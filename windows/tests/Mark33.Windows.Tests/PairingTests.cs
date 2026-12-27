namespace Mark33.Windows.Tests;

using System;
using System.Collections.Generic;
using System.IO;
using System.Text;
using System.Security.Cryptography;
using System.Linq;
using System.Text.Json;
using Mark33.Windows.App.Services.Pairing;
using Xunit;

public class PairingPolicyTests
{
    private static readonly JsonSerializerOptions JsonOptions = new()
    {
        PropertyNamingPolicy = JsonNamingPolicy.CamelCase
    };

    [Fact]
    public void ValidatePairingOfferEnvelope_ValidOffer_ReturnsSuccess()
    {
        var envelope = CreateValidEnvelope();
        var result = PairingPolicy.ValidatePairingOfferEnvelope(envelope);

        Assert.True(result.IsValid);
        Assert.Null(result.ErrorCode);
    }

    [Fact]
    public void ValidatePairingOfferEnvelope_NullEnvelope_ReturnsFail()
    {
        var result = PairingPolicy.ValidatePairingOfferEnvelope(null!);

        Assert.False(result.IsValid);
        Assert.Equal("ENVELOPE_NULL", result.ErrorCode);
    }

    [Fact]
    public void ValidatePairingOfferEnvelope_UnsupportedVersion_ReturnsFail()
    {
        var envelope = CreateValidEnvelope(protocolVersion: 99);
        var result = PairingPolicy.ValidatePairingOfferEnvelope(envelope);

        Assert.False(result.IsValid);
        Assert.Equal("UNSUPPORTED_VERSION", result.ErrorCode);
    }

    [Fact]
    public void ValidatePairingOfferEnvelope_InvalidProject_ReturnsFail()
    {
        var envelope = CreateValidEnvelope(project: "INVALID");
        var result = PairingPolicy.ValidatePairingOfferEnvelope(envelope);

        Assert.False(result.IsValid);
        Assert.Equal("INVALID_PROJECT", result.ErrorCode);
    }

    [Fact]
    public void ValidatePairingOfferEnvelope_InvalidDeviceId_ReturnsFail()
    {
        var envelope = CreateValidEnvelope(deviceId: "invalid-device-id");
        var result = PairingPolicy.ValidatePairingOfferEnvelope(envelope);

        Assert.False(result.IsValid);
        Assert.Equal("INVALID_DEVICE_ID", result.ErrorCode);
    }

    [Fact]
    public void ValidatePairingOfferEnvelope_InvalidFingerprint_ReturnsFail()
    {
        var envelope = CreateValidEnvelope(fingerprint: "invalid-fingerprint");
        var result = PairingPolicy.ValidatePairingOfferEnvelope(envelope);

        Assert.False(result.IsValid);
        Assert.Equal("INVALID_FINGERPRINT", result.ErrorCode);
    }

    [Fact]
    public void ValidatePairingOfferEnvelope_InvalidVerificationCode_ReturnsFail()
    {
        var envelope = CreateValidEnvelope(verificationCode: "12345");
        var result = PairingPolicy.ValidatePairingOfferEnvelope(envelope);

        Assert.False(result.IsValid);
        Assert.Equal("INVALID_VERIFICATION_CODE", result.ErrorCode);
    }

    [Fact]
    public void ValidatePairingOfferEnvelope_InvalidNonce_ReturnsFail()
    {
        var envelope = CreateValidEnvelope(nonce: "short");
        var result = PairingPolicy.ValidatePairingOfferEnvelope(envelope);

        Assert.False(result.IsValid);
        Assert.Equal("INVALID_NONCE", result.ErrorCode);
    }

    [Fact]
    public void ValidatePairingOfferEnvelope_NonCanonicalNonce_ReturnsFail()
    {
        var envelope = CreateValidEnvelope(nonce: "AAAAAAAAAAAAAAAAAAAAAB");
        var result = PairingPolicy.ValidatePairingOfferEnvelope(envelope);

        Assert.False(result.IsValid);
        Assert.Equal("INVALID_NONCE", result.ErrorCode);
    }

    [Fact]
    public void ValidatePairingOfferEnvelope_DeviceModelAbove128Characters_ReturnsFail()
    {
        var envelope = CreateValidEnvelope() with { DeviceModel = new string('x', 129) };
        var result = PairingPolicy.ValidatePairingOfferEnvelope(envelope);

        Assert.False(result.IsValid);
        Assert.Equal("INVALID_DEVICE_MODEL", result.ErrorCode);
    }

    [Fact]
    public void ValidatePairingOfferEnvelope_ExpiredOffer_ReturnsFailWithRetryable()
    {
        var issuedAt = DateTime.UtcNow.AddMinutes(-11).ToString("O");
        var past = DateTime.UtcNow.AddMinutes(-10).ToString("O");
        var envelope = CreateValidEnvelope(issuedAt: issuedAt, expiresAt: past);
        var result = PairingPolicy.ValidatePairingOfferEnvelope(envelope);

        Assert.False(result.IsValid);
        Assert.Equal("OFFER_EXPIRED", result.ErrorCode);
        Assert.True(result.Retryable);
    }

    [Fact]
    public void ValidatePairingOfferEnvelope_FutureExpiry_ReturnsSuccess()
    {
        var future = DateTime.UtcNow.AddMinutes(2).ToString("O");
        var envelope = CreateValidEnvelope(expiresAt: future);
        var result = PairingPolicy.ValidatePairingOfferEnvelope(envelope);

        Assert.True(result.IsValid);
    }

    [Fact]
    public void ValidatePairingOfferEnvelope_ExcessiveTtl_ReturnsFail()
    {
        var issuedAt = DateTime.UtcNow.ToString("O");
        var expiresAt = DateTime.UtcNow.AddMinutes(10).ToString("O");
        var envelope = CreateValidEnvelope(issuedAt: issuedAt, expiresAt: expiresAt);
        var result = PairingPolicy.ValidatePairingOfferEnvelope(envelope);

        Assert.False(result.IsValid);
        Assert.Equal("INVALID_TTL", result.ErrorCode);
    }

    [Fact]
    public void ValidatePairingOfferEnvelope_LifetimeAbove120Seconds_ReturnsFail()
    {
        var issuedAt = DateTime.UtcNow;
        var envelope = CreateValidEnvelope(
            issuedAt: issuedAt.ToString("O"),
            expiresAt: issuedAt.AddSeconds(121).ToString("O"));
        var result = PairingPolicy.ValidatePairingOfferEnvelope(envelope);

        Assert.False(result.IsValid);
        Assert.Equal("INVALID_TTL", result.ErrorCode);
    }

    [Fact]
    public void ValidatePairingChallenge_ValidChallenge_ReturnsSuccess()
    {
        var challenge = CreateValidChallenge();
        var result = PairingPolicy.ValidatePairingChallenge(challenge);

        Assert.True(result.IsValid);
    }

    [Fact]
    public void ValidatePairingChallenge_OversizedRequestId_ReturnsFail()
    {
        var challenge = CreateValidChallenge(requestId: new string('a', 65));
        var result = PairingPolicy.ValidatePairingChallenge(challenge);

        Assert.False(result.IsValid);
        Assert.Equal("INVALID_REQUEST_ID", result.ErrorCode);
    }

    [Fact]
    public void ValidatePairingChallenge_NullChallenge_ReturnsFail()
    {
        var result = PairingPolicy.ValidatePairingChallenge(null!);

        Assert.False(result.IsValid);
        Assert.Equal("CHALLENGE_NULL", result.ErrorCode);
    }

    [Fact]
    public void ValidatePairingChallenge_ExpiredChallenge_ReturnsRetryableFail()
    {
        var expired = CreateValidChallenge(
            issuedAt: DateTimeOffset.UtcNow.AddSeconds(-PairingConstants.ChallengeTtlSeconds - 1).ToString("O"));

        var result = PairingPolicy.ValidatePairingChallenge(expired);

        Assert.False(result.IsValid);
        Assert.Equal("CHALLENGE_EXPIRED", result.ErrorCode);
        Assert.True(result.Retryable);
    }

    [Fact]
    public void ValidatePairingChallenge_InvalidRequestId_ReturnsFail()
    {
        var challenge = CreateValidChallenge(requestId: "");
        var result = PairingPolicy.ValidatePairingChallenge(challenge);

        Assert.False(result.IsValid);
        Assert.Equal("INVALID_REQUEST_ID", result.ErrorCode);
    }

    [Fact]
    public void ValidatePairingConfirm_ValidConfirm_ReturnsSuccess()
    {
        var challenge = CreateValidChallenge();
        var confirm = CreateValidConfirm(challenge);
        var result = PairingPolicy.ValidatePairingConfirm(confirm, challenge);

        Assert.True(result.IsValid);
    }

    [Fact]
    public void ValidatePairingConfirm_NullConfirm_ReturnsFail()
    {
        var challenge = CreateValidChallenge();
        var result = PairingPolicy.ValidatePairingConfirm(null!, challenge);

        Assert.False(result.IsValid);
        Assert.Equal("CONFIRM_NULL", result.ErrorCode);
    }

    [Fact]
    public void ValidatePairingConfirm_NullChallenge_ReturnsFail()
    {
        var confirm = CreateValidConfirm(CreateValidChallenge());
        var result = PairingPolicy.ValidatePairingConfirm(confirm, null!);

        Assert.False(result.IsValid);
        Assert.Equal("CHALLENGE_NULL", result.ErrorCode);
    }

    [Fact]
    public void ValidatePairingConfirm_RequestIdMismatch_ReturnsFail()
    {
        var challenge = CreateValidChallenge(requestId: "req-1");
        var confirm = CreateValidConfirm(challenge, requestId: "req-2");
        var result = PairingPolicy.ValidatePairingConfirm(confirm, challenge);

        Assert.False(result.IsValid);
        Assert.Equal("REQUEST_ID_MISMATCH", result.ErrorCode);
    }

    [Fact]
    public void ValidatePairingConfirm_DeviceIdMismatch_ReturnsFail()
    {
        var challenge = CreateValidChallenge(deviceId: "coconut-abc123");
        var confirm = CreateValidConfirm(challenge, deviceId: "coconut-def456");
        var result = PairingPolicy.ValidatePairingConfirm(confirm, challenge);

        Assert.False(result.IsValid);
        Assert.Equal("DEVICE_ID_MISMATCH", result.ErrorCode);
    }

    [Fact]
    public void ValidatePairingConfirm_NonceMismatch_ReturnsFail()
    {
        var challenge = CreateValidChallenge(nonce: "nonce1");
        var confirm = CreateValidConfirm(challenge, challengeNonce: "nonce2");
        var result = PairingPolicy.ValidatePairingConfirm(confirm, challenge);

        Assert.False(result.IsValid);
        Assert.Equal("NONCE_MISMATCH", result.ErrorCode);
    }

    [Fact]
    public void ValidatePairingConfirm_MissingSignature_ReturnsFail()
    {
        var challenge = CreateValidChallenge();
        var confirm = CreateValidConfirm(challenge, signature: "");
        var result = PairingPolicy.ValidatePairingConfirm(confirm, challenge);

        Assert.False(result.IsValid);
        Assert.Equal("MISSING_SIGNATURE", result.ErrorCode);
    }

    [Fact]
    public void ValidatePairingConfirm_InvalidSignatureBase64_ReturnsFail()
    {
        var challenge = CreateValidChallenge();
        var confirm = CreateValidConfirm(challenge, signature: "not-valid-base64!");
        var result = PairingPolicy.ValidatePairingConfirm(confirm, challenge);

        Assert.False(result.IsValid);
        Assert.Equal("INVALID_SIGNATURE", result.ErrorCode);
    }

    [Fact]
    public void ValidatePairingConfirm_StaleConfirm_ReturnsFailWithRetryable()
    {
        var challenge = CreateValidChallenge();
        var oldTime = DateTime.UtcNow.AddMinutes(-10).ToString("O");
        var confirm = CreateValidConfirm(challenge, verifiedAt: oldTime);
        var result = PairingPolicy.ValidatePairingConfirm(confirm, challenge);

        Assert.False(result.IsValid);
        Assert.Equal("CONFIRM_STALE", result.ErrorCode);
        Assert.True(result.Retryable);
    }

    [Fact]
    public void ValidateTrustedDeviceRecord_ValidRecord_ReturnsSuccess()
    {
        var record = CreateValidTrustedDeviceRecord();
        var result = PairingPolicy.ValidateTrustedDeviceRecord(record);

        Assert.True(result.IsValid);
    }

    [Fact]
    public void ValidateTrustedDeviceRecord_RevokedWithoutRevokedAt_ReturnsFail()
    {
        var record = CreateValidTrustedDeviceRecord(isRevoked: true, revokedAt: null);
        var result = PairingPolicy.ValidateTrustedDeviceRecord(record);

        Assert.False(result.IsValid);
        Assert.Equal("INVALID_REVOKED_AT", result.ErrorCode);
    }

    [Fact]
    public void ValidateTrustedDeviceRecord_DeviceIdPrefixMustMatchPlatform()
    {
        var record = CreateValidTrustedDeviceRecord(platform: "windows");
        var result = PairingPolicy.ValidateTrustedDeviceRecord(record);

        Assert.False(result.IsValid);
        Assert.Equal("DEVICE_PLATFORM_MISMATCH", result.ErrorCode);
    }

    [Fact]
    public void ValidateTrustedDeviceRecord_MismatchedEmbeddedPublicKey_ReturnsFail()
    {
        using var ecdsa = ECDsa.Create(ECCurve.NamedCurves.nistP256);
        var spki = ecdsa.ExportSubjectPublicKeyInfo();
        var digest = SHA256.HashData(spki);
        var hex = Convert.ToHexString(digest);
        var fingerprint = string.Join(":", Enumerable.Range(0, 32).Select(i => hex.Substring(i * 2, 2)));
        var record = CreateValidTrustedDeviceRecord() with
        {
            PublicKeySpkiB64 = Convert.ToBase64String(spki),
            FingerprintSha256 = fingerprint
        };

        var result = PairingPolicy.ValidateTrustedDeviceRecord(record);

        Assert.False(result.IsValid);
        Assert.Equal("DEVICE_ID_KEY_MISMATCH", result.ErrorCode);
    }

    [Fact]
    public void ValidateDeviceIdentitySummary_ValidIdentity_ReturnsSuccess()
    {
        var identity = CreateValidDeviceIdentity();
        var result = PairingPolicy.ValidateDeviceIdentitySummary(identity);

        Assert.True(result.IsValid);
    }

    private static PairingOfferEnvelope CreateValidEnvelope(
        int protocolVersion = 1,
        string project = "MARK 33",
        string app = "Coconut",
        string deviceId = "coconut-abcdef123456",
        string fingerprint = "AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99",
        string verificationCode = "123456",
        string nonce = "AAECAwQFBgcICQoLDA0ODw",
        string? issuedAt = null,
        string? expiresAt = null)
    {
        var now = DateTime.UtcNow;
        return new PairingOfferEnvelope
        {
            ProtocolVersion = protocolVersion,
            Project = project,
            App = app,
            DeviceId = deviceId,
            DeviceModel = "POCO M6 5G",
            FingerprintSha256 = fingerprint,
            VerificationCode = verificationCode,
            Nonce = nonce,
            IssuedAtUtc = issuedAt ?? now.ToString("O"),
            ExpiresAtUtc = expiresAt ?? now.AddMinutes(2).ToString("O")
        };
    }

    private static PairingChallenge CreateValidChallenge(
        string requestId = "abc123def456",
        string deviceId = "coconut-abcdef123456",
        string nonce = "AAECAwQFBgcICQoLDA0ODw",
        string? issuedAt = null)
    {
        return new PairingChallenge
        {
            RequestId = requestId,
            DeviceId = deviceId,
            Nonce = nonce,
            IssuedAtUtc = issuedAt ?? DateTime.UtcNow.ToString("O")
        };
    }

    private static PairingConfirm CreateValidConfirm(
        PairingChallenge challenge,
        string? requestId = null,
        string? deviceId = null,
        string? challengeNonce = null,
        string signature = "MEUCIQD1234567890abcdef1234567890abcdef1234567890abcdef1234567890abcd",
        string? verifiedAt = null)
    {
        return new PairingConfirm
        {
            RequestId = requestId ?? challenge.RequestId,
            DeviceId = deviceId ?? challenge.DeviceId,
            ChallengeNonce = challengeNonce ?? challenge.Nonce,
            Signature = signature,
            VerifiedAtUtc = verifiedAt ?? DateTime.UtcNow.ToString("O")
        };
    }

    private static TrustedDeviceRecord CreateValidTrustedDeviceRecord(
        string deviceId = "coconut-abcdef123456",
        string platform = "android",
        bool isRevoked = false,
        string? revokedAt = null)
    {
        return new TrustedDeviceRecord
        {
            DeviceId = deviceId,
            DeviceModel = "POCO M6 5G",
            FingerprintSha256 = "AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99",
            Platform = platform,
            PairedAtUtc = DateTime.UtcNow.AddDays(-1).ToString("O"),
            LastSeenAtUtc = DateTime.UtcNow.ToString("O"),
            IsRevoked = isRevoked,
            RevokedAtUtc = revokedAt,
            Capabilities = new List<string> { "screen", "input", "files" }
        };
    }

    private static DeviceIdentitySummary CreateValidDeviceIdentity(
        string deviceId = "coconut-abcdef123456",
        string fingerprint = "AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99")
    {
        return new DeviceIdentitySummary
        {
            Alias = "mark33_coconut_device_identity_v1",
            DeviceId = deviceId,
            Algorithm = "EC P-256 (AndroidKeyStore)",
            FingerprintSha256 = fingerprint,
            ShortFingerprint = "AABB-CCDD-EEFF-0011",
            CreatedAtUtc = DateTime.UtcNow.AddDays(-1).ToString("O")
        };
    }
}

public class PairingModelsSerializationTests
{
    private static readonly JsonSerializerOptions JsonOptions = new()
    {
        PropertyNamingPolicy = JsonNamingPolicy.CamelCase,
        WriteIndented = true
    };

    [Fact]
    public void PairingOfferEnvelope_RoundTrip_SerializesCorrectly()
    {
        var envelope = new PairingOfferEnvelope
        {
            ProtocolVersion = 1,
            Project = "MARK 33",
            App = "Coconut",
            DeviceId = "coconut-abcdef123456",
            DeviceModel = "POCO M6 5G",
            FingerprintSha256 = "AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99",
            VerificationCode = "123456",
            Nonce = "AbCdEfGhIjKlMnOpQrStUvWxYz123456",
            IssuedAtUtc = "2026-12-16T10:00:00Z",
            ExpiresAtUtc = "2026-12-16T10:02:00Z"
        };

        var json = JsonSerializer.Serialize(envelope, JsonOptions);
        var deserialized = JsonSerializer.Deserialize<PairingOfferEnvelope>(json, JsonOptions);

        Assert.NotNull(deserialized);
        Assert.Equal(envelope.ProtocolVersion, deserialized!.ProtocolVersion);
        Assert.Equal(envelope.DeviceId, deserialized.DeviceId);
        Assert.Equal(envelope.VerificationCode, deserialized.VerificationCode);
        Assert.Equal(envelope.Nonce, deserialized.Nonce);
    }

    [Fact]
    public void PairingOffer_RoundTrip_SerializesCorrectly()
    {
        var offer = new PairingOffer
        {
            ProtocolVersion = 1,
            DeviceId = "coconut-abcdef123456",
            VerificationCode = "123456",
            Nonce = "AbCdEfGhIjKlMnOpQrStUvWxYz123456",
            FingerprintSha256 = "AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99",
            IssuedAtUtc = "2026-12-16T10:00:00Z",
            ExpiresAtUtc = "2026-12-16T10:02:00Z",
            TtlSeconds = 120,
            QrPayloadJson = "{}"
        };

        var json = JsonSerializer.Serialize(offer, JsonOptions);
        var deserialized = JsonSerializer.Deserialize<PairingOffer>(json, JsonOptions);

        Assert.NotNull(deserialized);
        Assert.Equal(offer.DeviceId, deserialized!.DeviceId);
        Assert.Equal(offer.VerificationCode, deserialized.VerificationCode);
    }

    [Fact]
    public void PairingChallenge_RoundTrip_SerializesCorrectly()
    {
        var challenge = new PairingChallenge
        {
            RequestId = "req-123",
            DeviceId = "coconut-abcdef123456",
            Nonce = "AbCdEfGhIjKlMnOpQrStUvWxYz123456",
            IssuedAtUtc = "2026-12-16T10:00:00Z"
        };

        var json = JsonSerializer.Serialize(challenge, JsonOptions);
        var deserialized = JsonSerializer.Deserialize<PairingChallenge>(json, JsonOptions);

        Assert.NotNull(deserialized);
        Assert.Equal(challenge.RequestId, deserialized!.RequestId);
        Assert.Equal(challenge.Nonce, deserialized.Nonce);
    }

    [Fact]
    public void PairingConfirm_RoundTrip_SerializesCorrectly()
    {
        var confirm = new PairingConfirm
        {
            RequestId = "req-123",
            DeviceId = "coconut-abcdef123456",
            ChallengeNonce = "AbCdEfGhIjKlMnOpQrStUvWxYz123456",
            Signature = "MEUCIQD1234567890abcdef1234567890abcdef1234567890abcdef1234567890abcd",
            VerifiedAtUtc = "2026-12-16T10:00:05Z"
        };

        var json = JsonSerializer.Serialize(confirm, JsonOptions);
        var deserialized = JsonSerializer.Deserialize<PairingConfirm>(json, JsonOptions);

        Assert.NotNull(deserialized);
        Assert.Equal(confirm.RequestId, deserialized!.RequestId);
        Assert.Equal(confirm.Signature, deserialized.Signature);
    }

    [Fact]
    public void PairingComplete_RoundTrip_SerializesCorrectly()
    {
        var complete = new PairingComplete
        {
            ProtocolVersion = 1,
            SessionId = "session-123",
            DeviceId = "windows-fedcba654321",
            PeerDeviceId = "coconut-abcdef123456",
            EstablishedAtUtc = "2026-12-16T10:00:10Z",
            Capabilities = new List<string> { "screen", "input", "files" }
        };

        var json = JsonSerializer.Serialize(complete, JsonOptions);
        var deserialized = JsonSerializer.Deserialize<PairingComplete>(json, JsonOptions);

        Assert.NotNull(deserialized);
        Assert.Equal(complete.SessionId, deserialized!.SessionId);
        Assert.Equal(complete.PeerDeviceId, deserialized.PeerDeviceId);
        Assert.Equal(complete.Capabilities, deserialized.Capabilities);
    }

    [Fact]
    public void RevokeTrust_RoundTrip_SerializesCorrectly()
    {
        var revoke = new RevokeTrust
        {
            DeviceId = "windows-fedcba654321",
            RevokedDeviceId = "coconut-abcdef123456",
            RevokedAtUtc = "2026-12-16T10:05:00Z",
            Signature = "MEUCIQD1234567890abcdef1234567890abcdef1234567890abcdef1234567890abcd"
        };

        var json = JsonSerializer.Serialize(revoke, JsonOptions);
        var deserialized = JsonSerializer.Deserialize<RevokeTrust>(json, JsonOptions);

        Assert.NotNull(deserialized);
        Assert.Equal(revoke.DeviceId, deserialized!.DeviceId);
        Assert.Equal(revoke.RevokedDeviceId, deserialized.RevokedDeviceId);
    }

    [Fact]
    public void PairingMessage_PolymorphicSerialization_Works()
    {
        var offerMessage = new PairingOfferMessage
        {
            Payload = new PairingOffer
            {
                DeviceId = "coconut-abcdef123456",
                VerificationCode = "123456",
                Nonce = "AbCdEfGhIjKlMnOpQrStUvWxYz123456",
                FingerprintSha256 = "AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99",
                IssuedAtUtc = "2026-12-16T10:00:00Z",
                ExpiresAtUtc = "2026-12-16T10:02:00Z",
                TtlSeconds = 120,
                QrPayloadJson = "{}"
            }
        };

        var json = JsonSerializer.Serialize<PairingMessage>(offerMessage, JsonOptions);
        using var jsonDocument = JsonDocument.Parse(json);
        Assert.Equal(
            "PairingOffer",
            jsonDocument.RootElement.GetProperty("messageType").GetString());

        var deserialized = JsonSerializer.Deserialize<PairingMessage>(json, JsonOptions);
        Assert.NotNull(deserialized);
        Assert.Equal("PairingOffer", deserialized.MessageType);
        Assert.IsType<PairingOfferMessage>(deserialized);
    }

    [Fact]
    public void TrustedDeviceRecord_RoundTrip_SerializesCorrectly()
    {
        var record = new TrustedDeviceRecord
        {
            DeviceId = "coconut-abcdef123456",
            DeviceModel = "POCO M6 5G",
            FingerprintSha256 = "AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99",
            Platform = "android",
            PairedAtUtc = "2026-12-15T10:00:00Z",
            LastSeenAtUtc = "2026-12-16T10:00:00Z",
            IsRevoked = false,
            Capabilities = new List<string> { "screen", "input" }
        };

        var json = JsonSerializer.Serialize(record, JsonOptions);
        var deserialized = JsonSerializer.Deserialize<TrustedDeviceRecord>(json, JsonOptions);

        Assert.NotNull(deserialized);
        Assert.Equal(record.DeviceId, deserialized!.DeviceId);
        Assert.Equal(record.Platform, deserialized.Platform);
        Assert.Equal(record.IsRevoked, deserialized.IsRevoked);
    }

    [Fact]
    public void DeviceIdentitySummary_RoundTrip_SerializesCorrectly()
    {
        var identity = new DeviceIdentitySummary
        {
            Alias = "mark33_coconut_device_identity_v1",
            DeviceId = "coconut-abcdef123456",
            Algorithm = "EC P-256 (AndroidKeyStore)",
            FingerprintSha256 = "AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99",
            ShortFingerprint = "AABB-CCDD-EEFF-0011",
            CreatedAtUtc = "2026-12-15T10:00:00Z"
        };

        var json = JsonSerializer.Serialize(identity, JsonOptions);
        var deserialized = JsonSerializer.Deserialize<DeviceIdentitySummary>(json, JsonOptions);

        Assert.NotNull(deserialized);
        Assert.Equal(identity.DeviceId, deserialized!.DeviceId);
        Assert.Equal(identity.FingerprintSha256, deserialized.FingerprintSha256);
    }

    [Fact]
    public void TrustedDeviceRecord_WithPublicKeySpkiB64_RoundTrip_SerializesCorrectly()
    {
        var record = new TrustedDeviceRecord
        {
            DeviceId = "coconut-abcdef123456",
            DeviceModel = "POCO M6 5G",
            FingerprintSha256 = "AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99",
            Platform = "android",
            PairedAtUtc = "2026-12-15T10:00:00Z",
            LastSeenAtUtc = "2026-12-16T10:00:00Z",
            IsRevoked = false,
            Capabilities = new List<string> { "screen", "input" },
            PublicKeySpkiB64 = "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE1234567890abcdef1234567890abcdef1234567890abcdef1234567890abcd"
        };

        var json = JsonSerializer.Serialize(record, JsonOptions);
        var deserialized = JsonSerializer.Deserialize<TrustedDeviceRecord>(json, JsonOptions);

        Assert.NotNull(deserialized);
        Assert.Equal(record.DeviceId, deserialized!.DeviceId);
        Assert.Equal(record.PublicKeySpkiB64, deserialized.PublicKeySpkiB64);
    }

    [Fact]
    public void DeviceIdentitySummary_WithPublicKeySpkiB64_RoundTrip_SerializesCorrectly()
    {
        var identity = new DeviceIdentitySummary
        {
            Alias = "mark33_coconut_device_identity_v1",
            DeviceId = "windows-fedcba654321",
            Algorithm = "EC P-256 (Windows CNG)",
            FingerprintSha256 = "AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99",
            ShortFingerprint = "AABB-CCDD-EEFF-0011",
            CreatedAtUtc = "2026-12-15T10:00:00Z",
            PublicKeySpkiB64 = "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE1234567890abcdef1234567890abcdef1234567890abcdef1234567890abcd"
        };

        var json = JsonSerializer.Serialize(identity, JsonOptions);
        var deserialized = JsonSerializer.Deserialize<DeviceIdentitySummary>(json, JsonOptions);

        Assert.NotNull(deserialized);
        Assert.Equal(identity.DeviceId, deserialized!.DeviceId);
        Assert.Equal(identity.PublicKeySpkiB64, deserialized.PublicKeySpkiB64);
    }

    [Fact]
    public void PairingOfferEnvelope_WithPublicKeySpkiB64_RoundTrip_SerializesCorrectly()
    {
        var envelope = new PairingOfferEnvelope
        {
            ProtocolVersion = 1,
            Project = "MARK 33",
            App = "Coconut",
            DeviceId = "coconut-abcdef123456",
            DeviceModel = "POCO M6 5G",
            FingerprintSha256 = "AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99",
            VerificationCode = "123456",
            Nonce = "AbCdEfGhIjKlMnOpQrStUvWxYz123456",
            IssuedAtUtc = "2026-12-16T10:00:00Z",
            ExpiresAtUtc = "2026-12-16T10:02:00Z",
            PublicKeySpkiB64 = "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE1234567890abcdef1234567890abcdef1234567890abcdef1234567890abcd"
        };

        var json = JsonSerializer.Serialize(envelope, JsonOptions);
        var deserialized = JsonSerializer.Deserialize<PairingOfferEnvelope>(json, JsonOptions);

        Assert.NotNull(deserialized);
        Assert.Equal(envelope.DeviceId, deserialized!.DeviceId);
        Assert.Equal(envelope.PublicKeySpkiB64, deserialized.PublicKeySpkiB64);
    }
}

public class PairingSecurityTests
{
    private static readonly JsonSerializerOptions JsonOptions = new()
    {
        PropertyNamingPolicy = JsonNamingPolicy.CamelCase,
        WriteIndented = true
    };

    /// <summary>
    /// Creates a real EC P-256 key pair for testing.
    /// </summary>
    private sealed class TestKeyPair : IDisposable
    {
        public TestKeyPair(ECDsa privateKey, ECDsa publicKey, string spkiB64, string fingerprint)
        {
            PrivateKey = privateKey;
            PublicKey = publicKey;
            SpkiB64 = spkiB64;
            Fingerprint = fingerprint;
        }

        public ECDsa PrivateKey { get; }
        public ECDsa PublicKey { get; }
        public string SpkiB64 { get; }
        public string Fingerprint { get; }

        public void Dispose()
        {
            PrivateKey.Dispose();
            PublicKey.Dispose();
        }
    }

    private static TestKeyPair GenerateTestKeyPair()
    {
        var privateKey = ECDsa.Create(ECCurve.NamedCurves.nistP256);
        try
        {
            var publicKeyBytes = privateKey.ExportSubjectPublicKeyInfo();
            var spkiB64 = Convert.ToBase64String(publicKeyBytes);
            var fingerprintBytes = System.Security.Cryptography.SHA256.HashData(publicKeyBytes);
            var hexUpper = string.Concat(fingerprintBytes.Select(b => b.ToString("X2")));
            var colonSeparated = string.Join(":", Enumerable.Range(0, 32).Select(i => hexUpper.Substring(i * 2, 2)));

            var ecParams = privateKey.ExportParameters(false);
            var publicKeyOnly = ECDsa.Create();
            try
            {
                publicKeyOnly.ImportParameters(ecParams);
                return new TestKeyPair(privateKey, publicKeyOnly, spkiB64, colonSeparated);
            }
            catch
            {
                publicKeyOnly.Dispose();
                throw;
            }
        }
        catch
        {
            privateKey.Dispose();
            throw;
        }
    }

    private static byte[] CreateCanonicalPayload(PairingChallenge challenge)
    {
        var payload = $"{challenge.RequestId}|{challenge.DeviceId}|{challenge.Nonce}|{challenge.IssuedAtUtc}";
        return Encoding.UTF8.GetBytes(payload);
    }

    private static PairingChallenge CreateTestChallenge(string deviceId = "coconut-abcdef123456")
    {
        return new PairingChallenge
        {
            RequestId = Guid.NewGuid().ToString("N"),
            DeviceId = deviceId,
            Nonce = Convert.ToBase64String(System.Security.Cryptography.RandomNumberGenerator.GetBytes(16)).TrimEnd('=').Replace('+', '-').Replace('/', '_'),
            IssuedAtUtc = DateTime.UtcNow.ToString("O")
        };
    }

    [Fact]
    public void ECDSA_SignAndVerify_ValidSignature_ReturnsTrue()
    {
        // Generate a real key pair
        using var keyPair = GenerateTestKeyPair();
        var privateKey = keyPair.PrivateKey;
        var publicKey = keyPair.PublicKey;
        var spkiB64 = keyPair.SpkiB64;
        var fingerprint = keyPair.Fingerprint;
        var challenge = CreateTestChallenge();
        var payload = CreateCanonicalPayload(challenge);

        // Sign with private key
        var signature = privateKey.SignData(payload, HashAlgorithmName.SHA256);

        // Verify with public key
        var isValid = publicKey.VerifyData(payload, signature, HashAlgorithmName.SHA256);

        Assert.True(isValid);
    }

    [Fact]
    public void ECDSA_Verify_TamperedPayload_ReturnsFalse()
    {
        using var keyPair = GenerateTestKeyPair();
        var privateKey = keyPair.PrivateKey;
        var publicKey = keyPair.PublicKey;
        var spkiB64 = keyPair.SpkiB64;
        var fingerprint = keyPair.Fingerprint;
        var challenge = CreateTestChallenge();
        var payload = CreateCanonicalPayload(challenge);

        var signature = privateKey.SignData(payload, HashAlgorithmName.SHA256);

        // Tamper with payload
        var tamperedPayload = Encoding.UTF8.GetBytes("tampered-data");
        var isValid = publicKey.VerifyData(tamperedPayload, signature, HashAlgorithmName.SHA256);

        Assert.False(isValid);
    }

    [Fact]
    public void ECDSA_Verify_TamperedSignature_ReturnsFalse()
    {
        using var keyPair = GenerateTestKeyPair();
        var privateKey = keyPair.PrivateKey;
        var publicKey = keyPair.PublicKey;
        var spkiB64 = keyPair.SpkiB64;
        var fingerprint = keyPair.Fingerprint;
        var challenge = CreateTestChallenge();
        var payload = CreateCanonicalPayload(challenge);

        var signature = privateKey.SignData(payload, HashAlgorithmName.SHA256);

        // Tamper with signature (flip a bit)
        signature[0] ^= 0xFF;
        var isValid = publicKey.VerifyData(payload, signature, HashAlgorithmName.SHA256);

        Assert.False(isValid);
    }

    [Fact]
    public void ECDSA_Verify_WrongPublicKey_ReturnsFalse()
    {
        using var keyPair1 = GenerateTestKeyPair();
        using var keyPair2 = GenerateTestKeyPair();
        var privateKey1 = keyPair1.PrivateKey;
        var publicKey1 = keyPair1.PublicKey;
        var spkiB64_1 = keyPair1.SpkiB64;
        var fingerprint1 = keyPair1.Fingerprint;
        var privateKey2 = keyPair2.PrivateKey;
        var publicKey2 = keyPair2.PublicKey;
        var spkiB64_2 = keyPair2.SpkiB64;
        var fingerprint2 = keyPair2.Fingerprint;
        var challenge = CreateTestChallenge();
        var payload = CreateCanonicalPayload(challenge);

        // Sign with key 1
        var signature = privateKey1.SignData(payload, HashAlgorithmName.SHA256);

        // Verify with key 2 (different key pair)
        var isValid = publicKey2.VerifyData(payload, signature, HashAlgorithmName.SHA256);

        Assert.False(isValid);
    }

    [Fact]
    public void ECDSA_Verify_ReplayAttack_SameSignatureDifferentChallenge_ReturnsFalse()
    {
        using var keyPair = GenerateTestKeyPair();
        var privateKey = keyPair.PrivateKey;
        var publicKey = keyPair.PublicKey;
        var spkiB64 = keyPair.SpkiB64;
        var fingerprint = keyPair.Fingerprint;
        var challenge1 = CreateTestChallenge();
        var challenge2 = CreateTestChallenge(); // Different nonce, different requestId
        var payload1 = CreateCanonicalPayload(challenge1);
        var payload2 = CreateCanonicalPayload(challenge2);

        // Sign challenge 1
        var signature = privateKey.SignData(payload1, HashAlgorithmName.SHA256);

        // Try to verify against challenge 2 (replay attack)
        var isValid = publicKey.VerifyData(payload2, signature, HashAlgorithmName.SHA256);

        Assert.False(isValid);
    }

    [Fact]
    public void ECDSA_Verify_ExpiredChallenge_DetectedByTimestamp()
    {
        using var keyPair = GenerateTestKeyPair();
        var privateKey = keyPair.PrivateKey;
        var publicKey = keyPair.PublicKey;
        var spkiB64 = keyPair.SpkiB64;
        var fingerprint = keyPair.Fingerprint;
        var challenge = CreateTestChallenge();
        var payload = CreateCanonicalPayload(challenge);
        var signature = privateKey.SignData(payload, HashAlgorithmName.SHA256);

        // Create confirm with old timestamp (10 minutes ago)
        var oldTime = DateTime.UtcNow.AddMinutes(-10).ToString("O");
        var confirm = new PairingConfirm
        {
            RequestId = challenge.RequestId,
            DeviceId = challenge.DeviceId,
            ChallengeNonce = challenge.Nonce,
            Signature = Convert.ToBase64String(signature),
            VerifiedAtUtc = oldTime
        };

        // The policy should detect this as stale
        var result = PairingPolicy.ValidatePairingConfirm(confirm, challenge);
        Assert.False(result.IsValid);
        Assert.Equal("CONFIRM_STALE", result.ErrorCode);
        Assert.True(result.Retryable);
    }

    [Fact]
    public void ECDSA_Verify_InvalidProtocolVersion_Rejected()
    {
        var envelope = new PairingOfferEnvelope
        {
            ProtocolVersion = 99, // Invalid version
            Project = "MARK 33",
            App = "Coconut",
            DeviceId = "coconut-abcdef123456",
            DeviceModel = "POCO M6 5G",
            FingerprintSha256 = "AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99",
            VerificationCode = "123456",
            Nonce = "AbCdEfGhIjKlMnOpQrStUvWxYz123456",
            IssuedAtUtc = DateTime.UtcNow.ToString("O"),
            ExpiresAtUtc = DateTime.UtcNow.AddMinutes(2).ToString("O")
        };

        var result = PairingPolicy.ValidatePairingOfferEnvelope(envelope);
        Assert.False(result.IsValid);
        Assert.Equal("UNSUPPORTED_VERSION", result.ErrorCode);
    }

    [Fact]
    public void ValidateTrustedDeviceRecord_DeviceModelAbove128Characters_ReturnsFail()
    {
        var record = new TrustedDeviceRecord(
            DeviceId: "coconut-abcdef123456",
            DeviceModel: new string('x', 129),
            FingerprintSha256: "AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99",
            Platform: "android",
            PairedAtUtc: DateTime.UtcNow.AddDays(-1).ToString("O"),
            LastSeenAtUtc: DateTime.UtcNow.ToString("O"),
            Capabilities: new List<string> { "screen", "input", "files" });
        var result = PairingPolicy.ValidateTrustedDeviceRecord(record);

        Assert.False(result.IsValid);
        Assert.Equal("INVALID_DEVICE_MODEL", result.ErrorCode);
    }

    [Fact]
    public void ValidateDeviceIdPublicKeyBinding_ValidAndroidAndWindowsIds_ReturnsSuccess()
    {
        using var ecdsa = ECDsa.Create(ECCurve.NamedCurves.nistP256);
        var spki = ecdsa.ExportSubjectPublicKeyInfo();
        var digest = SHA256.HashData(spki);
        var hex = Convert.ToHexString(digest);
        var fingerprint = string.Join(":", Enumerable.Range(0, 32).Select(i => hex.Substring(i * 2, 2)));
        var suffix = hex[..12].ToLowerInvariant();

        var android = PairingPolicy.ValidateDeviceIdPublicKeyBinding(
            "coconut-" + suffix, Convert.ToBase64String(spki), fingerprint);
        var windows = PairingPolicy.ValidateDeviceIdPublicKeyBinding(
            "windows-" + suffix, Convert.ToBase64String(spki), fingerprint);

        Assert.True(android.IsValid);
        Assert.True(windows.IsValid);
    }

    [Fact]
    public void ValidateDeviceIdPublicKeyBinding_MismatchedDeviceId_ReturnsFail()
    {
        using var ecdsa = ECDsa.Create(ECCurve.NamedCurves.nistP256);
        var spki = ecdsa.ExportSubjectPublicKeyInfo();
        var digest = SHA256.HashData(spki);
        var hex = Convert.ToHexString(digest);
        var fingerprint = string.Join(":", Enumerable.Range(0, 32).Select(i => hex.Substring(i * 2, 2)));

        var result = PairingPolicy.ValidateDeviceIdPublicKeyBinding(
            "coconut-000000000000", Convert.ToBase64String(spki), fingerprint);

        Assert.False(result.IsValid);
        Assert.Equal("DEVICE_ID_KEY_MISMATCH", result.ErrorCode);
    }

    [Fact]
    public void ECDSA_Verify_WrongIdentityFingerprint_Rejected()
    {
        using var ecdsa = ECDsa.Create(ECCurve.NamedCurves.nistP256);
        var spki = ecdsa.ExportSubjectPublicKeyInfo();
        var spkiB64 = Convert.ToBase64String(spki);
        var digest = System.Security.Cryptography.SHA256.HashData(spki);
        var hex = Convert.ToHexString(digest);
        var fingerprint = string.Join(":", Enumerable.Range(0, 32).Select(i => hex.Substring(i * 2, 2)));

        var matching = PairingPolicy.ValidatePublicKeyFingerprint(spkiB64, fingerprint);
        Assert.True(matching.IsValid);

        var wrongFingerprint = (fingerprint.StartsWith("AA:", StringComparison.Ordinal) ? "AB" : "AA") + fingerprint[2..];
        var mismatched = PairingPolicy.ValidatePublicKeyFingerprint(spkiB64, wrongFingerprint);
        Assert.False(mismatched.IsValid);
        Assert.Equal("FINGERPRINT_KEY_MISMATCH", mismatched.ErrorCode);
    }

    [Fact]
    public void PairingSecurity_AndroidEcdsaDerSignature_RoundTrips()
    {
        using var signer = ECDsa.Create(ECCurve.NamedCurves.nistP256);
        var spki = signer.ExportSubjectPublicKeyInfo();
        using var verifier = ECDsa.Create();
        verifier.ImportSubjectPublicKeyInfo(spki, out _);

        var payload = Encoding.UTF8.GetBytes("mark33-android-ecdsa-der-test");
        var signature = signer.SignData(payload, HashAlgorithmName.SHA256, DSASignatureFormat.Rfc3279DerSequence);

        Assert.True(verifier.VerifyData(
            payload,
            signature,
            HashAlgorithmName.SHA256,
            DSASignatureFormat.Rfc3279DerSequence));
    }

    [Fact]
    public void PairingSecurity_RejectsNonP256SpkiEvenWithMatchingFingerprint()
    {
        using var ecdsa = ECDsa.Create(ECCurve.NamedCurves.nistP384);
        var spki = ecdsa.ExportSubjectPublicKeyInfo();
        var digest = System.Security.Cryptography.SHA256.HashData(spki);
        var hex = Convert.ToHexString(digest);
        var fingerprint = string.Join(":", Enumerable.Range(0, 32).Select(i => hex.Substring(i * 2, 2)));

        var result = PairingPolicy.ValidatePublicKeyFingerprint(Convert.ToBase64String(spki), fingerprint);

        Assert.False(result.IsValid);
        Assert.Equal("INVALID_PUBLIC_KEY", result.ErrorCode);
    }

    [Fact]
    public void TrustStore_EmptyFingerprint_Rejected()
    {
        var record = new TrustedDeviceRecord
        {
            DeviceId = "coconut-abcdef123456",
            DeviceModel = "POCO M6 5G",
            FingerprintSha256 = "", // Empty fingerprint - should be rejected
            Platform = "android",
            PairedAtUtc = DateTime.UtcNow.ToString("O"),
            LastSeenAtUtc = DateTime.UtcNow.ToString("O"),
            IsRevoked = false,
            Capabilities = new List<string> { "screen", "input" }
        };

        var result = PairingPolicy.ValidateTrustedDeviceRecord(record);
        Assert.False(result.IsValid);
        Assert.Equal("INVALID_FINGERPRINT", result.ErrorCode);
    }

    [Fact]
    public void TrustStore_RevokedWithoutRevokedAt_Rejected()
    {
        var record = new TrustedDeviceRecord
        {
            DeviceId = "coconut-abcdef123456",
            DeviceModel = "POCO M6 5G",
            FingerprintSha256 = "AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99",
            Platform = "android",
            PairedAtUtc = DateTime.UtcNow.AddDays(-1).ToString("O"),
            LastSeenAtUtc = DateTime.UtcNow.ToString("O"),
            IsRevoked = true,
            RevokedAtUtc = null, // Missing revokedAt - should be rejected
            Capabilities = new List<string> { "screen", "input" }
        };

        var result = PairingPolicy.ValidateTrustedDeviceRecord(record);
        Assert.False(result.IsValid);
        Assert.Equal("INVALID_REVOKED_AT", result.ErrorCode);
    }

    [Fact]
    public void CanonicalPayload_Deterministic_SameInputsProduceSameOutput()
    {
        var challenge = new PairingChallenge
        {
            RequestId = "fixed-request-id",
            DeviceId = "coconut-abcdef123456",
            Nonce = "fixed-nonce-value",
            IssuedAtUtc = "2026-12-16T10:00:00Z"
        };

        var payload1 = CreateCanonicalPayload(challenge);
        var payload2 = CreateCanonicalPayload(challenge);

        Assert.Equal(payload1, payload2);
    }

    [Fact]
    public void CanonicalPayload_DifferentInputs_ProduceDifferentOutput()
    {
        var challenge1 = new PairingChallenge
        {
            RequestId = "req-1",
            DeviceId = "coconut-abcdef123456",
            Nonce = "nonce-1",
            IssuedAtUtc = "2026-12-16T10:00:00Z"
        };

        var challenge2 = new PairingChallenge
        {
            RequestId = "req-2", // Different request ID
            DeviceId = "coconut-abcdef123456",
            Nonce = "nonce-1",
            IssuedAtUtc = "2026-12-16T10:00:00Z"
        };

        var payload1 = CreateCanonicalPayload(challenge1);
        var payload2 = CreateCanonicalPayload(challenge2);

        Assert.NotEqual(payload1, payload2);
    }

    [Fact]
    public void AndroidKeyCompatibility_SPKIFormat_Matches()
    {
        // Test that the SPKI format we generate is compatible with Android's X.509 SubjectPublicKeyInfo
        using var ecdsa = ECDsa.Create(ECCurve.NamedCurves.nistP256);
        var spkiBytes = ecdsa.ExportSubjectPublicKeyInfo();

        // Verify it's a valid ASN.1 SEQUENCE with EC public key
        Assert.True(spkiBytes.Length > 0);
        Assert.Equal(0x30, spkiBytes[0]); // SEQUENCE tag

        // Verify we can re-import it
        using var imported = ECDsa.Create();
        imported.ImportSubjectPublicKeyInfo(spkiBytes, out _);

        // Verify the imported key can verify signatures from the original
        var payload = Encoding.UTF8.GetBytes("test-payload");
        var signature = ecdsa.SignData(payload, HashAlgorithmName.SHA256);
        var isValid = imported.VerifyData(payload, signature, HashAlgorithmName.SHA256);

        Assert.True(isValid);
    }
}

public class PairingServiceSecurityTests
{
    private sealed class AndroidOfferFixture : IDisposable
    {
        public AndroidOfferFixture(
            PairingOfferEnvelope envelope,
            string payloadJson,
            ECDsa privateKey)
        {
            Envelope = envelope;
            PayloadJson = payloadJson;
            PrivateKey = privateKey;
        }

        public PairingOfferEnvelope Envelope { get; }
        public string PayloadJson { get; }
        public ECDsa PrivateKey { get; }

        public void Dispose() => PrivateKey.Dispose();
    }

    private static AndroidOfferFixture CreateValidAndroidOffer()
    {
        var peerKey = ECDsa.Create(ECCurve.NamedCurves.nistP256);
        try
        {
            var spki = peerKey.ExportSubjectPublicKeyInfo();
            var fingerprintBytes = SHA256.HashData(spki);
            var fingerprintHex = Convert.ToHexString(fingerprintBytes);
            var fingerprint = string.Join(
                ":",
                Enumerable.Range(0, 32).Select(index => fingerprintHex.Substring(index * 2, 2)));
            var deviceId = "coconut-" + fingerprintHex[..12].ToLowerInvariant();
            var now = DateTimeOffset.UtcNow;
            var nonceBytes = RandomNumberGenerator.GetBytes(16);
            var nonce = Convert.ToBase64String(nonceBytes)
                .TrimEnd('=')
                .Replace('+', '-')
                .Replace('/', '_');

            var envelope = new PairingOfferEnvelope(
                ProtocolVersion: PairingConstants.ProtocolVersion,
                Project: PairingConstants.ProjectIdentity,
                App: PairingConstants.AppDisplayName,
                DeviceId: deviceId,
                DeviceModel: "POCO M6 5G",
                FingerprintSha256: fingerprint,
                VerificationCode: "381624",
                Nonce: nonce,
                IssuedAtUtc: now.ToString("O"),
                ExpiresAtUtc: now.AddMinutes(2).ToString("O"),
                PublicKeySpkiB64: Convert.ToBase64String(spki));

            return new AndroidOfferFixture(
                envelope,
                JsonSerializer.Serialize(envelope, JsonOptions),
                peerKey);
        }
        catch
        {
            peerKey.Dispose();
            throw;
        }
    }

    private static readonly JsonSerializerOptions JsonOptions = new()
    {
        PropertyNamingPolicy = JsonNamingPolicy.CamelCase
    };

    private static string CreateIsolatedDirectory()
    {
        var path = Path.Combine(
            Path.GetTempPath(),
            "MARK33-PairingTests",
            Guid.NewGuid().ToString("N"));
        Directory.CreateDirectory(path);
        return path;
    }

    private static PairingConfirm CreateSignedConfirm(
        AndroidOfferFixture fixture,
        PairingChallenge challenge)
    {
        var canonicalPayload = Encoding.UTF8.GetBytes(
            $"{challenge.RequestId}|{challenge.DeviceId}|{challenge.Nonce}|{challenge.IssuedAtUtc}");
        var signature = fixture.PrivateKey.SignData(
            canonicalPayload,
            HashAlgorithmName.SHA256,
            DSASignatureFormat.Rfc3279DerSequence);

        return new PairingConfirm(
            RequestId: challenge.RequestId,
            DeviceId: challenge.DeviceId,
            ChallengeNonce: challenge.Nonce,
            Signature: Convert.ToBase64String(signature),
            VerifiedAtUtc: DateTimeOffset.UtcNow.ToString("O"));
    }

    private static async Task<List<TrustedDeviceRecord>> ReadPersistedTrustStoreAsync(PairingService service)
    {
        var pathField = typeof(PairingService).GetField(
            "_trustStorePath",
            System.Reflection.BindingFlags.Instance | System.Reflection.BindingFlags.NonPublic);
        var path = Assert.IsType<string>(pathField?.GetValue(service));
        var json = await File.ReadAllTextAsync(path);
        return JsonSerializer.Deserialize<List<TrustedDeviceRecord>>(
            json,
            new JsonSerializerOptions { PropertyNameCaseInsensitive = true })
            ?? throw new InvalidDataException("Persisted trust store did not contain a JSON array.");
    }

    [Fact]
    public async Task VerifyOffer_DoesNotPersistDeviceBeforeSignedProof()
    {
        var directory = CreateIsolatedDirectory();
        try
        {
            var service = new PairingService(directory);
            using var offerFixture = CreateValidAndroidOffer();
            var envelope = offerFixture.Envelope;
            var payload = offerFixture.PayloadJson;

            var offerResult = await service.VerifyPairingOfferAsync(payload);
            Assert.True(offerResult.IsSuccess, offerResult.Error?.UserMessage);

            var trustedResult = await service.ListTrustedDevicesAsync();
            Assert.True(trustedResult.IsSuccess, trustedResult.Error?.UserMessage);
            Assert.Empty(trustedResult.Value!);

            var challengeResult = await service.CreatePairingChallengeAsync(envelope.DeviceId);
            Assert.True(challengeResult.IsSuccess, challengeResult.Error?.UserMessage);
            Assert.NotNull(challengeResult.Value);
        }
        finally
        {
            if (Directory.Exists(directory))
            {
                Directory.Delete(directory, recursive: true);
            }
        }
    }

    [Fact]
    public async Task SignChallengePayload_RejectsChallengeTargetingAnotherDevice()
    {
        var directory = CreateIsolatedDirectory();
        try
        {
            var service = new PairingService(directory);
            var identity = await service.GenerateOrLoadWindowsIdentityAsync();
            Assert.True(identity.IsSuccess, identity.Error?.UserMessage);

            var challenge = new PairingChallenge(
                RequestId: Guid.NewGuid().ToString("N"),
                DeviceId: "coconut-abcdef123456",
                Nonce: Convert.ToBase64String(RandomNumberGenerator.GetBytes(16))
                    .TrimEnd('=').Replace('+', '-').Replace('/', '_'),
                IssuedAtUtc: DateTimeOffset.UtcNow.ToString("O"));

            var result = await service.SignChallengePayloadAsync(challenge);

            Assert.False(result.IsSuccess);
            Assert.Equal("CHALLENGE_TARGET_MISMATCH", result.Error?.Code);
        }
        finally
        {
            if (Directory.Exists(directory))
            {
                Directory.Delete(directory, recursive: true);
            }
        }
    }

    [Fact]
    public async Task SignChallengePayload_RejectsExpiredChallengeBeforeSigning()
    {
        var directory = CreateIsolatedDirectory();
        try
        {
            var service = new PairingService(directory);
            var identity = await service.GenerateOrLoadWindowsIdentityAsync();
            Assert.True(identity.IsSuccess, identity.Error?.UserMessage);

            var challenge = new PairingChallenge(
                RequestId: Guid.NewGuid().ToString("N"),
                DeviceId: identity.Value!.DeviceId,
                Nonce: Convert.ToBase64String(RandomNumberGenerator.GetBytes(16))
                    .TrimEnd('=').Replace('+', '-').Replace('/', '_'),
                IssuedAtUtc: DateTimeOffset.UtcNow
                    .AddSeconds(-PairingConstants.ChallengeTtlSeconds - 1).ToString("O"));

            var result = await service.SignChallengePayloadAsync(challenge);

            Assert.False(result.IsSuccess);
            Assert.Equal("CHALLENGE_EXPIRED", result.Error?.Code);
        }
        finally
        {
            if (Directory.Exists(directory))
            {
                Directory.Delete(directory, recursive: true);
            }
        }
    }

    [Fact]
    public async Task SignChallengePayload_ConcurrentReplayRequestsProduceOnlyOneSignature()
    {
        var directory = CreateIsolatedDirectory();
        try
        {
            var service = new PairingService(directory);
            var identity = await service.GenerateOrLoadWindowsIdentityAsync();
            Assert.True(identity.IsSuccess, identity.Error?.UserMessage);

            var challenge = new PairingChallenge(
                RequestId: Guid.NewGuid().ToString("N"),
                DeviceId: identity.Value!.DeviceId,
                Nonce: Convert.ToBase64String(RandomNumberGenerator.GetBytes(16))
                    .TrimEnd('=').Replace('+', '-').Replace('/', '_'),
                IssuedAtUtc: DateTimeOffset.UtcNow.ToString("O"));

            var results = await Task.WhenAll(
                service.SignChallengePayloadAsync(challenge),
                service.SignChallengePayloadAsync(challenge),
                service.SignChallengePayloadAsync(challenge),
                service.SignChallengePayloadAsync(challenge));

            Assert.Single(results.Where(result => result.IsSuccess));
            Assert.Equal(
                3,
                results.Count(result => result.Error?.Code == "CHALLENGE_ALREADY_SIGNED"));
        }
        finally
        {
            if (Directory.Exists(directory))
            {
                Directory.Delete(directory, recursive: true);
            }
        }
    }

    [Fact]
    public async Task SignChallengePayload_SignsOnlyOneFreshChallengeForLocalWindowsIdentity()
    {
        var directory = CreateIsolatedDirectory();
        try
        {
            var service = new PairingService(directory);
            var identity = await service.GenerateOrLoadWindowsIdentityAsync();
            Assert.True(identity.IsSuccess, identity.Error?.UserMessage);
            Assert.NotNull(identity.Value!.PublicKeySpkiB64);

            var challenge = new PairingChallenge(
                RequestId: Guid.NewGuid().ToString("N"),
                DeviceId: identity.Value.DeviceId,
                Nonce: Convert.ToBase64String(RandomNumberGenerator.GetBytes(16))
                    .TrimEnd('=').Replace('+', '-').Replace('/', '_'),
                IssuedAtUtc: DateTimeOffset.UtcNow.ToString("O"));

            var signed = await service.SignChallengePayloadAsync(challenge);
            Assert.True(signed.IsSuccess, signed.Error?.UserMessage);
            Assert.False(string.IsNullOrWhiteSpace(signed.Value));

            var publicKeyBytes = Convert.FromBase64String(identity.Value.PublicKeySpkiB64!);
            using var verifier = ECDsa.Create();
            verifier.ImportSubjectPublicKeyInfo(publicKeyBytes, out var consumed);
            Assert.Equal(publicKeyBytes.Length, consumed);

            var canonicalPayload = Encoding.UTF8.GetBytes(
                $"{challenge.RequestId}|{challenge.DeviceId}|{challenge.Nonce}|{challenge.IssuedAtUtc}");
            Assert.True(verifier.VerifyData(
                canonicalPayload,
                Convert.FromBase64String(signed.Value!),
                HashAlgorithmName.SHA256,
                DSASignatureFormat.Rfc3279DerSequence));

            var replay = await service.SignChallengePayloadAsync(challenge);
            Assert.False(replay.IsSuccess);
            Assert.Equal("CHALLENGE_ALREADY_SIGNED", replay.Error?.Code);
        }
        finally
        {
            if (Directory.Exists(directory))
            {
                Directory.Delete(directory, recursive: true);
            }
        }
    }

    [Fact]
    public async Task VerifyConfirm_RejectsChallengeNotIssuedByThisService()
    {
        var directory = CreateIsolatedDirectory();
        try
        {
            var service = new PairingService(directory);
            var now = DateTimeOffset.UtcNow;
            var challenge = new PairingChallenge(
                RequestId: Guid.NewGuid().ToString("N"),
                DeviceId: "coconut-abcdef123456",
                Nonce: Convert.ToBase64String(RandomNumberGenerator.GetBytes(16))
                    .TrimEnd('=')
                    .Replace('+', '-')
                    .Replace('/', '_'),
                IssuedAtUtc: now.ToString("O"));
            var confirm = new PairingConfirm(
                RequestId: challenge.RequestId,
                DeviceId: challenge.DeviceId,
                ChallengeNonce: challenge.Nonce,
                Signature: Convert.ToBase64String(new byte[] { 1, 2, 3 }),
                VerifiedAtUtc: now.ToString("O"));

            var result = await service.VerifyPairingConfirmAsync(confirm, challenge);

            Assert.False(result.IsSuccess);
            Assert.Equal("CHALLENGE_NOT_ISSUED", result.Error?.Code);
            var trusted = await service.ListTrustedDevicesAsync();
            Assert.True(trusted.IsSuccess);
            Assert.Empty(trusted.Value!);
        }
        finally
        {
            if (Directory.Exists(directory))
            {
                Directory.Delete(directory, recursive: true);
            }
        }
    }

    [Fact]
    public async Task VerifyConfirm_ConsumesChallengeEvenWhenSignatureIsInvalid()
    {
        var directory = CreateIsolatedDirectory();
        try
        {
            var service = new PairingService(directory);
            using var offerFixture = CreateValidAndroidOffer();
            var payload = offerFixture.PayloadJson;
            var offerResult = await service.VerifyPairingOfferAsync(payload);
            Assert.True(offerResult.IsSuccess, offerResult.Error?.UserMessage);

            var challengeResult = await service.CreatePairingChallengeAsync(offerResult.Value!.DeviceId);
            Assert.True(challengeResult.IsSuccess, challengeResult.Error?.UserMessage);
            var challenge = challengeResult.Value!;
            // Produce a well-formed DER ECDSA signature with the wrong key.
            // The ASN.1 signature parses, but it must fail against the SPKI from the offer.
            using var wrongSigner = ECDsa.Create(ECCurve.NamedCurves.nistP256);
            var canonicalPayload = Encoding.UTF8.GetBytes(
                $"{challenge.RequestId}|{challenge.DeviceId}|{challenge.Nonce}|{challenge.IssuedAtUtc}");
            var wrongSignature = wrongSigner.SignData(
                canonicalPayload,
                HashAlgorithmName.SHA256,
                DSASignatureFormat.Rfc3279DerSequence);
            var confirm = new PairingConfirm(
                RequestId: challenge.RequestId,
                DeviceId: challenge.DeviceId,
                ChallengeNonce: challenge.Nonce,
                Signature: Convert.ToBase64String(wrongSignature),
                VerifiedAtUtc: DateTimeOffset.UtcNow.ToString("O"));

            var firstAttempt = await service.VerifyPairingConfirmAsync(confirm, challenge);
            Assert.False(firstAttempt.IsSuccess);
            Assert.Equal("SIGNATURE_VERIFICATION_FAILED", firstAttempt.Error?.Code);

            var replayAttempt = await service.VerifyPairingConfirmAsync(confirm, challenge);
            Assert.False(replayAttempt.IsSuccess);
            Assert.Equal("CHALLENGE_NOT_ISSUED", replayAttempt.Error?.Code);

            var trusted = await service.ListTrustedDevicesAsync();
            Assert.True(trusted.IsSuccess);
            Assert.Empty(trusted.Value!);
        }
        finally
        {
            if (Directory.Exists(directory))
            {
                Directory.Delete(directory, recursive: true);
            }
        }
    }

    [Fact]
    public async Task VerifyConfirm_StoresTrustedIdentityOnlyAfterValidSignatureAndKeepsCapabilitiesEmpty()
    {
        var directory = CreateIsolatedDirectory();
        try
        {
            using var offerFixture = CreateValidAndroidOffer();
            var service = new PairingService(directory);

            var offerResult = await service.VerifyPairingOfferAsync(offerFixture.PayloadJson);
            Assert.True(offerResult.IsSuccess, offerResult.Error?.UserMessage);

            var beforeProof = await service.ListTrustedDevicesAsync();
            Assert.True(beforeProof.IsSuccess);
            Assert.Empty(beforeProof.Value!);

            var challengeResult = await service.CreatePairingChallengeAsync(offerFixture.Envelope.DeviceId);
            Assert.True(challengeResult.IsSuccess, challengeResult.Error?.UserMessage);
            var challenge = challengeResult.Value!;

            var canonicalPayload = Encoding.UTF8.GetBytes(
                $"{challenge.RequestId}|{challenge.DeviceId}|{challenge.Nonce}|{challenge.IssuedAtUtc}");
            var signature = offerFixture.PrivateKey.SignData(
                canonicalPayload,
                HashAlgorithmName.SHA256,
                DSASignatureFormat.Rfc3279DerSequence);
            var confirm = new PairingConfirm(
                RequestId: challenge.RequestId,
                DeviceId: challenge.DeviceId,
                ChallengeNonce: challenge.Nonce,
                Signature: Convert.ToBase64String(signature),
                VerifiedAtUtc: DateTimeOffset.UtcNow.ToString("O"));

            var completed = await service.VerifyPairingConfirmAsync(confirm, challenge);
            Assert.True(completed.IsSuccess, completed.Error?.UserMessage);
            Assert.NotNull(completed.Value);
            Assert.Equal(offerFixture.Envelope.DeviceId, completed.Value!.PeerDeviceId);
            Assert.Empty(completed.Value.Capabilities);

            var restartedService = new PairingService(directory);
            var trustedResult = await restartedService.ListTrustedDevicesAsync();
            Assert.True(trustedResult.IsSuccess, trustedResult.Error?.UserMessage);
            var trusted = Assert.Single(trustedResult.Value!);
            Assert.Equal(offerFixture.Envelope.DeviceId, trusted.DeviceId);
            Assert.Equal(offerFixture.Envelope.FingerprintSha256, trusted.FingerprintSha256);
            Assert.Equal(offerFixture.Envelope.PublicKeySpkiB64, trusted.PublicKeySpkiB64);
            Assert.Empty(trusted.Capabilities);
            Assert.False(trusted.IsRevoked);

            var windowsIdentity = await restartedService.GenerateOrLoadWindowsIdentityAsync();
            Assert.True(windowsIdentity.IsSuccess, windowsIdentity.Error?.UserMessage);
            Assert.StartsWith("windows-", windowsIdentity.Value!.DeviceId);
            Assert.NotNull(windowsIdentity.Value.KeyContainerName);
        }
        finally
        {
            if (Directory.Exists(directory))
            {
                Directory.Delete(directory, recursive: true);
            }
        }
    }


    [Fact]
    public async Task VerifyOffer_RejectsOffersBeyondPendingStateLimit()
    {
        var directory = CreateIsolatedDirectory();
        var fixtures = new List<AndroidOfferFixture>();
        try
        {
            var service = new PairingService(directory);
            for (var index = 0; index < 16; index++)
            {
                var fixture = CreateValidAndroidOffer();
                fixtures.Add(fixture);
                var accepted = await service.VerifyPairingOfferAsync(fixture.PayloadJson);
                Assert.True(accepted.IsSuccess, accepted.Error?.UserMessage);
            }

            using var overflowFixture = CreateValidAndroidOffer();
            var overflow = await service.VerifyPairingOfferAsync(overflowFixture.PayloadJson);

            Assert.False(overflow.IsSuccess);
            Assert.Equal("PENDING_OFFER_LIMIT", overflow.Error?.Code);
            var trusted = await service.ListTrustedDevicesAsync();
            Assert.True(trusted.IsSuccess);
            Assert.Empty(trusted.Value!);
        }
        finally
        {
            foreach (var fixture in fixtures)
            {
                fixture.Dispose();
            }

            if (Directory.Exists(directory))
            {
                Directory.Delete(directory, recursive: true);
            }
        }
    }

    [Fact]
    public async Task CreateChallenge_InvalidatesPreviousChallengeForSamePeer()
    {
        var directory = CreateIsolatedDirectory();
        try
        {
            using var offerFixture = CreateValidAndroidOffer();
            var service = new PairingService(directory);
            var offer = await service.VerifyPairingOfferAsync(offerFixture.PayloadJson);
            Assert.True(offer.IsSuccess, offer.Error?.UserMessage);

            var firstChallenge = await service.CreatePairingChallengeAsync(offerFixture.Envelope.DeviceId);
            Assert.True(firstChallenge.IsSuccess, firstChallenge.Error?.UserMessage);
            var secondChallenge = await service.CreatePairingChallengeAsync(offerFixture.Envelope.DeviceId);
            Assert.True(secondChallenge.IsSuccess, secondChallenge.Error?.UserMessage);
            Assert.NotEqual(firstChallenge.Value!.RequestId, secondChallenge.Value!.RequestId);

            var staleConfirm = new PairingConfirm(
                RequestId: firstChallenge.Value.RequestId,
                DeviceId: firstChallenge.Value.DeviceId,
                ChallengeNonce: firstChallenge.Value.Nonce,
                Signature: Convert.ToBase64String(new byte[] { 1, 2, 3 }),
                VerifiedAtUtc: DateTimeOffset.UtcNow.ToString("O"));
            var staleResult = await service.VerifyPairingConfirmAsync(staleConfirm, firstChallenge.Value);

            Assert.False(staleResult.IsSuccess);
            Assert.Equal("CHALLENGE_NOT_ISSUED", staleResult.Error?.Code);
            var trusted = await service.ListTrustedDevicesAsync();
            Assert.True(trusted.IsSuccess);
            Assert.Empty(trusted.Value!);
        }
        finally
        {
            if (Directory.Exists(directory))
            {
                Directory.Delete(directory, recursive: true);
            }
        }
    }


    [Fact]
    public async Task VerifyConfirm_ConcurrentPairingsPreserveAllTrustedRecords()
    {
        const int concurrentPairingCount = 16;
        var directory = CreateIsolatedDirectory();
        var fixtures = new List<AndroidOfferFixture>();

        try
        {
            var service = new PairingService(directory);
            var pendingPairings = new List<(AndroidOfferFixture Fixture, PairingChallenge Challenge)>();

            // Fill the bounded pending-offer queue with distinct, cryptographically valid peers.
            for (var index = 0; index < concurrentPairingCount; index++)
            {
                var fixture = CreateValidAndroidOffer();
                fixtures.Add(fixture);

                var offerResult = await service.VerifyPairingOfferAsync(fixture.PayloadJson);
                Assert.True(offerResult.IsSuccess, offerResult.Error?.UserMessage);

                var challengeResult = await service.CreatePairingChallengeAsync(fixture.Envelope.DeviceId);
                Assert.True(challengeResult.IsSuccess, challengeResult.Error?.UserMessage);
                pendingPairings.Add((fixture, challengeResult.Value!));
            }

            // Submit valid signatures concurrently to exercise the full read/modify/save boundary.
            var confirmationTasks = pendingPairings.Select(async pairing =>
            {
                var challenge = pairing.Challenge;
                var canonicalPayload = Encoding.UTF8.GetBytes(
                    $"{challenge.RequestId}|{challenge.DeviceId}|{challenge.Nonce}|{challenge.IssuedAtUtc}");
                var signature = pairing.Fixture.PrivateKey.SignData(
                    canonicalPayload,
                    HashAlgorithmName.SHA256,
                    DSASignatureFormat.Rfc3279DerSequence);
                var confirm = new PairingConfirm(
                    RequestId: challenge.RequestId,
                    DeviceId: challenge.DeviceId,
                    ChallengeNonce: challenge.Nonce,
                    Signature: Convert.ToBase64String(signature),
                    VerifiedAtUtc: DateTimeOffset.UtcNow.ToString("O"));

                return await service.VerifyPairingConfirmAsync(confirm, challenge);
            }).ToArray();

            var confirmationResults = await Task.WhenAll(confirmationTasks);
            Assert.All(
                confirmationResults,
                result => Assert.True(result.IsSuccess, result.Error?.UserMessage));

            var trustedResult = await service.ListTrustedDevicesAsync();
            Assert.True(trustedResult.IsSuccess, trustedResult.Error?.UserMessage);

            var trustedDevices = trustedResult.Value!;
            Assert.Equal(concurrentPairingCount, trustedDevices.Count);
            Assert.Equal(
                concurrentPairingCount,
                trustedDevices.Select(device => device.DeviceId).Distinct(StringComparer.Ordinal).Count());
            Assert.All(trustedDevices, device => Assert.Empty(device.Capabilities));

            var expectedDeviceIds = pendingPairings
                .Select(pairing => pairing.Fixture.Envelope.DeviceId)
                .OrderBy(deviceId => deviceId, StringComparer.Ordinal)
                .ToArray();
            var actualDeviceIds = trustedDevices
                .Select(device => device.DeviceId)
                .OrderBy(deviceId => deviceId, StringComparer.Ordinal)
                .ToArray();
            Assert.Equal(expectedDeviceIds, actualDeviceIds);
        }
        finally
        {
            foreach (var fixture in fixtures)
            {
                fixture.Dispose();
            }

            if (Directory.Exists(directory))
            {
                Directory.Delete(directory, recursive: true);
            }
        }
    }


    [Fact]
    public async Task TrustStore_ConcurrentConfirmationAndRevocationPreserveBothMutations()
    {
        var directory = CreateIsolatedDirectory();
        using var firstFixture = CreateValidAndroidOffer();
        using var secondFixture = CreateValidAndroidOffer();

        try
        {
            var service = new PairingService(directory);
            var windowsIdentity = await service.GenerateOrLoadWindowsIdentityAsync();
            Assert.True(windowsIdentity.IsSuccess, windowsIdentity.Error?.UserMessage);

            var firstOffer = await service.VerifyPairingOfferAsync(firstFixture.PayloadJson);
            Assert.True(firstOffer.IsSuccess, firstOffer.Error?.UserMessage);
            var firstChallenge = await service.CreatePairingChallengeAsync(firstFixture.Envelope.DeviceId);
            Assert.True(firstChallenge.IsSuccess, firstChallenge.Error?.UserMessage);

            var firstConfirm = CreateSignedConfirm(firstFixture, firstChallenge.Value!);
            var firstCompleted = await service.VerifyPairingConfirmAsync(firstConfirm, firstChallenge.Value!);
            Assert.True(firstCompleted.IsSuccess, firstCompleted.Error?.UserMessage);

            var secondOffer = await service.VerifyPairingOfferAsync(secondFixture.PayloadJson);
            Assert.True(secondOffer.IsSuccess, secondOffer.Error?.UserMessage);
            var secondChallenge = await service.CreatePairingChallengeAsync(secondFixture.Envelope.DeviceId);
            Assert.True(secondChallenge.IsSuccess, secondChallenge.Error?.UserMessage);
            var secondConfirm = CreateSignedConfirm(secondFixture, secondChallenge.Value!);

            var confirmationTask = service.VerifyPairingConfirmAsync(secondConfirm, secondChallenge.Value!);
            var revocationTask = service.RevokeTrustAsync(
                windowsIdentity.Value!.DeviceId,
                firstFixture.Envelope.DeviceId);

            await Task.WhenAll(confirmationTask, revocationTask);

            Assert.True(confirmationTask.Result.IsSuccess, confirmationTask.Result.Error?.UserMessage);
            Assert.True(revocationTask.Result.IsSuccess, revocationTask.Result.Error?.UserMessage);

            // The public list intentionally returns only active peers. Inspect the persisted
            // trust store to verify that the revoked record was retained rather than deleted.
            var persistedDevices = await ReadPersistedTrustStoreAsync(service);
            Assert.Equal(2, persistedDevices.Count);

            var revokedPeer = Assert.Single(persistedDevices.Where(
                device => device.DeviceId == firstFixture.Envelope.DeviceId));
            Assert.True(revokedPeer.IsRevoked);
            Assert.False(string.IsNullOrWhiteSpace(revokedPeer.RevokedAtUtc));

            var newlyPairedPeer = Assert.Single(persistedDevices.Where(
                device => device.DeviceId == secondFixture.Envelope.DeviceId));
            Assert.False(newlyPairedPeer.IsRevoked);
            Assert.Null(newlyPairedPeer.RevokedAtUtc);
            Assert.Empty(newlyPairedPeer.Capabilities);
            Assert.Empty(revokedPeer.Capabilities);

            var activeResult = await service.ListTrustedDevicesAsync();
            Assert.True(activeResult.IsSuccess, activeResult.Error?.UserMessage);
            var activePeer = Assert.Single(activeResult.Value!);
            Assert.Equal(secondFixture.Envelope.DeviceId, activePeer.DeviceId);
        }
        finally
        {
            if (Directory.Exists(directory))
            {
                Directory.Delete(directory, recursive: true);
            }
        }
    }

    [Fact]
    public async Task RevokeTrust_CancelledWhileWaitingDoesNotMutateOrPoisonLaterCalls()
    {
        var directory = CreateIsolatedDirectory();
        using var offerFixture = CreateValidAndroidOffer();

        try
        {
            var service = new PairingService(directory);
            var windowsIdentity = await service.GenerateOrLoadWindowsIdentityAsync();
            Assert.True(windowsIdentity.IsSuccess, windowsIdentity.Error?.UserMessage);

            var offer = await service.VerifyPairingOfferAsync(offerFixture.PayloadJson);
            Assert.True(offer.IsSuccess, offer.Error?.UserMessage);
            var challenge = await service.CreatePairingChallengeAsync(offerFixture.Envelope.DeviceId);
            Assert.True(challenge.IsSuccess, challenge.Error?.UserMessage);

            var confirm = CreateSignedConfirm(offerFixture, challenge.Value!);
            var completed = await service.VerifyPairingConfirmAsync(confirm, challenge.Value!);
            Assert.True(completed.IsSuccess, completed.Error?.UserMessage);

            var lockField = typeof(PairingService).GetField(
                "_trustStoreMutationLock",
                System.Reflection.BindingFlags.Instance | System.Reflection.BindingFlags.NonPublic);
            var mutationLock = Assert.IsType<SemaphoreSlim>(lockField?.GetValue(service));

            await mutationLock.WaitAsync();
            using var cancellation = new CancellationTokenSource();
            try
            {
                var waitingRevoke = service.RevokeTrustAsync(
                    windowsIdentity.Value!.DeviceId,
                    offerFixture.Envelope.DeviceId,
                    cancellation.Token);

                Assert.False(waitingRevoke.IsCompleted);
                cancellation.Cancel();
                await Assert.ThrowsAnyAsync<OperationCanceledException>(
                    async () => await waitingRevoke);
            }
            finally
            {
                mutationLock.Release();
            }

            var unchangedResult = await service.ListTrustedDevicesAsync();
            Assert.True(unchangedResult.IsSuccess, unchangedResult.Error?.UserMessage);
            var unchangedPeer = Assert.Single(unchangedResult.Value!);
            Assert.Equal(offerFixture.Envelope.DeviceId, unchangedPeer.DeviceId);
            Assert.False(unchangedPeer.IsRevoked);
            Assert.Null(unchangedPeer.RevokedAtUtc);

            var unchangedPersisted = await ReadPersistedTrustStoreAsync(service);
            var unchangedRecord = Assert.Single(unchangedPersisted);
            Assert.False(unchangedRecord.IsRevoked);
            Assert.Null(unchangedRecord.RevokedAtUtc);

            var retryRevoke = await service.RevokeTrustAsync(
                windowsIdentity.Value.DeviceId,
                offerFixture.Envelope.DeviceId);
            Assert.True(retryRevoke.IsSuccess, retryRevoke.Error?.UserMessage);

            var finalActiveResult = await service.ListTrustedDevicesAsync();
            Assert.True(finalActiveResult.IsSuccess, finalActiveResult.Error?.UserMessage);
            Assert.Empty(finalActiveResult.Value!);

            var finalPersisted = await ReadPersistedTrustStoreAsync(service);
            var finalRecord = Assert.Single(finalPersisted);
            Assert.True(finalRecord.IsRevoked);
            Assert.False(string.IsNullOrWhiteSpace(finalRecord.RevokedAtUtc));
        }
        finally
        {
            if (Directory.Exists(directory))
            {
                Directory.Delete(directory, recursive: true);
            }
        }
    }


}
