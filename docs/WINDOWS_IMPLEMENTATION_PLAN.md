# MARK 33 — Windows Companion Implementation Plan

**Owner:** ChatGPT  
**Product:** MARK 33 Companion for Windows  
**Android peer:** Coconut (Google AI Studio)  
**Repository:** thevloger2024/mark33  
**Status:** W0 source foundation is committed on agent/chatgpt/windows-foundation-v2 and proposed in a draft pull request. Rust/.NET build and real Windows/device verification remain NOT RUN because this environment lacks the required toolchains.

## 1. Chosen stack
- **C# / WPF / .NET 10 LTS** for desktop UI, system tray, logged-in user session and Windows-specific APIs. Use the latest .NET 10 servicing patch.
- **Rust stable 1.100.0** for core sidecar: protocol validation, state machines, diagnostics, reconnect policy and later ADB/scrcpy process supervision.
- **Python is not selected** for the shipped Windows runtime. It may be used for one-off dev scripts only.
- **IPC:** Rust is a child of the WPF host; bounded JSON Lines over redirected stdin/stdout. stderr is diagnostics only. No local TCP listener for internal IPC.

## 2. W0 implementation
- WPF disconnected dashboard, system-tray minimize/restore and explicit Exit.
- Rust core commands: health, capabilities, diagnostics and shutdown.
- Strict typed requests, 64 KiB bound, request ID validation and unknown-field/unknown-command rejection.
- C# child-process client with correlation IDs, timeouts, bounded shutdown and stdout/stderr draining.
- Initial Rust unit tests for valid/malformed/oversized requests, unknown fields/commands, health/shutdown dispatch and bounded line parsing.
- No ADB discovery, scrcpy execution, pairing, LAN listener, remote input, Firebase, camera/audio or wake functionality in W0. UI actions remain disabled.

## 3. Process boundary
WPF is the parent/supervisor and owns the user-facing lifetime. Rust core:
- reads one bounded request line;
- parses a typed request and validates command names and IDs;
- returns exactly one JSON response line per request;
- writes no non-protocol messages to stdout;
- writes diagnostics only to stderr;
- exits cleanly on an explicit shutdown request or stdin EOF.

No arbitrary shell command is accepted. Later ADB/scrcpy executables will be separate supervised child processes with timeouts, bounded output, cancellation and restart backoff.

## 4. Next phases
### W1 — Core process and device capability discovery
Add typed adapters around ADB version/device list; detect missing binary, unauthorized phone, offline phone and transport mismatch. Record tool provenance and validate executable path/hash. Do not initiate device control before explicit setup authorization.

### W2 — Screen sharing
Bundle official ADB Platform Tools and scrcpy into the Windows installer after license/provenance audit. Start scrcpy only for a selected authorized phone; observe process/frame health and degraded input. Provide one-click open/close and meaningful errors.

### W3 — Secure paired control channel
Implement device identity/mutual trust using reviewed cryptography aligned with docs/SHARED_PROTOCOL.md. Use Windows DPAPI/CNG protected storage; never store private keys in plaintext. Enforce expiry, nonce/sequence, allowlisted capabilities and protocol version.

### W4 — Persistent tray and local connection
Add the approved authenticated local LAN transport, restrict it to trusted networks/paired identities, and implement heartbeat/reconnect. Sleep, logoff and network loss must be reflected accurately.

### W5 — Phone-to-PC controls
Allowlisted Windows app launcher, remote keyboard/touchpad and supported media keys. Respect logged-in user session, UAC and secure desktop. Audit WoL/WoWLAN support and report unsupported states.

### W6 — Diagnostics and recovery
Structured redacted logs, correlation IDs, self-checks, repair hints, controlled recovery and no restart storm.

### W7 — Packaging and hardening
Self-contained WPF + Rust x64 sidecar. Bundle verified redistributable ADB/scrcpy. Code sign only with an owner-provided valid certificate. Complete tests, license review and ASUS target laptop verification.

## 5. Verification status
- GitHub tree/file ownership checks: PASS.
- Rust formatting/unit tests/Clippy: NOT RUN (rustc/cargo unavailable in this execution environment).
- .NET restore/build: NOT RUN (dotnet unavailable).
- PowerShell script: NOT RUN (pwsh unavailable).
- ASUS laptop and connected-phone tests: NOT RUN.
- Cargo.lock: not generated; first successful Cargo run must create and commit it before any reproducible release.

The W0 dashboard must show Disconnected / Not Configured unless a real paired phone session has been tested.
