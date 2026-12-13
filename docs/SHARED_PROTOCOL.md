# MARK 33 — Shared Phone ↔ Windows Protocol

Status: **Version 1 design contract; implementation not started.** This is a cross-agent interface. Do not change message names or fields without coordinating both owners.

## Principles
- Local-first transport over a trusted network; USB/ADB is a separate Android debugging/screen-control transport.
- All sessions authenticated and encrypted; no unauthenticated UDP command listener.
- Device identity is public-key based. Private keys never cross the wire.
- Every request includes a protocol version, request ID, capability, timestamp, nonce/sequence and bounded payload.
- Windows validates the sender identity and allowlisted capability before action.
- Unknown commands and protocol versions are rejected safely.
- Never accept arbitrary shell commands or filesystem paths without validation.

## Initial message families
- Pairing: PairingOffer, PairingChallenge, PairingConfirm, PairingComplete, RevokeTrust.
- Session: Hello, SessionReady, Heartbeat, Disconnect, CapabilityReport.
- Screen: OpenPhoneScreen, ClosePhoneScreen, ScreenSessionStatus, EngineHealth, EngineFailure.
- PC control: WakeLaptop, LaunchAllowedApp, TextInput, PointerMove, PointerButton, Scroll, MediaKey, LockLaptop, ConfirmedPowerAction.
- Phone status: GetDeviceSnapshot, DeviceSnapshot, MetricsUpdate.
- Files: BrowseRequest, FileList, TransferOffer, TransferChunk, TransferComplete, DeleteRequest, DeleteConfirmation.
- Capture: RequestCameraSession, CameraSessionState, CapturePhoto, StartVideo, StopVideo, StartAudio, StopAudio, MediaReady.
- Diagnostics: DiagnosticRequest, DiagnosticReport, RepairSuggestion.

## Required envelope (conceptual)
~~~json
{
  "protocolVersion": 1,
  "requestId": "random-unique-id",
  "deviceId": "paired-device-id",
  "capability": "screen.open",
  "issuedAtUtc": "ISO-8601",
  "sequence": 123,
  "nonce": "per-request-random-value",
  "payload": {},
  "authentication": "message authentication over canonical envelope"
}
~~~

This is illustrative, not yet a production schema. Use a standard reviewed serialization and TLS implementation; do not create custom cryptographic algorithms. Add explicit request/response types, error codes, size limits, deadlines and schema tests before implementation.

## Standard error fields
code, userMessage, diagnosticDetail, retryable, requiredAction, component, timestampUtc, correlationId. Do not send secrets in diagnostics.

## V2 multi-target protocol proposal — NOT ACTIVE / NOT IMPLEMENTED

This section records the coordinated direction for Android-to-Android plus Android-to-Windows. Protocol v1 above remains unchanged and authoritative until the owner approves a versioned schema and both platform owners implement compatibility tests. Do not emit these fields/messages in production v1 traffic yet.

### Proposed envelope additions
- sourceDeviceId and targetDeviceId (both unique, trust-bound identities)
- sourcePlatform and targetPlatform (android | windows)
- sessionId (random, short-lived session binding)
- targetRole (controller | android_host | windows_host)
- capabilityScope (explicit allowlisted capability IDs and expiry)
- transportId (lan | wifi_direct | wifi_aware | bluetooth_bootstrap | usb_adb)
- targetCapabilityRevision and capabilitySnapshotTimestampUtc

Every v2 request still requires protocolVersion, requestId, capability, issuedAtUtc, nonce/sequence, bounded payload and message authentication. These additional fields do not replace mutual TLS or target-side authorization.

### Proposed message families
- Discovery/pair: DiscoverTargets, TargetAdvertisement, TargetCapabilityProbe, TargetCapabilityReport, PairingOfferV2, PairingChallengeV2, PairingConfirmV2, PairingCompleteV2, RevokeTrust, ForgetTarget.
- Session: SessionOpen, SessionReady, SessionHeartbeat, SessionDegraded, SessionReconnect, SessionClose, CapabilitySnapshotChanged.
- Android target: StartTargetHost, StopTargetHost, RequestTargetPermission, RequestFreshScreenConsent, ScreenSessionStarted, ScreenSessionStopped, InputGesture, InputText, FlashlightSet, CameraSessionRequest, AudioSessionRequest, SafFolderGrant, DeviceWakeRequest.
- Windows target: StartWindowsSession, OpenScrcpyScreen, WindowsInputAction, LaunchAllowedWindowsApp, WindowsClipboardRequest, WindowsPowerAction.
- Shared tools: DeviceSnapshotRequest, DeviceSnapshot, FileTransferOfferV2, FileTransferChunkV2, FileTransferCompleteV2, MediaAssetOfferV2, MediaAssetChunkV2, CapabilityError, RepairAction.

### Mandatory design constraints
- Discovery messages are unauthenticated hints only and must never execute commands.
- Pairing must verify target identity/fingerprint out of band on both screens. Pairing is not consent for camera, microphone, accessibility or screen capture.
- Every operation is typed and capability-scoped. No arbitrary shell command, path execution, hidden media capture or lock-screen input.
- File/media transfer is size-limited, chunked, resumable where safe, SHA-256 verified, path/URI scoped and user-confirmed for destructive actions.
- Schema compatibility tests and explicit v1/v2 negotiation are required before adoption. Unknown versions/fields fail closed.