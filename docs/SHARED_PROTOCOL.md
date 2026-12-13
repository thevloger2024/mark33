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
