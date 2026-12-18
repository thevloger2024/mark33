namespace Mark33.Windows.App.Services.Pairing;

using System.Collections.Generic;
using System.Text.Json.Serialization;

public static class PairingConstants
{
    public const int ProtocolVersion = 1;
    public const string ProjectIdentity = "MARK 33";
    public const string AppDisplayName = "Coconut";
    public const string CompanionName = "MARK 33 Companion";
    public const int DefaultOfferTtlSeconds = 120;
    public const int ChallengeTtlSeconds = 30;
    public const string KeyAlias = "mark33_coconut_device_identity_v1";
    public const string KeyAlgorithm = "EC";
    public const string KeySpec = "secp256r1";
    public const string SignatureAlgorithm = "SHA256withECDSA";
}

public record PairingOfferEnvelope(
    [property: JsonPropertyName("protocolVersion")] int ProtocolVersion = PairingConstants.ProtocolVersion,
    [property: JsonPropertyName("project")] string Project = PairingConstants.ProjectIdentity,
    [property: JsonPropertyName("app")] string App = PairingConstants.AppDisplayName,
    [property: JsonPropertyName("deviceId")] string DeviceId = "",
    [property: JsonPropertyName("deviceModel")] string DeviceModel = "",
    [property: JsonPropertyName("fingerprintSha256")] string FingerprintSha256 = "",
    [property: JsonPropertyName("verificationCode")] string VerificationCode = "",
    [property: JsonPropertyName("nonce")] string Nonce = "",
    [property: JsonPropertyName("issuedAtUtc")] string IssuedAtUtc = "",
    [property: JsonPropertyName("expiresAtUtc")] string ExpiresAtUtc = "",
    [property: JsonPropertyName("publicKeySpkiB64")] string? PublicKeySpkiB64 = null
);

public record PairingOffer(
    [property: JsonPropertyName("protocolVersion")] int ProtocolVersion = PairingConstants.ProtocolVersion,
    [property: JsonPropertyName("deviceId")] string DeviceId = "",
    [property: JsonPropertyName("verificationCode")] string VerificationCode = "",
    [property: JsonPropertyName("nonce")] string Nonce = "",
    [property: JsonPropertyName("fingerprintSha256")] string FingerprintSha256 = "",
    [property: JsonPropertyName("issuedAtUtc")] string IssuedAtUtc = "",
    [property: JsonPropertyName("expiresAtUtc")] string ExpiresAtUtc = "",
    [property: JsonPropertyName("ttlSeconds")] int TtlSeconds = PairingConstants.DefaultOfferTtlSeconds,
    [property: JsonPropertyName("qrPayloadJson")] string QrPayloadJson = ""
);

public record PairingChallenge(
    [property: JsonPropertyName("requestId")] string RequestId = "",
    [property: JsonPropertyName("deviceId")] string DeviceId = "",
    [property: JsonPropertyName("nonce")] string Nonce = "",
    [property: JsonPropertyName("issuedAtUtc")] string IssuedAtUtc = ""
);

public record PairingConfirm(
    [property: JsonPropertyName("requestId")] string RequestId = "",
    [property: JsonPropertyName("deviceId")] string DeviceId = "",
    [property: JsonPropertyName("challengeNonce")] string ChallengeNonce = "",
    [property: JsonPropertyName("signature")] string Signature = "",
    [property: JsonPropertyName("verifiedAtUtc")] string VerifiedAtUtc = ""
);

public record PairingComplete(
    [property: JsonPropertyName("protocolVersion")] int ProtocolVersion = PairingConstants.ProtocolVersion,
    [property: JsonPropertyName("sessionId")] string SessionId = "",
    [property: JsonPropertyName("deviceId")] string DeviceId = "",
    [property: JsonPropertyName("peerDeviceId")] string PeerDeviceId = "",
    [property: JsonPropertyName("establishedAtUtc")] string EstablishedAtUtc = "",
    [property: JsonPropertyName("capabilities")] List<string> Capabilities = null!
);

public record RevokeTrust(
    [property: JsonPropertyName("deviceId")] string DeviceId = "",
    [property: JsonPropertyName("revokedDeviceId")] string RevokedDeviceId = "",
    [property: JsonPropertyName("revokedAtUtc")] string RevokedAtUtc = "",
    [property: JsonPropertyName("signature")] string Signature = ""
);

[JsonPolymorphic(TypeDiscriminatorPropertyName = "messageType")]
[JsonDerivedType(typeof(PairingOfferMessage), "PairingOffer")]
[JsonDerivedType(typeof(PairingChallengeMessage), "PairingChallenge")]
[JsonDerivedType(typeof(PairingConfirmMessage), "PairingConfirm")]
[JsonDerivedType(typeof(PairingCompleteMessage), "PairingComplete")]
[JsonDerivedType(typeof(RevokeTrustMessage), "RevokeTrust")]
[JsonDerivedType(typeof(PairingErrorMessage), "PairingError")]
public abstract record PairingMessage
{
    [JsonIgnore]
    public abstract string MessageType { get; }
}

public record PairingOfferMessage(
    [property: JsonPropertyName("payload")] PairingOffer Payload = null!
) : PairingMessage
{
    [JsonIgnore]
    public override string MessageType => "PairingOffer";
}

public record PairingChallengeMessage(
    [property: JsonPropertyName("payload")] PairingChallenge Payload = null!
) : PairingMessage
{
    [JsonIgnore]
    public override string MessageType => "PairingChallenge";
}

public record PairingConfirmMessage(
    [property: JsonPropertyName("payload")] PairingConfirm Payload = null!
) : PairingMessage
{
    [JsonIgnore]
    public override string MessageType => "PairingConfirm";
}

public record PairingCompleteMessage(
    [property: JsonPropertyName("payload")] PairingComplete Payload = null!
) : PairingMessage
{
    [JsonIgnore]
    public override string MessageType => "PairingComplete";
}

public record RevokeTrustMessage(
    [property: JsonPropertyName("payload")] RevokeTrust Payload = null!
) : PairingMessage
{
    [JsonIgnore]
    public override string MessageType => "RevokeTrust";
}

public record PairingErrorMessage(
    [property: JsonPropertyName("code")] string Code = "",
    [property: JsonPropertyName("userMessage")] string UserMessage = "",
    [property: JsonPropertyName("diagnosticDetail")] string? DiagnosticDetail = null,
    [property: JsonPropertyName("retryable")] bool Retryable = false,
    [property: JsonPropertyName("requiredAction")] string? RequiredAction = null,
    [property: JsonPropertyName("component")] string Component = "",
    [property: JsonPropertyName("timestampUtc")] string TimestampUtc = "",
    [property: JsonPropertyName("correlationId")] string CorrelationId = ""
) : PairingMessage
{
    [JsonIgnore]
    public override string MessageType => "PairingError";
}

public record TrustedDeviceRecord(
    [property: JsonPropertyName("deviceId")] string DeviceId = "",
    [property: JsonPropertyName("deviceModel")] string DeviceModel = "",
    [property: JsonPropertyName("fingerprintSha256")] string FingerprintSha256 = "",
    [property: JsonPropertyName("platform")] string Platform = "",
    [property: JsonPropertyName("pairedAtUtc")] string PairedAtUtc = "",
    [property: JsonPropertyName("lastSeenAtUtc")] string LastSeenAtUtc = "",
    [property: JsonPropertyName("isRevoked")] bool IsRevoked = false,
    [property: JsonPropertyName("revokedAtUtc")] string? RevokedAtUtc = null,
    [property: JsonPropertyName("capabilities")] List<string> Capabilities = null!,
    [property: JsonPropertyName("publicKeySpkiB64")] string? PublicKeySpkiB64 = null
);

public record DeviceIdentitySummary(
    [property: JsonPropertyName("alias")] string Alias = "",
    [property: JsonPropertyName("deviceId")] string DeviceId = "",
    [property: JsonPropertyName("algorithm")] string Algorithm = "",
    [property: JsonPropertyName("fingerprintSha256")] string FingerprintSha256 = "",
    [property: JsonPropertyName("shortFingerprint")] string ShortFingerprint = "",
    [property: JsonPropertyName("createdAtUtc")] string CreatedAtUtc = "",
    [property: JsonPropertyName("publicKeySpkiB64")] string? PublicKeySpkiB64 = null,
    [property: JsonPropertyName("keyContainerName")] string? KeyContainerName = null
);

public enum PairingStateKind
{
    Idle,
    IdentityGenerated,
    OfferActive,
    ChallengeReceived,
    ConfirmSent,
    Completed,
    Error
}

public abstract record PairingState(PairingStateKind Kind);
public record PairingStateIdle() : PairingState(PairingStateKind.Idle);
public record PairingStateIdentityGenerated(DeviceIdentitySummary DeviceIdentity) : PairingState(PairingStateKind.IdentityGenerated);
public record PairingStateOfferActive(PairingOffer Offer, int SecondsRemaining) : PairingState(PairingStateKind.OfferActive);
public record PairingStateChallengeReceived(PairingChallenge Challenge) : PairingState(PairingStateKind.ChallengeReceived);
public record PairingStateConfirmSent(PairingConfirm Confirm) : PairingState(PairingStateKind.ConfirmSent);
public record PairingStateCompleted(string SessionId, TrustedDeviceRecord PeerRecord) : PairingState(PairingStateKind.Completed);
public record PairingStateError(PairingErrorMessage Error) : PairingState(PairingStateKind.Error);
