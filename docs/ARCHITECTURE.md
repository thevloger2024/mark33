# MARK 33 — Architecture

## 1. System boundary
Two installed applications communicate directly where possible:
- Android MARK 33 — Kotlin/Jetpack Compose app.
- Windows MARK 33 Companion — C#/.NET 10 LTS WPF app with system-tray/background host.

The Windows companion owns the ADB client and scrcpy host process. The Android app is the trusted mobile UI/controller and exposes phone-side Android APIs. ADB authorization is separate from MARK 33 mutual pairing.

## 2. Windows modules
- Presentation: WPF screens, tray menu, connection status, diagnostics.
- Host: Generic Host lifetime, startup-at-login option, background workers, cancellation.
- Domain/Core: device trust, capabilities, command policy, state machines.
- Infrastructure: ADB process manager, scrcpy process manager, LAN transport, Wake-on-LAN sender, Windows input/app-launch adapters, protected storage.
- Protocol: versioned message DTOs, validation, authentication, compatibility checks.
- Packaging: self-contained .NET application and installer containing approved ADB/scrcpy assets and licenses.

Risky external processes must run as child processes with bounded output, timeouts, cancellation, health checks and restart policy. They must not share the GUI process's crash fate.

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

Do not perform blocking I/O on the main thread. Use lifecycle-aware coroutines, bounded queues, structured cancellation and state-driven UI.

## 4. Pairing and connection
1. Owner starts pairing on one device.
2. Generate a short-lived random nonce/code and exchange public keys/identity fingerprints through QR or a manually confirmed code.
3. Confirm matching fingerprints on both screens.
4. Derive/establish an authenticated encrypted session; store private keys in protected OS storage.
5. Use a local LAN transport for MARK 33 commands and file transfer; keep USB/ADB as a separate screen-control transport.
6. Authorize every command against a capability and device identity; enforce timestamp/nonce/sequence replay checks.
7. Revoke and forget operations invalidate pairing, sessions and cached endpoints.

Use reviewed TLS/mTLS libraries and standard primitives; do not invent cryptography. Define protocol versioning, request IDs, timeouts, maximum payload sizes and explicit errors.

## 5. Screen sharing lifecycle
Windows starts the bundled ADB client, checks the phone's authorization and transport, launches bundled official scrcpy, then confirms frame activity and requested controls. Android can send a signed/authenticated request to Windows to open or close the screen session.
Primary: scrcpy on Windows.
Fallback: native MediaProjection capture with a visible, consented session; Android 14+ requires fresh consent for each new session.
Recovery: ADB diagnostics/capture, reported as degraded mode.
Failover is a state machine, not an unbounded retry loop.

## 6. Two-way commands
Phone → Windows: Wake packet, allowlisted application launch, text input, mouse/touchpad, supported media keys and confirmed power controls.
Windows → Phone: Screen view/control, permitted file operations, metrics, user-consented capture and media transfer.
No arbitrary shell command endpoint. All commands are typed, versioned, bounded and allowlisted.

## 7. Persistent operation
Android connection worker uses only an eligible service type and user-visible notification. Windows runs a tray host in the logged-in user session. Both use heartbeat, network-change notifications, jittered exponential backoff, cancellation and reconnection limits. Minimize is not disconnect. Force-stop, reboot, power loss, revoked permission, unsupported network wake or OS restrictions remain valid failure causes.

## 8. Local-first and Firebase
Direct LAN/USB control, telemetry and media stay local. Firebase is an optional future add-on for specifically approved metadata/configuration/notification needs; it is not a screen/audio/video relay or required control plane. No remote-control command should be accepted from an untrusted cloud document.

## 9. Windows framework decision
Use .NET 10 LTS as the conservative supported baseline, WPF for a native desktop/tray UI, and a Generic Host for background lifecycle. Microsoft currently lists .NET 10 as LTS through November 2028. Re-check the latest patch and the target Windows version at implementation time. Avoid upgrading to an STS runtime just because it is newer without an explicit compatibility decision.

## 10. Resilience principles
- UI process remains responsive if ADB/scrcpy child process fails.
- Every operation has cancellation, timeout, bounded retries and a user-readable failure state.
- Background loops have backoff and stop correctly on disposal.
- Validate network payloads and file paths; prevent traversal and oversized messages.
- Do not silently swallow exceptions; redact secrets in logs.
- Use health states and recovery. Never fabricate telemetry or mark a device connected when heartbeat has expired.
