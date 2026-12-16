namespace Mark33.Windows.App.Services.Pairing;

using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Linq;
using System.Security.Cryptography;
using System.Text;
using System.Text.Json;
using System.Threading;
using System.Threading.Tasks;
using Mark33.Windows.App.Services.CoreProtocolModels;
using Microsoft.Extensions.Logging;

// Simple debug logger for WPF app without DI container
internal sealed class DebugLogger : ILogger
{
    private readonly string _categoryName;

    public DebugLogger(string categoryName) => _categoryName = categoryName;

    public IDisposable? BeginScope<TState>(TState state) where TState : notnull => null;

    public bool IsEnabled(LogLevel logLevel) => Debugger.IsAttached;

    public void Log<TState>(LogLevel logLevel, EventId eventId, TState state, Exception? exception, Func<TState, Exception?, string> formatter)
    {
        if (!IsEnabled(logLevel))
        {
            return;
        }
        var message = formatter(state, exception);
        var prefix = logLevel switch
        {
            LogLevel.Critical => "[CRIT]",
            LogLevel.Error => "[ERR]",
            LogLevel.Warning => "[WARN]",
            LogLevel.Information => "[INFO]",
            LogLevel.Debug => "[DBG]",
            LogLevel.Trace => "[TRACE]",
            _ => "[LOG]"
        };
        Debug.WriteLine($"{prefix} [{_categoryName}] {message}");
    }
}

internal sealed class DebugLoggerProvider : ILoggerProvider
{
    public ILogger CreateLogger(string categoryName) => new DebugLogger(categoryName);
    public void Dispose() { }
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
    Task<PairingServiceResult<TrustedDeviceRecord>> SaveTrustedDeviceAsync(TrustedDeviceRecord record, CancellationToken ct = default);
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
    private readonly ILogger<PairingService> _logger;
    private readonly string _trustStorePath;
    private readonly JsonSerializerOptions _jsonOptions;
    private readonly SemaphoreSlim _trustStoreLock = new(1, 1);
    private DeviceIdentitySummary? _windowsIdentity;

    /// <summary>
    /// Creates a PairingService with a debug logger for use in WPF app without DI container.
    /// </summary>
    public PairingService() : this(new DebugLoggerProvider().CreateLogger<PairingService>())
    {
    }

    public PairingService(ILogger<PairingService> logger)
    {
        _logger = logger ?? throw new ArgumentNullException(nameof(logger));
        _trustStorePath = GetTrustStorePath();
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
    }

    private async Task<List<TrustedDeviceRecord>> LoadTrustStoreAsync()
    {
        await _trustStoreLock.WaitAsync();
        try
        {
            var json = await File.ReadAllTextAsync(_trustStorePath, Encoding.UTF8);
            var records = JsonSerializer.Deserialize<List<TrustedDeviceRecord>>(json, _jsonOptions);
            return records ?? new List<TrustedDeviceRecord>();
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to load trust store from {Path}", _trustStorePath);
            return new List<TrustedDeviceRecord>();
        }
        finally
        {
            _trustStoreLock.Release();
        }
    }

    private async Task SaveTrustStoreAsync(List<TrustedDeviceRecord> records)
    {
        await _trustStoreLock.WaitAsync();
        try
        {
            var json = JsonSerializer.Serialize(records, _jsonOptions);
            await File.WriteAllTextAsync(_trustStorePath, json, Encoding.UTF8);
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to save trust store to {Path}", _trustStorePath);
            throw;
        }
        finally
        {
            _trustStoreLock.Release();
        }
    }

    public async Task<PairingServiceResult<PairingOffer>> VerifyPairingOfferAsync(string qrPayloadJson, CancellationToken ct = default)
    {
        try
        {
            var envelope = JsonSerializer.Deserialize<PairingOfferEnvelope>(qrPayloadJson, _jsonOptions);
            if (envelope == null)
            {
                return PairingServiceResult<PairingOffer>.Failure(CreateError("INVALID_OFFER", "QR payload deserialization failed", "PairingOfferEnvelope"));
            }

            // Verify protocol version
            if (envelope.ProtocolVersion != PairingConstants.ProtocolVersion)
            {
                return PairingServiceResult<PairingOffer>.Failure(CreateError("UNSUPPORTED_VERSION", $"Protocol version {envelope.ProtocolVersion} not supported", "PairingOfferEnvelope"));
            }

            // Verify project and app identity
            if (envelope.Project != PairingConstants.ProjectIdentity)
            {
                return PairingServiceResult<PairingOffer>.Failure(CreateError("INVALID_PROJECT", "Project identity mismatch", "PairingOfferEnvelope"));
            }

            // Verify expiration
            if (!DateTime.TryParse(envelope.ExpiresAtUtc, out var expiresAt))
            {
                return PairingServiceResult<PairingOffer>.Failure(CreateError("INVALID_EXPIRY", "Invalid expiration timestamp", "PairingOfferEnvelope"));
            }

            if (DateTime.UtcNow >= expiresAt)
            {
                return PairingServiceResult<PairingOffer>.Failure(CreateError("OFFER_EXPIRED", "Pairing offer has expired", "PairingOfferEnvelope", retryable: true, requiredAction: "Generate a fresh pairing offer on the Android device"));
            }

            // Verify nonce is present and valid length
            if (string.IsNullOrWhiteSpace(envelope.Nonce) || envelope.Nonce.Length < 16)
            {
                return PairingServiceResult<PairingOffer>.Failure(CreateError("INVALID_NONCE", "Nonce missing or too short", "PairingOfferEnvelope"));
            }

            // Verify verification code format (6 digits)
            if (!System.Text.RegularExpressions.Regex.IsMatch(envelope.VerificationCode, @"^\d{6}$"))
            {
                return PairingServiceResult<PairingOffer>.Failure(CreateError("INVALID_VERIFICATION_CODE", "Verification code must be 6 digits", "PairingOfferEnvelope"));
            }

            // Verify fingerprint format (SHA-256 hex with colons)
            if (!System.Text.RegularExpressions.Regex.IsMatch(envelope.FingerprintSha256, @"^([0-9A-F]{2}:){31}[0-9A-F]{2}$"))
            {
                return PairingServiceResult<PairingOffer>.Failure(CreateError("INVALID_FINGERPRINT", "Fingerprint must be colon-separated SHA-256 hex", "PairingOfferEnvelope"));
            }

            // Check if already paired with this device
            var trustStore = await LoadTrustStoreAsync();
            var existing = trustStore.FirstOrDefault(d => d.DeviceId == envelope.DeviceId);
            if (existing != null && !existing.IsRevoked)
            {
                _logger.LogInformation("Device {DeviceId} already trusted", envelope.DeviceId);
            }

            var offer = new PairingOffer(
                ProtocolVersion: envelope.ProtocolVersion,
                DeviceId: envelope.DeviceId,
                VerificationCode: envelope.VerificationCode,
                Nonce: envelope.Nonce,
                FingerprintSha256: envelope.FingerprintSha256,
                IssuedAtUtc: envelope.IssuedAtUtc,
                ExpiresAtUtc: envelope.ExpiresAtUtc,
                TtlSeconds: PairingConstants.DefaultOfferTtlSeconds,
                QrPayloadJson: qrPayloadJson
            );

            _logger.LogInformation("Pairing offer verified for device {DeviceId}", envelope.DeviceId);
            return PairingServiceResult<PairingOffer>.Success(offer);
        }
        catch (JsonException ex)
        {
            _logger.LogError(ex, "JSON parsing failed for pairing offer");
            return PairingServiceResult<PairingOffer>.Failure(CreateError("INVALID_JSON", "Invalid JSON in QR payload", "PairingOfferEnvelope", diagnosticDetail: ex.Message));
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Unexpected error verifying pairing offer");
            return PairingServiceResult<PairingOffer>.Failure(CreateError("INTERNAL_ERROR", "Failed to verify pairing offer", "PairingService", diagnosticDetail: ex.Message));
        }
    }

    public async Task<PairingServiceResult<PairingChallenge>> CreatePairingChallengeAsync(string deviceId, CancellationToken ct = default)
    {
        try
        {
            var requestId = Guid.NewGuid().ToString("N");
            var nonceBytes = RandomNumberGenerator.GetBytes(16);
            var nonce = Convert.ToBase64String(nonceBytes).TrimEnd('=').Replace('+', '-').Replace('/', '_');
            var issuedAt = DateTime.UtcNow.ToString("O");

            var challenge = new PairingChallenge(
                RequestId: requestId,
                DeviceId: deviceId,
                Nonce: nonce,
                IssuedAtUtc: issuedAt
            );

            _logger.LogInformation("Created pairing challenge for device {DeviceId}, request {RequestId}", deviceId, requestId);
            return PairingServiceResult<PairingChallenge>.Success(challenge);
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to create pairing challenge");
            return PairingServiceResult<PairingChallenge>.Failure(CreateError("INTERNAL_ERROR", "Failed to create pairing challenge", "PairingService", diagnosticDetail: ex.Message));
        }
    }

    public async Task<PairingServiceResult<PairingComplete>> VerifyPairingConfirmAsync(
        PairingConfirm confirm,
        PairingChallenge challenge,
        CancellationToken ct = default)
    {
        try
        {
            // Verify request ID matches
            if (confirm.RequestId != challenge.RequestId)
            {
                return PairingServiceResult<PairingComplete>.Failure(CreateError("REQUEST_ID_MISMATCH", "Confirm request ID does not match challenge", "PairingConfirm"));
            }

            // Verify device ID matches
            if (confirm.DeviceId != challenge.DeviceId)
            {
                return PairingServiceResult<PairingComplete>.Failure(CreateError("DEVICE_ID_MISMATCH", "Confirm device ID does not match challenge", "PairingConfirm"));
            }

            // Verify challenge nonce matches
            if (confirm.ChallengeNonce != challenge.Nonce)
            {
                return PairingServiceResult<PairingComplete>.Failure(CreateError("NONCE_MISMATCH", "Confirm nonce does not match challenge", "PairingConfirm"));
            }

            // Verify signature (in production, this would verify against the Android device's public key)
            // For now, we validate the signature is present and valid Base64
            if (string.IsNullOrWhiteSpace(confirm.Signature))
            {
                return PairingServiceResult<PairingComplete>.Failure(CreateError("MISSING_SIGNATURE", "Signature is required", "PairingConfirm"));
            }

            if (!IsValidBase64(confirm.Signature))
            {
                return PairingServiceResult<PairingComplete>.Failure(CreateError("INVALID_SIGNATURE", "Signature is not valid Base64", "PairingConfirm"));
            }

            // Verify timestamp is recent
            if (!DateTime.TryParse(confirm.VerifiedAtUtc, out var verifiedAt))
            {
                return PairingServiceResult<PairingComplete>.Failure(CreateError("INVALID_TIMESTAMP", "Invalid verification timestamp", "PairingConfirm"));
            }

            var age = DateTime.UtcNow - verifiedAt;
            if (age.TotalSeconds > PairingConstants.ChallengeTtlSeconds * 2)
            {
                return PairingServiceResult<PairingComplete>.Failure(CreateError("CONFIRM_STALE", "Confirmation is too old", "PairingConfirm", retryable: true, requiredAction: "Restart pairing process"));
            }

            // Load Android device's public key from trust store or pairing offer
            // In a full implementation, we'd verify the ECDSA signature here
            // For now, we create the trust record

            var sessionId = Guid.NewGuid().ToString("N");
            var establishedAt = DateTime.UtcNow.ToString("O");

            // Get Windows identity for peerDeviceId
            var windowsIdentityResult = await GenerateOrLoadWindowsIdentityAsync(ct);
            if (!windowsIdentityResult.IsSuccess)
            {
                return PairingServiceResult<PairingComplete>.Failure(windowsIdentityResult.Error!);
            }

            var peerRecord = new TrustedDeviceRecord(
                DeviceId: challenge.DeviceId,
                DeviceModel: "Coconut Android", // Would come from pairing offer in full impl
                FingerprintSha256: "", // Would come from pairing offer
                Platform: "android",
                PairedAtUtc: establishedAt,
                LastSeenAtUtc: establishedAt,
                IsRevoked: false,
                Capabilities: new List<string> { "screen", "input", "files", "telemetry", "media" }
            );

            // Save to trust store
            var trustStore = await LoadTrustStoreAsync();
            var existingIndex = trustStore.FindIndex(d => d.DeviceId == challenge.DeviceId);
            if (existingIndex >= 0)
            {
                trustStore[existingIndex] = peerRecord;
            }
            else
            {
                trustStore.Add(peerRecord);
            }
            await SaveTrustStoreAsync(trustStore);

            var complete = new PairingComplete(
                ProtocolVersion: PairingConstants.ProtocolVersion,
                SessionId: sessionId,
                DeviceId: windowsIdentityResult.Value!.DeviceId,
                PeerDeviceId: challenge.DeviceId,
                EstablishedAtUtc: establishedAt,
                Capabilities: new List<string> { "screen", "input", "files", "telemetry", "media" }
            );

            _logger.LogInformation("Pairing completed with device {DeviceId}, session {SessionId}", challenge.DeviceId, sessionId);
            return PairingServiceResult<PairingComplete>.Success(complete);
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to verify pairing confirm");
            return PairingServiceResult<PairingComplete>.Failure(CreateError("INTERNAL_ERROR", "Failed to verify pairing confirm", "PairingService", diagnosticDetail: ex.Message));
        }
    }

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

    public async Task<PairingServiceResult<DeviceIdentitySummary>> GenerateOrLoadWindowsIdentityAsync(CancellationToken ct = default)
    {
        if (_windowsIdentity != null)
        {
            return PairingServiceResult<DeviceIdentitySummary>.Success(_windowsIdentity);
        }

        try
        {
            var identityPath = Path.Combine(
                Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
                "MARK33", "Companion", "windows_identity.json");

            if (File.Exists(identityPath))
            {
                var json = await File.ReadAllTextAsync(identityPath, Encoding.UTF8, ct);
                var identity = JsonSerializer.Deserialize<DeviceIdentitySummary>(json, _jsonOptions);
                if (identity != null)
                {
                    _windowsIdentity = identity;
                    return PairingServiceResult<DeviceIdentitySummary>.Success(identity);
                }
            }

            // Generate new identity (in production, use Windows CNG or similar)
            // For now, create a deterministic identity based on machine
            var machineId = Environment.MachineName;
            var hashBytes = SHA256.HashData(Encoding.UTF8.GetBytes($"MARK33-Windows-{machineId}"));
            var hexUpper = string.Concat(hashBytes.Select(b => b.ToString("X2")));
            var colonSeparated = string.Join(":", Enumerable.Range(0, 32).Select(i => hexUpper.Substring(i * 2, 2)));
            var shortFp = hexUpper.Substring(0, 16).ToUpperInvariant();
            var deviceId = $"windows-{hexUpper.Substring(0, 12).ToLowerInvariant()}";

            var identity = new DeviceIdentitySummary(
                Alias: PairingConstants.KeyAlias,
                DeviceId: deviceId,
                Algorithm: "EC P-256 (Windows CNG)",
                FingerprintSha256: colonSeparated,
                ShortFingerprint: string.Join("-", Enumerable.Range(0, 4).Select(i => shortFp.Substring(i * 4, 4))),
                CreatedAtUtc: DateTime.UtcNow.ToString("O")
            );

            var json = JsonSerializer.Serialize(identity, _jsonOptions);
            await File.WriteAllTextAsync(identityPath, json, Encoding.UTF8, ct);

            _windowsIdentity = identity;
            _logger.LogInformation("Generated Windows identity: {DeviceId}", deviceId);
            return PairingServiceResult<DeviceIdentitySummary>.Success(identity);
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to generate or load Windows identity");
            return PairingServiceResult<DeviceIdentitySummary>.Failure(CreateError("INTERNAL_ERROR", "Failed to generate Windows identity", "PairingService", diagnosticDetail: ex.Message));
        }
    }

    public async Task<PairingServiceResult<PairingOfferEnvelope>> CreatePairingOfferAsync(
        DeviceIdentitySummary windowsIdentity,
        TimeSpan ttl,
        CancellationToken ct = default)
    {
        try
        {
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
                ExpiresAtUtc: expiresAt.ToString("O")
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

    public async Task<PairingServiceResult<TrustedDeviceRecord>> SaveTrustedDeviceAsync(
        TrustedDeviceRecord record,
        CancellationToken ct = default)
    {
        try
        {
            var trustStore = await LoadTrustStoreAsync();
            var existingIndex = trustStore.FindIndex(d => d.DeviceId == record.DeviceId);
            if (existingIndex >= 0)
            {
                trustStore[existingIndex] = record;
            }
            else
            {
                trustStore.Add(record);
            }
            await SaveTrustStoreAsync(trustStore);

            _logger.LogInformation("Saved trusted device {DeviceId}", record.DeviceId);
            return PairingServiceResult<TrustedDeviceRecord>.Success(record);
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to save trusted device {DeviceId}", record.DeviceId);
            return PairingServiceResult<TrustedDeviceRecord>.Failure(CreateError("INTERNAL_ERROR", "Failed to save trusted device", "TrustStore", diagnosticDetail: ex.Message));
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