# MARK 33 — Architecture

## 1. System boundary
Two installed applications communicate directly where possible:
- **Android Coconut:** Kotlin/Jetpack Compose app maintained by Google AI Studio. The current AI Studio workspace has its Android Gradle project at repository root (app/, settings.gradle.kts, gradle/ and related config); see its changelog entry. ChatGPT must not edit these files.
- **Windows MARK 33 Companion:** C#/.NET 10 LTS WPF app plus a Rust core sidecar, maintained by ChatGPT under windows/.

The Windows companion owns ADB and scrcpy processes. ADB authorization is separate from MARK 33 application-level pairing.

## 2. Windows stack and process boundary
- **C# / WPF / .NET 10 LTS:** native dashboard, system tray, logged-in Windows session, settings and Windows OS integration.
- **Rust stable 1.100.0 sidecar:** typed command validation, device/session state machine, capability reporting, diagnostics, bounded retry logic and later ADB/scrcpy process supervision.
- **Internal IPC:** WPF starts Rust as a child process and exchanges bounded JSON Lines over redirected stdin/stdout. stderr is reserved for diagnostics. Internal IPC does not open a listening TCP port.
- **Fault isolation:** Rust and ADB/scrcpy run outside the WPF UI process. A helper failure must be surfaced as offline/degraded status, not crash the UI. Restart must be bounded and must not form a restart storm.
- **Python:** not selected as a required packaged runtime. Python may be used for optional one-off development scripts, never as a production runtime dependency.

### WPF host
- Dashboard and connection status.
- Minimize-to-tray, restore and explicit Exit.
- Rust sidecar lifecycle and request correlation.
- Future user-session integrations: allowlisted application launch, keyboard/touchpad input, WoL and Windows-protected key storage.

### Rust core
- Strict JSON request schema and bounded input.
- Health, capabilities and diagnostics.
- Pairing/session state machine (future phase).
- Heartbeat and reconnect policy (future phase).
- ADB/scrcpy process orchestration (future phase).
- Structured, redacted error reporting.

## 3. Android modules
- Compose UI and navigation.
- Pairing and key management (Android Keystore).
- Connection client and protocol state machine.
- Setup wizard and capability registry.
- Dashboard data providers.
- Remote keyboard/touchpad command sender.
- Camera/audio capture coordinators, explicit permission/session management.
- Foreground/companion service as allowed by current Android version.
- File/media transfer with scoped storage.
- Diagnostics and local redacted logs.

Do not perform blocking I/O on the Android main thread. Use lifecycle-aware coroutines, bounded queues, structured cancellation and state-driven UI.

## 4. Pairing and connection
1. Owner starts pairing on one device.
2. Generate a short-lived random nonce/code and exchange public keys/identity fingerprints through QR or a manually confirmed code.
3. Confirm matching fingerprints on both screens.
4. Establish an authenticated encrypted session; store private keys in protected OS storage.
5. Use local LAN transport for MARK 33 commands and file transfer; keep USB/ADB as a separate screen-control transport.
6. Authorize every command against a capability and device identity; enforce timestamp/nonce/sequence replay checks.
7. Revoke and forget operations invalidate pairing, sessions and cached endpoints.

Use reviewed TLS/mTLS libraries and standard primitives; do not invent cryptography. Define protocol versioning, request IDs, timeouts, maximum payload sizes and explicit errors.

## 5. Screen sharing lifecycle
Windows starts bundled ADB, checks phone authorization and transport, launches official scrcpy, then confirms frame activity and requested controls. Android can send authenticated requests to Windows.
- Primary: scrcpy on Windows.
- Fallback: native MediaProjection with a visible, consented session; Android 14+ requires fresh consent for each new session.
- Recovery: ADB diagnostics/capture, reported as degraded mode.
- Failover is a state machine, not an unbounded retry loop.

## 6. Two-way commands
Phone to Windows: Wake packet, allowlisted app launch, text input, mouse/touchpad, supported media keys and confirmed power controls.
Windows to Phone: Screen view/control, permitted file operations, metrics, user-consented capture and media transfer.
No arbitrary shell command endpoint. All commands are typed, versioned, bounded and allowlisted.

## 7. Persistent operation
Android connection worker uses only an eligible service type and user-visible notification. Windows runs a tray host in the logged-in user session. Both use heartbeat, network-change notifications, jittered exponential backoff, cancellation and reconnection limits. Minimize is not disconnect. Force-stop, reboot, power loss, revoked permission, unsupported network wake or OS restrictions remain valid failure causes.

## 8. Local-first and Firebase
Direct LAN/USB control, telemetry and media stay local. Firebase is an optional future add-on for specifically approved metadata/configuration/notification needs; it is not a screen/audio/video relay or required control plane. No remote-control command should be accepted from an untrusted cloud document.

## 9. Runtime selection
- .NET 10 LTS is the Windows UI baseline; use the latest servicing patch and confirm target Windows compatibility.
- Rust 1.100.0 is pinned for the current core scaffold; upgrade only through a reviewed compatibility/dependency change.
- Pin NuGet and Cargo dependencies. Commit Cargo.lock after the first successful Cargo resolution/build.
- Do not adopt a preview toolchain without a recorded decision.

## 10. Resilience principles
- UI process remains responsive if Rust core, ADB or scrcpy fails.
- Every operation has cancellation, timeout, bounded retries and a user-readable failure state.
- Background loops have backoff and stop correctly on disposal.
- Validate payloads and file paths; prevent traversal and oversized messages.
- Do not silently swallow exceptions; redact secrets in logs.
- Use health states and recovery. Never fabricate telemetry or mark a device connected when heartbeat has expired.

## 11. Multi-target topology and platform adapters

### Common control plane
- Coconut uses the same role/session UI for Controller and Android Target/Host mode. A Windows Target is hosted by MARK 33 Companion.
- The controller connects to a selected target ID, authenticates the peer, fetches a fresh capability snapshot and constructs the tool UI from the target capability intersection.
- Shared semantic command IDs are adapted by the target platform. Android and Windows implementations stay isolated behind platform adapters; platform-specific permissions and unsupported states remain explicit.
- Target-side policy enforcement is authoritative. Every command is validated for target identity, session, capability scope, permission/consent, timestamp, sequence, payload bounds and confirmation.

### Android-to-Android transport
- Prefer trusted-LAN NSD/mDNS discovery then authenticated TLS to a target host endpoint.
- Add Wi-Fi Direct as a separate optional adapter. Add Wi-Fi Aware only after runtime hardware/API capability checks. BLE is discovery/proximity/bootstrap or low-bandwidth control only, not a default media stream.
- Discovery multicast never authenticates commands. No unauthenticated UDP command listener.
- Target Host uses a user-visible service/notification and graceful stop/revoke lifecycle. A target may be both controller and host; avoid loopback command routing and identity collisions.

### Target adapters
- Android: public APIs, AccessibilityService for explicitly enabled gestures, MediaProjection for consented screen capture, CameraX/Camera2/MediaRecorder, CameraManager torch, Storage Access Framework, telemetry providers and allowlisted app intents.
- Windows: Rust core + WPF host, authenticated LAN transport, ADB/scrcpy orchestration, allowlisted input/app/clipboard/file/power capabilities and protected DPAPI/CNG keys.
- Optional Bluetooth HID/IME adapters must be independent capabilities with hardware/API checks; do not claim a simulated tap is a physical cursor.

### Permissions and protected surfaces
- Accessibility must be manually enabled by the target user; gesture support is not universal.
- Android 14+ requires fresh MediaProjection consent for each capture session and the correct foreground service. Handle stop when the target locks or the system revokes projection.
- Camera and microphone use separate permissions/foreground conditions and visible target-side actions. SAF folder grants are per-folder and revocable.
- Do not bypass Keyguard/PIN/pattern/biometric, Windows sign-in, UAC or secure desktop. Wake is best-effort and screen-on does not imply unlock.
- Read docs/MULTI_DEVICE_ARCHITECTURE_PLAN.md for the full transport/state/acceptance design.