using System.Diagnostics;
using System.IO;
using System.Runtime.InteropServices;
using System.Text;
using System.Text.Json;
using Mark33.Windows.App.Services;
using Mark33.Windows.App.Services.Pairing;

namespace Mark33.Windows.Tests;

internal static class Program
{
    private static async Task<int> Main(string[] args)
    {
        if (args.Length > 0 && args[0] == "--fake-core")
        {
            return await FakeCore.RunAsync(args.Skip(1).ToArray());
        }

        if (args.Length == 1 && args[0] == "--appearance-tests")
        {
            var appearanceFailures = new List<string>();
            await RunAppearanceTestsAsync(appearanceFailures);
            Console.WriteLine($"MARK 33 appearance tests: {7 - appearanceFailures.Count}/7 passed.");
            return appearanceFailures.Count == 0 ? 0 : 1;
        }

        if (args.Length == 1 && args[0] == "--desktop-tests")
        {
            var desktopFailures = new List<string>();
            await RunDesktopExperienceTestsAsync(desktopFailures);
            Console.WriteLine($"MARK 33 desktop tests: {16 - desktopFailures.Count}/16 passed.");
            return desktopFailures.Count == 0 ? 0 : 1;
        }

        var failures = new List<string>();
        var pairingPolicyTests = new PairingPolicyTests();
        var pairingSerializationTests = new PairingModelsSerializationTests();
        var pairingSecurityTests = new PairingSecurityTests();
        var pairingServiceSecurityTests = new PairingServiceSecurityTests();
        var windowsTelemetryTests = new WindowsTelemetryTests();
        var diagnosticEventTests = new DiagnosticEventPolicyTests();
        var appearanceTests = new AppearancePreferencesTests();
        await Run("multiple JSONL frames and buffered bytes", MultipleFramesAsync, failures);
        await Run("CRLF and unterminated EOF frame", CrLfAndEofAsync, failures);
        await Run("split UTF-8 sequence", SplitUtf8Async, failures);
        await Run("invalid UTF-8 rejected", InvalidUtf8Async, failures);
        await Run("oversized frame rejected before decode", OversizedFrameAsync, failures);
        await Run("maximum frame accepted", MaximumFrameAsync, failures);
        await Run("ADB parser classifies USB authorization states", AdbParserStatesAsync, failures);
        await Run("ADB parser filters malformed and duplicate rows", AdbParserFiltersAsync, failures);
        await Run("phone file names and remote path policy", PhoneFileTransferPolicyTests.ValidatesPhoneFileNames, failures);
        await Run("phone transfer staging paths are unique and scoped", PhoneFileTransferPolicyTests.CreatesPrivateTemporaryPhonePaths, failures);
        await Run("ADB policy allows fixed discovery and read-only commands", PhoneAdbCommandPolicyTests.AllowsFixedDiscoveryAndReadOnlyCommands, failures);
        await Run("ADB policy allows fixed Downloads listing and metadata", PhoneAdbCommandPolicyTests.AllowsFixedDownloadsListingAndMetadata, failures);
        await Run("ADB policy allows checksums and safe staging operations", PhoneAdbCommandPolicyTests.AllowsChecksumsAndSafeStagingOperations, failures);
        await Run("ADB policy allows only validated push and pull vectors", PhoneAdbCommandPolicyTests.AllowsOnlyValidatedPushAndPullVectors, failures);
        await Run("ADB policy rejects arbitrary shell and system commands", PhoneAdbCommandPolicyTests.RejectsArbitraryShellAndSystemCommands, failures);
        await Run("ADB policy rejects unsafe paths and extra arguments", PhoneAdbCommandPolicyTests.RejectsUnsafePathsAndAdditionalArguments, failures);
        await Run("scrcpy process uses only fixed safe arguments", PhoneScrcpyProcessPolicyTests.BuildsOnlyTheApprovedScrcpyArguments, failures);
        await Run("scrcpy process rejects unsafe device serials", PhoneScrcpyProcessPolicyTests.RejectsUnsafeDeviceSerials, failures);
        await Run("scrcpy process rejects a missing executable path", PhoneScrcpyProcessPolicyTests.RejectsMissingExecutablePath, failures);
        await Run("scrcpy process rejects a missing working directory", PhoneScrcpyProcessPolicyTests.RejectsMissingWorkingDirectory, failures);
        await Run("scrcpy process keeps audio off and the window title fixed", PhoneScrcpyProcessPolicyTests.KeepsAudioDisabledAndWindowTitleFixed, failures);
        await Run("scrcpy exit notifies for the current process", PhoneScrcpySessionExitTests.NotifiesForTheCurrentScrcpyProcess, failures);
        await Run("scrcpy exit is ignored without a tracked session", PhoneScrcpySessionExitTests.IgnoresExitWhenNoSessionIsTracked, failures);
        await Run("scrcpy exit ignores a stale previous process", PhoneScrcpySessionExitTests.IgnoresAStalePreviousProcess, failures);
        await Run("scrcpy exit accepts only the replacement session", PhoneScrcpySessionExitTests.AcceptsOnlyTheReplacementSession, failures);
        await Run("scrcpy exit policy rejects a missing process", PhoneScrcpySessionExitTests.RejectsMissingExitedProcess, failures);
        await Run("ADB device parser keeps USB and network states distinct", PhoneAdbDeviceListParserTests.ParsesAuthorizedUsbAndNetworkDevices, failures);
        await Run("ADB device parser represents non-authorized states", PhoneAdbDeviceListParserTests.ParsesUnauthorizedOfflineAndNoPermissionStates, failures);
        await Run("ADB device parser drops conflicting duplicate serials", PhoneAdbDeviceListParserTests.DropsConflictingDuplicateSerials, failures);
        await Run("ADB device parser drops identical duplicates and malformed rows", PhoneAdbDeviceListParserTests.DropsIdenticalDuplicateSerialsAndMalformedRows, failures);
        await Run("ADB device parser rejects overlong and control-character rows", PhoneAdbDeviceListParserTests.IgnoresOversizedRowsAndControlCharacters, failures);
        await Run("ADB device parser rejects oversized list output", PhoneAdbDeviceListParserTests.RejectsOversizedDeviceListOutput, failures);
        await Run("phone transfer parses exact remote SHA-256 output", PhoneFileTransferIntegrityPolicyTests.ParsesExactToyboxSha256Output, failures);

        // Pairing tests (WN-029) — explicit executable harness registrations.
        await Run("pairing policy accepts valid offer envelope", pairingPolicyTests.ValidatePairingOfferEnvelope_ValidOffer_ReturnsSuccess, failures);
        await Run("pairing policy rejects null offer envelope", pairingPolicyTests.ValidatePairingOfferEnvelope_NullEnvelope_ReturnsFail, failures);
        await Run("pairing policy rejects unsupported protocol version", pairingPolicyTests.ValidatePairingOfferEnvelope_UnsupportedVersion_ReturnsFail, failures);
        await Run("pairing policy rejects invalid project identity", pairingPolicyTests.ValidatePairingOfferEnvelope_InvalidProject_ReturnsFail, failures);
        await Run("pairing policy rejects invalid offer device ID", pairingPolicyTests.ValidatePairingOfferEnvelope_InvalidDeviceId_ReturnsFail, failures);
        await Run("pairing policy rejects invalid fingerprint format", pairingPolicyTests.ValidatePairingOfferEnvelope_InvalidFingerprint_ReturnsFail, failures);
        await Run("pairing policy rejects invalid verification code", pairingPolicyTests.ValidatePairingOfferEnvelope_InvalidVerificationCode_ReturnsFail, failures);
        await Run("pairing policy rejects invalid offer nonce", pairingPolicyTests.ValidatePairingOfferEnvelope_InvalidNonce_ReturnsFail, failures);
        await Run("pairing policy rejects expired offer", pairingPolicyTests.ValidatePairingOfferEnvelope_ExpiredOffer_ReturnsFailWithRetryable, failures);
        await Run("pairing policy accepts future expiry within valid offer", pairingPolicyTests.ValidatePairingOfferEnvelope_FutureExpiry_ReturnsSuccess, failures);
        await Run("pairing policy rejects excessive QR offer lifetime", pairingPolicyTests.ValidatePairingOfferEnvelope_ExcessiveTtl_ReturnsFail, failures);
        await Run("pairing policy accepts valid challenge", pairingPolicyTests.ValidatePairingChallenge_ValidChallenge_ReturnsSuccess, failures);
        await Run("pairing policy rejects null challenge", pairingPolicyTests.ValidatePairingChallenge_NullChallenge_ReturnsFail, failures);
        await Run("pairing policy rejects invalid challenge request ID", pairingPolicyTests.ValidatePairingChallenge_InvalidRequestId_ReturnsFail, failures);
        await Run("pairing policy accepts valid confirm", pairingPolicyTests.ValidatePairingConfirm_ValidConfirm_ReturnsSuccess, failures);
        await Run("pairing policy rejects null confirm", pairingPolicyTests.ValidatePairingConfirm_NullConfirm_ReturnsFail, failures);
        await Run("pairing policy rejects null confirm challenge", pairingPolicyTests.ValidatePairingConfirm_NullChallenge_ReturnsFail, failures);
        await Run("pairing policy rejects confirm request ID mismatch", pairingPolicyTests.ValidatePairingConfirm_RequestIdMismatch_ReturnsFail, failures);
        await Run("pairing policy rejects confirm device ID mismatch", pairingPolicyTests.ValidatePairingConfirm_DeviceIdMismatch_ReturnsFail, failures);
        await Run("pairing policy rejects confirm nonce mismatch", pairingPolicyTests.ValidatePairingConfirm_NonceMismatch_ReturnsFail, failures);
        await Run("pairing policy rejects missing signature", pairingPolicyTests.ValidatePairingConfirm_MissingSignature_ReturnsFail, failures);
        await Run("pairing policy rejects invalid signature Base64", pairingPolicyTests.ValidatePairingConfirm_InvalidSignatureBase64_ReturnsFail, failures);
        await Run("pairing policy rejects stale confirmation timestamp", pairingPolicyTests.ValidatePairingConfirm_StaleConfirm_ReturnsFailWithRetryable, failures);
        await Run("pairing policy accepts valid trusted-device record", pairingPolicyTests.ValidateTrustedDeviceRecord_ValidRecord_ReturnsSuccess, failures);
        await Run("pairing policy rejects revoked trust without revoked timestamp", pairingPolicyTests.ValidateTrustedDeviceRecord_RevokedWithoutRevokedAt_ReturnsFail, failures);
        await Run("pairing policy accepts valid Windows identity summary", pairingPolicyTests.ValidateDeviceIdentitySummary_ValidIdentity_ReturnsSuccess, failures);

        // Pairing model JSON compatibility (all 12 serialization methods).
        await Run("pairing offer envelope JSON round-trip", pairingSerializationTests.PairingOfferEnvelope_RoundTrip_SerializesCorrectly, failures);
        await Run("pairing offer JSON round-trip", pairingSerializationTests.PairingOffer_RoundTrip_SerializesCorrectly, failures);
        await Run("pairing challenge JSON round-trip", pairingSerializationTests.PairingChallenge_RoundTrip_SerializesCorrectly, failures);
        await Run("pairing confirm JSON round-trip", pairingSerializationTests.PairingConfirm_RoundTrip_SerializesCorrectly, failures);
        await Run("pairing complete JSON round-trip", pairingSerializationTests.PairingComplete_RoundTrip_SerializesCorrectly, failures);
        await Run("revoke-trust JSON round-trip", pairingSerializationTests.RevokeTrust_RoundTrip_SerializesCorrectly, failures);
        await Run("pairing polymorphic message JSON round-trip", pairingSerializationTests.PairingMessage_PolymorphicSerialization_Works, failures);
        await Run("trusted-device record JSON round-trip", pairingSerializationTests.TrustedDeviceRecord_RoundTrip_SerializesCorrectly, failures);
        await Run("device-identity summary JSON round-trip", pairingSerializationTests.DeviceIdentitySummary_RoundTrip_SerializesCorrectly, failures);
        await Run("trusted-device SPKI JSON round-trip", pairingSerializationTests.TrustedDeviceRecord_WithPublicKeySpkiB64_RoundTrip_SerializesCorrectly, failures);
        await Run("device identity SPKI JSON round-trip", pairingSerializationTests.DeviceIdentitySummary_WithPublicKeySpkiB64_RoundTrip_SerializesCorrectly, failures);
        await Run("pairing offer SPKI JSON round-trip", pairingSerializationTests.PairingOfferEnvelope_WithPublicKeySpkiB64_RoundTrip_SerializesCorrectly, failures);

        // Pairing cryptographic security tests (WN-029 remediation).
        await Run("ECDSA valid sign/verify round-trip", pairingSecurityTests.ECDSA_SignAndVerify_ValidSignature_ReturnsTrue, failures);
        await Run("ECDSA rejects tampered payload", pairingSecurityTests.ECDSA_Verify_TamperedPayload_ReturnsFalse, failures);
        await Run("ECDSA rejects tampered signature", pairingSecurityTests.ECDSA_Verify_TamperedSignature_ReturnsFalse, failures);
        await Run("ECDSA rejects wrong public key", pairingSecurityTests.ECDSA_Verify_WrongPublicKey_ReturnsFalse, failures);
        await Run("ECDSA rejects replay against different challenge", pairingSecurityTests.ECDSA_Verify_ReplayAttack_SameSignatureDifferentChallenge_ReturnsFalse, failures);
        await Run("ECDSA detects expired challenge", pairingSecurityTests.ECDSA_Verify_ExpiredChallenge_DetectedByTimestamp, failures);
        await Run("ECDSA rejects unsupported protocol version", pairingSecurityTests.ECDSA_Verify_InvalidProtocolVersion_Rejected, failures);
        await Run("ECDSA rejects wrong identity fingerprint", pairingSecurityTests.ECDSA_Verify_WrongIdentityFingerprint_Rejected, failures);
        await Run("trust store rejects empty fingerprint", pairingSecurityTests.TrustStore_EmptyFingerprint_Rejected, failures);
        await Run("trust store rejects revocation without timestamp", pairingSecurityTests.TrustStore_RevokedWithoutRevokedAt_Rejected, failures);
        await Run("canonical challenge payload is deterministic", pairingSecurityTests.CanonicalPayload_Deterministic_SameInputsProduceSameOutput, failures);
        await Run("canonical challenge payload changes with inputs", pairingSecurityTests.CanonicalPayload_DifferentInputs_ProduceDifferentOutput, failures);
        await Run("Android public-key SPKI format is compatible", pairingSecurityTests.AndroidKeyCompatibility_SPKIFormat_Matches, failures);
        await Run("Android DER ECDSA signature round-trip", pairingSecurityTests.PairingSecurity_AndroidEcdsaDerSignature_RoundTrips, failures);
        await Run("non-P256 SPKI is rejected despite matching digest", pairingSecurityTests.PairingSecurity_RejectsNonP256SpkiEvenWithMatchingFingerprint, failures);

        // Service-level trust lifecycle and anti-replay regressions.
        await Run("scanned QR offer remains pending and is not trusted", pairingServiceSecurityTests.VerifyOffer_DoesNotPersistDeviceBeforeSignedProof, failures);
        await Run("service rejects a challenge it did not issue", pairingServiceSecurityTests.VerifyConfirm_RejectsChallengeNotIssuedByThisService, failures);
        await Run("service consumes challenge after invalid signature to stop replay", pairingServiceSecurityTests.VerifyConfirm_ConsumesChallengeEvenWhenSignatureIsInvalid, failures);
        await Run("valid signed pairing persists trusted identity with zero capabilities and reloads CNG key", pairingServiceSecurityTests.VerifyConfirm_StoresTrustedIdentityOnlyAfterValidSignatureAndKeepsCapabilitiesEmpty, failures);
        await Run("pairing rejects offers beyond the bounded pending-state limit", pairingServiceSecurityTests.VerifyOffer_RejectsOffersBeyondPendingStateLimit, failures);
        await Run("pairing invalidates older challenge for same peer", pairingServiceSecurityTests.CreateChallenge_InvalidatesPreviousChallengeForSamePeer, failures);
        await Run("concurrent signed pairings preserve every trusted-device record", pairingServiceSecurityTests.VerifyConfirm_ConcurrentPairingsPreserveAllTrustedRecords, failures);
        await Run("concurrent confirmation and revocation preserve both trust mutations", pairingServiceSecurityTests.TrustStore_ConcurrentConfirmationAndRevocationPreserveBothMutations, failures);
        await Run("cancelled trust revocation while waiting leaves store unchanged and usable", pairingServiceSecurityTests.RevokeTrust_CancelledWhileWaitingDoesNotMutateOrPoisonLaterCalls, failures);
        await Run("Windows telemetry calculates network transfer rates", windowsTelemetryTests.NetworkRate_CalculatesReceiveAndSendBytesPerSecond, failures);
        await Run("Windows telemetry rejects missing and decreasing network counters", windowsTelemetryTests.NetworkRate_RejectsMissingNegativeAndDecreasingCounters, failures);
        await Run("Windows telemetry validates battery percent availability", windowsTelemetryTests.BatteryPercent_MapsValidFractionAndRejectsUnavailableSentinels, failures);
        await Run("Windows telemetry validates storage capacity", windowsTelemetryTests.StorageSnapshot_RequiresNonNegativeCapacityAndFreeBytesWithinTotal, failures);
        await Run("Windows telemetry reports only coarse network type", windowsTelemetryTests.NetworkType_UsesCoarseLabelsAndNoAdapterIdentity, failures);
        await RunAppearanceTestsAsync(failures);
        await RunDesktopExperienceTestsAsync(failures);
        await Run("diagnostic policy creates structured event with correlation ID", diagnosticEventTests.Create_ProducesStableStructuredEventWithCorrelationId, failures);
        await Run("diagnostic policy redacts unsafe path-like values", diagnosticEventTests.Create_RedactsPathLikeAndUnsafeComponentValues, failures);
        await Run("diagnostic policy rejects unknown severity and bounds fields", diagnosticEventTests.Create_RejectsUnknownSeverityAndBoundsTokens, failures);
        await Run("diagnostic JSON contains only approved fields", diagnosticEventTests.ToJson_ContainsOnlyApprovedStructuredFields, failures);
        await Run("phone transfer parses SHA-256 binary marker", PhoneFileTransferIntegrityPolicyTests.ParsesBinaryModeSha256Output, failures);
        await Run("phone transfer rejects mismatched remote path or digest", PhoneFileTransferIntegrityPolicyTests.RejectsUnexpectedRemotePaths, failures);
        await Run("phone transfer rejects malformed SHA-256 rows", PhoneFileTransferIntegrityPolicyTests.RejectsMalformedSha256Rows, failures);
        await Run("phone transfer rejects empty or multi-line checksums", PhoneFileTransferIntegrityPolicyTests.RejectsEmptyAndMultiLineSha256Output, failures);
        await Run("phone Downloads listing rejects paths and duplicates", PhoneFileTransferPolicyTests.ParsesDownloadListingSafely, failures);
        await Run("remote file size is bounded before download", PhoneFileTransferPolicyTests.ParsesRemoteFileSizes, failures);
        await Run("local source file size and type validation", PhoneFileTransferServiceTests.ValidatesLocalSourceAndSize, failures);
        await Run("phone file receive never overwrites existing PC files", PhoneFileTransferServiceTests.RefusesExistingOrUnsafeDestinations, failures);
        await Run("file transfer cancellation is unavailable without an active transfer", PhoneFileTransferCancellationTests.HasNoActiveTransferByDefault, failures);
        await Run("file transfer cancellation signals the active token once", PhoneFileTransferCancellationTests.CancelsActiveTransferOnce, failures);
        await Run("file transfer completion clears active cancellation state", PhoneFileTransferCancellationTests.CompletionClearsActiveTransfer, failures);
        await Run("file transfer cancellation is linked to app shutdown", PhoneFileTransferCancellationTests.FollowsOwnerShutdownCancellation, failures);
        await Run("file transfer cancellation rejects overlapping sessions", PhoneFileTransferCancellationTests.RejectsOverlappingTransferSessions, failures);
        await Run("phone transfer space policy accepts an exact fit", PhoneFileTransferSpacePolicyTests.AcceptsExactFit, failures);
        await Run("phone transfer space policy rejects one byte short", PhoneFileTransferSpacePolicyTests.RejectsOneByteShort, failures);
        await Run("phone transfer space policy allows zero bytes with zero free space", PhoneFileTransferSpacePolicyTests.AllowsZeroByteTransferWithoutFreeSpace, failures);
        await Run("phone transfer space policy rejects negative requested bytes", PhoneFileTransferSpacePolicyTests.RejectsNegativeRequiredBytes, failures);
        await Run("phone transfer space policy rejects negative available bytes", PhoneFileTransferSpacePolicyTests.RejectsNegativeAvailableBytes, failures);
        await Run("phone transfer space policy preserves the 512 MiB limit", PhoneFileTransferSpacePolicyTests.RejectsTransferAboveMaximum, failures);
        await Run("battery dump parses charging and temperature", PhoneDeviceStatusParserTests.ParsesBatteryStatus, failures);
        await Run("battery parser rejects impossible level values", PhoneDeviceStatusParserTests.RejectsInvalidBatteryLevelAndHandlesUnknownState, failures);
        await Run("storage parser prefers shared user storage", PhoneDeviceStatusParserTests.ParsesSharedStorage, failures);
        await Run("storage parser rejects malformed rows", PhoneDeviceStatusParserTests.RejectsMalformedStorageRows, failures);
        await Run("battery parser accepts identical duplicate fields", PhoneDeviceStatusParserTests.ParsesIdenticalDuplicateBatteryFields, failures);
        await Run("battery parser rejects conflicting duplicate fields", PhoneDeviceStatusParserTests.RejectsConflictingDuplicateBatteryFields, failures);
        await Run("battery parser rejects conflicting optional fields", PhoneDeviceStatusParserTests.RejectsConflictingOptionalBatteryFields, failures);
        await Run("storage parser rejects duplicate mount points", PhoneDeviceStatusParserTests.RejectsDuplicateStorageMountPoints, failures);
        await Run("storage parser preserves primary selection with distinct mounts", PhoneDeviceStatusParserTests.KeepsDistinctMountPointsAndPrefersSharedStorage, failures);
        await Run("read-only phone status command allowlist", ReadOnlyPhoneStatusCommandAllowlistAsync, failures);
        await Run("public Android identity properties parse safely", PhoneDeviceIdentityParserTests.ParsesPublicDeviceIdentity, failures);
        await Run("missing and invalid Android identity properties stay unavailable", PhoneDeviceIdentityParserTests.RejectsMissingOrUnsafeRequiredProperties, failures);
        await Run("Android identity query command allowlist", AndroidIdentityCommandAllowlistAsync, failures);
        await Run("phone screenshot PNG structure and dimensions", PhoneScreenshotPolicyTests.ValidatesPngStructureAndDimensions, failures);
        await Run("phone screenshot rejects corrupt and oversized PNGs", PhoneScreenshotPolicyTests.RejectsMalformedOrOversizedPng, failures);
        await Run("phone screenshot saves locally without overwrite", PhoneScreenshotPolicyTests.SavesPngWithoutOverwriting, failures);
        await Run("PNG chunk policy accepts supported IHDR combinations", PhoneScreenshotPngStructurePolicyTests.AcceptsSupportedIhdrCombinations, failures);
        await Run("PNG chunk policy rejects invalid IHDR fields and dimensions", PhoneScreenshotPngStructurePolicyTests.RejectsInvalidIhdrFieldsAndDimensions, failures);
        await Run("PNG chunk policy validates chunk names and critical types", PhoneScreenshotPngStructurePolicyTests.ValidatesChunkTypeNamesAndCriticalChunks, failures);
        await Run("PNG chunk policy validates color palettes", PhoneScreenshotPngStructurePolicyTests.ValidatesPaletteRules, failures);
        await Run("PNG chunk policy enforces palette and IDAT ordering", PhoneScreenshotPngStructurePolicyTests.EnforcesPaletteAndIdatOrdering, failures);
        await Run("screenshot command is explicitly allowlisted", ScreenshotCommandAllowlistAsync, failures);
        await Run("screenshot ADB process uses exact safe argv", PhoneScreenshotAdbProcessPolicyTests.BuildsExactAdbScreenshotInvocation, failures);
        await Run("screenshot process rejects unsafe device serials", PhoneScreenshotAdbProcessPolicyTests.RejectsUnsafeDeviceSerials, failures);
        await Run("screenshot stdout accepts bounded multi-chunk data", PhoneScreenshotAdbProcessPolicyTests.ReadsMultiChunkDataAtExactLimit, failures);
        await Run("screenshot stdout drains and rejects over-limit data", PhoneScreenshotAdbProcessPolicyTests.DrainsAndRejectsOversizedOutput, failures);

        await Run("pinned ADB/scrcpy manifest accepts exact inventory", PhoneToolManifestPolicyTests.AcceptsCompletePinnedPackageInventory, failures);
        await Run("tool manifest rejects unlisted package files", PhoneToolManifestPolicyTests.RejectsUnexpectedUnlistedFiles, failures);
        await Run("tool manifest rejects missing and tampered files", PhoneToolManifestPolicyTests.RejectsMissingFilesAndChangedHashes, failures);
        await Run("tool manifest rejects traversal and duplicate paths", PhoneToolManifestPolicyTests.RejectsTraversalAndDuplicatePaths, failures);
        await Run("tool manifest rejects unpinned and malformed digests", PhoneToolManifestPolicyTests.RejectsUnpinnedArchiveAndInvalidHashes, failures);
        await Run("tool manifest requires both core executables", PhoneToolManifestPolicyTests.RejectsMissingRequiredExecutables, failures);
        await Run("tool manifest rejects unlisted nested files", PhoneToolManifestPolicyTests.RejectsUnlistedNestedFiles, failures);
        await Run("screenshot stdout honors cancellation and limits", PhoneScreenshotAdbProcessPolicyTests.HonorsCancellationAndValidatesLimit, failures);
        await Run("normal child start, correlation and shutdown", NormalProcessAsync, failures);
        await Run("concurrent starts reuse one supervised core", ConcurrentStartAsync, failures);
        await Run("cancelled stop still cleans up child", CancelledStopAsync, failures);
        await Run("oversized outbound request rejected before write", OversizedRequestAsync, failures);
        await Run("child exit before response fails startup", ChildExitProcessAsync, failures);
        await Run("unexpected child exit notifies supervisor once and fails pending request", UnexpectedExitNotificationAsync, failures);
        await Run("process-exit notification subscriber exceptions are contained", ExitNotificationHandlerFailureAsync, failures);
        await Run("stdout EOF with living child is terminated", StdoutEofProcessAsync, failures);
        await Run("WPF launch/minimize/restore/tray/exit lifecycle", WpfLifecycleSmokeAsync, failures);
        await Run("safe diagnostics summary redacts paths and bounds fields", SafeDiagnosticsReportAsync, failures);
        await Run("malformed child JSON fails startup promptly", MalformedProcessAsync, failures);
        await Run("invalid child UTF-8 fails startup promptly", InvalidUtf8ProcessAsync, failures);
        await Run("oversized child frame fails startup promptly", OversizedProcessAsync, failures);
        await Run("child stderr is drained under pressure", StderrFloodAsync, failures);
        await Run("request timeout does not poison next request", TimeoutRecoveryAsync, failures);
        await Run("ignored shutdown is bounded and terminates child", ForcedShutdownAsync, failures);
        await Run("concurrent IPC timeout backlog terminates unresponsive helper", ConcurrentRequestBacklogAsync, failures);

        Console.WriteLine();
        Console.WriteLine($"MARK 33 Windows tests: {197 - failures.Count}/197 passed.");
        foreach (var failure in failures)
        {
            Console.Error.WriteLine($"FAIL: {failure}");
        }

        return failures.Count == 0 ? 0 : 1;
    }

    private static async Task RunDesktopExperienceTestsAsync(List<string> failures)
    {
        var tests = new DesktopExperienceTests();
        await Run("desktop defaults preserve tray behavior", tests.MissingPreferencesUseExistingTrayDefaults, failures);
        await Run("desktop preferences round trip", tests.PreferencesRoundTrip, failures);
        await Run("desktop malformed preferences use defaults", tests.MalformedPreferencesUseDefaults, failures);
        await Run("desktop preferences report unavailable storage", tests.UnavailableDestinationReportsFailure, failures);
        await Run("desktop receive folder requires a full path", tests.RelativeReceiveFolderIsDiscarded, failures);
        await Run("desktop brightness uses supported levels", tests.BrightnessUsesAvailableLevels, failures);
        await Run("desktop support summary excludes folder paths", tests.SupportSummaryOmitsReceiveFolder, failures);
        await Run("desktop core recovery backs off and stops", tests.RecoveryBacksOffAndStops, failures);
        await Run("desktop core recovery window and reset", tests.RecoveryWindowAndManualResetRestoreAttempts, failures);
        await Run("desktop file batch runs in order", tests.FileBatchRunsInOrder, failures);
        await Run("desktop file batch stops on failure", tests.FileBatchStopsOnFailure, failures);
        await Run("desktop file batch stops on cancellation", tests.FileBatchStopsOnCancellation, failures);
        await Run("desktop brightness requires readback", tests.BrightnessRequiresReadback, failures);
        await Run("desktop file batch retries once with consent", tests.FileBatchRetriesOnceWithConsent, failures);
        await Run("desktop file batch requires retry consent", tests.FileBatchDoesNotRetryWithoutConsent, failures);
        await Run("desktop support summary reports local state", tests.SupportSummaryReportsLocalState, failures);
    }

    private static async Task RunAppearanceTestsAsync(List<string> failures)
    {
        var appearanceTests = new AppearancePreferencesTests();
        await Run("appearance parses supported themes and defaults to dark", appearanceTests.Parse_RecognizesLightAndDefaultsToDark, failures);
        await Run("appearance defaults when preference is missing", appearanceTests.Load_MissingFileDefaultsToDark, failures);
        await Run("appearance preference round trips", appearanceTests.Save_RoundTripsAndReplacesPreference, failures);
        await Run("appearance handles invalid themes and unavailable storage", appearanceTests.Save_RejectsInvalidThemeAndUnavailableDestination, failures);
        await Run("appearance palettes switch resources in place", appearanceTests.Palette_SwitchesAllResourcesInPlace, failures);
        await Run("appearance palettes provide readable text contrast", appearanceTests.Palette_TextHasReadableContrastOnPrimarySurfaces, failures);
        await Run("appearance loads WPF control themes", appearanceTests.ControlThemes_LoadBothWpfDictionaries, failures);
    }

    private static async Task Run(
        string name,
        Func<Task> test,
        List<string> failures)
    {
        try
        {
            await test();
            Console.WriteLine($"PASS: {name}");
        }
        catch (Exception exception)
        {
            failures.Add($"{name}: {exception.GetType().Name}: {exception.Message}");
        }
    }

    private static Task Run(
        string name,
        Action test,
        List<string> failures)
    {
        try
        {
            test();
            Console.WriteLine($"PASS: {name}");
        }
        catch (Exception exception)
        {
            failures.Add($"{name}: {exception.GetType().Name}: {exception.Message}");
        }

        return Task.CompletedTask;
    }

    private static Task ScreenshotCommandAllowlistAsync()
    {
        Assert(PhoneToolService.IsAllowedReadOnlyDeviceCommand(
            ["exec-out", "screencap", "-p"]),
            "The explicit phone PNG capture command should be allowed.");
        Assert(!PhoneToolService.IsAllowedReadOnlyDeviceCommand(
            ["exec-out", "cat", "/data/system/users/0.xml"]),
            "Arbitrary binary output commands must be denied.");
        Assert(!PhoneToolService.IsAllowedReadOnlyDeviceCommand(
            ["shell", "screencap", "-p", "/sdcard/private.png"]),
            "Phone-side screenshot files must not be created.");
        return Task.CompletedTask;
    }

    private static Task AndroidIdentityCommandAllowlistAsync()
    {
        Assert(PhoneToolService.IsAllowedReadOnlyDeviceCommand(
            ["shell", "getprop", "ro.product.manufacturer"]),
            "The manufacturer property query should be allowed.");
        Assert(PhoneToolService.IsAllowedReadOnlyDeviceCommand(
            ["shell", "getprop", "ro.build.version.security_patch"]),
            "The security patch property query should be allowed.");
        Assert(!PhoneToolService.IsAllowedReadOnlyDeviceCommand(
            ["shell", "getprop", "ro.serialno"]),
            "Device serial-number properties must not be queried.");
        Assert(!PhoneToolService.IsAllowedReadOnlyDeviceCommand(
            ["shell", "getprop"]),
            "Dumping every system property must not be allowed.");
        Assert(!PhoneToolService.IsAllowedReadOnlyDeviceCommand(
            ["shell", "getprop", "persist.sys.locale"]),
            "Unlisted properties must not be queried.");
        return Task.CompletedTask;
    }

    private static Task ReadOnlyPhoneStatusCommandAllowlistAsync()
    {
        Assert(PhoneToolService.IsAllowedReadOnlyDeviceCommand(["shell", "dumpsys", "battery"]),
            "Battery status read should be allowed.");
        Assert(PhoneToolService.IsAllowedReadOnlyDeviceCommand(["shell", "df", "-k", "/sdcard"]),
            "Shared-storage status read should be allowed.");
        Assert(!PhoneToolService.IsAllowedReadOnlyDeviceCommand(["shell", "rm", "-rf", "/sdcard"]),
            "Arbitrary destructive shell command must not be allowed.");
        Assert(!PhoneToolService.IsAllowedReadOnlyDeviceCommand(["shell", "dumpsys", "account"]),
            "Other system service dumps must not be exposed.");
        Assert(!PhoneToolService.IsAllowedReadOnlyDeviceCommand(["df", "-k", "/"]),
            "Host-level commands must not be allowed.");
        return Task.CompletedTask;
    }

    private static Task AdbParserStatesAsync()
    {
        const string output = """
            List of devices attached
            POCO123 device product:topaz model:POCO_M6_5G transport_id:1 usb:1-2
            PHONE456 unauthorized usb:1-3
            PHONE789 offline usb:1-4
            192.168.1.20:5555 device product:remote model:Android
            """;

        var devices = PhoneToolService.ParseAdbDevicesList(output);
        Assert(devices.Count == 4, "Expected four valid ADB device rows.");
        Assert(devices[0].IsUsb && devices[0].CanOpenScreen, "Authorized USB phone was not eligible.");
        Assert(devices[1].State == "unauthorized" && !devices[1].CanOpenScreen,
            "Unauthorized USB phone must not be eligible.");
        Assert(devices[2].State == "offline" && !devices[2].CanOpenScreen,
            "Offline USB phone must not be eligible.");
        Assert(!devices[3].IsUsb && !devices[3].CanOpenScreen,
            "Network ADB must not be treated as USB.");
        return Task.CompletedTask;
    }

    private static Task AdbParserFiltersAsync()
    {
        const string output = """
            List of devices attached
            * daemon not running; starting now at tcp:5037
            BAD;COMMAND device usb:1-2
            GOOD_123 device usb:1-5 product:test
            GOOD_123 device usb:1-5 product:test
            """;

        var devices = PhoneToolService.ParseAdbDevicesList(output);
        Assert(devices.Count == 0,
            "A serial with duplicate ADB rows must be excluded as ambiguous.");
        Assert(PhoneToolService.ParseAdbDevicesList("List of devices attached").Count == 0,
            "An empty ADB list should return zero devices.");
        return Task.CompletedTask;
    }

    private static async Task MultipleFramesAsync()
    {
        var reader = new BoundedJsonLineReader(
            new ChunkedReadStream(Encoding.UTF8.GetBytes("one\ntwo\n"), 2));
        Assert(await reader.ReadLineAsync() == "one", "First line mismatch.");
        Assert(await reader.ReadLineAsync() == "two", "Second line mismatch.");
        Assert(await reader.ReadLineAsync() is null, "Expected EOF.");
    }

    private static async Task CrLfAndEofAsync()
    {
        var reader = new BoundedJsonLineReader(
            new ChunkedReadStream(Encoding.UTF8.GetBytes("first\r\nlast"), 1));
        Assert(await reader.ReadLineAsync() == "first", "CRLF was not normalized.");
        Assert(await reader.ReadLineAsync() == "last", "Final unterminated line was lost.");
        Assert(await reader.ReadLineAsync() is null, "Expected EOF after final line.");
    }

    private static async Task SplitUtf8Async()
    {
        var reader = new BoundedJsonLineReader(
            new ChunkedReadStream(Encoding.UTF8.GetBytes("coconut-🌴\n"), 1));
        Assert(await reader.ReadLineAsync() == "coconut-🌴", "Split multi-byte UTF-8 was corrupted.");
    }

    private static async Task InvalidUtf8Async()
    {
        using var stream = new MemoryStream([0xC3, 0x28, 0x0A]);
        var reader = new BoundedJsonLineReader(stream);
        await AssertThrowsAsync<CoreProtocolException>(
            async () => { _ = await reader.ReadLineAsync(); },
            "Invalid UTF-8 should fail.");
    }

    private static async Task OversizedFrameAsync()
    {
        var bytes = new byte[BoundedJsonLineReader.MaximumLineBytes + 1];
        Array.Fill(bytes, (byte)'x');
        var reader = new BoundedJsonLineReader(new ChunkedReadStream(bytes, 127));
        await AssertThrowsAsync<CoreProtocolException>(
            async () => { _ = await reader.ReadLineAsync(); },
            "Oversized input should fail while it is being read.");
    }

    private static async Task MaximumFrameAsync()
    {
        var bytes = new byte[BoundedJsonLineReader.MaximumLineBytes + 1];
        Array.Fill(bytes, (byte)'a', 0, BoundedJsonLineReader.MaximumLineBytes);
        bytes[^1] = (byte)'\n';
        var reader = new BoundedJsonLineReader(new ChunkedReadStream(bytes, 997));
        var line = await reader.ReadLineAsync();
        Assert(line?.Length == BoundedJsonLineReader.MaximumLineBytes, "Maximum-sized frame was rejected.");
    }

    private static async Task NormalProcessAsync()
    {
        await using var client = CreateClient("normal");
        var exitNotification = new TaskCompletionSource<string>(
            TaskCreationOptions.RunContinuationsAsynchronously);
        client.ProcessExited += message => exitNotification.TrySetResult(message);

        var start = await client.StartAsync();
        Assert(start.Started, $"Core failed to start: {start.Message}");

        var tasks = new[]
        {
            client.SendCommandAsync("alpha", new { }, TimeSpan.FromSeconds(3)),
            client.SendCommandAsync("beta", new { }, TimeSpan.FromSeconds(3))
        };
        var responses = await Task.WhenAll(tasks);
        Assert(responses.All(response => response.Ok), "One of the concurrent requests failed.");
        var commands = responses
            .Select(response => response.Data!.Value.GetProperty("command").GetString())
            .ToHashSet(StringComparer.Ordinal);
        Assert(commands.SetEquals(["alpha", "beta"]), "Responses were not correlated to their requests.");

        await client.StopAsync(TimeSpan.FromSeconds(2));
        Assert(!client.IsRunning, "Core process remained running after graceful shutdown.");

        var exitMessage = await exitNotification.Task.WaitAsync(TimeSpan.FromSeconds(3));
        Assert(
            exitMessage.Contains("exited with code 0", StringComparison.OrdinalIgnoreCase),
            $"The graceful core shutdown did not preserve the exit code: {exitMessage}");
        Assert(
            !exitMessage.Contains("unexpectedly", StringComparison.OrdinalIgnoreCase),
            $"A requested shutdown was incorrectly reported as unexpected: {exitMessage}");
    }

    private static async Task ConcurrentStartAsync()
    {
        await using var client = CreateClient("normal");
        var starts = await Task.WhenAll(client.StartAsync(), client.StartAsync());
        Assert(starts.All(result => result.Started), "Concurrent start did not return a healthy core.");
        await client.StopAsync(TimeSpan.FromSeconds(2));
    }

    private static async Task CancelledStopAsync()
    {
        await using var client = CreateClient("normal");
        var start = await client.StartAsync();
        Assert(start.Started, start.Message);

        using var cancellation = new CancellationTokenSource();
        cancellation.Cancel();
        await client.StopAsync(TimeSpan.FromSeconds(2), cancellation.Token);
        Assert(!client.IsRunning, "A cancelled stop skipped child-process cleanup.");
    }

    private static async Task OversizedRequestAsync()
    {
        await using var client = CreateClient("normal");
        var start = await client.StartAsync();
        Assert(start.Started, start.Message);

        var payload = new { value = new string('z', BoundedJsonLineReader.MaximumLineBytes + 1024) };
        await AssertThrowsAsync<CoreProtocolException>(
            async () => { _ = await client.SendCommandAsync(
                "oversized-payload",
                payload,
                TimeSpan.FromSeconds(2)); },
            "Oversized request should fail before it is written to the child.");

        var response = await client.SendCommandAsync("after-reject", new { }, TimeSpan.FromSeconds(2));
        Assert(response.Ok, "A request after local size rejection did not succeed.");
        Assert(response.Data!.Value.GetProperty("command").GetString() == "after-reject",
            "The child received a partial oversized frame.");
        await client.StopAsync(TimeSpan.FromSeconds(2));
    }

    private static async Task ChildExitProcessAsync()
    {
        await using var client = CreateClient("exit");
        var result = await client.StartAsync();
        Assert(!result.Started, "A child that exited before answering passed health.");
        Assert(!client.IsRunning, "Exited child remained marked as running.");
    }


    private static async Task UnexpectedExitNotificationAsync()
    {
        await using var client = CreateClient("exit-on-request");
        var exitNotification = new TaskCompletionSource<string>(
            TaskCreationOptions.RunContinuationsAsynchronously);
        var notificationCount = 0;

        client.ProcessExited += message =>
        {
            Interlocked.Increment(ref notificationCount);
            exitNotification.TrySetResult(message);
        };

        var start = await client.StartAsync();
        Assert(start.Started, $"Core failed to start: {start.Message}");

        var pendingRequest = client.SendCommandAsync(
            "crash",
            new { },
            TimeSpan.FromSeconds(3));
        await AssertThrowsAsync<IOException>(
            async () => { _ = await pendingRequest; },
            "A pending request should fail when the running child exits unexpectedly.");

        var message = await exitNotification.Task.WaitAsync(TimeSpan.FromSeconds(3));
        Assert(
            message.Contains("exited with code 17", StringComparison.OrdinalIgnoreCase),
            $"The process-exit event did not include the child exit code: {message}");
        await Task.Delay(TimeSpan.FromMilliseconds(100));
        Assert(
            Volatile.Read(ref notificationCount) == 1,
            "The process-exit event should be raised exactly once for one child exit.");
        Assert(!client.IsRunning, "The unexpectedly exited helper remained marked as running.");

        await client.StopAsync(TimeSpan.FromSeconds(1));
    }

    private static async Task ExitNotificationHandlerFailureAsync()
    {
        await using var client = CreateClient("exit-on-request");
        var notificationObserved = new TaskCompletionSource<string>(
            TaskCreationOptions.RunContinuationsAsynchronously);

        var throwingSubscriberCount = 0;
        var laterSubscriberCount = 0;

        // Register the failing subscriber first. It must not prevent the later
        // observer from receiving the same process-exit notification.
        client.ProcessExited += _ =>
        {
            Interlocked.Increment(ref throwingSubscriberCount);
            throw new InvalidOperationException("Simulated notification subscriber failure.");
        };
        client.ProcessExited += message =>
        {
            Interlocked.Increment(ref laterSubscriberCount);
            notificationObserved.TrySetResult(message);
        };

        var start = await client.StartAsync();
        Assert(start.Started, $"Core failed to start: {start.Message}");

        var pendingRequest = client.SendCommandAsync(
            "crash",
            new { },
            TimeSpan.FromSeconds(3));
        await AssertThrowsAsync<IOException>(
            async () => { _ = await pendingRequest; },
            "The pending command should still fail with IOException after a notification subscriber throws.");

        var message = await notificationObserved.Task.WaitAsync(TimeSpan.FromSeconds(3));
        Assert(
            message.Contains("exited with code 17", StringComparison.OrdinalIgnoreCase),
            $"The process-exit notification did not include the child exit code: {message}");

        await Task.Delay(TimeSpan.FromMilliseconds(100));
        Assert(
            Volatile.Read(ref throwingSubscriberCount) == 1,
            "The throwing process-exit subscriber should be invoked exactly once.");
        Assert(
            Volatile.Read(ref laterSubscriberCount) == 1,
            "A throwing subscriber must not prevent later process-exit subscribers from being notified.");
        Assert(!client.IsRunning, "The helper remained running after a notification subscriber failed.");
        await client.StopAsync(TimeSpan.FromSeconds(1));
    }

    private static async Task StdoutEofProcessAsync()
    {
        await using var client = CreateClient("close-output");
        var timer = Stopwatch.StartNew();
        var result = await client.StartAsync();
        timer.Stop();

        Assert(!result.Started, "A helper with a closed stdout pipe was accepted.");
        Assert(!client.IsRunning, "A helper that closed stdout stayed alive.");
        Assert(timer.Elapsed < TimeSpan.FromSeconds(5), $"Stdout EOF recovery was not bounded (elapsed {timer.Elapsed}).");
    }


    private static Task SafeDiagnosticsReportAsync()
    {
        var snapshot = new DiagnosticSnapshot(
            "Core engine ready",
            "0.1.0\nInjected: yes",
            "disconnected",
            "not_paired",
            "not_configured",
            "0",
            "not_configured",
            [
                "core.health",
                "C:\\Users\\Owner\\private"
            ]);

        var report = DiagnosticReportFormatter.Format(
            snapshot,
            new DateTimeOffset(2026, 12, 13, 16, 0, 0, TimeSpan.Zero));

        Assert(report.Contains("Core status: Core engine ready", StringComparison.Ordinal),
            "The report omitted the core status.");
        Assert(report.Contains("core.health", StringComparison.Ordinal),
            "The report omitted a safe capability name.");
        Assert(report.Contains("[redacted]", StringComparison.Ordinal),
            "A path-like value was not redacted.");
        Assert(!report.Contains("Owner", StringComparison.Ordinal),
            "A user-specific path segment leaked into the report.");
        Assert(!report.Contains("Injected:", StringComparison.Ordinal),
            "A control character created an extra report field.");
        Assert(report.Length < 2048, "The report exceeded its output size bound.");
        return Task.CompletedTask;
    }

    private static async Task WpfLifecycleSmokeAsync()
    {
        DirectoryInfo? windowsRoot = new(AppContext.BaseDirectory);
        while (windowsRoot is not null
            && !File.Exists(Path.Combine(windowsRoot.FullName, "Mark33.Windows.sln")))
        {
            windowsRoot = windowsRoot.Parent;
        }

        Assert(windowsRoot is not null, "Could not locate the MARK 33 Windows solution root.");

        var appPath = Path.Combine(
            windowsRoot!.FullName,
            "src",
            "Mark33.Windows.App",
            "bin",
            "x64",
            "Release",
            "net10.0-windows",
            "Mark33.Windows.Companion.exe");
        Assert(File.Exists(appPath), $"The Release WPF executable was not found: {appPath}");

        var startInfo = new ProcessStartInfo
        {
            FileName = appPath,
            UseShellExecute = false,
            WorkingDirectory = Path.GetDirectoryName(appPath)!
        };
        startInfo.ArgumentList.Add("--w0-smoke-test");

        using var process = Process.Start(startInfo)
            ?? throw new InvalidOperationException("Windows did not start the WPF smoke-test process.");

        using var timeout = new CancellationTokenSource(TimeSpan.FromSeconds(30));
        try
        {
            await process.WaitForExitAsync(timeout.Token);
        }
        catch (OperationCanceledException)
        {
            try
            {
                process.Kill(entireProcessTree: true);
            }
            catch (InvalidOperationException)
            {
                // The app may have exited between timeout and termination.
            }

            await process.WaitForExitAsync();
            throw new TimeoutException("The WPF tray lifecycle smoke test exceeded 30 seconds.");
        }

        Assert(
            process.ExitCode == 0,
            $"The WPF tray lifecycle smoke test failed with exit code {process.ExitCode}.");
    }

    private static async Task MalformedProcessAsync()
    {
        await using var client = CreateClient("malformed");
        var result = await client.StartAsync();
        Assert(!result.Started, "Malformed child output was accepted.");
        Assert(!client.IsRunning, "Child was left running after malformed output.");
    }

    private static async Task InvalidUtf8ProcessAsync()
    {
        await using var client = CreateClient("invalid-utf8");
        var result = await client.StartAsync();
        Assert(!result.Started, "Invalid UTF-8 child output was accepted.");
        Assert(!client.IsRunning, "Child was left running after invalid UTF-8.");
    }

    private static async Task OversizedProcessAsync()
    {
        await using var client = CreateClient("oversized");
        var result = await client.StartAsync();
        Assert(!result.Started, "Oversized child output was accepted.");
        Assert(!client.IsRunning, "Child was left running after oversized output.");
    }

    private static async Task StderrFloodAsync()
    {
        await using var client = CreateClient("stderr-flood");
        var result = await client.StartAsync();
        Assert(result.Started, $"stderr flood blocked child startup: {result.Message}");
        await client.StopAsync(TimeSpan.FromSeconds(2));
    }

    private static async Task TimeoutRecoveryAsync()
    {
        await using var client = CreateClient("normal");
        var start = await client.StartAsync();
        Assert(start.Started, start.Message);

        await AssertThrowsAsync<TimeoutException>(
            async () => { _ = await client.SendCommandAsync(
                "hang",
                new { },
                TimeSpan.FromMilliseconds(150)); },
            "Timed-out request should throw TimeoutException.");

        var response = await client.SendCommandAsync("after-timeout", new { }, TimeSpan.FromSeconds(2));
        Assert(response.Ok, "A later request failed after a timeout.");
        Assert(response.Data!.Value.GetProperty("command").GetString() == "after-timeout",
            "The later response did not match its request.");
    }

    private static async Task ConcurrentRequestBacklogAsync()
    {
        await using var client = CreateClient("stop-reading-after-health");
        var start = await client.StartAsync();
        Assert(start.Started, $"Core failed to start: {start.Message}");

        var payload = new { value = new string('x', (BoundedJsonLineReader.MaximumLineBytes - 4096) / 8) };
        var timer = Stopwatch.StartNew();
        string? firstFailure = null;

        // Queue many valid bounded frames (small enough for the fixed serializer's worst-case
        // size hint) to fill the redirected stdin pipe and create concurrent timeouts. The
        // supervisor must terminate a helper that stops reading, while one timeout recovers.
        var requests = Enumerable.Range(0, 256)
            .Select(async index =>
            {
                try
                {
                    _ = await client.SendCommandAsync(
                        $"blocked-write-{index}",
                        payload,
                        TimeSpan.FromSeconds(2));
                }
                catch (Exception exception) when (
                    exception is TimeoutException or IOException or OperationCanceledException)
                {
                    Interlocked.CompareExchange(
                        ref firstFailure,
                        $"{exception.GetType().Name}: {exception.Message}",
                        null);
                    return true;
                }

                return false;
            })
            .ToArray();

        var terminatedByDeadline = await Task.WhenAll(requests);
        timer.Stop();

        Assert(
            terminatedByDeadline.All(wasInterrupted => wasInterrupted),
            "The unresponsive helper unexpectedly completed a request or returned a response."); 
        Assert(
            timer.Elapsed < TimeSpan.FromSeconds(5),
            "Blocked IPC writes exceeded their bounded timeout and cleanup window.");
        Assert(
            !client.IsRunning,
            $"The unresponsive helper survived the concurrent request timeout threshold (elapsed {timer.Elapsed}; first failure: {firstFailure ?? "none"}).");
    }

    private static async Task ForcedShutdownAsync()
    {
        await using var client = CreateClient("ignore-shutdown");
        var start = await client.StartAsync();
        Assert(start.Started, start.Message);

        var timer = Stopwatch.StartNew();
        await client.StopAsync(TimeSpan.FromMilliseconds(200));
        timer.Stop();

        Assert(timer.Elapsed < TimeSpan.FromSeconds(6), "Forced shutdown exceeded its hard deadline.");
        Assert(!client.IsRunning, "Child process survived forced shutdown.");
    }

    private static CoreEngineClient CreateClient(string mode)
    {
        var executable = Environment.ProcessPath
            ?? throw new InvalidOperationException("The test apphost path is unavailable.");
        return new CoreEngineClient(executable, ["--fake-core", mode]);
    }

    private static void Assert(bool condition, string message)
    {
        if (!condition)
        {
            throw new InvalidOperationException(message);
        }
    }

    private static async Task AssertThrowsAsync<TException>(
        Func<Task> action,
        string message)
        where TException : Exception
    {
        try
        {
            await action();
        }
        catch (TException)
        {
            return;
        }

        throw new InvalidOperationException(message);
    }

    private sealed class ChunkedReadStream(byte[] bytes, int maximumChunkSize) : Stream
    {
        private int _position;

        public override bool CanRead => true;
        public override bool CanSeek => false;
        public override bool CanWrite => false;
        public override long Length => throw new NotSupportedException();

        public override long Position
        {
            get => throw new NotSupportedException();
            set => throw new NotSupportedException();
        }

        public override int Read(byte[] buffer, int offset, int count)
        {
            var remaining = bytes.Length - _position;
            var length = Math.Min(Math.Min(count, maximumChunkSize), remaining);
            Array.Copy(bytes, _position, buffer, offset, length);
            _position += length;
            return length;
        }

        public override ValueTask<int> ReadAsync(
            Memory<byte> buffer,
            CancellationToken cancellationToken = default)
        {
            cancellationToken.ThrowIfCancellationRequested();
            var remaining = bytes.Length - _position;
            var length = Math.Min(Math.Min(buffer.Length, maximumChunkSize), remaining);
            bytes.AsMemory(_position, length).CopyTo(buffer);
            _position += length;
            return ValueTask.FromResult(length);
        }

        public override void Flush() => throw new NotSupportedException();
        public override long Seek(long offset, SeekOrigin origin) => throw new NotSupportedException();
        public override void SetLength(long value) => throw new NotSupportedException();
        public override void Write(byte[] buffer, int offset, int count) => throw new NotSupportedException();
    }

    [DllImport("kernel32.dll", SetLastError = true)]
    private static extern IntPtr GetStdHandle(int standardHandle);

    [DllImport("kernel32.dll", SetLastError = true)]
    [return: MarshalAs(UnmanagedType.Bool)]
    private static extern bool CloseHandle(IntPtr handle);

    private static class FakeCore
    {
        internal static async Task<int> RunAsync(string[] args)
        {
            var mode = args.FirstOrDefault() ?? "normal";
            var input = new StreamReader(
                Console.OpenStandardInput(),
                new UTF8Encoding(false, true),
                detectEncodingFromByteOrderMarks: false);
            var output = Console.OpenStandardOutput();
            var error = Console.OpenStandardError();

            while (await input.ReadLineAsync() is { } line)
            {
                using var document = JsonDocument.Parse(line);
                var root = document.RootElement;
                var requestId = root.GetProperty("requestId").GetString() ?? string.Empty;
                var command = root.GetProperty("command").GetString() ?? string.Empty;

                if (command == "health" && mode == "malformed")
                {
                    await output.WriteAsync(Encoding.UTF8.GetBytes("{not-json}\n"));
                    await output.FlushAsync();
                    return 11;
                }

                if (command == "health" && mode == "invalid-utf8")
                {
                    await output.WriteAsync(new byte[] { 0xFF, 0x0A });
                    await output.FlushAsync();
                    return 12;
                }

                if (command == "health" && mode == "oversized")
                {
                    var oversized = new byte[BoundedJsonLineReader.MaximumLineBytes + 1];
                    Array.Fill(oversized, (byte)'x');
                    await output.WriteAsync(oversized);
                    await output.WriteAsync(new byte[] { 0x0A });
                    await output.FlushAsync();
                    return 13;
                }

                if (command == "health" && mode == "stop-reading-after-health")
                {
                    var healthResponse = JsonSerializer.SerializeToUtf8Bytes(new
                    {
                        requestId,
                        ok = true,
                        data = new { command }
                    });
                    await output.WriteAsync(healthResponse);
                    await output.WriteAsync(new byte[] { 0x0A });
                    await output.FlushAsync();
                    await Task.Delay(Timeout.InfiniteTimeSpan);
                    return 16;
                }

                if (command == "health" && mode == "stderr-flood")
                {
                    var flood = new byte[1024 * 1024];
                    Array.Fill(flood, (byte)'e');
                    await error.WriteAsync(flood);
                    await error.FlushAsync();
                }

                if (command == "health" && mode == "exit")
                {
                    return 14;
                }

                if (command == "health" && mode == "close-output")
                {
                    // Console.OpenStandardOutput() is a non-owning console stream on
                    // Windows; closing the wrapper does not reliably close the inherited
                    // process handle. Close the actual redirected stdout HANDLE so the
                    // parent receives EOF while this child remains alive.
                    var stdoutHandle = GetStdHandle(-11); // STD_OUTPUT_HANDLE
                    if (stdoutHandle == IntPtr.Zero
                        || stdoutHandle == new IntPtr(-1)
                        || !CloseHandle(stdoutHandle))
                    {
                        throw new IOException(
                            $"Could not close the fake core stdout handle (Win32 {Marshal.GetLastWin32Error()}).");
                    }

                    await Task.Delay(Timeout.InfiniteTimeSpan);
                    return 15;
                }

                if (command == "crash" && mode == "exit-on-request")
                {
                    return 17;
                }

                if (command == "hang")
                {
                    continue;
                }

                if (command == "shutdown" && mode == "ignore-shutdown")
                {
                    await Task.Delay(Timeout.InfiniteTimeSpan);
                    return 0;
                }

                var response = JsonSerializer.SerializeToUtf8Bytes(new
                {
                    requestId,
                    ok = true,
                    data = new { command }
                });
                await output.WriteAsync(response);
                await output.WriteAsync(new byte[] { 0x0A });
                await output.FlushAsync();

                if (command == "shutdown")
                {
                    return 0;
                }
            }

            return 0;
        }
    }
}
