namespace Mark33.Windows.App.Services.Pairing;

using System;
using System.Collections.Generic;
using System.Collections.Concurrent;
using System.Globalization;
using System.Diagnostics;
using System.Linq;
using System.Security.Cryptography;
using System.Text;
using System.Text.Json;
using System.Threading;
using System.Threading.Tasks;
using System.Runtime.InteropServices;

// Local diagnostics adapter. Avoids adding an external logging dependency.
internal sealed class PairingTraceLogger
{
    private static void Write(string level, Exception? exception, string message, object?[] values)
    {
        if (!Debugger.IsAttached) return;

        var context = values.Length == 0
            ? string.Empty
            : " | " + string.Join(" | ", values.Select(value => value?.ToString() ?? "<null>"));
        Debug.WriteLine($"[{level}] {message}{context}");
        if (exception is not null) Debug.WriteLine(exception);
    }

    public void LogError(Exception? exception, string message, params object?[] values) =>
        Write("ERROR", exception, message, values);

    public void LogWarning(string message, params object?[] values) =>
        Write("WARN", null, message, values);

    public void LogInformation(string message, params object?[] values) =>
        Write("INFO", null, message, values);

    public void LogDebug(Exception? exception, string message, params object?[] values) =>
        Write("DEBUG", exception, message, values);
}

/// <summary>
/// Windows-side pairing service for MARK 33 secure QR pairing.
/// Handles pairing offer verification, challenge/response, trust store management.
/// </summary>
public interface IPairingService
{
    Task<PairingServiceResult<PairingOfferEnvelope>> CreatePairingOfferAsync(DeviceIdentitySummary windowsIdentity, TimeSpan ttl, CancellationToken ct = default);
    Task<PairingServiceResult<PairingOffer>> VerifyPairingOfferAsync(string qrPayloadJson, CancellationToken ct = default);
    Task<PairingServiceResult<PairingChallenge>> CreatePairingChallengeAsync(string deviceId, CancellationToken ct = default);
    Task<PairingServiceResult<PairingComplete>> VerifyPairingConfirmAsync(PairingConfirm confirm, PairingChallenge challenge, CancellationToken ct = default);
    Task<PairingServiceResult<TrustedDeviceRecord>> GetTrustedDeviceAsync(string deviceId, CancellationToken ct = default);
    Task<PairingServiceResult<IReadOnlyList<TrustedDeviceRecord>>> ListTrustedDevicesAsync(CancellationToken ct = default);
    Task<PairingServiceResult<bool>> RevokeTrustAsync(string deviceId, string revokedDeviceId, CancellationToken ct = default);
    Task<PairingServiceResult<DeviceIdentitySummary>> GenerateOrLoadWindowsIdentityAsync(CancellationToken ct = default);
    Task<PairingServiceResult<string>> SignChallengePayloadAsync(PairingChallenge challenge, CancellationToken ct = default);
}

public record PairingServiceResult<T>(
    bool IsSuccess,
    T? Value,
    PairingErrorMessage? Error = null
)
{
    public static PairingServiceResult<T> Success(T value) => new(true, value);
    public static PairingServiceResult<T> Failure(PairingErrorMessage error) => new(false, default, error);
}

public sealed class PairingService : IPairingService
{
    private readonly PairingTraceLogger _logger = new();
    private readonly string _trustStorePath;
    private readonly string _identityPath;
    private readonly JsonSerializerOptions _jsonOptions;
    private readonly SemaphoreSlim _trustStoreLock = new(1, 1);
    private readonly SemaphoreSlim _identityLock = new(1, 1);
    private DeviceIdentitySummary? _windowsIdentity;
    private ECDsa? _windowsEcdsaKey;

    private sealed record PendingPairingOffer(
        TrustedDeviceRecord Device,
        DateTimeOffset ExpiresAtUtc,
        string OfferNonce);

    private sealed record PendingPairingChallenge(
        PairingChallenge Challenge,
        DateTimeOffset ExpiresAtUtc,
        PendingPairingOffer Offer);

    private readonly ConcurrentDictionary<string, PendingPairingOffer> _pendingOffers =
        new(StringComparer.Ordinal);

    private readonly ConcurrentDictionary<string, PendingPairingChallenge> _pendingChallenges =
        new(StringComparer.Ordinal);

    public PairingService()
    {
        _trustStorePath = GetTrustStorePath();
        _identityPath = Path.Combine(
            Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
            "MARK33", "Companion", "windows_identity.json");
        _jsonOptions = new JsonSerializerOptions
        {
            PropertyNamingPolicy = JsonNamingPolicy.CamelCase,
            WriteIndented = true,
            DefaultIgnoreCondition = JsonIgnoreCondition.WhenWritingNull
        };

        EnsureTrustStoreExists();
    }

    private static string GetTrustStorePath()
    {
        var appData = Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData);
        var mark33Dir = Path.Combine(appData, "MARK33", "Companion");
        Directory.CreateDirectory(mark33Dir);
        return Path.Combine(mark33Dir, "trusted_devices.json");
    }

    private void EnsureTrustStoreExists()
    {
        if (!File.Exists(_trustStorePath))
        {
            var empty = new List<TrustedDeviceRecord>();
            var json = JsonSerializer.Serialize(empty, _jsonOptions);
            File.WriteAllText(_trustStorePath, json, Encoding.UTF8);
        }

        var identityDir = Path.GetDirectoryName(_identityPath);
        if (!string.IsNullOrEmpty(identityDir))
        {
            Directory.CreateDirectory(identityDir);
        }
    }

    private async Task<List<TrustedDeviceRecord>> LoadTrustStoreAsync()
    {
        await _trustStoreLock.WaitAsync();
        try
        {
            var fileInfo = new FileInfo(_trustStorePath);
            if (!fileInfo.Exists)
            {
                throw new InvalidDataException("The existing trusted-device store is missing; refusing to recreate it during a read.");
            }

            if (fileInfo.Length > 4 * 1024 * 1024)
            {
                throw new InvalidDataException("The trusted-device store exceeds the supported size limit.");
            }

            var json = await File.ReadAllTextAsync(_trustStorePath, Encoding.UTF8);
            var records = JsonSerializer.Deserialize<List<TrustedDeviceRecord>>(json, _jsonOptions);
            if (records == null)
            {
                throw new InvalidDataException("The trusted-device store did not contain a JSON array.");
            }

            if (records.Count > 256
                || records.Select(record => record.DeviceId).Distinct(StringComparer.Ordinal).Count() != records.Count)
            {
                throw new InvalidDataException("The trusted-device store contains too many records or duplicate device IDs.");
            }

            foreach (var record in records)
            {
                var validation = PairingPolicy.ValidateTrustedDeviceRecord(record);
                if (!validation.IsValid)
                {
                    throw new InvalidDataException(
                        $"The trusted-device store contains an invalid record ({validation.ErrorCode}).");
                }
            }

            return records;
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to load trusted-device store; refusing to treat it as empty");
            throw new InvalidDataException(
                "Unable to safely read the trusted-device store. No trust changes were applied.",
                ex);
        }
        finally
        {
            _trustStoreLock.Release();
        }
    }

    private async Task SaveTrustStoreAsync(List<TrustedDeviceRecord> records)
    {
        await _trustStoreLock.WaitAsync();
        string? temporaryPath = null;
        try
        {
            if (records.Count > 256
                || records.Select(record => record.DeviceId).Distinct(StringComparer.Ordinal).Count() != records.Count)
            {
                throw new InvalidDataException("Refusing to save an oversized or ambiguous trusted-device store.");
            }

            foreach (var record in records)
            {
                var validation = PairingPolicy.ValidateTrustedDeviceRecord(record);
                if (!validation.IsValid)
                {
                    throw new InvalidDataException(
                        $"Refusing to save an invalid trusted-device record ({validation.ErrorCode}).");
                }
            }

            var directory = Path.GetDirectoryName(_trustStorePath)
                ?? throw new InvalidOperationException("Trust-store directory is unavailable.");
            Directory.CreateDirectory(directory);
            temporaryPath = Path.Combine(
                directory,
                "trusted_devices." + Guid.NewGuid().ToString("N") + ".tmp");

            var json = JsonSerializer.Serialize(records, _jsonOptions);
            await File.WriteAllTextAsync(temporaryPath, json, Encoding.UTF8);
            File.Move(temporaryPath, _trustStorePath, overwrite: true);
            temporaryPath = null;
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to atomically save trusted-device store");
            throw;
        }
        finally
        {
            if (temporaryPath != null)
            {
                try
                {
                    if (File.Exists(temporaryPath))
                    {
                        File.Delete(temporaryPath);
                    }
                }
                catch (Exception cleanupException)
                {
                    _logger.LogWarning("Unable to remove temporary trust-store file: {Reason}", cleanupException.Message);
                }
            }

            _trustStoreLock.Release();
        }
    }

    // --- Windows CNG-based P-256 Identity Management ---

    public async Task<PairingServiceResult<DeviceIdentitySummary>> GenerateOrLoadWindowsIdentityAsync(CancellationToken ct = default)
    {
        if (_windowsIdentity != null && _windowsEcdsaKey != null)
        {
            return PairingServiceResult<DeviceIdentitySummary>.Success(_windowsIdentity);
        }

        await _identityLock.WaitAsync(ct);
        try
        {
            // Check if identity already cached in memory
            if (_windowsIdentity != null && _windowsEcdsaKey != null)
            {
                return PairingServiceResult<DeviceIdentitySummary>.Success(_windowsIdentity);
            }

            // Try loading existing identity from disk
            if (File.Exists(_identityPath))
            {
                var json = await File.ReadAllTextAsync(_identityPath, Encoding.UTF8, ct);
                var identity = JsonSerializer.Deserialize<DeviceIdentitySummary>(json, _jsonOptions);
                if (identity != null)
                {
                    // Try to load the associated CNG key
                    var keyLoaded = TryLoadCngKey(identity);
                    if (keyLoaded)
                    {
                        _windowsIdentity = identity;
                        return PairingServiceResult<DeviceIdentitySummary>.Success(identity);
                    }
                    else
                    {
                        _logger.LogWarning("Failed to load CNG key for existing identity {DeviceId}, will regenerate", identity.DeviceId);
                    }
                }
            }

            // Generate new EC P-256 key pair using Windows CNG
            var (identity, ecdsaKey) = GenerateCngIdentity(ct);
            _windowsIdentity = identity;
            _windowsEcdsaKey = ecdsaKey;

            // Persist identity summary (public info only, no private key)
            var identityJson = JsonSerializer.Serialize(identity, _jsonOptions);
            await File.WriteAllTextAsync(_identityPath, identityJson, Encoding.UTF8, ct);

            _logger.LogInformation("Generated new Windows CNG EC P-256 identity: {DeviceId}", identity.DeviceId);
            return PairingServiceResult<DeviceIdentitySummary>.Success(identity);
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to generate or load Windows identity");
            return PairingServiceResult<DeviceIdentitySummary>.Failure(CreateError("INTERNAL_ERROR", "Failed to generate Windows identity", "PairingService", diagnosticDetail: ex.Message));
        }
        finally
        {
            _identityLock.Release();
        }
    }

    private bool TryLoadCngKey(DeviceIdentitySummary identity)
    {
        var keyContainerName = identity.KeyContainerName;
        if (string.IsNullOrWhiteSpace(keyContainerName)
            || !System.Text.RegularExpressions.Regex.IsMatch(
                keyContainerName,
                @"^MARK33-windows-[0-9a-f]{32}$",
                System.Text.RegularExpressions.RegexOptions.CultureInvariant))
        {
            // Legacy identity files do not contain their persistent CNG key name.
            // Create a fresh identity rather than guessing a container.
            return false;
        }

        try
        {
            var cngKey = CngKey.Open(
                keyContainerName,
                CngProvider.MicrosoftSoftwareKeyStorageProvider);
            _windowsEcdsaKey = new ECDsaCng(cngKey);
            return true;
        }
        catch (Exception ex)
        {
            _logger.LogDebug(ex, "Could not load existing CNG key for {DeviceId}", identity.DeviceId);
            return false;
        }
    }

    private (DeviceIdentitySummary identity, ECDsa ecdsaKey) GenerateCngIdentity(CancellationToken ct)
    {
        // Generate a new CNG ECDsa P-256 key
        var keyCreationParams = new CngKeyCreationParameters
        {
            ExportPolicy = CngExportPolicies.None, // Private key never exportable
            KeyCreationOptions = CngKeyCreationOptions.None,
            Provider = CngProvider.MicrosoftSoftwareKeyStorageProvider,
            KeyUsage = CngKeyUsages.Signing
        };

        var keyContainerName = $"MARK33-windows-{Guid.NewGuid():N}";
        keyCreationParams.Parameters.Add(new CngProperty("Length", BitConverter.GetBytes(256), CngPropertyOptions.None));

        CngKey cngKey;
        try
        {
            cngKey = CngKey.Create(CngAlgorithm.ECDsaP256, keyContainerName, keyCreationParams);
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to create CNG ECDsa P-256 key");
            throw new InvalidOperationException("Windows CNG key generation failed. Ensure CNG is available and the app has key creation permissions.", ex);
        }

        var ecdsa = new ECDsaCng(cngKey)
        {
            Key = cngKey
        };

        // Export public key to get fingerprint
        var publicKeyBytes = ecdsa.ExportSubjectPublicKeyInfo();
        var publicKeySpkiB64 = Convert.ToBase64String(publicKeyBytes);
        var fingerprintBytes = SHA256.HashData(publicKeyBytes);
        var hexUpper = string.Concat(fingerprintBytes.Select(b => b.ToString("X2")));
        var colonSeparated = string.Join(":", Enumerable.Range(0, 32).Select(i => hexUpper.Substring(i * 2, 2)));
        var shortFp = hexUpper.Substring(0, 16).ToUpperInvariant();
        var deviceId = $"windows-{hexUpper.Substring(0, 12).ToLowerInvariant()}";

        var identity = new DeviceIdentitySummary(
            Alias: PairingConstants.KeyAlias,
            DeviceId: deviceId,
            Algorithm: "EC P-256 (Windows CNG)",
            FingerprintSha256: colonSeparated,
            ShortFingerprint: string.Join("-", Enumerable.Range(0, 4).Select(i => shortFp.Substring(i * 4, 4))),
            CreatedAtUtc: DateTime.UtcNow.ToString("O"),
            PublicKeySpkiB64: publicKeySpkiB64,
            KeyContainerName: keyContainerName
        );

        return (identity, ecdsa);
    }

    // --- Challenge Payload Signing (Windows signs challenge for Android verification) ---

    public async Task<PairingServiceResult<string>> SignChallengePayloadAsync(PairingChallenge challenge, CancellationToken ct = default)
    {
        try
        {
            var identityResult = await GenerateOrLoadWindowsIdentityAsync(ct);
            if (!identityResult.IsSuccess || _windowsEcdsaKey == null)
            {
                return PairingServiceResult<string>.Failure(identityResult.Error ?? CreateError("NO_IDENTITY_KEY", "Windows identity key not available", "PairingService"));
            }

            var canonicalPayload = CreateCanonicalChallengePayload(challenge);
            var signatureBytes = _windowsEcdsaKey.SignData(canonicalPayload, HashAlgorithmName.SHA256, DSASignatureFormat.Rfc3279DerSequence);
            var signatureB64 = Convert.ToBase64String(signatureBytes);

            _logger.LogInformation("Signed challenge payload for request {RequestId}", challenge.RequestId);
            return PairingServiceResult<string>.Success(signatureB64);
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to sign challenge payload");
            return PairingServiceResult<string>.Failure(CreateError("SIGN_FAILED", "Failed to sign challenge", "PairingService", diagnosticDetail: ex.Message));
        }
    }

    private static byte[] CreateCanonicalChallengePayload(PairingChallenge challenge)
    {
        // Canonical serialization: requestId|deviceId|nonce|issuedAtUtc
        // Must match Android's canonicalization exactly
        var payload = $"{challenge.RequestId}|{challenge.DeviceId}|{challenge.Nonce}|{challenge.IssuedAtUtc}";
        return Encoding.UTF8.GetBytes(payload);
    }

    // --- Pairing Offer Verification ---

    public async Task<PairingServiceResult<PairingOffer>> VerifyPairingOfferAsync(
        string qrPayloadJson,
        CancellationToken ct = default)
    {
        try
        {
            ct.ThrowIfCancellationRequested();
            if (string.IsNullOrWhiteSpace(qrPayloadJson) || qrPayloadJson.Length > 16_384)
            {
                return PairingServiceResult<PairingOffer>.Failure(CreateError(
                    "INVALID_OFFER_SIZE",
                    "Pairing QR payload is empty or exceeds the supported size",
                    "PairingOfferEnvelope"));
            }

            var envelope = JsonSerializer.Deserialize<PairingOfferEnvelope>(qrPayloadJson, _jsonOptions);
            if (envelope == null)
            {
                return PairingServiceResult<PairingOffer>.Failure(CreateError(
                    "INVALID_OFFER",
                    "QR payload deserialization failed",
                    "PairingOfferEnvelope"));
            }

            var policy = PairingPolicy.ValidatePairingOfferEnvelope(envelope);
            if (!policy.IsValid)
            {
                return PairingServiceResult<PairingOffer>.Failure(CreateError(
                    policy.ErrorCode ?? "INVALID_OFFER",
                    policy.ErrorMessage ?? "Pairing offer failed validation",
                    "PairingOfferEnvelope",
                    retryable: policy.Retryable));
            }

            var now = DateTimeOffset.UtcNow;
            if (!DateTimeOffset.TryParse(
                    envelope.IssuedAtUtc,
                    CultureInfo.InvariantCulture,
                    DateTimeStyles.AssumeUniversal | DateTimeStyles.AdjustToUniversal,
                    out var issuedAt)
                || !DateTimeOffset.TryParse(
                    envelope.ExpiresAtUtc,
                    CultureInfo.InvariantCulture,
                    DateTimeStyles.AssumeUniversal | DateTimeStyles.AdjustToUniversal,
                    out var expiresAt)
                || issuedAt > now.AddSeconds(5)
                || expiresAt <= now
                || expiresAt <= issuedAt
                || expiresAt - issuedAt > TimeSpan.FromMinutes(5))
            {
                return PairingServiceResult<PairingOffer>.Failure(CreateError(
                    "INVALID_OFFER_TIME",
                    "Pairing offer timestamps are invalid, expired or exceed the five-minute limit",
                    "PairingOfferEnvelope",
                    retryable: true));
            }

            var publicKeyPolicy = PairingPolicy.ValidatePublicKeyFingerprint(
                envelope.PublicKeySpkiB64 ?? string.Empty,
                envelope.FingerprintSha256);
            if (!publicKeyPolicy.IsValid)
            {
                return PairingServiceResult<PairingOffer>.Failure(CreateError(
                    publicKeyPolicy.ErrorCode ?? "INVALID_PUBLIC_KEY",
                    publicKeyPolicy.ErrorMessage ?? "Pairing public key validation failed",
                    "PairingOfferEnvelope"));
            }

            var trustStore = await LoadTrustStoreAsync();
            var existing = trustStore.FirstOrDefault(device =>
                string.Equals(device.DeviceId, envelope.DeviceId, StringComparison.Ordinal));
            if (existing is { IsRevoked: false })
            {
                return PairingServiceResult<PairingOffer>.Failure(CreateError(
                    "DEVICE_ALREADY_TRUSTED",
                    "This device is already trusted. Revoke it before starting a new pairing ceremony.",
                    "TrustStore",
                    requiredAction: "Review or revoke the existing trusted-device record"));
            }

            var pendingDevice = new TrustedDeviceRecord(
                DeviceId: envelope.DeviceId,
                DeviceModel: envelope.DeviceModel,
                FingerprintSha256: envelope.FingerprintSha256,
                Platform: "android",
                PairedAtUtc: now.ToString("O"),
                LastSeenAtUtc: now.ToString("O"),
                IsRevoked: false,
                RevokedAtUtc: null,
                Capabilities: new List<string>(),
                PublicKeySpkiB64: envelope.PublicKeySpkiB64);

            // Pending offers stay in memory only. Scanning a QR code must never
            // create a trusted-device record before signed proof is verified.
            var pendingOffer = new PendingPairingOffer(
                pendingDevice,
                expiresAt,
                envelope.Nonce);
            _pendingOffers[envelope.DeviceId] = pendingOffer;

            foreach (var pendingChallenge in _pendingChallenges)
            {
                if (string.Equals(
                    pendingChallenge.Value.Offer.Device.DeviceId,
                    envelope.DeviceId,
                    StringComparison.Ordinal))
                {
                    _pendingChallenges.TryRemove(pendingChallenge.Key, out _);
                }
            }

            var offer = new PairingOffer(
                ProtocolVersion: envelope.ProtocolVersion,
                DeviceId: envelope.DeviceId,
                VerificationCode: envelope.VerificationCode,
                Nonce: envelope.Nonce,
                FingerprintSha256: envelope.FingerprintSha256,
                IssuedAtUtc: envelope.IssuedAtUtc,
                ExpiresAtUtc: envelope.ExpiresAtUtc,
                TtlSeconds: Math.Max(1, (int)Math.Ceiling((expiresAt - now).TotalSeconds)),
                QrPayloadJson: qrPayloadJson);

            _logger.LogInformation(
                "Validated pairing offer for device {DeviceId}; pending state is memory-only until proof",
                envelope.DeviceId);
            return PairingServiceResult<PairingOffer>.Success(offer);
        }
        catch (JsonException ex)
        {
            _logger.LogError(ex, "JSON parsing failed for pairing offer");
            return PairingServiceResult<PairingOffer>.Failure(CreateError(
                "INVALID_JSON",
                "Invalid JSON in QR payload",
                "PairingOfferEnvelope",
                diagnosticDetail: ex.Message));
        }
        catch (OperationCanceledException)
        {
            throw;
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Unexpected error verifying pairing offer");
            return PairingServiceResult<PairingOffer>.Failure(CreateError(
                "INTERNAL_ERROR",
                "Failed to verify pairing offer",
                "PairingService",
                diagnosticDetail: ex.Message));
        }
    }

    // --- Challenge Creation ---

    public async Task<PairingServiceResult<PairingChallenge>> CreatePairingChallengeAsync(
        string deviceId,
        CancellationToken ct = default)
    {
        try
        {
            await Task.CompletedTask.ConfigureAwait(false);
            ct.ThrowIfCancellationRequested();
            if (string.IsNullOrWhiteSpace(deviceId)
                || !_pendingOffers.TryGetValue(deviceId, out var pendingOffer))
            {
                return PairingServiceResult<PairingChallenge>.Failure(CreateError(
                    "OFFER_REQUIRED",
                    "A validated, unexpired peer offer is required before creating a challenge",
                    "PairingChallenge",
                    requiredAction: "Scan a fresh peer pairing QR code first"));
            }

            var now = DateTimeOffset.UtcNow;
            if (pendingOffer.ExpiresAtUtc <= now)
            {
                _pendingOffers.TryRemove(deviceId, out _);
                return PairingServiceResult<PairingChallenge>.Failure(CreateError(
                    "OFFER_EXPIRED",
                    "The peer pairing offer has expired",
                    "PairingChallenge",
                    retryable: true));
            }

            foreach (var expired in _pendingChallenges)
            {
                if (expired.Value.ExpiresAtUtc <= now)
                {
                    _pendingChallenges.TryRemove(expired.Key, out _);
                }
            }

            var requestId = Guid.NewGuid().ToString("N");
            var nonceBytes = RandomNumberGenerator.GetBytes(16);
            var nonce = Convert.ToBase64String(nonceBytes)
                .TrimEnd('=')
                .Replace('+', '-')
                .Replace('/', '_');
            var challenge = new PairingChallenge(
                RequestId: requestId,
                DeviceId: deviceId,
                Nonce: nonce,
                IssuedAtUtc: now.ToString("O"));

            var challengeExpiry = now.AddSeconds(PairingConstants.ChallengeTtlSeconds);
            if (pendingOffer.ExpiresAtUtc < challengeExpiry)
            {
                challengeExpiry = pendingOffer.ExpiresAtUtc;
            }

            _pendingChallenges[requestId] = new PendingPairingChallenge(
                challenge,
                challengeExpiry,
                pendingOffer);

            _logger.LogInformation(
                "Created one-time pairing challenge for device {DeviceId}, request {RequestId}",
                deviceId,
                requestId);
            return PairingServiceResult<PairingChallenge>.Success(challenge);
        }
        catch (OperationCanceledException)
        {
            throw;
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to create pairing challenge");
            return PairingServiceResult<PairingChallenge>.Failure(CreateError(
                "INTERNAL_ERROR",
                "Failed to create pairing challenge",
                "PairingService",
                diagnosticDetail: ex.Message));
        }
    }

    // --- Pairing Confirmation Verification (ECDSA signature verification) ---

    public async Task<PairingServiceResult<PairingComplete>> VerifyPairingConfirmAsync(
        PairingConfirm confirm,
        PairingChallenge challenge,
        CancellationToken ct = default)
    {
        try
        {
            ct.ThrowIfCancellationRequested();
            if (confirm == null || challenge == null)
            {
                return PairingServiceResult<PairingComplete>.Failure(CreateError(
                    "INVALID_CONFIRM",
                    "Both pairing confirm and the issued challenge are required",
                    "PairingConfirm"));
            }

            var policy = PairingPolicy.ValidatePairingConfirm(confirm, challenge);
            if (!policy.IsValid)
            {
                return PairingServiceResult<PairingComplete>.Failure(CreateError(
                    policy.ErrorCode ?? "INVALID_CONFIRM",
                    policy.ErrorMessage ?? "Pairing confirmation failed validation",
                    "PairingConfirm",
                    retryable: policy.Retryable));
            }

            if (!_pendingChallenges.TryGetValue(challenge.RequestId, out var pendingChallenge)
                || pendingChallenge.Challenge != challenge)
            {
                return PairingServiceResult<PairingComplete>.Failure(CreateError(
                    "CHALLENGE_NOT_ISSUED",
                    "This challenge was not issued by this pairing service or has already been consumed",
                    "PairingConfirm",
                    requiredAction: "Start a fresh pairing challenge"));
            }

            var now = DateTimeOffset.UtcNow;
            if (pendingChallenge.ExpiresAtUtc <= now
                || pendingChallenge.Offer.ExpiresAtUtc <= now)
            {
                _pendingChallenges.TryRemove(challenge.RequestId, out _);
                return PairingServiceResult<PairingComplete>.Failure(CreateError(
                    "CHALLENGE_EXPIRED",
                    "The pairing challenge or its peer offer has expired",
                    "PairingConfirm",
                    retryable: true));
            }

            if (!DateTimeOffset.TryParse(
                    challenge.IssuedAtUtc,
                    CultureInfo.InvariantCulture,
                    DateTimeStyles.AssumeUniversal | DateTimeStyles.AdjustToUniversal,
                    out var challengeIssuedAt)
                || !DateTimeOffset.TryParse(
                    confirm.VerifiedAtUtc,
                    CultureInfo.InvariantCulture,
                    DateTimeStyles.AssumeUniversal | DateTimeStyles.AdjustToUniversal,
                    out var verifiedAt)
                || verifiedAt < challengeIssuedAt.AddSeconds(-5)
                || verifiedAt > now.AddSeconds(5)
                || now - challengeIssuedAt > TimeSpan.FromSeconds(PairingConstants.ChallengeTtlSeconds))
            {
                _pendingChallenges.TryRemove(challenge.RequestId, out _);
                return PairingServiceResult<PairingComplete>.Failure(CreateError(
                    "CONFIRM_TIMESTAMP_INVALID",
                    "The signed confirmation timestamp is outside the challenge validity window",
                    "PairingConfirm",
                    retryable: true));
            }

            if (confirm.Signature.Length > 512 || !IsValidBase64(confirm.Signature))
            {
                _pendingChallenges.TryRemove(challenge.RequestId, out _);
                return PairingServiceResult<PairingComplete>.Failure(CreateError(
                    "INVALID_SIGNATURE",
                    "The ECDSA signature is malformed or exceeds the supported size",
                    "PairingConfirm"));
            }

            // Consume the challenge before signature verification. Even an invalid
            // attempt cannot replay the same nonce; a fresh challenge is required.
            if (!_pendingChallenges.TryRemove(challenge.RequestId, out var consumedChallenge)
                || consumedChallenge.Challenge != challenge)
            {
                return PairingServiceResult<PairingComplete>.Failure(CreateError(
                    "CHALLENGE_ALREADY_USED",
                    "The pairing challenge has already been consumed",
                    "PairingConfirm",
                    retryable: true));
            }

            var peer = pendingChallenge.Offer.Device;
            var keyPolicy = PairingPolicy.ValidatePublicKeyFingerprint(
                peer.PublicKeySpkiB64 ?? string.Empty,
                peer.FingerprintSha256);
            if (!keyPolicy.IsValid)
            {
                return PairingServiceResult<PairingComplete>.Failure(CreateError(
                    keyPolicy.ErrorCode ?? "INVALID_PUBLIC_KEY",
                    keyPolicy.ErrorMessage ?? "Peer public key validation failed",
                    "PairingConfirm"));
            }

            var signatureBytes = Convert.FromBase64String(confirm.Signature);
            var publicKeyBytes = Convert.FromBase64String(peer.PublicKeySpkiB64!);
            using (var peerKey = ECDsa.Create())
            {
                peerKey.ImportSubjectPublicKeyInfo(publicKeyBytes, out var bytesConsumed);
                if (bytesConsumed != publicKeyBytes.Length
                    || peerKey.KeySize != 256
                    || !peerKey.VerifyData(
                        CreateCanonicalChallengePayload(challenge),
                        signatureBytes,
                        HashAlgorithmName.SHA256,
                        DSASignatureFormat.Rfc3279DerSequence))
                {
                    return PairingServiceResult<PairingComplete>.Failure(CreateError(
                        "SIGNATURE_VERIFICATION_FAILED",
                        "ECDSA signature or peer public-key validation failed",
                        "PairingConfirm"));
                }
            }

            var windowsIdentityResult = await GenerateOrLoadWindowsIdentityAsync(ct);
            if (!windowsIdentityResult.IsSuccess || windowsIdentityResult.Value == null)
            {
                return PairingServiceResult<PairingComplete>.Failure(
                    windowsIdentityResult.Error
                    ?? CreateError("NO_WINDOWS_IDENTITY", "Windows identity is not available", "PairingService"));
            }

            var trustStore = await LoadTrustStoreAsync();
            var existingIndex = trustStore.FindIndex(device =>
                string.Equals(device.DeviceId, peer.DeviceId, StringComparison.Ordinal));
            if (existingIndex >= 0 && !trustStore[existingIndex].IsRevoked)
            {
                return PairingServiceResult<PairingComplete>.Failure(CreateError(
                    "DEVICE_ALREADY_TRUSTED",
                    "The peer became trusted during this pairing attempt. Review the existing device record.",
                    "TrustStore"));
            }

            var establishedAt = DateTimeOffset.UtcNow.ToString("O");
            var trustedRecord = peer with
            {
                PairedAtUtc = establishedAt,
                LastSeenAtUtc = establishedAt,
                IsRevoked = false,
                RevokedAtUtc = null,
                // No remote capabilities are granted by identity pairing alone.
                Capabilities = new List<string>()
            };

            if (existingIndex >= 0)
            {
                trustStore[existingIndex] = trustedRecord;
            }
            else
            {
                trustStore.Add(trustedRecord);
            }
            await SaveTrustStoreAsync(trustStore);

            _pendingOffers.TryRemove(peer.DeviceId, out _);
            foreach (var staleChallenge in _pendingChallenges)
            {
                if (string.Equals(
                    staleChallenge.Value.Offer.Device.DeviceId,
                    peer.DeviceId,
                    StringComparison.Ordinal))
                {
                    _pendingChallenges.TryRemove(staleChallenge.Key, out _);
                }
            }

            var complete = new PairingComplete(
                ProtocolVersion: PairingConstants.ProtocolVersion,
                SessionId: Guid.NewGuid().ToString("N"),
                DeviceId: windowsIdentityResult.Value.DeviceId,
                PeerDeviceId: peer.DeviceId,
                EstablishedAtUtc: establishedAt,
                Capabilities: new List<string>());

            _logger.LogInformation(
                "Pairing identity proof completed for device {DeviceId}; capabilities remain ungranted",
                peer.DeviceId);
            return PairingServiceResult<PairingComplete>.Success(complete);
        }
        catch (OperationCanceledException)
        {
            throw;
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to verify pairing confirm");
            return PairingServiceResult<PairingComplete>.Failure(CreateError(
                "INTERNAL_ERROR",
                "Failed to verify pairing confirm",
                "PairingService",
                diagnosticDetail: ex.Message));
        }
    }

    // --- Trust Store Operations ---

    public async Task<PairingServiceResult<TrustedDeviceRecord>> GetTrustedDeviceAsync(string deviceId, CancellationToken ct = default)
    {
        try
        {
            var trustStore = await LoadTrustStoreAsync();
            var record = trustStore.FirstOrDefault(d => d.DeviceId == deviceId && !d.IsRevoked);
            if (record == null)
            {
                return PairingServiceResult<TrustedDeviceRecord>.Failure(CreateError("DEVICE_NOT_TRUSTED", $"Device {deviceId} is not trusted or has been revoked", "TrustStore"));
            }
            return PairingServiceResult<TrustedDeviceRecord>.Success(record);
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to get trusted device {DeviceId}", deviceId);
            return PairingServiceResult<TrustedDeviceRecord>.Failure(CreateError("INTERNAL_ERROR", "Failed to retrieve trusted device", "TrustStore", diagnosticDetail: ex.Message));
        }
    }

    public async Task<PairingServiceResult<IReadOnlyList<TrustedDeviceRecord>>> ListTrustedDevicesAsync(CancellationToken ct = default)
    {
        try
        {
            var trustStore = await LoadTrustStoreAsync();
            var active = trustStore.Where(d => !d.IsRevoked).ToList().AsReadOnly();
            return PairingServiceResult<IReadOnlyList<TrustedDeviceRecord>>.Success(active);
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to list trusted devices");
            return PairingServiceResult<IReadOnlyList<TrustedDeviceRecord>>.Failure(CreateError("INTERNAL_ERROR", "Failed to list trusted devices", "TrustStore", diagnosticDetail: ex.Message));
        }
    }

    public async Task<PairingServiceResult<bool>> RevokeTrustAsync(string deviceId, string revokedDeviceId, CancellationToken ct = default)
    {
        try
        {
            var trustStore = await LoadTrustStoreAsync();
            var record = trustStore.FirstOrDefault(d => d.DeviceId == revokedDeviceId);
            if (record == null)
            {
                return PairingServiceResult<bool>.Failure(CreateError("DEVICE_NOT_FOUND", $"Device {revokedDeviceId} not found in trust store", "TrustStore"));
            }

            var revokedRecord = record with
            {
                IsRevoked = true,
                RevokedAtUtc = DateTime.UtcNow.ToString("O")
            };

            var index = trustStore.FindIndex(d => d.DeviceId == revokedDeviceId);
            trustStore[index] = revokedRecord;
            await SaveTrustStoreAsync(trustStore);

            _pendingOffers.TryRemove(revokedDeviceId, out _);
            foreach (var pendingChallenge in _pendingChallenges)
            {
                if (string.Equals(
                    pendingChallenge.Value.Offer.Device.DeviceId,
                    revokedDeviceId,
                    StringComparison.Ordinal))
                {
                    _pendingChallenges.TryRemove(pendingChallenge.Key, out _);
                }
            }

            _logger.LogInformation("Revoked trust for device {RevokedDeviceId} by {DeviceId}", revokedDeviceId, deviceId);
            return PairingServiceResult<bool>.Success(true);
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to revoke trust for {RevokedDeviceId}", revokedDeviceId);
            return PairingServiceResult<bool>.Failure(CreateError("INTERNAL_ERROR", "Failed to revoke trust", "TrustStore", diagnosticDetail: ex.Message));
        }
    }

    public async Task<PairingServiceResult<PairingOfferEnvelope>> CreatePairingOfferAsync(
        DeviceIdentitySummary windowsIdentity,
        TimeSpan ttl,
        CancellationToken ct = default)
    {
namespace Mark33.Windows.App.Services.Pairing;

using System;
using System.Collections.Generic;
using System.Collections.Concurrent;
using System.Globalization;
using System.Diagnostics;
using System.Linq;
using System.Security.Cryptography;
using System.Text;
using System.Text.Json;
using System.Threading;
using System.Threading.Tasks;
using System.Runtime.InteropServices;

// Local diagnostics adapter. Avoids adding an external logging dependency.
internal sealed class PairingTraceLogger
{
    private static void Write(string level, Exception? exception, string message, object?[] values)
    {
        if (!Debugger.IsAttached) return;

        var context = values.Length == 0
            ? string.Empty
            : " | " + string.Join(" | ", values.Select(value => value?.ToString() ?? "<null>"));
        Debug.WriteLine($"[{level}] {message}{context}");
        if (exception is not null) Debug.WriteLine(exception);
    }

    public void LogError(Exception? exception, string message, params object?[] values) =>
        Write("ERROR", exception, message, values);

    public void LogWarning(string message, params object?[] values) =>
        Write("WARN", null, message, values);

    public void LogInformation(string message, params object?[] values) =>
        Write("INFO", null, message, values);

    public void LogDebug(Exception? exception, string message, params object?[] values) =>
        Write("DEBUG", exception, message, values);
}

/// <summary>
/// Windows-side pairing service for MARK 33 secure QR pairing.
/// Handles pairing offer verification, challenge/response, trust store management.
/// </summary>
public interface IPairingService
{
    Task<PairingServiceResult<PairingOfferEnvelope>> CreatePairingOfferAsync(DeviceIdentitySummary windowsIdentity, TimeSpan ttl, CancellationToken ct = default);
    Task<PairingServiceResult<PairingOffer>> VerifyPairingOfferAsync(string qrPayloadJson, CancellationToken ct = default);
    Task<PairingServiceResult<PairingChallenge>> CreatePairingChallengeAsync(string deviceId, CancellationToken ct = default);
    Task<PairingServiceResult<PairingComplete>> VerifyPairingConfirmAsync(PairingConfirm confirm, PairingChallenge challenge, CancellationToken ct = default);
    Task<PairingServiceResult<TrustedDeviceRecord>> GetTrustedDeviceAsync(string deviceId, CancellationToken ct = default);
    Task<PairingServiceResult<IReadOnlyList<TrustedDeviceRecord>>> ListTrustedDevicesAsync(CancellationToken ct = default);
    Task<PairingServiceResult<bool>> RevokeTrustAsync(string deviceId, string revokedDeviceId, CancellationToken ct = default);
    Task<PairingServiceResult<DeviceIdentitySummary>> GenerateOrLoadWindowsIdentityAsync(CancellationToken ct = default);
    Task<PairingServiceResult<string>> SignChallengePayloadAsync(PairingChallenge challenge, CancellationToken ct = default);
}

public record PairingServiceResult<T>(
    bool IsSuccess,
    T? Value,
    PairingErrorMessage? Error = null
)
{
    public static PairingServiceResult<T> Success(T value) => new(true, value);
    public static PairingServiceResult<T> Failure(PairingErrorMessage error) => new(false, default, error);
}

public sealed class PairingService : IPairingService
{
    private readonly PairingTraceLogger _logger = new();
    private readonly string _trustStorePath;
    private readonly string _identityPath;
    private readonly JsonSerializerOptions _jsonOptions;
    private readonly SemaphoreSlim _trustStoreLock = new(1, 1);
    private readonly SemaphoreSlim _identityLock = new(1, 1);
    private DeviceIdentitySummary? _windowsIdentity;
    private ECDsa? _windowsEcdsaKey;

    private sealed record PendingPairingOffer(
        TrustedDeviceRecord Device,
        DateTimeOffset ExpiresAtUtc,
        string OfferNonce);

    private sealed record PendingPairingChallenge(
        PairingChallenge Challenge,
        DateTimeOffset ExpiresAtUtc,
        PendingPairingOffer Offer);

    private readonly ConcurrentDictionary<string, PendingPairingOffer> _pendingOffers =
        new(StringComparer.Ordinal);

    private readonly ConcurrentDictionary<string, PendingPairingChallenge> _pendingChallenges =
        new(StringComparer.Ordinal);

    public PairingService()
    {
        _trustStorePath = GetTrustStorePath();
        _identityPath = Path.Combine(
            Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
            "MARK33", "Companion", "windows_identity.json");
        _jsonOptions = new JsonSerializerOptions
        {
            PropertyNamingPolicy = JsonNamingPolicy.CamelCase,
            WriteIndented = true,
            DefaultIgnoreCondition = JsonIgnoreCondition.WhenWritingNull
        };

        EnsureTrustStoreExists();
    }

    private static string GetTrustStorePath()
    {
        var appData = Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData);
        var mark33Dir = Path.Combine(appData, "MARK33", "Companion");
        Directory.CreateDirectory(mark33Dir);
        return Path.Combine(mark33Dir, "trusted_devices.json");
    }

    private void EnsureTrustStoreExists()
    {
        if (!File.Exists(_trustStorePath))
        {
            var empty = new List<TrustedDeviceRecord>();
            var json = JsonSerializer.Serialize(empty, _jsonOptions);
            File.WriteAllText(_trustStorePath, json, Encoding.UTF8);
        }

        var identityDir = Path.GetDirectoryName(_identityPath);
        if (!string.IsNullOrEmpty(identityDir))
        {
            Directory.CreateDirectory(identityDir);
        }
    }

    private async Task<List<TrustedDeviceRecord>> LoadTrustStoreAsync()
    {
        await _trustStoreLock.WaitAsync();
        try
        {
            var fileInfo = new FileInfo(_trustStorePath);
            if (!fileInfo.Exists)
            {
                throw new InvalidDataException("The existing trusted-device store is missing; refusing to recreate it during a read.");
            }

            if (fileInfo.Length > 4 * 1024 * 1024)
            {
                throw new InvalidDataException("The trusted-device store exceeds the supported size limit.");
            }

            var json = await File.ReadAllTextAsync(_trustStorePath, Encoding.UTF8);
            var records = JsonSerializer.Deserialize<List<TrustedDeviceRecord>>(json, _jsonOptions);
            if (records == null)
            {
                throw new InvalidDataException("The trusted-device store did not contain a JSON array.");
            }

            if (records.Count > 256
                || records.Select(record => record.DeviceId).Distinct(StringComparer.Ordinal).Count() != records.Count)
            {
                throw new InvalidDataException("The trusted-device store contains too many records or duplicate device IDs.");
            }

            foreach (var record in records)
            {
                var validation = PairingPolicy.ValidateTrustedDeviceRecord(record);
                if (!validation.IsValid)
                {
                    throw new InvalidDataException(
                        $"The trusted-device store contains an invalid record ({validation.ErrorCode}).");
                }
            }

            return records;
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to load trusted-device store; refusing to treat it as empty");
            throw new InvalidDataException(
                "Unable to safely read the trusted-device store. No trust changes were applied.",
                ex);
        }
        finally
        {
            _trustStoreLock.Release();
        }
    }

    private async Task SaveTrustStoreAsync(List<TrustedDeviceRecord> records)
    {
        await _trustStoreLock.WaitAsync();
        string? temporaryPath = null;
        try
        {
            if (records.Count > 256
                || records.Select(record => record.DeviceId).Distinct(StringComparer.Ordinal).Count() != records.Count)
            {
                throw new InvalidDataException("Refusing to save an oversized or ambiguous trusted-device store.");
            }

            foreach (var record in records)
            {
                var validation = PairingPolicy.ValidateTrustedDeviceRecord(record);
                if (!validation.IsValid)
                {
                    throw new InvalidDataException(
                        $"Refusing to save an invalid trusted-device record ({validation.ErrorCode}).");
                }
            }

            var directory = Path.GetDirectoryName(_trustStorePath)
                ?? throw new InvalidOperationException("Trust-store directory is unavailable.");
            Directory.CreateDirectory(directory);
            temporaryPath = Path.Combine(
                directory,
                "trusted_devices." + Guid.NewGuid().ToString("N") + ".tmp");

            var json = JsonSerializer.Serialize(records, _jsonOptions);
            await File.WriteAllTextAsync(temporaryPath, json, Encoding.UTF8);
            File.Move(temporaryPath, _trustStorePath, overwrite: true);
            temporaryPath = null;
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to atomically save trusted-device store");
            throw;
        }
        finally
        {
            if (temporaryPath != null)
            {
                try
                {
                    if (File.Exists(temporaryPath))
                    {
                        File.Delete(temporaryPath);
                    }
                }
                catch (Exception cleanupException)
                {
                    _logger.LogWarning("Unable to remove temporary trust-store file: {Reason}", cleanupException.Message);
                }
            }

            _trustStoreLock.Release();
        }
    }

    // --- Windows CNG-based P-256 Identity Management ---

    public async Task<PairingServiceResult<DeviceIdentitySummary>> GenerateOrLoadWindowsIdentityAsync(CancellationToken ct = default)
    {
        if (_windowsIdentity != null && _windowsEcdsaKey != null)
        {
            return PairingServiceResult<DeviceIdentitySummary>.Success(_windowsIdentity);
        }

        await _identityLock.WaitAsync(ct);
        try
        {
            // Check if identity already cached in memory
            if (_windowsIdentity != null && _windowsEcdsaKey != null)
            {
                return PairingServiceResult<DeviceIdentitySummary>.Success(_windowsIdentity);
            }

            // Try loading existing identity from disk
            if (File.Exists(_identityPath))
            {
                var json = await File.ReadAllTextAsync(_identityPath, Encoding.UTF8, ct);
                var identity = JsonSerializer.Deserialize<DeviceIdentitySummary>(json, _jsonOptions);
                if (identity != null)
                {
                    // Try to load the associated CNG key
                    var keyLoaded = TryLoadCngKey(identity);
                    if (keyLoaded)
                    {
                        _windowsIdentity = identity;
                        return PairingServiceResult<DeviceIdentitySummary>.Success(identity);
                    }
                    else
                    {
                        _logger.LogWarning("Failed to load CNG key for existing identity {DeviceId}, will regenerate", identity.DeviceId);
                    }
                }
            }

            // Generate new EC P-256 key pair using Windows CNG
            var (identity, ecdsaKey) = GenerateCngIdentity(ct);
            _windowsIdentity = identity;
            _windowsEcdsaKey = ecdsaKey;

            // Persist identity summary (public info only, no private key)
            var identityJson = JsonSerializer.Serialize(identity, _jsonOptions);
            await File.WriteAllTextAsync(_identityPath, identityJson, Encoding.UTF8, ct);

            _logger.LogInformation("Generated new Windows CNG EC P-256 identity: {DeviceId}", identity.DeviceId);
            return PairingServiceResult<DeviceIdentitySummary>.Success(identity);
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to generate or load Windows identity");
            return PairingServiceResult<DeviceIdentitySummary>.Failure(CreateError("INTERNAL_ERROR", "Failed to generate Windows identity", "PairingService", diagnosticDetail: ex.Message));
        }
        finally
        {
            _identityLock.Release();
        }
    }

    private bool TryLoadCngKey(DeviceIdentitySummary identity)
    {
        var keyContainerName = identity.KeyContainerName;
        if (string.IsNullOrWhiteSpace(keyContainerName)
            || !System.Text.RegularExpressions.Regex.IsMatch(
                keyContainerName,
                @"^MARK33-windows-[0-9a-f]{32}$",
                System.Text.RegularExpressions.RegexOptions.CultureInvariant))
        {
            // Legacy identity files do not contain their persistent CNG key name.
            // Create a fresh identity rather than guessing a container.
            return false;
        }

        try
        {
            var cngKey = CngKey.Open(
                keyContainerName,
                CngProvider.MicrosoftSoftwareKeyStorageProvider);
            _windowsEcdsaKey = new ECDsaCng(cngKey);
            return true;
        }
        catch (Exception ex)
        {
            _logger.LogDebug(ex, "Could not load existing CNG key for {DeviceId}", identity.DeviceId);
            return false;
        }
    }

    private (DeviceIdentitySummary identity, ECDsa ecdsaKey) GenerateCngIdentity(CancellationToken ct)
    {
        // Generate a new CNG ECDsa P-256 key
        var keyCreationParams = new CngKeyCreationParameters
        {
            ExportPolicy = CngExportPolicies.None, // Private key never exportable
            KeyCreationOptions = CngKeyCreationOptions.None,
            Provider = CngProvider.MicrosoftSoftwareKeyStorageProvider,
            KeyUsage = CngKeyUsages.Signing
        };

        var keyContainerName = $"MARK33-windows-{Guid.NewGuid():N}";
        keyCreationParams.Parameters.Add(new CngProperty("Length", BitConverter.GetBytes(256), CngPropertyOptions.None));

        CngKey cngKey;
        try
        {
            cngKey = CngKey.Create(CngAlgorithm.ECDsaP256, keyContainerName, keyCreationParams);
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to create CNG ECDsa P-256 key");
            throw new InvalidOperationException("Windows CNG key generation failed. Ensure CNG is available and the app has key creation permissions.", ex);
        }

        var ecdsa = new ECDsaCng(cngKey)
        {
            Key = cngKey
        };

        // Export public key to get fingerprint
        var publicKeyBytes = ecdsa.ExportSubjectPublicKeyInfo();
        var publicKeySpkiB64 = Convert.ToBase64String(publicKeyBytes);
        var fingerprintBytes = SHA256.HashData(publicKeyBytes);
        var hexUpper = string.Concat(fingerprintBytes.Select(b => b.ToString("X2")));
        var colonSeparated = string.Join(":", Enumerable.Range(0, 32).Select(i => hexUpper.Substring(i * 2, 2)));
        var shortFp = hexUpper.Substring(0, 16).ToUpperInvariant();
        var deviceId = $"windows-{hexUpper.Substring(0, 12).ToLowerInvariant()}";

        var identity = new DeviceIdentitySummary(
            Alias: PairingConstants.KeyAlias,
            DeviceId: deviceId,
            Algorithm: "EC P-256 (Windows CNG)",
            FingerprintSha256: colonSeparated,
            ShortFingerprint: string.Join("-", Enumerable.Range(0, 4).Select(i => shortFp.Substring(i * 4, 4))),
            CreatedAtUtc: DateTime.UtcNow.ToString("O"),
            PublicKeySpkiB64: publicKeySpkiB64,
            KeyContainerName: keyContainerName
        );

        return (identity, ecdsa);
    }

    // --- Challenge Payload Signing (Windows signs challenge for Android verification) ---

    public async Task<PairingServiceResult<string>> SignChallengePayloadAsync(PairingChallenge challenge, CancellationToken ct = default)
    {
        try
        {
            var identityResult = await GenerateOrLoadWindowsIdentityAsync(ct);
            if (!identityResult.IsSuccess || _windowsEcdsaKey == null)
            {
                return PairingServiceResult<string>.Failure(identityResult.Error ?? CreateError("NO_IDENTITY_KEY", "Windows identity key not available", "PairingService"));
            }

            var canonicalPayload = CreateCanonicalChallengePayload(challenge);
            var signatureBytes = _windowsEcdsaKey.SignData(canonicalPayload, HashAlgorithmName.SHA256, DSASignatureFormat.Rfc3279DerSequence);
            var signatureB64 = Convert.ToBase64String(signatureBytes);

            _logger.LogInformation("Signed challenge payload for request {RequestId}", challenge.RequestId);
            return PairingServiceResult<string>.Success(signatureB64);
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to sign challenge payload");
            return PairingServiceResult<string>.Failure(CreateError("SIGN_FAILED", "Failed to sign challenge", "PairingService", diagnosticDetail: ex.Message));
        }
    }

    private static byte[] CreateCanonicalChallengePayload(PairingChallenge challenge)
    {
        // Canonical serialization: requestId|deviceId|nonce|issuedAtUtc
        // Must match Android's canonicalization exactly
        var payload = $"{challenge.RequestId}|{challenge.DeviceId}|{challenge.Nonce}|{challenge.IssuedAtUtc}";
        return Encoding.UTF8.GetBytes(payload);
    }

    // --- Pairing Offer Verification ---

    public async Task<PairingServiceResult<PairingOffer>> VerifyPairingOfferAsync(
        string qrPayloadJson,
        CancellationToken ct = default)
    {
        try
        {
            ct.ThrowIfCancellationRequested();
            if (string.IsNullOrWhiteSpace(qrPayloadJson) || qrPayloadJson.Length > 16_384)
            {
                return PairingServiceResult<PairingOffer>.Failure(CreateError(
                    "INVALID_OFFER_SIZE",
                    "Pairing QR payload is empty or exceeds the supported size",
                    "PairingOfferEnvelope"));
            }

            var envelope = JsonSerializer.Deserialize<PairingOfferEnvelope>(qrPayloadJson, _jsonOptions);
            if (envelope == null)
            {
                return PairingServiceResult<PairingOffer>.Failure(CreateError(
                    "INVALID_OFFER",
                    "QR payload deserialization failed",
                    "PairingOfferEnvelope"));
            }

            var policy = PairingPolicy.ValidatePairingOfferEnvelope(envelope);
            if (!policy.IsValid)
            {
                return PairingServiceResult<PairingOffer>.Failure(CreateError(
                    policy.ErrorCode ?? "INVALID_OFFER",
                    policy.ErrorMessage ?? "Pairing offer failed validation",
                    "PairingOfferEnvelope",
                    retryable: policy.Retryable));
            }

            var now = DateTimeOffset.UtcNow;
            if (!DateTimeOffset.TryParse(
                    envelope.IssuedAtUtc,
                    CultureInfo.InvariantCulture,
                    DateTimeStyles.AssumeUniversal | DateTimeStyles.AdjustToUniversal,
                    out var issuedAt)
                || !DateTimeOffset.TryParse(
                    envelope.ExpiresAtUtc,
                    CultureInfo.InvariantCulture,
                    DateTimeStyles.AssumeUniversal | DateTimeStyles.AdjustToUniversal,
                    out var expiresAt)
                || issuedAt > now.AddSeconds(5)
                || expiresAt <= now
                || expiresAt <= issuedAt
                || expiresAt - issuedAt > TimeSpan.FromMinutes(5))
            {
                return PairingServiceResult<PairingOffer>.Failure(CreateError(
                    "INVALID_OFFER_TIME",
                    "Pairing offer timestamps are invalid, expired or exceed the five-minute limit",
                    "PairingOfferEnvelope",
                    retryable: true));
            }

            var publicKeyPolicy = PairingPolicy.ValidatePublicKeyFingerprint(
                envelope.PublicKeySpkiB64 ?? string.Empty,
                envelope.FingerprintSha256);
            if (!publicKeyPolicy.IsValid)
            {
                return PairingServiceResult<PairingOffer>.Failure(CreateError(
                    publicKeyPolicy.ErrorCode ?? "INVALID_PUBLIC_KEY",
                    publicKeyPolicy.ErrorMessage ?? "Pairing public key validation failed",
                    "PairingOfferEnvelope"));
            }

            var trustStore = await LoadTrustStoreAsync();
            var existing = trustStore.FirstOrDefault(device =>
                string.Equals(device.DeviceId, envelope.DeviceId, StringComparison.Ordinal));
            if (existing is { IsRevoked: false })
            {
                return PairingServiceResult<PairingOffer>.Failure(CreateError(
                    "DEVICE_ALREADY_TRUSTED",
                    "This device is already trusted. Revoke it before starting a new pairing ceremony.",
                    "TrustStore",
                    requiredAction: "Review or revoke the existing trusted-device record"));
            }

            var pendingDevice = new TrustedDeviceRecord(
                DeviceId: envelope.DeviceId,
                DeviceModel: envelope.DeviceModel,
                FingerprintSha256: envelope.FingerprintSha256,
                Platform: "android",
                PairedAtUtc: now.ToString("O"),
                LastSeenAtUtc: now.ToString("O"),
                IsRevoked: false,
                RevokedAtUtc: null,
                Capabilities: new List<string>(),
                PublicKeySpkiB64: envelope.PublicKeySpkiB64);

            // Pending offers stay in memory only. Scanning a QR code must never
            // create a trusted-device record before signed proof is verified.
            var pendingOffer = new PendingPairingOffer(
                pendingDevice,
                expiresAt,
                envelope.Nonce);
            _pendingOffers[envelope.DeviceId] = pendingOffer;

            foreach (var pendingChallenge in _pendingChallenges)
            {
                if (string.Equals(
                    pendingChallenge.Value.Offer.Device.DeviceId,
                    envelope.DeviceId,
                    StringComparison.Ordinal))
                {
                    _pendingChallenges.TryRemove(pendingChallenge.Key, out _);
                }
            }

            var offer = new PairingOffer(
                ProtocolVersion: envelope.ProtocolVersion,
                DeviceId: envelope.DeviceId,
                VerificationCode: envelope.VerificationCode,
                Nonce: envelope.Nonce,
                FingerprintSha256: envelope.FingerprintSha256,
                IssuedAtUtc: envelope.IssuedAtUtc,
                ExpiresAtUtc: envelope.ExpiresAtUtc,
                TtlSeconds: Math.Max(1, (int)Math.Ceiling((expiresAt - now).TotalSeconds)),
                QrPayloadJson: qrPayloadJson);

            _logger.LogInformation(
                "Validated pairing offer for device {DeviceId}; pending state is memory-only until proof",
                envelope.DeviceId);
            return PairingServiceResult<PairingOffer>.Success(offer);
        }
        catch (JsonException ex)
        {
            _logger.LogError(ex, "JSON parsing failed for pairing offer");
            return PairingServiceResult<PairingOffer>.Failure(CreateError(
                "INVALID_JSON",
                "Invalid JSON in QR payload",
                "PairingOfferEnvelope",
                diagnosticDetail: ex.Message));
        }
        catch (OperationCanceledException)
        {
            throw;
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Unexpected error verifying pairing offer");
            return PairingServiceResult<PairingOffer>.Failure(CreateError(
                "INTERNAL_ERROR",
                "Failed to verify pairing offer",
                "PairingService",
                diagnosticDetail: ex.Message));
        }
    }

    // --- Challenge Creation ---

    public async Task<PairingServiceResult<PairingChallenge>> CreatePairingChallengeAsync(
        string deviceId,
        CancellationToken ct = default)
    {
        try
        {
            await Task.CompletedTask.ConfigureAwait(false);
            ct.ThrowIfCancellationRequested();
            if (string.IsNullOrWhiteSpace(deviceId)
                || !_pendingOffers.TryGetValue(deviceId, out var pendingOffer))
            {
                return PairingServiceResult<PairingChallenge>.Failure(CreateError(
                    "OFFER_REQUIRED",
                    "A validated, unexpired peer offer is required before creating a challenge",
                    "PairingChallenge",
                    requiredAction: "Scan a fresh peer pairing QR code first"));
            }

            var now = DateTimeOffset.UtcNow;
            if (pendingOffer.ExpiresAtUtc <= now)
            {
                _pendingOffers.TryRemove(deviceId, out _);
                return PairingServiceResult<PairingChallenge>.Failure(CreateError(
                    "OFFER_EXPIRED",
                    "The peer pairing offer has expired",
                    "PairingChallenge",
                    retryable: true));
            }

            foreach (var expired in _pendingChallenges)
            {
                if (expired.Value.ExpiresAtUtc <= now)
                {
                    _pendingChallenges.TryRemove(expired.Key, out _);
                }
            }

            var requestId = Guid.NewGuid().ToString("N");
            var nonceBytes = RandomNumberGenerator.GetBytes(16);
            var nonce = Convert.ToBase64String(nonceBytes)
                .TrimEnd('=')
                .Replace('+', '-')
                .Replace('/', '_');
            var challenge = new PairingChallenge(
                RequestId: requestId,
                DeviceId: deviceId,
                Nonce: nonce,
                IssuedAtUtc: now.ToString("O"));

            var challengeExpiry = now.AddSeconds(PairingConstants.ChallengeTtlSeconds);
            if (pendingOffer.ExpiresAtUtc < challengeExpiry)
            {
                challengeExpiry = pendingOffer.ExpiresAtUtc;
            }

            _pendingChallenges[requestId] = new PendingPairingChallenge(
                challenge,
                challengeExpiry,
                pendingOffer);

            _logger.LogInformation(
                "Created one-time pairing challenge for device {DeviceId}, request {RequestId}",
                deviceId,
                requestId);
            return PairingServiceResult<PairingChallenge>.Success(challenge);
        }
        catch (OperationCanceledException)
        {
            throw;
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to create pairing challenge");
            return PairingServiceResult<PairingChallenge>.Failure(CreateError(
                "INTERNAL_ERROR",
                "Failed to create pairing challenge",
                "PairingService",
                diagnosticDetail: ex.Message));
        }
    }

    // --- Pairing Confirmation Verification (ECDSA signature verification) ---

    public async Task<PairingServiceResult<PairingComplete>> VerifyPairingConfirmAsync(
        PairingConfirm confirm,
        PairingChallenge challenge,
        CancellationToken ct = default)
    {
        try
        {
            ct.ThrowIfCancellationRequested();
            if (confirm == null || challenge == null)
            {
                return PairingServiceResult<PairingComplete>.Failure(CreateError(
                    "INVALID_CONFIRM",
                    "Both pairing confirm and the issued challenge are required",
                    "PairingConfirm"));
            }

            var policy = PairingPolicy.ValidatePairingConfirm(confirm, challenge);
            if (!policy.IsValid)
            {
                return PairingServiceResult<PairingComplete>.Failure(CreateError(
                    policy.ErrorCode ?? "INVALID_CONFIRM",
                    policy.ErrorMessage ?? "Pairing confirmation failed validation",
                    "PairingConfirm",
                    retryable: policy.Retryable));
            }

            if (!_pendingChallenges.TryGetValue(challenge.RequestId, out var pendingChallenge)
                || pendingChallenge.Challenge != challenge)
            {
                return PairingServiceResult<PairingComplete>.Failure(CreateError(
                    "CHALLENGE_NOT_ISSUED",
                    "This challenge was not issued by this pairing service or has already been consumed",
                    "PairingConfirm",
                    requiredAction: "Start a fresh pairing challenge"));
            }

            var now = DateTimeOffset.UtcNow;
            if (pendingChallenge.ExpiresAtUtc <= now
                || pendingChallenge.Offer.ExpiresAtUtc <= now)
            {
                _pendingChallenges.TryRemove(challenge.RequestId, out _);
                return PairingServiceResult<PairingComplete>.Failure(CreateError(
                    "CHALLENGE_EXPIRED",
                    "The pairing challenge or its peer offer has expired",
                    "PairingConfirm",
                    retryable: true));
            }

            if (!DateTimeOffset.TryParse(
                    challenge.IssuedAtUtc,
                    CultureInfo.InvariantCulture,
                    DateTimeStyles.AssumeUniversal | DateTimeStyles.AdjustToUniversal,
                    out var challengeIssuedAt)
                || !DateTimeOffset.TryParse(
                    confirm.VerifiedAtUtc,
                    CultureInfo.InvariantCulture,
                    DateTimeStyles.AssumeUniversal | DateTimeStyles.AdjustToUniversal,
                    out var verifiedAt)
                || verifiedAt < challengeIssuedAt.AddSeconds(-5)
                || verifiedAt > now.AddSeconds(5)
                || now - challengeIssuedAt > TimeSpan.FromSeconds(PairingConstants.ChallengeTtlSeconds))
            {
                _pendingChallenges.TryRemove(challenge.RequestId, out _);
                return PairingServiceResult<PairingComplete>.Failure(CreateError(
                    "CONFIRM_TIMESTAMP_INVALID",
                    "The signed confirmation timestamp is outside the challenge validity window",
                    "PairingConfirm",
                    retryable: true));
            }

            if (confirm.Signature.Length > 512 || !IsValidBase64(confirm.Signature))
            {
                _pendingChallenges.TryRemove(challenge.RequestId, out _);
                return PairingServiceResult<PairingComplete>.Failure(CreateError(
                    "INVALID_SIGNATURE",
                    "The ECDSA signature is malformed or exceeds the supported size",
                    "PairingConfirm"));
            }

            // Consume the challenge before signature verification. Even an invalid
            // attempt cannot replay the same nonce; a fresh challenge is required.
            if (!_pendingChallenges.TryRemove(challenge.RequestId, out var consumedChallenge)
                || consumedChallenge.Challenge != challenge)
            {
                return PairingServiceResult<PairingComplete>.Failure(CreateError(
                    "CHALLENGE_ALREADY_USED",
                    "The pairing challenge has already been consumed",
                    "PairingConfirm",
                    retryable: true));
            }

            var peer = pendingChallenge.Offer.Device;
            var keyPolicy = PairingPolicy.ValidatePublicKeyFingerprint(
                peer.PublicKeySpkiB64 ?? string.Empty,
                peer.FingerprintSha256);
            if (!keyPolicy.IsValid)
            {
                return PairingServiceResult<PairingComplete>.Failure(CreateError(
                    keyPolicy.ErrorCode ?? "INVALID_PUBLIC_KEY",
                    keyPolicy.ErrorMessage ?? "Peer public key validation failed",
                    "PairingConfirm"));
            }

            var signatureBytes = Convert.FromBase64String(confirm.Signature);
            var publicKeyBytes = Convert.FromBase64String(peer.PublicKeySpkiB64!);
            using (var peerKey = ECDsa.Create())
            {
                peerKey.ImportSubjectPublicKeyInfo(publicKeyBytes, out var bytesConsumed);
                if (bytesConsumed != publicKeyBytes.Length
                    || peerKey.KeySize != 256
                    || !peerKey.VerifyData(
                        CreateCanonicalChallengePayload(challenge),
                        signatureBytes,
                        HashAlgorithmName.SHA256,
                        DSASignatureFormat.Rfc3279DerSequence))
                {
                    return PairingServiceResult<PairingComplete>.Failure(CreateError(
                        "SIGNATURE_VERIFICATION_FAILED",
                        "ECDSA signature or peer public-key validation failed",
                        "PairingConfirm"));
                }
            }

            var windowsIdentityResult = await GenerateOrLoadWindowsIdentityAsync(ct);
            if (!windowsIdentityResult.IsSuccess || windowsIdentityResult.Value == null)
            {
                return PairingServiceResult<PairingComplete>.Failure(
                    windowsIdentityResult.Error
                    ?? CreateError("NO_WINDOWS_IDENTITY", "Windows identity is not available", "PairingService"));
            }

            var trustStore = await LoadTrustStoreAsync();
            var existingIndex = trustStore.FindIndex(device =>
                string.Equals(device.DeviceId, peer.DeviceId, StringComparison.Ordinal));
            if (existingIndex >= 0 && !trustStore[existingIndex].IsRevoked)
            {
                return PairingServiceResult<PairingComplete>.Failure(CreateError(
                    "DEVICE_ALREADY_TRUSTED",
                    "The peer became trusted during this pairing attempt. Review the existing device record.",
                    "TrustStore"));
            }

            var establishedAt = DateTimeOffset.UtcNow.ToString("O");
            var trustedRecord = peer with
            {
                PairedAtUtc = establishedAt,
                LastSeenAtUtc = establishedAt,
                IsRevoked = false,
                RevokedAtUtc = null,
                // No remote capabilities are granted by identity pairing alone.
                Capabilities = new List<string>()
            };

            if (existingIndex >= 0)
            {
                trustStore[existingIndex] = trustedRecord;
            }
            else
            {
                trustStore.Add(trustedRecord);
            }
            await SaveTrustStoreAsync(trustStore);

            _pendingOffers.TryRemove(peer.DeviceId, out _);
            foreach (var staleChallenge in _pendingChallenges)
            {
                if (string.Equals(
                    staleChallenge.Value.Offer.Device.DeviceId,
                    peer.DeviceId,
                    StringComparison.Ordinal))
                {
                    _pendingChallenges.TryRemove(staleChallenge.Key, out _);
                }
            }

            var complete = new PairingComplete(
                ProtocolVersion: PairingConstants.ProtocolVersion,
                SessionId: Guid.NewGuid().ToString("N"),
                DeviceId: windowsIdentityResult.Value.DeviceId,
                PeerDeviceId: peer.DeviceId,
                EstablishedAtUtc: establishedAt,
                Capabilities: new List<string>());

            _logger.LogInformation(
                "Pairing identity proof completed for device {DeviceId}; capabilities remain ungranted",
                peer.DeviceId);
            return PairingServiceResult<PairingComplete>.Success(complete);
        }
        catch (OperationCanceledException)
        {
            throw;
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to verify pairing confirm");
            return PairingServiceResult<PairingComplete>.Failure(CreateError(
                "INTERNAL_ERROR",
                "Failed to verify pairing confirm",
                "PairingService",
                diagnosticDetail: ex.Message));
        }
    }

    // --- Trust Store Operations ---

    public async Task<PairingServiceResult<TrustedDeviceRecord>> GetTrustedDeviceAsync(string deviceId, CancellationToken ct = default)
    {
        try
        {
            var trustStore = await LoadTrustStoreAsync();
            var record = trustStore.FirstOrDefault(d => d.DeviceId == deviceId && !d.IsRevoked);
            if (record == null)
            {
                return PairingServiceResult<TrustedDeviceRecord>.Failure(CreateError("DEVICE_NOT_TRUSTED", $"Device {deviceId} is not trusted or has been revoked", "TrustStore"));
            }
            return PairingServiceResult<TrustedDeviceRecord>.Success(record);
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to get trusted device {DeviceId}", deviceId);
            return PairingServiceResult<TrustedDeviceRecord>.Failure(CreateError("INTERNAL_ERROR", "Failed to retrieve trusted device", "TrustStore", diagnosticDetail: ex.Message));
        }
    }

    public async Task<PairingServiceResult<IReadOnlyList<TrustedDeviceRecord>>> ListTrustedDevicesAsync(CancellationToken ct = default)
    {
        try
        {
            var trustStore = await LoadTrustStoreAsync();
            var active = trustStore.Where(d => !d.IsRevoked).ToList().AsReadOnly();
            return PairingServiceResult<IReadOnlyList<TrustedDeviceRecord>>.Success(active);
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to list trusted devices");
            return PairingServiceResult<IReadOnlyList<TrustedDeviceRecord>>.Failure(CreateError("INTERNAL_ERROR", "Failed to list trusted devices", "TrustStore", diagnosticDetail: ex.Message));
        }
    }

    public async Task<PairingServiceResult<bool>> RevokeTrustAsync(string deviceId, string revokedDeviceId, CancellationToken ct = default)
    {
        try
        {
            var trustStore = await LoadTrustStoreAsync();
            var record = trustStore.FirstOrDefault(d => d.DeviceId == revokedDeviceId);
            if (record == null)
            {
                return PairingServiceResult<bool>.Failure(CreateError("DEVICE_NOT_FOUND", $"Device {revokedDeviceId} not found in trust store", "TrustStore"));
            }

            var revokedRecord = record with
            {
                IsRevoked = true,
                RevokedAtUtc = DateTime.UtcNow.ToString("O")
            };

            var index = trustStore.FindIndex(d => d.DeviceId == revokedDeviceId);
            trustStore[index] = revokedRecord;
            await SaveTrustStoreAsync(trustStore);

            _logger.LogInformation("Revoked trust for device {RevokedDeviceId} by {DeviceId}", revokedDeviceId, deviceId);
            return PairingServiceResult<bool>.Success(true);
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to revoke trust for {RevokedDeviceId}", revokedDeviceId);
            return PairingServiceResult<bool>.Failure(CreateError("INTERNAL_ERROR", "Failed to revoke trust", "TrustStore", diagnosticDetail: ex.Message));
        }
    }

    public async Task<PairingServiceResult<PairingOfferEnvelope>> CreatePairingOfferAsync(
        DeviceIdentitySummary windowsIdentity,
        TimeSpan ttl,
        CancellationToken ct = default)
    {
        try
        {
            await Task.CompletedTask.ConfigureAwait(false);
            ct.ThrowIfCancellationRequested();

            if (windowsIdentity == null)
            {
                return PairingServiceResult<PairingOfferEnvelope>.Failure(CreateError(
                    "WINDOWS_IDENTITY_MISSING",
                    "Windows identity is required to create a pairing offer",
                    "PairingService"));
            }

            var identityPolicy = PairingPolicy.ValidateDeviceIdentitySummary(windowsIdentity);
            var keyPolicy = PairingPolicy.ValidatePublicKeyFingerprint(
                windowsIdentity.PublicKeySpkiB64 ?? string.Empty,
                windowsIdentity.FingerprintSha256);
            if (!identityPolicy.IsValid || !keyPolicy.IsValid)
            {
                var reason = !identityPolicy.IsValid ? identityPolicy : keyPolicy;
                return PairingServiceResult<PairingOfferEnvelope>.Failure(CreateError(
                    reason.ErrorCode ?? "INVALID_WINDOWS_IDENTITY",
                    reason.ErrorMessage ?? "Windows identity failed validation",
                    "PairingService"));
            }

            if (ttl <= TimeSpan.Zero || ttl > TimeSpan.FromMinutes(5))
            {
                return PairingServiceResult<PairingOfferEnvelope>.Failure(CreateError(
                    "INVALID_OFFER_TTL",
                    "Pairing offer lifetime must be greater than zero and no more than five minutes",
                    "PairingService"));
            }

            var issuedAt = DateTime.UtcNow;
            var expiresAt = issuedAt.Add(ttl);

            // Generate nonce (16 bytes = 22 chars base64url)
            var nonceBytes = RandomNumberGenerator.GetBytes(16);
            var nonce = Convert.ToBase64String(nonceBytes).TrimEnd('=').Replace('+', '-').Replace('/', '_');

            // Generate 6-digit verification code
            var verificationCode = RandomNumberGenerator.GetInt32(100000, 1000000).ToString("D6");

            var envelope = new PairingOfferEnvelope(
                ProtocolVersion: PairingConstants.ProtocolVersion,
                Project: PairingConstants.ProjectIdentity,
                App: PairingConstants.AppDisplayName,
                DeviceId: windowsIdentity.DeviceId,
                DeviceModel: "Windows Companion",
                FingerprintSha256: windowsIdentity.FingerprintSha256,
                VerificationCode: verificationCode,
                Nonce: nonce,
                IssuedAtUtc: issuedAt.ToString("O"),
                ExpiresAtUtc: expiresAt.ToString("O"),
                PublicKeySpkiB64: windowsIdentity.PublicKeySpkiB64
            );

            _logger.LogInformation("Created pairing offer for Windows device {DeviceId}, expires at {ExpiresAt}", windowsIdentity.DeviceId, expiresAt);
            return PairingServiceResult<PairingOfferEnvelope>.Success(envelope);
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to create pairing offer");
            return PairingServiceResult<PairingOfferEnvelope>.Failure(CreateError("INTERNAL_ERROR", "Failed to create pairing offer", "PairingService", diagnosticDetail: ex.Message));
        }
    }

    private static PairingErrorMessage CreateError(
        string code,
        string userMessage,
        string component,
        string? diagnosticDetail = null,
        bool retryable = false,
        string? requiredAction = null)
    {
        return new PairingErrorMessage(
            Code: code,
            UserMessage: userMessage,
            DiagnosticDetail: diagnosticDetail,
            Retryable: retryable,
            RequiredAction: requiredAction,
            Component: component,
            TimestampUtc: DateTime.UtcNow.ToString("O"),
            CorrelationId: Guid.NewGuid().ToString("N")[..8]
        );
    }

    private static bool IsValidBase64(string s)
    {
        Span<byte> buffer = new byte[s.Length];
        return Convert.TryFromBase64String(s, buffer, out _);
    }
}