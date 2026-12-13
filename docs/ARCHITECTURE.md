# MARK 33 — Architecture

## 1. System boundary
Two installed applications communicate directly where possible:
- Android Coconut — Kotlin/Jetpack Compose app, owned by Google AI Studio.
- Windows MARK 33 Companion — C#/.NET 10 LTS WPF shell plus a Rust core sidecar, owned by ChatGPT.

The Windows companion owns ADB and scrcpy processes. The Android app is the trusted mobile UI/controller and exposes phone-side Android APIs. ADB authorization is separate from MARK 33 mutual pairing.

## 2. Windows stack decision
- WPF / C# / .NET 10 LTS: native Windows UI, system tray, Windows session integration, startup/installer integration and OS-specific APIs.
- Rust stable: core sidecar for device/connection state machines, protocol validation, diagnostics, retry/backoff policies, and later ADB/scrcpy process orchestration.
- IPC: one Rust child process launched by the WPF host; bounded JSON Lines requests/responses over redirected stdin/stdout. stderr is diagnostics only. No listening TCP port is exposed by the core. Every request has a bounded size, request ID, timeout and typed command.
- Isolation: core process failure must not crash the WPF process. The WPF host detects exit, presents a useful offline state and may offer a bounded restart. Do not auto-restart in a tight loop.
- Python is not selected for the production Windows core; Rust is chosen for a compiled, strongly typed, low-level sidecar and testable state machines.

## 3. Windows modules
### WPF shell (windows/src/Mark33.Windows.App)
- Presentation: dashboard, status panels, settings and diagnostics.
- Host: application lifetime, startup-at-login option, tray integration and cancellation.
- Core client: manages the Rust process, JSONL IPC, pending requests and timeouts.
- Windows adapters: user-session app launch allowlist, keyboard/touchpad input where permitted, WoL and protected key storage.
### Rust core (windows/core)
- Typed IPC protocol and validation.
- Device identity/session state machine.
- Capability registry and truthful health status.
- Connection supervision, heartbeat and bounded exponential backoff.
- ADB/scrcpy orchestration in later phases, with each external tool isolated as a child process.
- Redacted structured diagnostics.
### Packaging
- Self-contained .NET WPF application plus matching Windows x64 Rust sidecar.
- Bundle official ADB/scrcpy binaries only after exact version, provenance, hash and redistribution terms are recorded.
- Include third-party notices. No manual separate tool installation for the end user where redistribution is permitted.

## 4. Android modules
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

## 5. Pairing and connection
1. Owner starts pairing on one device.
2. Generate short-lived random nonce/code and exchange public keys/identity fingerprints through QR or a manually confirmed code.
3. Confirm matching fingerprints on both screens.
4. Establish an authenticated encrypted session; store private keys in protected OS storage.
5. Use local LAN transport for MARK 33 commands and file transfer; keep USB/ADB as a separate screen-control transport.
6. Authorize every command against a capability and device identity; enforce timestamp/nonce/sequence replay checks.
7. Revoke and forget operations invalidate pairing, sessions and cached endpoints.

Use reviewed TLS/mTLS libraries and standard primitives; do not invent cryptography. Define protocol versioning, request IDs, timeouts, maximum payload sizes and explicit errors.

## 6. Screen sharing lifecycle
Windows starts bundled ADB, checks phone authorization and transport, launches official scrcpy, then confirms frame activity and requested controls. Android can send authenticated requests to Windows.
Primary: scrcpy on Windows.
Fallback: native MediaProjection with a visible, consented session; Android 14+ requires fresh consent for each new session.
Recovery: ADB diagnostics/capture, reported as degraded mode.
Failover is a state machine, not an unbounded retry loop.

## 7. Two-way commands
Phone → Windows: Wake packet, allowlisted app launch, text input, mouse/touchpad, supported media keys and confirmed power controls.
Windows → Phone: Screen view/control, permitted file operations, metrics, user-consented capture and media transfer.
No arbitrary shell command endpoint. All commands are typed, versioned, bounded and allowlisted.

## 8. Persistent operation
Android connection worker uses only an eligible service type and user-visible notification. Windows runs a tray host in the logged-in user session. Both use heartbeat, network-change notifications, jittered exponential backoff, cancellation and reconnection limits. Minimize is not disconnect. Force-stop, reboot, power loss, revoked permission, unsupported network wake or OS restrictions remain valid failure causes.

## 9. Local-first and Firebase
Direct LAN/USB control, telemetry and media stay local. Firebase is an optional future add-on for specifically approved metadata/configuration/notification needs; it is not a screen/audio/video relay or required control plane. No remote-control command should be accepted from an untrusted cloud document.

## 10. Framework versions
- .NET 10 LTS is the initial Windows UI target because it remains supported and is the current LTS line; use the latest servicing patch available at build time. Microsoft lists .NET 10 LTS and .NET 11 STS as supported in December 2026. Official support policy: https://dotnet.microsoft.com/en-us/platform/support/policy
- Rust stable is the initial core toolchain; pin the actual stable toolchain in the first Windows implementation commit. Rust Forge lists stable 1.100 in December 2026. https://forge.rust-lang.org/
- Do not adopt STS .NET or preview Rust toolchains merely because they have a higher number; record a compatibility decision first.

## 11. Resilience principles
- UI process remains responsive if Rust core, ADB or scrcpy child process fails.
- Every operation has cancellation, timeout, bounded retries and a user-readable failure state.
- Background loops have backoff and stop correctly on disposal.
- Validate network payloads and file paths; prevent traversal and oversized messages.
- Do not silently swallow exceptions; redact secrets in logs.
- Use health states and recovery. Never fabricate telemetry or mark a device connected when heartbeat has expired.
