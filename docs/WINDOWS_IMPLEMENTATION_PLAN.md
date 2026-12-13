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


## 6. W0 — Full execution plan (Windows foundation hardening)

**Execution branch:** `agent/chatgpt/w0-full-plan`  
**Scope:** Windows-only foundation. This phase does not discover or control an Android device and does not change the Android workspace, shared protocol, Firebase, or network listener configuration.

### W0 objective
Deliver a reliable, observable Windows desktop host that can start, supervise, communicate with, and stop its isolated Rust core without freezing or falsely reporting phone connectivity. The existing W0 scaffold is the starting point; this execution plan closes its verification and hardening gaps rather than replacing it.

### Work packages and exact ownership

| ID | Work package | Expected files (Windows-owned unless stated) | Acceptance evidence |
|---|---|---|---|
| W0-A | Baseline audit and reproducible toolchain | `windows/README.md`, `windows/core/rust-toolchain.toml`, `windows/core/Cargo.toml`, `windows/scripts/verify.ps1` | Rust/.NET versions pinned/documented; clean checkout instructions; Cargo.lock generated by successful Cargo resolution and committed |
| W0-B | Rust IPC contract hardening | `windows/core/src/protocol.rs`, `windows/core/src/service.rs` | Strict request schema; byte-bounded line reader including unterminated EOF lines; deterministic errors; no stdout noise; unit tests for malformed, oversized, unknown and valid requests |
| W0-C | Rust core service behavior | `windows/core/src/main.rs`, `windows/core/src/service.rs` | Health/capabilities/diagnostics/shutdown return truthful states; stdin EOF exits cleanly; shutdown is acknowledged once; errors go to stderr |
| W0-D | WPF process supervisor | `windows/src/Mark33.Windows.App/Services/CoreEngineClient.cs`, `CoreProtocolModels.cs` | Child process startup is bounded; request IDs correlate responses; response line size is bounded before unbounded allocation; malformed output fails pending calls visibly; stdout/stderr are drained; timeout/cancel/exit do not leak tasks or processes |
| W0-E | Desktop lifecycle and tray | `App.xaml`, `App.xaml.cs`, `MainWindow.xaml`, `MainWindow.xaml.cs` | Minimize and window-close hide to tray; explicit Exit performs bounded core shutdown; tray icon/menu are disposed; startup/core failure leaves UI usable and clearly degraded |
| W0-F | Diagnostics and truthful UI | Windows UI/services under `windows/src/Mark33.Windows.App/**` | UI distinguishes Core Ready, Core Unavailable, Phone Not Paired and Not Configured; never labels phone connected without a verified session; errors are actionable and redact sensitive data |
| W0-G | Automated verification | `windows/tests/**`, `windows/scripts/verify.ps1`, `windows/Mark33.Windows.sln` | Rust fmt/test/clippy/release build and .NET restore/release build run from one PowerShell command; tests cover protocol and process lifecycle; failures stop the script with non-zero exit |
| W0-H | Documentation and audit trail | `windows/README.md`, `docs/WINDOWS_IMPLEMENTATION_PLAN.md`, `docs/AI_CHANGELOG.md` | Setup, architecture, known limitations, exact commands and honest PASS/FAIL/NOT RUN results recorded; changelog appended, never rewritten |

### Detailed implementation sequence
1. Re-read the current branch head, ownership rules, current source, and existing tests. Do not assume prior generated code is correct.
2. Establish the pinned Rust and .NET toolchain expectations; ensure the verification script fails early with clear instructions if a toolchain is missing.
3. Harden Rust framing: enforce the 64 KiB limit while reading bytes (not only after parsing), handle CRLF and final EOF lines, and return deterministic structured errors without unbounded buffering.
4. Keep Rust dispatch allowlisted. W0 supports only `health`, `capabilities`, `diagnostics`, and `shutdown`; no shell, arbitrary process launch, device commands or network listener.
5. Harden the C# supervisor: serialize writes, correlate responses, bound each request, handle child exit, cancel pending requests, capture only redacted bounded diagnostics, and shut down with a deadline followed by a controlled process-tree termination fallback.
6. Harden WPF lifecycle: global dispatcher/task exception reporting, UI-safe status updates, minimize/close-to-tray, explicit Exit, and deterministic disposal. Do not make the app auto-elevate.
7. Add focused automated tests for protocol edge cases and process lifecycle using a fake helper where practical. Do not use a real phone or ADB in W0.
8. Make the UI truthful: core availability is not phone connectivity. Pairing, device, screen and remote-control actions remain disabled/not configured until their later phases.
9. Run the single verification script on a Windows x64 machine with the pinned toolchains. Commit Cargo.lock only after successful dependency resolution. Inspect the diff and generated files before commit.
10. Append this work batch to the canonical AI changelog and report the exact environment, commands, outcomes and unrun target-device checks.

### W0 explicit non-goals
- No ADB installation/discovery or device access.
- No scrcpy/native screen capture, camera, microphone, file transfer or hardware telemetry.
- No pairing keys, LAN listener, Firebase, cloud dependency or remote-control commands.
- No Wake-on-LAN, Windows app launching, keyboard injection or arbitrary shell.
- No installer/release claim and no assertion of crash-proof behavior.

### W0 release gate
W0 may be marked **verified** only after all of the following are PASS on Windows x64: Rust formatting, Rust unit tests, Clippy with warnings denied, Rust release build, .NET restore, .NET Release build, WPF launch/tray/exit smoke test, Rust helper startup/health/shutdown smoke test, and ownership/diff review. If any required check is unavailable, report W0 as **source implemented; verification pending**, not complete.

### Baseline findings from the current main branch
- Existing Windows W0 source and draft foundation were already merged to `main`; this task starts from that real baseline.
- Existing Rust tests cover core request parsing, command allowlisting, shutdown dispatch and bounded line parsing.
- Existing C# process client correlates requests and drains both redirected pipes, but its stdout uses `ReadLineAsync` before checking response length, so the check does not prevent a very large line allocation. Malformed JSON output is currently ignored until the request times out. These are W0 hardening targets.
- Existing WPF tray behavior is present. Global exception reporting and a dedicated automated .NET test project are not yet evidenced by the inspected tree.
- The repository currently contains a tracked root `.gradle/` cache directory. It is outside ChatGPT ownership and will not be edited or cleaned by this W0 task.
- The current environment used for this plan has not run Rust/.NET/PowerShell builds; those results remain NOT RUN until executed on the Windows laptop.
