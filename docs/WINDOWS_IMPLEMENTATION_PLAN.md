# MARK 33 — Windows Companion Implementation Plan

**Owner:** ChatGPT  
**Product:** MARK 33 Companion for Windows  
**Android peer:** Coconut (Google AI Studio owns android/**)  
**Repository:** thevloger2024/mark33  
**Status:** W0 source scaffold committed on agent/chatgpt/windows-foundation; compiler, Rust tests and Windows runtime verification are NOT RUN in this environment.

## 1. Chosen stack
- **C# / WPF / .NET 10 LTS** for desktop UI, system tray, logged-in user session and Windows-specific APIs. Use the latest .NET 10 servicing patch. Microsoft lists .NET 10 LTS and .NET 11 STS as active in December 2026; LTS is selected for the stable companion.
- **Rust stable** for the core sidecar: protocol validation, state machines, diagnostics, reconnect policy, and ADB/scrcpy child-process supervision.
- **Python is not selected** for the shipped Windows runtime. It may be used for one-off development scripts only.
- **IPC:** Rust is started as a child of the WPF host; use bounded JSON Lines over redirected stdin/stdout. stderr is reserved for diagnostics. This avoids opening a local TCP listener for internal IPC and keeps Rust process crashes isolated from the WPF process.

## 2. Process boundary
WPF is the parent/supervisor and owns the user-facing lifetime. Rust core:
- reads one bounded request line;
- parses a typed request and validates command names and IDs;
- returns exactly one JSON response line per request;
- writes no non-protocol messages to stdout;
- writes diagnostics only to stderr;
- exits cleanly on an explicit shutdown request or stdin EOF.

No arbitrary shell command is accepted. Later ADB/scrcpy executables will be separate supervised child processes of the core and will have timeouts, bounded output, cancellation and restart backoff.

## 3. Phase plan
### W0 — Repository and build foundation (source scaffold committed; verification pending)
- Create Windows project directories and solution.
- Create WPF shell with an honest Disconnected/Not Paired dashboard.
- Add tray behavior: minimize hides to tray; tray Open restores; tray Exit stops child processes.
- Add Rust core sidecar with health, capabilities, diagnostics and shutdown commands.
- Add C# client for sidecar startup, JSONL request/response correlation, timeouts and clean shutdown.
- Add Rust unit tests for parse/validation/dispatch and a PowerShell verification script.
- No ADB, scrcpy, remote commands, pairing or Firebase is enabled in W0.
- Current validation: GitHub file/tree checks pass. Rust formatting/tests/Clippy and Windows .NET Release build are NOT RUN because this execution environment has no Rust, .NET or PowerShell tools.
- Exit: Rust formatting/tests/lints and Windows .NET Release build pass; process lifecycle manually tested on Windows.

### W1 — Core process and device capability discovery
- Add typed adapters around ADB version/device list; detect missing binary, unauthorized phone, offline phone and transport mismatch.
- Store tool provenance and validate executable path/hash.
- Do not initiate device control before explicit setup authorization.

### W2 — Screen sharing
- Bundle official ADB Platform Tools and scrcpy into the Windows installer after license/provenance audit.
- Start scrcpy only for a selected authorized phone; observe process/frame health; detect degraded input.
- Provide one-click open/close UI and meaningful errors.

### W3 — Secure paired control channel
- Implement device identity and mutual trust using a reviewed cryptographic design aligned with docs/SHARED_PROTOCOL.md.
- Use Windows protected key storage (DPAPI/CNG); never store plain private keys.
- Enforce expiry, nonces/sequences, allowlisted capabilities and protocol version.

### W4 — Persistent tray and local connection
- Add local LAN listener only for the approved authenticated MARK 33 protocol (not internal WPF↔Rust IPC).
- Restrict to trusted profile/firewall rules and paired identities.
- Add heartbeat and bounded reconnect. Sleep, logoff and network loss must be reflected accurately.

### W5 — Phone-to-PC controls
- Allowlisted Windows app launcher, remote keyboard/touchpad and supported media keys.
- Use logged-in interactive user session APIs; respect UAC and secure desktop.
- WoL/WoWLAN capability audit; report unsupported states.

### W6 — Diagnostics and recovery
- Structured redacted logs, correlation IDs, self-checks, repair hints, controlled recovery and no restart storm.

### W7 — Packaging and hardening
- Self-contained WPF + Rust x64 sidecar.
- Bundle verified redistributable ADB/scrcpy tools.
- Code signing only when a valid owner-provided certificate is available; never fabricate a certificate/key.
- Full tests, license review, target laptop verification and private-use installer.

## 4. W0 exact deliverables
- windows/Mark33.Windows.sln
- windows/core/Cargo.toml, rust-toolchain.toml, src/main.rs, src/protocol.rs, src/service.rs
- windows/src/Mark33.Windows.App/Mark33.Windows.App.csproj
- WPF App/MainWindow XAML and code-behind
- CoreEngineClient.cs and typed IPC DTOs
- windows/scripts/verify.ps1
- Windows third-party notice, README and local .gitignore

Cargo.lock has not yet been generated because Cargo is unavailable in the current environment. The first successful Cargo resolution/test run must generate and commit Cargo.lock before a reproducible package/release.

The W0 dashboard must never claim a device is connected or a capability is ready unless a real test established it. With no phone paired, the correct state is Disconnected / Not Configured.
