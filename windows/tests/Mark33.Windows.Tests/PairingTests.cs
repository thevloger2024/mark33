namespace Mark33.Windows.Tests;

using System;
using System.Collections.Generic;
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
    public void ValidatePairingOfferEnvelope_ExpiredOffer_ReturnsFailWithRetryable()
    {
        var past = DateTime.UtcNow.AddMinutes(-10).ToString("O");
        var envelope = CreateValidEnvelope(expiresAt: past);
        var result = PairingPolicy.ValidatePairingOfferEnvelope(envelope);

        Assert.False(result.IsValid);
        Assert.Equal("OFFER_EXPIRED", result.ErrorCode);
        Assert.True(result.Retryable);
    }

    [Fact]
    public void ValidatePairingOfferEnvelope_FutureExpiry_ReturnsSuccess()
    {
        var future = DateTime.UtcNow.AddHours(1).ToString("O");
        var envelope = CreateValidEnvelope(expiresAt: future);
        var result = PairingPolicy.ValidatePairingOfferEnvelope(envelope);

        Assert.True(result.IsValid);
    }

    [Fact]
    public void ValidatePairingChallenge_ValidChallenge_ReturnsSuccess()
    {
        var challenge = CreateValidChallenge();
        var result = PairingPolicy.ValidatePairingChallenge(challenge);

        Assert.True(result.IsValid);
    }

    [Fact]
    public void ValidatePairingChallenge_NullChallenge_ReturnsFail()
    {
        var result = PairingPolicy.ValidatePairingChallenge(null!);

        Assert.False(result.IsValid);
        Assert.Equal("CHALLENGE_NULL", result.ErrorCode);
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
        string fingerprint = "AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA",
        string verificationCode = "123456",
        string nonce = "AbCdEfGhIjKlMnOpQrStUvWxYz123456",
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
        string nonce = "AbCdEfGhIjKlMnOpQrStUvWxYz123456",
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
            FingerprintSha256 = "AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA",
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
        string fingerprint = "AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA")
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
            FingerprintSha256 = "AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA",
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
            FingerprintSha256 = "AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA",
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
                FingerprintSha256 = "AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA",
                IssuedAtUtc = "2026-12-16T10:00:00Z",
                ExpiresAtUtc = "2026-12-16T10:02:00Z",
                TtlSeconds = 120,
                QrPayloadJson = "{}"
            }
        };

        var json = JsonSerializer.Serialize<PairingMessage>(offerMessage, JsonOptions);
        Assert.Contains("\"messageType\":\"PairingOffer\"", json);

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
            FingerprintSha256 = "AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA",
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
            FingerprintSha256 = "AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA",
            ShortFingerprint = "AABB-CCDD-EEFF-0011",
            CreatedAtUtc = "2026-12-15T10:00:00Z"
        };

        var json = JsonSerializer.Serialize(identity, JsonOptions);
        var deserialized = JsonSerializer.Deserialize<DeviceIdentitySummary>(json, JsonOptions);

        Assert.NotNull(deserialized);
        Assert.Equal(identity.DeviceId, deserialized!.DeviceId);
        Assert.Equal(identity.FingerprintSha256, deserialized.FingerprintSha256);
    }
}