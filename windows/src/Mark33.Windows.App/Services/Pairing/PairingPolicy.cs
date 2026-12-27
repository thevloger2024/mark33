namespace Mark33.Windows.App.Services.Pairing;

using System;
using System.Text.RegularExpressions;
using System.Globalization;
using System.Security.Cryptography;

/// <summary>
/// Pure policy functions for pairing validation.
/// No I/O, no external dependencies - deterministic and testable.
/// </summary>
public static class PairingPolicy
{
    private static readonly Regex FingerprintRegex = new(@"^([0-9A-F]{2}:){31}[0-9A-F]{2}$", RegexOptions.Compiled);
    private static readonly Regex VerificationCodeRegex = new(@"^\d{6}$", RegexOptions.Compiled);
    private static readonly Regex DeviceIdRegex = new(@"^(coconut|windows)-[0-9a-f]{12}$", RegexOptions.Compiled);
    private static readonly Regex RequestIdRegex = new(@"^[A-Za-z0-9_-]{12,64}$", RegexOptions.Compiled);
    private static readonly Regex NonceRegex = new(@"^[A-Za-z0-9_-]{22}$", RegexOptions.Compiled);
    private static readonly Regex Base64Regex = new(@"^[A-Za-z0-9+/]*={0,2}$", RegexOptions.Compiled);

    public static PairingPolicyResult ValidatePairingOfferEnvelope(PairingOfferEnvelope envelope)
    {
        if (envelope == null)
            return PairingPolicyResult.Fail("ENVELOPE_NULL", "Pairing offer envelope is null");

        if (envelope.ProtocolVersion != PairingConstants.ProtocolVersion)
            return PairingPolicyResult.Fail("UNSUPPORTED_VERSION", $"Protocol version {envelope.ProtocolVersion} not supported; expected {PairingConstants.ProtocolVersion}");

        if (envelope.Project != PairingConstants.ProjectIdentity)
            return PairingPolicyResult.Fail("INVALID_PROJECT", $"Project identity mismatch; expected '{PairingConstants.ProjectIdentity}'");

        if (envelope.App != PairingConstants.AppDisplayName)
            return PairingPolicyResult.Fail("INVALID_APP", $"App display name mismatch; expected '{PairingConstants.AppDisplayName}'");

        if (string.IsNullOrWhiteSpace(envelope.DeviceId) || !DeviceIdRegex.IsMatch(envelope.DeviceId))
            return PairingPolicyResult.Fail("INVALID_DEVICE_ID", "Device ID format invalid; expected 'coconut-<12 hex>' or 'windows-<12 hex>'");

        if (string.IsNullOrWhiteSpace(envelope.DeviceModel) || envelope.DeviceModel.Length > 128)
            return PairingPolicyResult.Fail("INVALID_DEVICE_MODEL", "Device model is required and cannot exceed 128 characters");

        if (string.IsNullOrWhiteSpace(envelope.FingerprintSha256) || !FingerprintRegex.IsMatch(envelope.FingerprintSha256))
            return PairingPolicyResult.Fail("INVALID_FINGERPRINT", "Fingerprint must be colon-separated SHA-256 hex (32 bytes, 63 chars with colons)");

        if (string.IsNullOrWhiteSpace(envelope.VerificationCode) || !VerificationCodeRegex.IsMatch(envelope.VerificationCode))
            return PairingPolicyResult.Fail("INVALID_VERIFICATION_CODE", "Verification code must be exactly 6 digits");

        if (!IsCanonicalNonce(envelope.Nonce))
            return PairingPolicyResult.Fail("INVALID_NONCE", "Nonce must be canonical unpadded Base64URL encoding of exactly 16 bytes");

        if (!DateTimeOffset.TryParse(
                envelope.IssuedAtUtc,
                CultureInfo.InvariantCulture,
                DateTimeStyles.AssumeUniversal | DateTimeStyles.AdjustToUniversal,
                out var issuedAt))
            return PairingPolicyResult.Fail("INVALID_ISSUED_AT", "Issued timestamp is not valid ISO-8601 UTC");

        if (!DateTimeOffset.TryParse(
                envelope.ExpiresAtUtc,
                CultureInfo.InvariantCulture,
                DateTimeStyles.AssumeUniversal | DateTimeStyles.AdjustToUniversal,
                out var expiresAt))
            return PairingPolicyResult.Fail("INVALID_EXPIRES_AT", "Expiration timestamp is not valid ISO-8601 UTC");

        if (expiresAt <= issuedAt)
            return PairingPolicyResult.Fail("INVALID_TTL", "Expiration must be after issuance");

        if (expiresAt - issuedAt > TimeSpan.FromSeconds(PairingConstants.DefaultOfferTtlSeconds))
            return PairingPolicyResult.Fail("INVALID_TTL", "Pairing offer lifetime cannot exceed 120 seconds");

        if (expiresAt <= DateTimeOffset.UtcNow)
            return PairingPolicyResult.Fail("OFFER_EXPIRED", "Pairing offer has expired", retryable: true);

        return PairingPolicyResult.Success();
    }

    private static bool IsCanonicalNonce(string? nonce)
    {
        if (string.IsNullOrWhiteSpace(nonce) || !NonceRegex.IsMatch(nonce))
            return false;

        try
        {
            var base64 = nonce.Replace('-', '+').Replace('_', '/') + "==";
            var bytes = Convert.FromBase64String(base64);
            var canonical = Convert.ToBase64String(bytes)
                .TrimEnd('=')
                .Replace('+', '-')
                .Replace('/', '_');
            return bytes.Length == 16
                && string.Equals(canonical, nonce, StringComparison.Ordinal);
        }
        catch (FormatException)
        {
            return false;
        }
    }

    public static PairingPolicyResult ValidatePairingChallenge(PairingChallenge challenge)
    {
        if (challenge == null)
            return PairingPolicyResult.Fail("CHALLENGE_NULL", "Pairing challenge is null");

        if (string.IsNullOrWhiteSpace(challenge.RequestId) || !RequestIdRegex.IsMatch(challenge.RequestId))
            return PairingPolicyResult.Fail("INVALID_REQUEST_ID", "Request ID must contain 12–64 URL-safe characters");

        if (string.IsNullOrWhiteSpace(challenge.DeviceId) || !DeviceIdRegex.IsMatch(challenge.DeviceId))
            return PairingPolicyResult.Fail("INVALID_DEVICE_ID", "Device ID format invalid");

        if (!IsCanonicalNonce(challenge.Nonce))
            return PairingPolicyResult.Fail("INVALID_NONCE", "Nonce must be canonical unpadded Base64URL encoding of exactly 16 bytes");

        if (!DateTimeOffset.TryParse(
                challenge.IssuedAtUtc,
                CultureInfo.InvariantCulture,
                DateTimeStyles.AssumeUniversal | DateTimeStyles.AdjustToUniversal,
                out var issuedAt))
            return PairingPolicyResult.Fail("INVALID_ISSUED_AT", "Issued timestamp is not valid ISO-8601 UTC");

        var now = DateTimeOffset.UtcNow;
        if (issuedAt > now.AddSeconds(5))
            return PairingPolicyResult.Fail("CHALLENGE_FUTURE", "Challenge timestamp is in the future");

        if (now - issuedAt > TimeSpan.FromSeconds(PairingConstants.ChallengeTtlSeconds))
            return PairingPolicyResult.Fail("CHALLENGE_EXPIRED", "Pairing challenge has expired", retryable: true);

        return PairingPolicyResult.Success();
    }

    public static PairingPolicyResult ValidatePairingConfirm(PairingConfirm confirm, PairingChallenge challenge)
    {
        if (confirm == null)
            return PairingPolicyResult.Fail("CONFIRM_NULL", "Pairing confirm is null");

        if (challenge == null)
            return PairingPolicyResult.Fail("CHALLENGE_NULL", "Challenge is required for confirm validation");

        if (confirm.RequestId != challenge.RequestId)
            return PairingPolicyResult.Fail("REQUEST_ID_MISMATCH", "Confirm request ID does not match challenge");

        if (confirm.DeviceId != challenge.DeviceId)
            return PairingPolicyResult.Fail("DEVICE_ID_MISMATCH", "Confirm device ID does not match challenge");

        if (confirm.ChallengeNonce != challenge.Nonce)
            return PairingPolicyResult.Fail("NONCE_MISMATCH", "Confirm nonce does not match challenge");

        if (string.IsNullOrWhiteSpace(confirm.Signature))
            return PairingPolicyResult.Fail("MISSING_SIGNATURE", "Signature is required");

        if (!Base64Regex.IsMatch(confirm.Signature))
            return PairingPolicyResult.Fail("INVALID_SIGNATURE", "Signature is not valid Base64");

        if (!DateTime.TryParse(confirm.VerifiedAtUtc, out var verifiedAt))
            return PairingPolicyResult.Fail("INVALID_VERIFIED_AT", "Verification timestamp is not valid ISO-8601");

        var age = DateTime.UtcNow - verifiedAt;
        if (age.TotalSeconds > PairingConstants.ChallengeTtlSeconds * 2)
            return PairingPolicyResult.Fail("CONFIRM_STALE", "Confirmation is too old", retryable: true);

        return PairingPolicyResult.Success();
    }

    public static PairingPolicyResult ValidateTrustedDeviceRecord(TrustedDeviceRecord record)
    {
        if (record == null)
            return PairingPolicyResult.Fail("RECORD_NULL", "Trusted device record is null");

        if (string.IsNullOrWhiteSpace(record.DeviceId) || !DeviceIdRegex.IsMatch(record.DeviceId))
            return PairingPolicyResult.Fail("INVALID_DEVICE_ID", "Device ID format invalid");

        if (string.IsNullOrWhiteSpace(record.DeviceModel) || record.DeviceModel.Length > 128)
            return PairingPolicyResult.Fail("INVALID_DEVICE_MODEL", "Device model is required and cannot exceed 128 characters");

        if (string.IsNullOrWhiteSpace(record.FingerprintSha256) || !FingerprintRegex.IsMatch(record.FingerprintSha256))
            return PairingPolicyResult.Fail("INVALID_FINGERPRINT", "Fingerprint must be colon-separated SHA-256 hex");

        if (record.Platform != "android" && record.Platform != "windows")
            return PairingPolicyResult.Fail("INVALID_PLATFORM", "Platform must be 'android' or 'windows'");

        var requiredDeviceIdPrefix = record.Platform == "android" ? "coconut-" : "windows-";
        if (!record.DeviceId.StartsWith(requiredDeviceIdPrefix, StringComparison.Ordinal))
            return PairingPolicyResult.Fail("DEVICE_PLATFORM_MISMATCH", "Device ID prefix does not match the trusted platform");

        if (!DateTime.TryParse(record.PairedAtUtc, out _))
            return PairingPolicyResult.Fail("INVALID_PAIRED_AT", "Paired timestamp is not valid ISO-8601");

        if (!DateTime.TryParse(record.LastSeenAtUtc, out _))
            return PairingPolicyResult.Fail("INVALID_LAST_SEEN", "Last seen timestamp is not valid ISO-8601");

        if (record.IsRevoked && string.IsNullOrWhiteSpace(record.RevokedAtUtc))
            return PairingPolicyResult.Fail("INVALID_REVOKED_AT", "Revoked timestamp required when IsRevoked is true");

        if (!string.IsNullOrWhiteSpace(record.RevokedAtUtc) && !DateTime.TryParse(record.RevokedAtUtc, out _))
            return PairingPolicyResult.Fail("INVALID_REVOKED_AT", "Revoked timestamp is not valid ISO-8601");

        if (!string.IsNullOrWhiteSpace(record.PublicKeySpkiB64))
        {
            var binding = ValidateDeviceIdPublicKeyBinding(
                record.DeviceId,
                record.PublicKeySpkiB64,
                record.FingerprintSha256);
            if (!binding.IsValid)
                return binding;
        }

        return PairingPolicyResult.Success();
    }

    public static PairingPolicyResult ValidatePublicKeyFingerprint(string publicKeySpkiB64, string fingerprintSha256)
    {
        if (string.IsNullOrWhiteSpace(publicKeySpkiB64) || publicKeySpkiB64.Length > 4096)
            return PairingPolicyResult.Fail("INVALID_PUBLIC_KEY", "Public key is missing or exceeds the supported size");

        if (string.IsNullOrWhiteSpace(fingerprintSha256) || !FingerprintRegex.IsMatch(fingerprintSha256))
            return PairingPolicyResult.Fail("INVALID_FINGERPRINT", "Fingerprint must be colon-separated SHA-256 hex");

        try
        {
            var spkiBytes = Convert.FromBase64String(publicKeySpkiB64);
            using var ecdsa = ECDsa.Create();
            ecdsa.ImportSubjectPublicKeyInfo(spkiBytes, out var bytesConsumed);
            if (bytesConsumed != spkiBytes.Length || ecdsa.KeySize != 256)
                return PairingPolicyResult.Fail("INVALID_PUBLIC_KEY", "Public key must be a complete P-256 SubjectPublicKeyInfo value");

            var curveOid = ecdsa.ExportParameters(false).Curve.Oid.Value;
            if (!string.Equals(curveOid, "1.2.840.10045.3.1.7", StringComparison.Ordinal))
                return PairingPolicyResult.Fail("INVALID_PUBLIC_KEY", "Public key must use the NIST P-256 curve");

            var expectedFingerprint = Convert.FromHexString(fingerprintSha256.Replace(":", string.Empty, StringComparison.Ordinal));
            var actualFingerprint = SHA256.HashData(spkiBytes);
            if (!CryptographicOperations.FixedTimeEquals(actualFingerprint, expectedFingerprint))
                return PairingPolicyResult.Fail("FINGERPRINT_KEY_MISMATCH", "Public key does not match the advertised SHA-256 fingerprint");

            return PairingPolicyResult.Success();
        }
        catch (Exception exception) when (exception is FormatException or CryptographicException or ArgumentException)
        {
            return PairingPolicyResult.Fail("INVALID_PUBLIC_KEY", "Public key is not a valid P-256 SPKI value");
        }
    }

    public static PairingPolicyResult ValidateDeviceIdPublicKeyBinding(
        string deviceId,
        string publicKeySpkiB64,
        string fingerprintSha256)
    {
        if (string.IsNullOrWhiteSpace(deviceId) || !DeviceIdRegex.IsMatch(deviceId))
            return PairingPolicyResult.Fail("INVALID_DEVICE_ID", "Device ID format invalid");

        var keyPolicy = ValidatePublicKeyFingerprint(publicKeySpkiB64, fingerprintSha256);
        if (!keyPolicy.IsValid)
            return keyPolicy;

        try
        {
            var spkiBytes = Convert.FromBase64String(publicKeySpkiB64);
            var digest = SHA256.HashData(spkiBytes);
            var suffix = Convert.ToHexString(digest)[..12].ToLowerInvariant();
            var prefix = deviceId.StartsWith("windows-", StringComparison.Ordinal)
                ? "windows"
                : "coconut";
            var expectedDeviceId = prefix + "-" + suffix;
            if (!string.Equals(deviceId, expectedDeviceId, StringComparison.Ordinal))
                return PairingPolicyResult.Fail(
                    "DEVICE_ID_KEY_MISMATCH",
                    "Device ID does not match the SHA-256 identity of the advertised public key");

            return PairingPolicyResult.Success();
        }
        catch (Exception exception) when (exception is FormatException or CryptographicException or ArgumentException)
        {
            return PairingPolicyResult.Fail("INVALID_PUBLIC_KEY", "Public key identity could not be verified");
        }
    }

    public static PairingPolicyResult ValidateDeviceIdentitySummary(DeviceIdentitySummary identity)
    {
        if (identity == null)
            return PairingPolicyResult.Fail("IDENTITY_NULL", "Device identity summary is null");

        if (string.IsNullOrWhiteSpace(identity.Alias))
            return PairingPolicyResult.Fail("INVALID_ALIAS", "Alias is required");

        if (string.IsNullOrWhiteSpace(identity.DeviceId) || !DeviceIdRegex.IsMatch(identity.DeviceId))
            return PairingPolicyResult.Fail("INVALID_DEVICE_ID", "Device ID format invalid");

        if (string.IsNullOrWhiteSpace(identity.Algorithm))
            return PairingPolicyResult.Fail("INVALID_ALGORITHM", "Algorithm is required");

        if (string.IsNullOrWhiteSpace(identity.FingerprintSha256) || !FingerprintRegex.IsMatch(identity.FingerprintSha256))
            return PairingPolicyResult.Fail("INVALID_FINGERPRINT", "Fingerprint must be colon-separated SHA-256 hex");

        if (string.IsNullOrWhiteSpace(identity.ShortFingerprint))
            return PairingPolicyResult.Fail("INVALID_SHORT_FINGERPRINT", "Short fingerprint is required");

        if (!DateTime.TryParse(identity.CreatedAtUtc, out _))
            return PairingPolicyResult.Fail("INVALID_CREATED_AT", "Created timestamp is not valid ISO-8601");

        if (!string.IsNullOrWhiteSpace(identity.PublicKeySpkiB64))
        {
            var binding = ValidateDeviceIdPublicKeyBinding(
                identity.DeviceId,
                identity.PublicKeySpkiB64,
                identity.FingerprintSha256);
            if (!binding.IsValid)
                return binding;
        }

        return PairingPolicyResult.Success();
    }
}

public record PairingPolicyResult(
    bool IsValid,
    string? ErrorCode = null,
    string? ErrorMessage = null,
    bool Retryable = false
)
{
    public static PairingPolicyResult Success() => new(true);
    public static PairingPolicyResult Fail(string code, string message, bool retryable = false) => new(false, code, message, retryable);
}