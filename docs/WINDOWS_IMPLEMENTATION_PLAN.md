# MARK 33 — Windows Companion Implementation Plan

**Owner:** ChatGPT  
**Product:** MARK 33 Companion for Windows  
**Android peer:** Coconut (Google AI Studio)  
**Repository:** thevloger2024/mark33  
**Status (2026-12-15):** PR #92 WN-023 CI #207 PASS 82/82 + artifact 16882405040; PR #93 WN-024 CI #208 PASS 87/87 + artifact 16881392332; PR #94 WN-025 expected 92 scenarios, CI pending. WN-026 user-cancellable phone file transfers are implemented on WN-025 with five tests (97 total expected); PR/CI pending. Android/Coconut remains FROZEN.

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

**Execution branch:** `agent/chatgpt/w0-1-ipc-implementation`  
**Scope:** Windows-only foundation. This phase does not discover or control an Android device and does not change the Android workspace, shared protocol, Firebase, or network listener configuration.

### W0 objective
Deliver a reliable, observable Windows desktop host that can start, supervise, communicate with, and stop its isolated Rust core without freezing or falsely reporting phone connectivity. The existing W0 scaffold is the starting point; this execution plan closes its verification and hardening gaps rather than replacing it.

### Work packages and exact ownership

| ID | Work package | Expected files (Windows-owned unless stated) | Acceptance evidence |
|---|---|---|---|
| W0-A | Baseline audit and reproducible toolchain | `windows/README.md`, `windows/core/rust-toolchain.toml`, `windows/core/Cargo.toml`, `windows/scripts/verify.ps1` | Rust/.NET versions pinned/documented; clean checkout instructions; Cargo.lock generated by successful Cargo resolution and committed |
| W0-B | Rust IPC contract hardening | `windows/core/src/protocol.rs`, `windows/core/src/service.rs` | Strict request schema; byte-bounded line reader including unterminated EOF lines; deterministic errors; no stdout noise; unit tests for malformed, oversized, unknown and valid requests |
| W0-C | Rust core service behavior | `windows/core/src/main.rs`, `windows/core/src/service.rs` | Health/capabilities/diagnostics/shutdown return truthful states; stdin EOF exits cleanly; shutdown is acknowledged once; errors go to stderr |
| W0-D | WPF process supervisor | `windows/src/Mark33.Windows.App/Services/CoreEngineClient.cs`, `CoreProtocolModels.cs` | Child process startup is bounded; request IDs correlate responses; response line size is bounded before unbounded allocation; malformed output fails pending calls visibly; stdout/stderr are drained; outbound writes obey command deadlines; an incomplete/cancelled frame terminates the helper; timeout/cancel/exit do not leak tasks or processes |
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


## 7. W0.1 — Bounded IPC and core-process supervision

**Status:** Source implementation present on `agent/chatgpt/w0-1-ipc-implementation`; Windows execution verification pending.  
**Execution branch:** `agent/chatgpt/w0-1-ipc-implementation`  
**Parent:** W0, specifically the first vertical slice of W0-D and W0-G.  
**Purpose:** Make the WPF ↔ Rust process boundary safe under malformed, oversized, delayed, cancelled and abruptly terminated child-process behavior before adding device capabilities.

### 7.1 Outcome

The Windows host must exchange bounded JSON Lines with the Rust sidecar without unbounded line allocation, silent protocol failures, permanently pending requests or orphaned helper processes. A Rust-core failure must leave the WPF UI alive and display an accurate degraded state.

W0.1 is deliberately narrower than all of W0. It does not add device discovery, pairing, network transport or Android features.

### 7.2 Files in scope

| File / path | Planned action | Ownership |
|---|---|---|
| `windows/src/Mark33.Windows.App/Services/CoreEngineClient.cs` | Harden request writing, response dispatch, cancellation, child-exit and stop/dispose lifecycle | ChatGPT-owned |
| `windows/src/Mark33.Windows.App/Services/BoundedJsonLineReader.cs` | Add a fixed-buffer, byte-limited JSONL reader; preserve buffered bytes between lines | New, ChatGPT-owned |
| `windows/tests/Mark33.Windows.Tests/**` | Add focused unit/integration tests for framing and process supervision | New, ChatGPT-owned |
| `windows/tests/Mark33.Windows.Tests/Program.cs` | Self-host the deterministic fake child process and its regression scenarios | ChatGPT-owned |
| `windows/Mark33.Windows.sln` | Register test/helper projects if required by the selected test layout | ChatGPT-owned |
| `windows/scripts/verify.ps1` | Include test restore/run and keep fail-fast exit behavior | ChatGPT-owned |
| `windows/README.md` | Document the W0.1 verification command and known limitations | ChatGPT-owned |
| `docs/WINDOWS_IMPLEMENTATION_PLAN.md` | Maintain this plan and update status after implementation | Documentation maintainer |
| `docs/AI_CHANGELOG.md` | Append the factual work record after each completed batch | Documentation maintainer |

No Android-owned root file, `shared/**`, Firebase file/resource, installer, signing material or tracked root `.gradle/**` path is in scope.

### 7.3 Implementation sequence

**W0.1-A — Establish the IPC limits**
- Use the same 64 KiB maximum line size as the Rust request contract; enforce it in UTF-8 bytes, not UTF-16 character count.
- Serialize outgoing requests to UTF-8 bytes and reject oversized requests before writing to the child pipe.
- Keep one request per line and one response per line. Preserve the existing JSON field names and command allowlist; do not alter the shared phone↔Windows protocol.

**W0.1-B — Replace unbounded response-line reads**
- Stop using `StreamReader.ReadLineAsync()` as the framing boundary.
- Add a fixed-size buffered reader over the child stdout stream. It must retain bytes read beyond the current newline for the next call, without growing its internal buffer beyond the documented maximum plus delimiter handling.
- Detect an oversized line at the point the byte limit is crossed, before creating a string or JSON object from it.
- Support LF and CRLF, a final unterminated line at EOF, split reads, and valid multibyte UTF-8 characters that cross stream-read boundaries.
- Decode UTF-8 strictly. Invalid UTF-8, malformed JSON and oversized responses are protocol failures, not responses to ignore.

**W0.1-C — Make request completion deterministic**
- Register a pending request before writing; preserve unique request IDs and the existing serialized-write lock.
- Complete only the pending request whose response ID matches. A late response for an already-cancelled request must not complete a different request.
- On malformed JSON, invalid UTF-8, oversized output or unexpected stdout closure, fail all currently pending requests promptly with a typed protocol/transport exception. Do not leave them waiting for their individual timeout.
- On normal child exit, fail pending requests immediately and expose the real exit/transport state to the host.
- On caller cancellation or timeout, remove only that request from the pending map and release all temporary resources.

**W0.1-D — Close process lifecycle races**
- Serialize Start/Stop/Dispose lifecycle transitions so two callers cannot create or dispose competing child-process instances.
- Handle start failure and health-check failure with deterministic cleanup.
- Keep shutdown bounded: send the explicit `shutdown` request, close stdin, wait to the configured deadline, then use the existing controlled process-tree termination fallback if the process does not exit.
- Ensure cancellation during shutdown cannot silently skip cleanup. Disposal must be idempotent.
- Keep stdout and stderr continuously drained so neither redirected pipe can deadlock the child. Do not add automatic restart loops in W0.1.

**W0.1-E — Add a deterministic fake-core test harness**
The fake helper must support controlled modes without a real phone or ADB:
- normal request/response and request-ID correlation;
- delayed response and no-response timeout;
- malformed JSON and invalid UTF-8;
- response line just below the limit and one byte above the limit;
- LF, CRLF, EOF without a newline, split reads and split multibyte UTF-8;
- child exit before a response and stdout EOF while the process is still alive;
- stderr output larger than a typical pipe buffer;
- graceful shutdown and a helper that ignores shutdown so the timeout/kill path is exercised.

Tests must assert prompt failure, correct exception/state mapping, no cross-request completion, no pipe deadlock and no surviving helper process after shutdown. Avoid timing-only assertions where a deterministic synchronization signal can be used.

**W0.1-F — Verification and review**
- Add tests to the single Windows verification workflow.
- Run Rust formatting, Rust tests, Clippy with warnings denied and Rust Release build to ensure the existing sidecar contract remains intact.
- Run .NET restore, Release build and the new test suite.
- Run the fake-core smoke scenarios on Windows x64; verify helper exit and process cleanup.
- Inspect the final diff for ownership violations, unbounded reads, unbounded buffers, swallowed protocol errors, secrets and unrelated generated files.
- Record exact tool versions, commands and PASS/FAIL/NOT RUN outcomes in the changelog. Do not claim Windows verification when only source inspection was possible.

### 7.4 Acceptance criteria

W0.1 is accepted only when all applicable checks below pass:

1. Both inbound and outbound IPC lines are limited to 64 KiB in UTF-8 bytes before unbounded allocation or serialization output is written.
2. The reader handles LF, CRLF, EOF, split reads and UTF-8 boundary cases deterministically.
3. Malformed JSON, invalid UTF-8, oversized output, unexpected EOF and child exit fail pending requests promptly and visibly.
4. Concurrent requests cannot receive another request's response; cancelled requests cannot poison later requests.
5. Start, health-check failure, Stop and Dispose leave no orphaned Rust or fake-helper process.
6. The fake helper proves stdout and stderr are drained and shutdown remains bounded.
7. Rust and .NET build/test gates pass on Windows x64, and the diff passes ownership review.
8. The UI continues to report the core state only. It must not report a phone as paired or connected.

### 7.5 Explicit exclusions

- No changes to Rust request/response field names or `docs/SHARED_PROTOCOL.md`.
- No ADB, scrcpy, USB, Wireless Debugging, phone pairing, LAN listener or remote-control feature.
- No Firebase, cloud relay, telemetry upload, auto-elevation or arbitrary command execution.
- No Android app edits, root workspace cleanup, package-wide formatting or dependency upgrades unrelated to tests.
- No installer/release claim and no assertion of crash-proof behavior.

### 7.6 Failure containment and rollback

- Keep the implementation in small commits on the dedicated ChatGPT branch.
- If a test reveals a protocol incompatibility, stop and preserve the last known-good IPC contract; do not “fix” it by changing shared fields without coordinated approval.
- If the new test harness or reader destabilizes the WPF app, revert only the W0.1 implementation commit(s), not the earlier W0 plan or unrelated Android work.
- Keep the dashboard in a truthful degraded/disconnected state when the helper is unavailable.
- Do not merge W0.1 until all required Windows checks are green and the final diff has been reviewed.

### 7.7 Baseline risks confirmed before W0.1 implementation

- `CoreEngineClient` currently reads stdout with `ReadLineAsync()` and checks the length only after the entire line has been materialized.
- Malformed JSON is currently ignored, leaving matching requests to fail later by timeout rather than reporting a protocol fault.
- C# outgoing JSON is not currently checked against the Rust 64 KiB request limit before writing.
- The process client does not yet expose an explicit child-exit event path that immediately fails outstanding requests.
- Before implementation, the solution contained only the WPF app project; the implementation branch now adds the console regression harness.
- This planning pass did not run Rust, .NET, PowerShell or target-device tests. All such results remain **NOT RUN**.


### 7.8 W0.1 implementation batch — source status

**Status:** Source changes are present on the ChatGPT implementation branch. **Windows build and runtime verification are NOT RUN.** This is not a W0.1 verified/release claim.

Implemented in the current source batch:
- Added `BoundedJsonLineReader`: fixed 4 KiB stream-read buffer; strict UTF-8 decoding; 64 KiB line-content cap; LF/CRLF handling; EOF final-line support; buffered-byte preservation.
- Added `BoundedJsonBufferWriter`: fixed serialization capacity with a small bounded serializer scratch allowance; rejects any final request exceeding 64 KiB before the request is written to the child pipe.
- Hardened `CoreEngineClient`: serialized writes; unique request correlation; malformed/invalid/oversized response failure; child-exit notifications; bounded raw stderr draining; cancellation-safe shutdown cleanup; bounded process-tree termination; serialized start/stop lifecycle; faulty stdout helper termination.
- Added a no-third-party-package Windows x64 regression runner with 20 scenarios. It launches its own apphost as a fake core helper and covers framing, UTF-8, 64 KiB request/response limits, concurrent startup/request correlation, child exit, malformed output, stderr pressure, timeout recovery, cancelled stop, forced shutdown and real WPF tray lifecycle.
- Updated the solution and `windows/scripts/verify.ps1` to restore/build the complete .NET solution and execute the regression runner after Rust fmt/test/Clippy/Release checks. The script checks Rust 1.100.0 and .NET 10, and uses `--locked` after the first Cargo lockfile is generated.
- Added app-wide dispatcher/domain/task exception reporting and bounded local fault records that contain only timestamp, source and exception type. Hardened tray/menu disposal and the asynchronous startup/shutdown event paths.
- Added a WPF smoke-test startup mode that verifies core health, visible main window, minimize-to-tray, restore-from-tray, and explicit clean exit. The regression runner launches the actual Release companion EXE and checks its exit code.
- Corrected Rust JSONL framing to allow a maximum-size request with CRLF while still rejecting a payload above the 64 KiB contract.
- Added a one-second orderly process-exit grace period after stdout EOF, then fail/terminate a helper that closes stdout but remains alive. Added a corresponding fake-core scenario.
- Added `.github/workflows/windows-w0.yml` to execute the same verification gate on a Windows x64 GitHub-hosted runner with Rust 1.100.0 and .NET 10.

Files changed in this implementation batch:
- `.github/workflows/windows-w0.yml`
- `windows/global.json`
- `windows/src/Mark33.Windows.App/Services/BoundedJsonLineReader.cs`
- `windows/src/Mark33.Windows.App/Services/BoundedJsonBufferWriter.cs`
- `windows/src/Mark33.Windows.App/Services/CoreEngineClient.cs`
- `windows/src/Mark33.Windows.App/Services/DiagnosticLog.cs`
- `windows/src/Mark33.Windows.App/Properties/AssemblyInfo.cs`
- `windows/src/Mark33.Windows.App/App.xaml.cs`
- `windows/src/Mark33.Windows.App/MainWindow.xaml.cs`
- `windows/core/src/service.rs`
- `windows/tests/Mark33.Windows.Tests/Mark33.Windows.Tests.csproj`
- `windows/tests/Mark33.Windows.Tests/Program.cs`
- `windows/Mark33.Windows.sln`
- `windows/scripts/verify.ps1`
- `windows/README.md`
- `docs/WINDOWS_IMPLEMENTATION_PLAN.md` and `docs/AI_CHANGELOG.md`

Verification status:
- Source and ownership review: in progress; no ownership violation is intended.
- Rust formatting/tests/Clippy/release build: **NOT RUN** in this execution environment.
- .NET restore/Release build and 20 fake-core/WPF scenarios: **NOT RUN** in this execution environment.
- PowerShell script execution and ASUS laptop smoke test: **NOT RUN**.
- POCO pairing/device tests: not in W0.1 scope and **NOT RUN**.
- Dependency/package changes: none; the .NET regression runner uses no added NuGet packages.

Next gates:
1. Complete final source/diff review and merge the remaining follow-up only after the owner has a chance to review.
2. Run `.\windows\scripts\verify.ps1` on Windows x64 with the pinned Rust 1.100.0 MSVC toolchain and .NET 10 SDK.
3. Commit `windows/core/Cargo.lock` only after successful first Cargo resolution.
4. Fix every actual compiler/test failure before calling W0.1 verified.


### 7.9 Windows CI feedback and SDK selection correction

The first Windows x64 GitHub Actions attempt successfully installed Rust 1.100.0 and .NET 10.0.405, but the hosted image also had .NET 11.0.100 preinstalled. Because the .NET SDK resolver was invoked from the repository root without a scoped global.json, dotnet --version selected 11.0.100 and the verification script correctly stopped before compiling. This was an SDK-selection/configuration failure; it was not a C# compiler or test failure.

Correction applied:
- Added windows/global.json with minimum SDK 10.0.100 and rollForward: latestFeature, keeping the selection scoped to the Windows subtree rather than changing root Android/Google AI Studio workspace behavior.
- Updated windows/scripts/verify.ps1 to run the Rust release build first (so the Rust core is available for WPF content-copy), then enter windows/** before selecting the .NET SDK and running restore/build/tests.
- The next CI attempt must prove that SDK 10 is selected and continue through Rust fmt/tests/Clippy/Release, .NET Release build and all 22 combined fake-core/WPF scenarios.

**CI status:** first attempt failed at SDK selection; remediation committed to the implementation branch; rerun pending.


## 8. W0 work-package status snapshot

This status separates code presence from runtime verification. A source file or test case being present does not count as a passing build or device test.

| Work package | Source status | Verification status / remaining gate |
|---|---|---|
| W0-A — toolchain and reproducibility | Rust 1.100.0 pin, Windows-scoped .NET 10 SDK selection, fail-fast PowerShell verification and Linux/Windows workflows are present. | windows/core/Cargo.lock is absent; locked Cargo tests/Clippy/Release and full verification remain NOT RUN. |
| W0-B — Rust IPC framing | Bounded 64 KiB JSONL framing, UTF-8 handling, request correlation and bounded input/output validation are implemented. | Rust fmt/test/Clippy/Release have no completed successful current run; local test attempt stopped before test execution due missing MSVC link.exe. |
| W0-C — Rust core behavior | Allowlisted health/capabilities/diagnostics/shutdown, EOF exit and stderr error reporting are implemented. | Core startup/health/shutdown runtime smoke, Rust unit tests and Release checks remain NOT RUN. |
| W0-D — WPF process supervisor | Bounded requests, cancellation, deadlines, child exit notifications, subscriber exception containment, helper shutdown and 23 fake-core scenarios are in source on main. | .NET Release build and all 23 fake-core/WPF scenarios remain NOT RUN. |
| W0-E — desktop lifecycle and tray | WPF dashboard, global exception hooks, minimize/restore/tray and explicit Exit lifecycle are in source. | WPF build, automated launch/minimize/restore/exit smoke and ASUS target-laptop smoke remain NOT RUN. |
| W0-F — diagnostics and truthful UI | Refreshable core diagnostics/capabilities and a bounded redacted Copy safe summary are in source; disconnected/unpaired states remain truthful. | Verify XAML/C# build, clipboard/report behavior and redaction on a real Windows x64 host; NOT RUN. |
| W0-G — automated verification | PowerShell gate and active GitHub Actions workflow define Ubuntu and Windows x64 jobs. | Main runs #57, #61 and #65 failed with null steps/logs; no compiler/test command is evidenced. Runner/dispatch cause remains UNCONFIRMED. |
| W0-H — audit trail | README, implementation plan, safety rules and append-only AI changelog are maintained. | Keep recording exact PASS/FAIL/NOT RUN results; no installer/release until all W0 gates pass. |

**Overall W0 state:** W0 source is present on `main`, but **verification remains pending**. Main runs #57, #61 and #65 all failed before runner steps/logs, so they provide no build/test result. The local Cargo test attempt stopped before tests because MSVC `link.exe` was unavailable. The cause of hosted-runner allocation remains UNCONFIRMED. No installer, EXE release, phone discovery or remote-control functionality is claimed by W0.

### 7.10 Windows CI result — Rust formatting gate

The first verification attempt after .NET SDK selection was corrected reached the Rust formatting gate and failed at `cargo fmt --all -- --check`. The pinned Rust 1.100.0 formatter reported style-only differences in `windows/core/src/protocol.rs` and `windows/core/src/service.rs` (import ordering, line wrapping and one extra blank line); no compilation or unit-test stage was reached in that attempt.

Correction applied:
- Re-formatted only the two Windows-owned Rust core files touched by W0.1, matching the pinned Rust 1.100.0 formatter output.
- No behavior, protocol fields or dispatch semantics were changed in this formatting-only correction.
- The updated Windows verification run must now continue through Rust tests, Clippy, Release build, .NET restore/build and all 22 fake-core/WPF scenarios.

**CI status:** formatting failure identified and corrected in PR #9; next Windows x64 run pending. W0.1 remains **verification pending** until the complete gate passes.


### 7.11 Latest CI runner-allocation blocker

The PR #9 workflow now has two independent jobs:
- `linux-source-check` on `ubuntu-latest` for Rust formatting/tests/Clippy/Release and a Windows-targeted .NET Release cross-build.
- `windows-x64` on `windows-2022` for the full PowerShell gate, fake-core process tests and actual WPF tray lifecycle smoke test.

Latest Actions run `49119238666` reported both jobs as failed before runner allocation:
- Ubuntu job `151096488372`: `runner_id=0`, zero steps, no runner name.
- Windows job `151096488611`: `runner_id=0`, zero steps, no runner name.
- GitHub did not provide job logs because neither job started on a runner. Therefore this run executed no Cargo, .NET or PowerShell command and cannot be counted as a source failure or success.

Earlier assigned Windows run `49117826510` did execute setup and reached `cargo fmt --all -- --check`; it failed on style-only diffs in the two Windows-owned Rust files. Those files have since been corrected to the formatter output. The latest runner-allocation failure means that correction has not yet been confirmed by a completed build.

**Current blocker:** GitHub Actions hosted-runner assignment/access for this repository. The available connector can inspect and rerun workflows but cannot inspect or change repository/owner Actions billing or enablement settings. Check the repository's GitHub **Settings → Actions → General** and the account's **Billing / Actions minutes** for hosted-runner availability. Do not make the repository public just to work around this.

Next gates:
1. Resolve hosted-runner availability or provide an accessible Windows x64 runner.
2. Require the Ubuntu job to pass Rust tests/Clippy and Windows-targeted .NET compile.
3. Require the Windows job to pass the full 22-scenario regression runner, including the WPF tray smoke test.
3. Require the Windows job to pass the full 23-scenario regression runner, including the WPF tray smoke test.
4. Run the same verification on the owner's ASUS Windows x64 machine and record the exact PASS/FAIL results.
5. Only then continue the W1 ADB adapter and later pairing/screen-control phases as release-bound features; do not describe W0 as complete merely because source files exist.


### 7.12 Post-merge CI checkpoint — PR #10 and retry of main run #25

- PR #10 was merged on 2026-12-13 at 14:34:15 UTC (20:04:15 IST). Its two changed files were `.github/workflows/windows-w0.yml` (two additional documentation paths under the pull-request filter) and `docs/WINDOWS_IMPLEMENTATION_PLAN.md` (W0 status text). It did not change Windows application source, Android source, shared contracts or dependencies.
- PR-branch Actions run #24 (`49122215806`) and post-merge main run #25 (`49122237482`) both ended in failure before runner allocation. Each run had two jobs (Ubuntu and Windows); both jobs reported `runner_id=0`, an empty runner name and zero steps.
- The owner-facing job details for main run #25 are [Ubuntu job](https://github.com/thevloger2024/mark33/actions/runs/49122237482/job/151105940082) and [Windows job](https://github.com/thevloger2024/mark33/actions/runs/49122237482/job/151105940239). No Cargo, .NET, PowerShell or WPF test command ran in that attempt.
- The failed jobs from run #25 were re-run. The retry jobs again reported `runner_id=0`, zero steps, null logs URLs and no downloadable job logs. Re-running did not restore runner allocation.
- This execution environment has no local `cargo`, `rustc`, `dotnet` or `pwsh`; a local build/test result cannot be claimed here.
- **Current blocker:** GitHub-hosted runner allocation/access. The available GitHub connection can inspect workflow runs and retry failed jobs but cannot inspect or change owner billing or Actions enablement settings. Check personal account **Settings → Billing and plans → Usage/Budgets**, payment status, and repository **Settings → Actions → General**. Confirm the runner policy allows GitHub-hosted Ubuntu and Windows runners. Do not make this private repository public as a workaround.
- The exact root reason (quota/payment, Actions policy, or GitHub-side dispatch issue) is not confirmed because the annotations are not exposed through the available repository connection and job logs do not exist. Do not state that billing is definitely the cause until the annotation/settings confirm it.
- **W0 remains unverified.** Do not release an EXE/installer or advance into release-bound W1 ADB work until the full W0 gate executes and passes. After CI passes, run the same verification and tray/exit smoke test on the ASUS laptop.



### 7.12 W0 follow-up — deadline-aware outbound IPC writes

**Problem found during source audit:** the C# supervisor serialized each request into a bounded buffer, but wrote the frame using `CancellationToken.None`. If the Rust helper stayed alive but stopped reading stdin, a sufficiently large request could block the WPF caller indefinitely despite the command timeout.

**Correction proposed on branch `agent/chatgpt/w0-bounded-write-timeout`:**
- Pass the linked request/deadline token to the JSON bytes write, newline write and flush.
- If cancellation occurs while a frame is being written, terminate the Rust helper process tree and wait for its exit before releasing the IPC write lock. This prevents a partial JSONL frame from being interpreted as the start of a later request.
- If the input pipe fails mid-write, terminate the helper as well and fail all pending requests with a transport error.
- Preserve normal request timeout behavior after a complete frame has been sent; a slow response alone does not terminate a healthy helper.
- Add one fake-core regression scenario: helper answers the initial health check, then intentionally stops reading stdin; a maximum-sized subsequent request must time out and the helper must be terminated. The suite count is 20 in this follow-up branch.

**Files changed in the proposed follow-up:**
- `windows/src/Mark33.Windows.App/Services/CoreEngineClient.cs`
- `windows/tests/Mark33.Windows.Tests/Program.cs`
- `windows/README.md`
- `docs/WINDOWS_IMPLEMENTATION_PLAN.md`
- `docs/PROJECT_PLAN.md`
- `docs/AI_CHANGELOG.md`

**Verification:** source/diff inspection only. This environment does not provide `cargo`, `rustc`, `dotnet` or `pwsh`; the new test and all existing W0 tests are **NOT RUN** here. GitHub hosted-runner allocation remains blocked, so do not call the new code or 20-scenario suite verified until a real Windows x64 run passes. ASUS target-laptop testing remains NOT RUN.

**Safety:** no Android/Coconut source, `shared/**`, Firebase, login/auth, signing material, package dependencies or GitHub settings changed.

### 7.13 Post-merge checkpoint — PR #12 outbound IPC write deadline fix

- PR #12 (`fix(windows): enforce deadlines for blocked IPC writes`) merged to `main` on 2026-12-13 at 15:04:31 UTC (20:34:31 IST). Merge commit: `6649774643bac893147d50bcdda83a85cc72d7cb`.
- The merged change passes the linked request/deadline token through outbound JSON, newline and flush writes. If an in-flight frame is cancelled or the pipe fails, the helper process tree is terminated before releasing the serialized write path, preventing a partial JSONL frame from being reused. A fake-core regression scenario was added for a helper that stops reading stdin. The main-branch source now contains 20 scenarios.
- Main push run #30 (`49125366153`) failed. Its two jobs were the Ubuntu source-check and Windows x64 verification jobs. A rerun of failed jobs was accepted by GitHub, but attempt 2 also failed. Latest job IDs: Ubuntu `151117305877`; Windows `151117306197`. The job response contains no step records (`steps: null`), and log downloads returned 404; therefore no Cargo/.NET/PowerShell/WPF test pass can be inferred from this run.
- The cause of the hosted workflow failure remains unconfirmed. The available GitHub connection cannot inspect account billing/Actions settings or the hidden dispatch annotations. Do not claim that billing, payment, source compilation or a code defect is the cause without evidence.
- Local toolchains (`cargo`, `rustc`, `dotnet`, `pwsh`) are unavailable in this execution environment. Rust formatting/tests/Clippy/Release, .NET restore/build, the 20-scenario suite, PowerShell verification and ASUS target-laptop smoke test remain **NOT RUN** here.
- **Release gate:** W0 remains unverified. Do not create or publish a Windows installer/EXE or treat W1 ADB work as release-bound until the complete CI verification and ASUS laptop checks pass.
- Scope: no Android/Coconut source, `shared/**`, Firebase, login/auth, signing material, package dependencies or GitHub settings changed in this post-merge documentation correction.

### 7.14 Owner laptop verification attempt — Cargo unavailable in PowerShell

- On 2026-12-13, the owner ran `.\windows\scripts\verify.ps1` from `C:\Users\amanp\Downloads\mark33` in Windows PowerShell.
- The script stopped at its early prerequisite guard (line 23): `Rust/Cargo is required. Install the pinned Rust 1.100.0 MSVC toolchain before building MARK 33.`
- This confirms that PowerShell could not discover the `cargo` command in that terminal session. It does **not** establish whether rustup is absent or merely missing from PATH; that must be checked separately.
- No Rust formatter, Rust unit test, Clippy, Rust Release build, .NET restore/build, or W0 fake-core test ran in this attempt. The .NET prerequisite was not reached.
- Next action: install/repair rustup on the ASUS Windows host, ensure `%USERPROFILE%\.cargo\bin` is in PATH, then install the exact project-pinned `1.100.0` toolchain with `rustfmt` and `clippy`. Verify `cargo +1.100.0 --version` and `rustc +1.100.0 --version` before rerunning the full verification script.
- If Rust later reports a missing linker, install Visual Studio C++ desktop build tools / the MSVC x64 toolset and Windows SDK. Do not change the repository's pinned Rust version to work around a missing local prerequisite.
- Result: **verification attempt stopped at prerequisite detection; application build/tests NOT RUN**. No source-code compilation failure is evidenced by this output.

### 7.15 Rustup WinGet installer failure — recovery path

- On 2026-12-13, the owner ran `winget install --id Rustlang.Rustup --exact --source winget`.
- WinGet found Rustup 1.29.3 and downloaded the x64 MSVC `rustup-init.exe`; WinGet reported that the installer hash was successfully verified. The package install then failed with installer exit code `1`.
- Follow-up PowerShell checks confirmed `rustup`, `cargo` and `rustc` were still not discoverable. The MARK 33 verification script therefore stopped again at the Cargo prerequisite guard; no compilation or tests ran.
- The exact cause of rustup-init exit code `1` is **not known** from the captured output because installer diagnostics were not included. Do not attribute it to PATH, MSVC prerequisites or an existing Rust install without further evidence.
- Recovery procedure: use the official Rustup Windows x64 installer directly and preserve its full console output. Bootstrap Rustup with `-y --default-host x86_64-pc-windows-msvc --default-toolchain none --profile minimal`; then use Rustup to install the exact repository-pinned `1.100.0` toolchain with `rustfmt` and `clippy`. Add `%USERPROFILE%\.cargo\bin` to the current shell PATH and verify the shim executables before rerunning the W0 script.
- Keep the MSVC ABI. If compilation later reports that `link.exe` or Windows SDK libraries are absent, install the supported Visual Studio C++ build tools and Windows SDK; do not switch the project to GNU to bypass that prerequisite.
- Result: Rustup installation still **NOT INSTALLED / NOT VERIFIED** on the owner laptop; W0 build and tests remain **NOT RUN**.

### 7.16 Rustup install blocked by default Cargo directory permissions

- On 2026-12-13, the owner ran the official Rustup Windows x64 installer from PowerShell. Rustup printed the MSVC prerequisite warning, then failed with: \`could not create bin directory: 'C:\Users\amanp\.cargo\bin': Access is denied. (os error 5)\`.
- The installer returned exit code \`1\`. No \`rustup.exe\`, \`cargo.exe\` or \`rustc.exe\` was created at the expected default Cargo bin path. The owner then re-ran version checks and the verification script; those failed because the tools remained unavailable. The final "Rust toolchain installation completed" echo in the pasted session was reached after an earlier caught/continued PowerShell error and is not evidence of successful installation.
- The failure is now localized to creating/writing the default \`%USERPROFILE%\.cargo\bin\` directory. The transcript does not establish why Windows denied that operation (ACL, existing path state, security software or another cause); do not reset permissions or delete that folder without inspecting it.
- Safer next attempt: use dedicated user-local paths under \`%LOCALAPPDATA%\MARK33\Rust\`, set both \`CARGO_HOME\` and \`RUSTUP_HOME\` as current-user environment variables before launching rustup-init from the same PowerShell session, verify the custom Cargo directory is writable, and install the MSVC host without a default toolchain. Rustup's documentation supports custom \`CARGO_HOME\` and \`RUSTUP_HOME\`; its Windows issue discussion notes that environment-variable scope/process inheritance matters.
- Add the custom \`CARGO_HOME\bin\` directory to the user PATH only after the Rustup installer and toolchain installation succeed. Preserve MSVC target \`x86_64-pc-windows-msvc\`; install Visual Studio C++ build tools only if the later compile/link step reports missing MSVC prerequisites.
- Result: Rustup and the pinned toolchain remain **NOT INSTALLED / NOT VERIFIED** on the owner laptop. W0 compile/test gates remain **NOT RUN**.
### 7.17 Owner laptop verification — pinned Rust installed; .NET 10 SDK missing

- On 2026-12-13, the owner successfully bootstrapped Rustup using a custom writable home under %LOCALAPPDATA%\MARK33\Rust, avoiding the access-denied default %USERPROFILE%\.cargo\bin location.
- Rustup and its toolchain were installed at the custom paths. The owner added the custom Cargo bin path to the current-user PATH and verified all three commands were discoverable: rustup.exe, cargo.exe, and rustc.exe.
- Direct pinned-version checks passed: rustc +1.100.0 --version returned rustc 1.100.0 (0ef1bc386 2026-11-09); cargo +1.100.0 --version returned cargo 1.100.0 (3acc79c0c 2026-11-05).
- Rustup's toolchain installer initially printed 'installed - (timeout reading rustc version)', but the subsequent direct rustc +1.100.0 and cargo +1.100.0 invocations both succeeded. Treat the direct version checks as evidence that the pinned compiler and Cargo can run; do not claim any project build/test has passed.
- The owner then reran .\windows\scripts\verify.ps1. It passed the script's Rust/Cargo command-discovery guard and stopped at line 27 because the .NET 10 SDK command was not discoverable.
- The script checks both Rust/Cargo and .NET prerequisites before invoking cargo fmt; therefore no Rust formatting, Rust tests, Clippy, Rust Release build, .NET restore/build, or 20-scenario W0 fake-core/WPF tests ran in this attempt.
- Next action: install the Microsoft .NET 10 SDK (not just the runtime). The project contains windows/global.json with SDK 10.0.100 and rollForward latestFeature; install a current .NET 10 SDK, reopen PowerShell so PATH refreshes, and confirm .NET 10 is selected from the windows directory before rerunning the verification script.
- Result: Rust 1.100.0 command verification PASS; .NET 10 prerequisite MISSING; project verification and all build/tests NOT RUN.
### 7.18 Owner laptop verification — .NET SDK installed but CLI not found in current shell

- On 2026-12-13, the owner installed Microsoft .NET SDK package `Microsoft.DotNet.SDK.10` through WinGet. WinGet reported version `10.0.405`, successful hash verification, and `Successfully installed`.
- In the same already-open Windows PowerShell process, `dotnet --list-sdks`, `dotnet --version` and the MARK 33 verification script could not discover the `dotnet` command.
- The verification script therefore stopped at its .NET SDK prerequisite guard (line 27). No Rust formatting, Rust unit tests, Clippy, Rust Release build, .NET restore/build, or 20-scenario fake-core/WPF test ran in this attempt.
- This is consistent with the current process having an old PATH snapshot from before the WinGet installation, but the actual executable location must still be checked. Microsoft documents the normal x64 Windows install location as `%ProgramFiles%\dotnet` and lists `dotnet.exe` and SDK folders there.
- Next action: inspect `C:\Program Files\dotnet\dotnet.exe`; invoke that executable directly with `--list-sdks`; verify it lists SDK `10.0.405`; prepend its directory to the current PowerShell process PATH; from the repository `windows` directory, confirm `dotnet --version` resolves to .NET 10 under `windows/global.json`; then rerun the root `windows/scripts/verify.ps1`.
- Avoid reinstalling the SDK or changing `windows/global.json` unless the expected executable or SDK is genuinely absent. Do not change system-wide PATH manually if a new PowerShell process already inherits the installer-updated PATH.
- Result: WinGet SDK install report PASS; current PowerShell dotnet command discovery FAIL; actual SDK executable and .NET 10 CLI version NOT YET VERIFIED; application build/tests NOT RUN.

### 7.19 W0 local-core diagnostics action — source proposal

- Owner request: continue useful Windows application work without asking the owner to install more build tools at this point. The owner explicitly asked to defer the Visual Studio C++ Build Tools installation and requested that Windows app development continue.
- Scope remains W0. No W1 ADB, scrcpy, USB discovery, pairing, LAN listener or remote-control functionality is introduced.
- Dashboard change on `agent/chatgpt/w0-core-diagnostics-ui`: the Diagnostics quick action becomes a real refresh button. It requests the existing allowlisted Rust `diagnostics` command with a 3-second deadline and displays only the current core fields: connection, pairing, screen-engine configuration and active child-process count.
- The button stays disabled until the Rust core health check reports ready. It is disabled while a refresh is in progress and after shutdown begins. Errors are logged through the existing redacted diagnostic logger and shown as a user-facing status; no raw stderr or request payload is exposed.
- The existing WPF lifecycle smoke-test path is extended to assert that the fake/real core diagnostics snapshot reports disconnected and not paired before tray lifecycle checks.
- Documentation and source changes do not change `docs/SHARED_PROTOCOL.md`, Android/Coconut sources, dependencies, Firebase, login/auth or signing material.
- Owner laptop evidence from 2026-12-13: `cargo fmt --all -- --check` **PASS**. `cargo test --all-targets` stopped with exit code 101 while compiling Rust dependencies because `link.exe` was not found. This is a missing MSVC linker prerequisite; the Rust unit tests did not execute. Clippy, Rust Release build, .NET restore/build, 20 WPF regression scenarios and ASUS UI testing are **NOT RUN**. The owner requested that further build-tool installation be paused for now.
- Result: diagnostics UI source proposal only; build/runtime verification is **NOT RUN**. W0 remains source implemented, verification pending. No EXE/installer release is claimed.
- Next gate: continue only W0-safe UI/diagnostic work while preserving the current protocol and truthful disconnected status. Before marking W0 verified or making W1/device-control work release-bound, all required Windows build/tests and ASUS smoke checks must pass.


### 7.21 W0 capability visibility — source proposal

- Sprint target: make the current desktop foundation more useful without moving into W1 while W0 verification is blocked.
- The Diagnostics card now queries the existing allowlisted `diagnostics` and `capabilities` core commands in parallel, each with a 3-second timeout.
- It displays the core's current device-control configuration and up to 12 bounded capability names. The UI never infers that an attached phone exists or that device control is operational.
- The WPF lifecycle smoke path now asserts the expected `deviceControl: not_configured` state and the presence of `core.diagnostics` in the capability report.
- No new Rust command, shared protocol field, external process, dependency, ADB, scrcpy, pairing, network listener or remote-control feature is introduced.
- Verification remains **NOT RUN** for this increment because MSVC `link.exe` is absent on the owner laptop and hosted Actions jobs still fail before runner steps. XAML/C# compile and WPF smoke assertions are unverified.


## W0 follow-up — recoverable core startup — 2026-12-13

### Objective
Let the owner recover the local Windows Rust helper from the desktop UI when the executable is absent, startup fails, or health reports a non-ready state, without asking them to close/reopen the app.

### Implementation boundary
- Add a retry action to the existing Windows Core Engine card.
- Retry uses only the existing supervised local child process: bounded stop of an existing helper, a fresh start, health verification and diagnostics refresh.
- Do not add device discovery, ADB, scrcpy, pairing, network listeners, Android changes or shared protocol changes.
- Extend the WPF lifecycle smoke test to verify helper stop/start recovery and a fresh diagnostics snapshot before tray lifecycle assertions.

### Verification
Source/static review only for this proposal. Windows XAML/C# Release build, Rust tests/Clippy/build, WPF smoke tests and ASUS laptop test remain **NOT RUN** until a Windows x64 verification run reaches its steps. A new hosted Actions run must be inspected for actual runner step records; a failed job with null steps/logs is not a code test result.


## W0 follow-up — unexpected core process exit recovery — 2026-12-13

- The C# core supervisor publishes a process-exit notification to the WPF host.
- If the Rust helper exits outside an intentional retry/shutdown, the desktop dashboard clears stale version/diagnostics, reports **Core engine stopped**, disables diagnostics refresh and exposes **Retry core startup**.
- Intentional retry and application shutdown suppress the stopped-state notification to avoid showing a false failure during normal lifecycle transitions.
- The WPF smoke flow stops the local helper while the app remains open, verifies the exit notification and retry UI, then starts the helper again and verifies health/diagnostics before tray lifecycle tests.
- This remains W0 local process recovery only. It adds no ADB, scrcpy, pairing, network listener, device control or shared protocol change.
- Verification remains **NOT RUN** until a Windows x64 runner/laptop executes the complete quality gate. Latest main Actions run #43 had no step/log records; local Cargo tests stopped before test execution because `link.exe` was unavailable.


## W0 follow-up — unexpected exit event regression coverage — 2026-12-13

- Added scenario 21 to `windows/tests/Mark33.Windows.Tests/Program.cs`: a fake helper passes startup health, then exits with code 17 after receiving a later command.
- The test subscribes to `CoreEngineClient.ProcessExited`, verifies exactly one event carrying the child exit code, verifies the pending IPC request fails promptly, and verifies the stopped process is no longer reported as running.
- README and active W0 suite-count statements are updated to 21 scenarios. Historic changelog entries retain their original counts because those counts were accurate when recorded.
- Verification for this increment is **NOT RUN**. Windows x64 .NET build and fake-core suite still require an executable Windows runner; previous hosted jobs had null steps/logs, while owner-local Cargo tests stopped before tests because `link.exe` was unavailable.


## 7.22 W0 regression — notification subscriber exception containment

- Added the 22nd deterministic fake-core scenario to `windows/tests/Mark33.Windows.Tests/Program.cs`.
- The test deliberately registers a `CoreEngineClient.ProcessExited` subscriber that signals entry and then throws an `InvalidOperationException`, matching a failing UI notification/listener.
- It verifies the pending IPC command still completes as the expected `IOException`, the event message retains the helper exit code, the test process survives the notification callback and the helper is no longer running.
- Scenario 21 now allows a short callback-settling interval before asserting exactly one process-exit notification, avoiding an immediate count check racing a second callback.
- `windows/README.md`, active Project Plan status and the W0 verification table now describe 22 proposed PR-branch scenarios while `main` remains at 20.
- Source review confirms the existing `CoreEngineClient` dispatch wraps event invocation in a catch block after failing pending requests. No production supervisor behavior or shared protocol changed in this increment.
- Verification is **NOT RUN**. The PR #24 Windows x64/.NET/Rust gates and the 22-scenario suite still require an actual runner execution; recent hosted attempts have no recorded steps/logs. ASUS target-laptop smoke remains NOT RUN.
## W0 follow-up — safe local diagnostics summary — 2026-12-13

### Objective
Give the owner a simple way to copy a bounded, shareable Windows-core support summary from the dashboard without exposing machine-specific paths, raw exception text, local log contents or device data.

### Implementation
- Added **Copy safe summary** beside the existing local diagnostics refresh action.
- The action stays disabled until a fresh diagnostics response is received and is disabled again while refreshing or when the Rust core exits.
- The report contains only the core status/version, the current disconnected/pairing/screen-engine snapshot, active child-process count, device-control state and at most 12 capability names.
- Every dynamic field is length-bounded. Values containing control characters or path/email-style separators are replaced with a redaction marker; the report does not read or attach the local fault log.
- Clipboard failures are caught, logged through the existing redacted logger and shown as a safe UI message.
- Added regression coverage for path redaction, control-character/injected-line rejection and the total report-size bound.

### Files
- `windows/src/Mark33.Windows.App/Services/DiagnosticReportFormatter.cs`
- `windows/src/Mark33.Windows.App/MainWindow.xaml`
- `windows/src/Mark33.Windows.App/MainWindow.xaml.cs`
- `windows/tests/Mark33.Windows.Tests/Program.cs`
- `windows/README.md`
- `docs/WINDOWS_IMPLEMENTATION_PLAN.md`
- `docs/AI_CHANGELOG.md`

### Verification and release boundary
- Source/static review only. The new formatter test is **NOT RUN**; the full 22-scenario suite, WPF/XAML/.NET Release build, Rust fmt/test/Clippy/Release build and ASUS laptop smoke test are **NOT RUN** in this environment.
- Latest main Actions run #51 (`49137428480`) ended with both jobs failing before any runner steps were recorded (`runner_id=0`, empty runner name, no steps). This provides no source-compilation or test result; the runner/dispatch cause remains unconfirmed.
- No dependency, shared protocol, Android/Coconut source, ADB/scrcpy, pairing, LAN listener, Firebase, auth, signing material or release configuration changed.
- W0 remains **source implemented; verification pending**. Do not begin release-bound W1 device discovery or claim an EXE/installer until the required Windows x64 gates pass.


### PR #25 initial hosted verification dispatch — 2026-12-13

- PR #25 workflow run #52 (`49138129289`) ended in failure before either job ran a step. The Ubuntu source-check job (`151156544591`) and Windows x64 job (`151156544871`) both reported `runner_id=0`, an empty runner name and no step records.
- No compiler, formatter, unit test, Clippy, WPF smoke test or packaging command is evidenced as having executed. The hosted runner/dispatch cause remains **UNCONFIRMED**; this is not evidence of a source-code build failure.
- PR #25 remains Draft. The 22-scenario suite and all W0 Windows x64 quality gates remain **NOT RUN**.

## Latest merged W0 checkpoint — PR #25 / PR #28 / main run #57 — 2026-12-13

- PR #25 (safe diagnostics summary/copy and redaction-bound regression coverage) merged into main at b4c1d083233debb898da8f67c8f122ff682118a1. This supersedes the earlier checkpoint above that described PR #25 as Draft.
- PR #28 (process-exit subscriber exception containment) merged into main at c097ae8a46f9d5af02148eefe4e26139d7336ae3.
- The current main Windows fake-core/WPF regression harness contains **23 scenarios**. The added scenario checks that a throwing ProcessExited notification subscriber is contained and does not crash the process or suppress pending-request failure handling.
- The dashboard Copy safe summary report remains bounded and excludes raw logs, raw exception text, machine/user names, filesystem paths, phone data and secrets.
- Main push Actions run #57 (49140639935) failed in both jobs. Both job records have steps: null and logs_url: null; no formatter, compiler, test or packaging command is evidenced as having executed.
- W0 remains **source implemented; verification pending**. Hosted runner/dispatch cause remains **UNCONFIRMED**. Rust fmt/test/Clippy/Release, .NET/WPF Release build, all 23 scenarios and ASUS laptop smoke tests remain **NOT RUN**.
- No Android/Coconut source, shared protocol, Firebase, authentication, signing material, dependencies, ADB/scrcpy integration, pairing, LAN listener or release configuration changed in PRs #25/#28.

## W0 CI runner-allocation audit — main run #57 — 2026-12-13

- Workflow: `.github/workflows/windows-w0.yml` is present and GitHub reports it as **active**. It defines two GitHub-hosted jobs: `ubuntu-latest` and `windows-2022`; the workflow file and repository Actions settings were not changed in this audit.
- Main push run #57: `49140639935`, triggered by merge commit `c097ae8a46f9d5af02148eefe4e26139d7336ae3` at 17:28:29 UTC (22:58:29 Asia/Kolkata).
- Windows x64 job `151164511508` and Ubuntu job `151164511959` both started and completed within about three seconds, but each reports `runner_id=0`, an empty `runner_name`, `steps=[]` and `logs_url=null`.
- No checkout, toolchain setup, formatter, compiler, unit test, PowerShell gate, WPF smoke test or packaging command is evidenced as having executed. This is **not** a source-code build/test failure.
- Public service check: GitHub Status at `https://www.githubstatus.com/?date=now` reported **All Systems Operational**, Actions **Operational**, and no incidents reported for December 13, 2026. This public status snapshot does not reveal private repository/account-specific quotas or runner-allocation policy, and cannot by itself identify the cause.
- Root cause remains **UNCONFIRMED**. Do not attribute the failures to billing, repository settings, workflow YAML or source compilation without supporting evidence. Do not change GitHub Actions settings, add a self-hosted runner or install more tools as an unapproved workaround.
- Current source state: PR #28 has merged the throwing-`ProcessExited`-subscriber containment regression; main contains 23 scenarios. Rust tests/Clippy/Release, .NET Release build, all 23 scenarios and ASUS smoke remain **NOT RUN**.
- Next gate: obtain account/repository-specific runner availability evidence or GitHub Support guidance, then run the existing workflow unchanged and require real step/log records before interpreting build/test results.

## W1+ Android-to-Windows target workflow — coordinated with multi-device plan

**Status: PLAN ONLY — W0 verification is still pending; no phone pairing, LAN listener, ADB discovery, scrcpy launch or remote input is currently implemented.**

### Target architecture
- Windows Companion is the Windows Target/Host. WPF owns user-session UI/tray; Rust core owns typed state, authenticated protocol handling, device/permission capability reporting and supervised child processes.
- Coconut is the Android Controller. It discovers or scans a Windows pairing offer, verifies identity/fingerprint, establishes an authenticated encrypted session and requests only explicitly granted target capabilities.
- The Windows host reports a capability snapshot; do not display controls for unsupported or unconfigured features as Ready.
- Bundle official ADB Platform Tools and official scrcpy components only after exact version, license, checksum, provenance and redistribution notices are reviewed.

### W1 — host discovery and authenticated pairing
1. First pass W0 quality gate on a real Windows x64 runner or the ASUS host; do not rely on jobs with no step/log records.
2. Implement a user-visible Windows pairing server and transport on the existing architecture; no unauthenticated UDP command listener.
3. Add short-lived pairing offer, QR/code verification, mutual identity check, OS-protected key persistence, mTLS or equivalent reviewed secure channel, replay/expiry and Revoke/Forget controls.
4. Add protocol compatibility tests; any multi-target message additions require coordinated v2 proposal approval in docs/SHARED_PROTOCOL.md.

### W2 — ADB and scrcpy host adapter
- Validate official bundled ADB/scrcpy assets at startup. Check USB or paired Wireless Debugging authorisation, device identity, platform version and tool integrity.
- Start scrcpy as a bounded supervised child process. Verify frame activity and input independently; handle process exit, stale frames, transport loss, user cancellation and bounded restart.
- Keep ADB diagnostics/recovery marked Degraded; never represent screenshot recovery as full video/input.

### W3 — shared capabilities and Windows tools
- Implement target-adapter reports for screen, pointer/keyboard, scroll, clipboard, files, allowlisted app launch, telemetry, wake and confirmed power actions.
- Windows security boundaries remain: active signed-in user session, no UAC/secure-desktop/sign-in bypass, no arbitrary shell, allowlisted app launch, explicit clipboard/file confirmation.
- Camera/microphone access on Windows is a separate opt-in capability with visible OS privacy indicators and a separate review.

### W4 — Android Controller end-to-end QA
- Test POCO M6 5G Android 15 to ASUS Windows x64: pairing, USB, Wireless Debugging, screen view, input, clipboard, file transfer, disconnect/reconnect, helper crash and trust revoke.
- Test target sleep/wake only if BIOS/NIC/router support is confirmed; show Unsupported where not available.
- Run complete Rust/.NET/WPF suite and target hardware smoke tests before calling the Windows app complete or preparing an installer.

All W1+ work is gated on W0 verification and coordinated protocol design. This plan does not authorise production installer release or Class Hub APK publication.
## Latest CI checkpoint — PR #30 / run #61 — 2026-12-13

- PR #30 merged the W0 run #57 runner-allocation audit and updated this plan. Its own Actions run #61 (`49141383288`) also failed before recorded steps/logs in both jobs.
- Both job records returned `steps: null` and `logs_url: null`; no compiler, test or packaging command is evidenced. Root cause remains unconfirmed.
- W0 remains **source implemented; verification pending**. The 23 regression scenarios are present in source but have not been run successfully.
- The multi-device W1 plan is recorded above. Do not begin release-bound host transport/control implementation until W0 verification passes and the coordinated protocol proposal is approved.

## 8. W0 PR #34 static-audit correction — completed and merged

- Base: `main` commit `2657157dfb49c25b11993e084ad4dc041cfce996`; implementation branch `agent/chatgpt/w0-pr34-test-fix`.
- Static review of the merged `windows/tests/Mark33.Windows.Tests/Program.cs` found the new `ExitNotificationHandlerFailureAsync` test starts an unnecessary `ProcessExited` lambda and then declares the counter / subscribes a second handler inside that lambda. This leaves the event registration structurally malformed and prevents the intended regression test from being valid.
- The test runner also still prints a stale `22/22` summary immediately before the correct `23/23` summary although 23 scenarios are registered.
- Planned source correction: declare the notification counter before a single `ProcessExited` subscription, retain the existing throwing-handler assertions, and remove only the obsolete `22/22` summary line.
- Exact files: `windows/tests/Mark33.Windows.Tests/Program.cs`, this plan, and `docs/AI_CHANGELOG.md` (append-only).
- No production Windows runtime logic, Android/Coconut files, shared protocol, authentication, Firebase, signing material, dependencies, CI workflow/settings or deployments will change.
- Verification target: inspect the resulting method and test registration/summary statically. .NET/Rust build and all 23 scenarios remain NOT RUN unless an actual runner provides step/log evidence. Main run #65 and its failed-job retry both returned runner ID 0, empty steps and no logs; W0 remains unverified.
- Rollback: revert only the isolated test-harness correction commit; preserve the already-merged W0 implementation and the prior APK/Windows state.
- **Execution result:** The correction is present on `main` through PR #40 (merge commit `b96aa1663cf88971cb72fa78f6dcf7ef898bca50`). Static read-back confirms 23 registrations, one correctly scoped `ProcessExited` subscriber and only the 23/23 summary. CI run #71 did not allocate runners, so this is a source correction, not a tested W0 pass.
## Latest Windows W0 verification checkpoint — main run #65 — 2026-12-13

- Main push workflow run #65 (`49143968248`) failed in both Windows x64 and Rust/.NET compile jobs.
- Both jobs returned `steps: null` and `logs_url: null`; no checkout, formatter, compiler, unit-test, PowerShell, WPF smoke or packaging command is evidenced as having executed.
- This is not evidence of a source compile/test failure. Hosted runner allocation/dispatch cause remains **UNCONFIRMED**.
- W0 remains **source implemented; verification pending**. All 23 regression scenarios and the full Windows x64 gate remain **NOT RUN**.
- Do not claim the Windows application is complete or prepare a release installer until the existing workflow executes real steps and all required gates pass.

## 10. W0 PR #34 static-audit correction — scoped implementation plan

- Base: `main` commit `f8911c72d74b61d8dc0a9d2af0e0e37f5c0aa9c2`; implementation branch `agent/chatgpt/w0-pr34-test-fix-latest-main`.
- Static review of the merged `windows/tests/Mark33.Windows.Tests/Program.cs` found the new `ExitNotificationHandlerFailureAsync` test starts an unnecessary `ProcessExited` lambda before declaring its counter and registering the intended handler. This leaves the event-handler regression test structurally malformed.
- The runner also contains an obsolete `22/22` summary immediately before the correct `23/23` summary even though 23 scenarios are registered.
- Planned correction: declare the notification counter at method scope before one `ProcessExited` subscription; preserve the throwing-handler assertions; remove only the stale `22/22` summary line.
- Exact files: `windows/tests/Mark33.Windows.Tests/Program.cs`, this plan and `docs/AI_CHANGELOG.md` (append-only).
- Verification: static read-back only. .NET/Rust builds, all 23 scenarios, PowerShell verification and ASUS smoke tests remain NOT RUN. Main run #65 and PR runs #68/#69 returned runner ID 0, empty steps and no logs; no source test output is available. Root cause remains unconfirmed.
- Do not change Android/Coconut source, APK, shared protocol, Windows runtime code, authentication, Firebase, signing material, dependencies, Actions workflow/settings, Class Hub or production deployments.
- Rollback: revert only this isolated test-harness patch; preserve the current main branch and known-good APK/Windows state.

## Latest W0 verification checkpoint — PR #40 merged / main run #71 — 2026-12-13

- PR #40 merged the W0 process-exit test-handler and `23/23` summary correction to `main` at merge commit `b96aa1663cf88971cb72fa78f6dcf7ef898bca50`.
- Static read-back of `windows/tests/Mark33.Windows.Tests/Program.cs` confirms 23 registered scenarios, one `ProcessExited` subscription in the throwing-subscriber test, the counter declared before that subscription, and only the `23/23` summary line. This is not runtime test evidence.
- Main push run #71 (`49144785198`) failed in both jobs: `151177790107` (Rust/.NET compile job) and `151177790564` (Windows x64 job). Both report `runner_id=0`, empty `steps` and `logs_url=null`; neither a runner nor a source command is evidenced.
- Subsequent checks: PR run #70 (`49144761093`) jobs `151177709311` and `151177709625`, and PR run #72 (`49144882763`) jobs `151178103755` and `151178104106`, also failed with null step/log records. No workflow step ran in either job.
- Across the 100 most recent Actions records returned on 2026-12-13, no successful run was present. The Windows W0 workflow definition remains active and has both `ubuntu-latest` and `windows-2022` standard runner labels.
- Next diagnostic must use the exact run-summary annotation. If it names billing/usage, inspect account-level included compute, payment method and budget; do not raise a budget or enable paid usage without the owner's explicit approval. If billing is clean or the annotation is missing, open a GitHub Support request with runs #65/#68/#69/#70/#71/#72 and the affected job IDs.

- PR run #68 (`49144523637`) and concurrent PR run #69 (`49144693566`) showed the same pre-runner failure pattern. PR #38 was closed as a duplicate of merged PR #40.
- A runner-allocation/billing/policy issue is plausible but **not confirmed**. Inspect the run summary annotation and owner account Actions usage/spending controls using [GitHub Actions billing documentation](https://docs.github.com/en/actions/concepts/billing-and-usage); if no annotation or usage issue explains it, contact [GitHub Support](https://support.github.com/contact) under Actions. Do not infer that Rust/.NET source failed.
- W0 remains **source correction merged; verification pending**. Keep W1 device discovery, installer and release claims gated on successful real builds/tests and ASUS smoke tests.


## 11. Windows README scenario-count documentation correction — planned

- Baseline: `main` commit `8233dfe2d2fe5b7934cd53dca4edb945ebc5586c`; isolated branch `agent/chatgpt/w0-readme-23-scenario-doc-fix`.
- Static audit found `windows/README.md` contains two consecutive descriptions of the same W0.1 regression harness: one obsolete paragraph says 22 scenarios and the following paragraph correctly says 23.
- Current `windows/tests/Mark33.Windows.Tests/Program.cs` has 23 registered `Run(...)` calls and prints the `23/23` summary. This is source inspection only, not test execution.
- Planned files: `windows/README.md` (remove only the obsolete duplicate 22-scenario paragraph), this plan (record the scoped correction), and `docs/AI_CHANGELOG.md` (append work evidence).
- No source/runtime code, Android/Coconut files or APK, shared protocol, auth/Firebase, signing, dependencies, Actions workflow/settings, production deployment or release artifact will change.
- Verification: read-back of the exact paragraph and 23 registered scenarios; compilation/tests remain **NOT RUN** because hosted jobs have no runner steps/logs and no local Windows executor is attached to this task.
- Rollback: revert this documentation-only PR; no application behavior or user data is affected.


## 12. W0 process-exit subscriber isolation — implementation prepared; verification pending

- Baseline: main commit `d2b244921d48c6770f69bc0bec31f795739f0c5b`; isolated branch `agent/chatgpt/w0-isolate-process-exit-subscribers`.
- Static finding in `windows/src/Mark33.Windows.App/Services/CoreEngineClient.cs`: the `ProcessExited` multicast delegate is invoked inside one surrounding try/catch. If an earlier subscriber throws, .NET stops invoking the rest of that delegate list; the catch contains the exception but does not notify later subscribers.
- Implemented on this isolated branch: snapshot the event delegate, invoke each `Action<string>` subscriber individually, and log/contain each subscriber exception without preventing later subscribers from running.
- Regression coverage updated in the existing `ExitNotificationHandlerFailureAsync` scenario: an intentionally throwing first subscriber is followed by a second observer; the scenario asserts the later observer receives exactly one notification and the pending command fails safely. Total scenario count remains 23.
- Exact files: `windows/src/Mark33.Windows.App/Services/CoreEngineClient.cs`, `windows/tests/Mark33.Windows.Tests/Program.cs`, this plan and append-only `docs/AI_CHANGELOG.md`.
- No Android/Coconut source or APK, shared protocol, Firebase/Auth/login, signing, dependency versions, workflow YAML/settings, deployment, production release or user data will change.
- Static verification: source and regression-test read-back **PASS**; diff scope is limited to the two planned Windows files plus this plan and changelog. Actual .NET/Rust builds and all 23 scenarios remain **NOT RUN** until a runner or ASUS Windows host executes `windows/scripts/verify.ps1`.
- Rollback: revert only this isolated Windows event/test patch; retain the W0 source baseline and current Coconut APK.


## 13. Current W0 checkpoint — PR #43 merged / main run #78 — 2026-12-14

- PR #43 merged to `main` at `a5e4debb714d867cebbbb3aea9e7aed114173fa4`. It changes only the Windows-owned `CoreEngineClient` process-exit notification dispatch, extends the existing throwing-subscriber regression scenario so a later observer must still be notified exactly once, and updates the plan/changelog. The harness remains at 23 scenarios.
- PR #42 also merged at `d2b244921d48c6770f69bc0bec31f795739f0c5b`, removing the duplicate stale 22-scenario paragraph from `windows/README.md`.
- Latest main push Actions run #78 (`49150638741`) failed before runner allocation. Jobs `151196485267` (Windows x64) and `151196485562` (Rust tests + Windows-targeted .NET compile) both report `runner_id=0`, empty `steps` and no job logs. No source compile, test or PowerShell command is evidenced as having started.
- Recent PR/branch runs #75 (`49147180081`), #76 (`49147201653`) and #77 (`49147377126`) show the same pre-runner failure pattern. Each failed check exposes one annotation in check-run metadata, but the annotation body cannot be retrieved through the current connected GitHub interface. The specific runner/dispatch/billing/policy cause remains **UNCONFIRMED**.
- No Actions budget, billing method, repository visibility, workflow YAML/settings, runner configuration, branch protection or production settings were changed. No retry was started as part of this checkpoint.
- Static read-back of the merged Windows implementation and test confirms per-subscriber isolation is present and 23 test registrations remain. This is **static review only**, not runtime proof.
- Rust fmt/tests/Clippy/Release, .NET Release build, all 23 fake-core/WPF scenarios, PowerShell verification and ASUS smoke remain **NOT RUN**. The current agent container has no `rustc`, `cargo`, `dotnet` or `pwsh` executable.
- Next required gate: run `windows/scripts/verify.ps1` on the ASUS Windows x64 host and capture its full output. W1 ADB/device transport, installer and release remain blocked until all Windows gates and ASUS smoke pass.
- Scope: this checkpoint is documentation-only. No additional application source, Android/Coconut APK, shared protocol, auth/Firebase, signing, dependencies or deployment changed.


## Latest W0 verification retry — PR #44 run #79 attempt 2 — 2026-12-14

- Action: re-ran the failed jobs from PR #44 workflow run #79 (`49151062413`) as attempt 2 at 2026-12-14 11:45 IST.
- Result: the retry completed with `failure` before runner allocation. Windows x64 job `151436821595` and Rust/.NET job `151436821867` both report `runner_id=0`, an empty `steps` array and no job logs.
- Interpretation: no checkout, PowerShell, formatter, compiler, unit-test, WPF smoke or packaging step is evidenced as having started. This is not a source build/test failure. The exact GitHub dispatch/account policy cause remains **UNCONFIRMED** because the check-run annotation is not available through the connected GitHub interface.
- W0 remains **source implemented; verification pending**. Rust format/tests/Clippy/Release, .NET Release build, all 23 fake-core/WPF scenarios and ASUS target-laptop smoke remain **NOT RUN**. Do not start W1 ADB/scrcpy/device transport or release work until the full existing W0 gate passes.
- No source code, Android/Coconut files or APK, shared protocol, workflow YAML/settings, runner configuration, billing/payment/budget, signing, deployment, installer or release artifact changed. Only the existing PR verification retry and documentation status update were performed.
- Next gate: the owner must inspect the run-summary annotation in GitHub Actions and account-level Actions usage/policy, or run `windows/scripts/verify.ps1` on the ASUS Windows x64 host after the MSVC `link.exe` prerequisite is available. Do not enable paid usage or raise budgets without explicit approval.
- Rollback: this is documentation-only; revert the note if it becomes obsolete. No application behavior or user data is affected.


## Confirmed GitHub Actions billing block — run #81 — 2026-12-14

- Owner-provided annotations for workflow run #81 (`49225889733`) show the same explicit error on both jobs: **“The job was not started because recent account payments have failed or your spending limit needs to be increased. Please check the 'Billing & plans' section in your settings.”**
- Affected jobs: Rust tests + Windows-targeted .NET compile (`151438085381`); Windows x64 · Rust + .NET + W0.1 fake-core tests (`151438084999`). Both were stopped before a runner started (`runner_id=0`, no executed steps or logs). The workflow therefore did not run a compiler, test, or packaging command. This confirms an account-level GitHub billing restriction; it is not evidence of a code failure.
- Run #80 (`49225736713`) and run #79 (`49151062413`, attempt 2) also failed before runner allocation. Their earlier annotations were not yet visible to the project maintainer, so the current explicit cause is sourced from the owner-provided run #81 annotation.
- The annotation gives two possible billing conditions but does not tell us which is active: (1) a declined/past-due recent payment/account billing lock, or (2) an Actions budget/spending limit. Do not guess or increase a limit automatically.
- Owner action: open [personal-account Billing & Licensing](https://github.com/settings/billing). Review the payment information/current balance first. If an overdue/declined payment appears, resolve that through GitHub's payment flow and confirm the account unlock. Then open **Budgets and alerts** and inspect any account-wide or repository-scoped **Actions** budget and whether “Stop usage when budget limit is reached” is enabled. Only set/change a budget amount after choosing an acceptable spending cap. GitHub's personal-account budget steps are documented at [Setting up budgets](https://docs.github.com/en/billing/how-tos/set-up-budgets); troubleshooting a billing lock is covered by [Unlocking a locked account](https://docs.github.com/en/billing/how-tos/troubleshooting/locked-account).
- Once the billing condition is visibly resolved, re-run failed jobs on a new or latest workflow run. Do not alter workflow YAML, add a self-hosted runner, remove checks, change repository visibility, or mark W0 passed to bypass the restriction.
- Current quality result: source-level 23-scenario harness exists; actual Rust format/tests/Clippy/Release, .NET Release build, all 23 runtime scenarios, PowerShell verification and ASUS smoke remain **NOT RUN** until a runner starts and commands complete successfully.
- Safety: ChatGPT did not change payment details, budgets, spending limits, billing plans, Actions settings or workflow configuration. Android/Coconut, APK, Windows source/tests, shared protocol, Firebase/Auth/login, signing, deployment and release artifacts remain untouched.


## 14. W0 process-exit message accuracy — planned

- Static review on 2026-12-14 found that `CoreEngineClient` uses the phrase “exited unexpectedly” as its fallback message for every process exit, including a clean exit after the explicit `shutdown` command. When the exit-code lookup races teardown, the misleading fallback can reach the WPF recovery/diagnostics observer.
- Decision: keep the existing `ProcessExited` event contract and per-subscriber exception isolation, but use a neutral fallback such as “The Rust core process exited.” Preserve the exit code when available.
- Regression coverage: extend the existing `NormalProcessAsync` scenario to observe the normal shutdown event, assert its exit code is 0, and assert the message does not contain “unexpectedly”. Keep the existing 23-scenario count unchanged.
- Exact implementation files: `windows/src/Mark33.Windows.App/Services/CoreEngineClient.cs` and `windows/tests/Mark33.Windows.Tests/Program.cs`. Update this plan and append `docs/AI_CHANGELOG.md`.
- No Android/Coconut source or APK, shared protocol, Firebase/Auth/login, signing, dependencies, workflow YAML/settings, billing/budget, deployment, installer, or production release will change.
- Verification target: static diff/read-back plus the complete `windows/scripts/verify.ps1` gate on a real Windows x64 environment. GitHub Actions run #81 established an account billing restriction before runner allocation; do not merge this change or mark it verified until a runner starts and all checks pass.
- Rollback: revert only this isolated event-message/test change; retain the existing W0 supervisor implementation and Coconut APK.

## AI collaboration checkpoint — Android freeze and Windows/Rust work allocation — 2026-12-14

- Owner instruction: all Coconut/Android implementation and workflow changes are **FROZEN for every AI** until the owner explicitly unfreezes them. No Android source, Gradle, build, APK, signing, permissions, Firebase/Auth, CI, release or deployment changes are authorized.
- Mandatory coordination entry point: root `AI_TEAM_HUB.md`. Every AI must read it first, then `AGENTS.md`, `PROJECT_SAFETY_RULES.md`, `docs/AI_OWNERSHIP.md` and this plan. Agents must claim a scoped task and record handoffs in the hub before source edits.
- Windows integration lead: ChatGPT. Other AIs may review or implement a Windows-only task only when explicitly assigned in the hub, on a dedicated branch with exact paths and one active writer per file. All completed changes must append the exact file list and actual test results to `docs/AI_CHANGELOG.md`.
- Confirmed Windows stack remains C# / WPF / .NET 10 host plus Rust 1.100.0 sidecar under `windows/core`. Preserve Rust edition 2024, `#![forbid(unsafe_code)]`, the existing bounded JSON Lines stdio process boundary, protocol behavior, process supervision and WPF workflows. No replacement scaffold, arbitrary shell, new network listener or unreviewed toolchain/dependency change.
- **WN-001:** complete the full Windows W0 verification gate (Rust format/tests/Clippy/Release, .NET Release build, all 23 fake-core/WPF scenarios and ASUS smoke). GitHub Actions run #81 established the account billing restriction. Pull-request run #84 (`49232674186`) and post-merge main run #85 (`49233239990`) also failed before runner allocation (runner ID 0, no steps/logs). Required builds/tests remain **NOT RUN**; do not bypass the blocker or weaken CI.
- **WN-002:** PR #47's neutral clean-shutdown message correction merged to main at `466a229216b8632dd35db30a5eefa3f21708a485`. This merge does not constitute runtime verification because runs #84/#85 did not allocate a runner. Verify the merged source through the full W0 gate when the billing restriction is resolved.
- **WN-003:** W1 discovery/pairing remains planning-only until W0 passes and the owner approves the next scope. Android remains frozen independently of any Windows milestone.
- **WN-004:** an independent read-only Windows W0 Rust/WPF review has been requested from Google AI Studio/Gemini through `AI_TEAM_HUB.md` (Message `MSG-20261214-02`). Receipt is unconfirmed; no participation or code change is claimed. Any later edit requires a separate task assignment and branch.
- No Windows source, Rust code, WPF source, tests, toolchain, dependencies, workflow YAML, user data, package identity, installer or deployment was changed in this governance batch. Verification for this checkpoint is documentation read-back only; runtime tests are **NOT RUN**.
- Rollback: revert this isolated documentation PR if the owner changes the coordination policy; do not revert or alter the Android/Windows implementation baseline.


---

## 2026-12-14 — WN-008: Rust formatting gate correction

### Evidence from latest verification run
- Workflow run: [49236080890](https://github.com/thevloger2024/mark33/actions/runs/49236080890).
- Runner allocation: both the Linux and Windows x64 jobs received runners. Earlier `runner_id=0` failures remain valid historical events, but this run did not fail before runner allocation.
- Linux: toolchain setup completed, then `cargo fmt --all -- --check` failed in `windows/core/src/protocol.rs` around line 60. The command chain stopped before `cargo test`, the Cargo.lock assertion, Clippy and Release build.
- Windows: toolchain setup and version recording completed, then `windows/scripts/verify.ps1` failed at its first `cargo fmt --all -- --check` gate on the same formatting difference. The remaining Windows verification commands did not run.
- Classification: **confirmed formatting-gate failure**. Functional Rust tests, Clippy, Release compilation, .NET build and the 23 fake-core/WPF scenarios are still **NOT RUN** in this run.

### Planned minimal correction
- Task owner: ChatGPT (Windows integration lead).
- Branch: `agent/chatgpt/w0-rustfmt-parse-request`.
- Exact source file: `windows/core/src/protocol.rs`.
- Change: use the line wrapping emitted by the pinned Rust 1.100.0 rustfmt for the existing JSON parse error mapping. No functional behavior, protocol contract, dependency, command, limit or validation rule may change.
- Required tests after the correction: Linux Rust formatting, unit tests, Cargo.lock check, Clippy and Release build; Windows x64 full `windows/scripts/verify.ps1` including all fake-core/WPF regression scenarios; later ASUS hardware smoke test before W0 can be marked complete.
- Stop condition: any additional failure must be recorded exactly and investigated in its own narrow task. Do not weaken or skip the failing gate.
- Rollback: revert the formatting-only change if its diff includes anything beyond the expected formatting hunk.

### Current W0 state
W0 remains **NOT VERIFIED**. This task addresses only the first formatting check that prevented later gates from executing. A passing formatter does not imply that tests or builds pass.


---

## 2026-12-14 — Agent prompt kit and latest W0 gate evidence

### Copy/paste prompts published
- Universal instructions: `docs/AI_PROMPTS/UNIVERSAL_AGENT_PROMPT.md`.
- Gemini WN-004: `docs/AI_PROMPTS/GEMINI_WN-004_PROMPT.md`.
- Claude WN-005: `docs/AI_PROMPTS/CLAUDE_WN-005_PROMPT.md`.
- Kimi WN-006: `docs/AI_PROMPTS/KIMI_WN-006_PROMPT.md`.
- Grok WN-007: `docs/AI_PROMPTS/GROK_WN-007_PROMPT.md`.
- Index and usage: `docs/AI_PROMPTS/README.md`.
- Workflow: paste universal prompt first, then only the matching agent prompt. Each AI must read the latest Hub/rules, acknowledge the base SHA, perform only the assigned review, commit its unique report + changelog, push its own branch and open a PR. No direct push to main and no self-merge.

### Latest W0 evidence
- Run: [49236839244](https://github.com/thevloger2024/mark33/actions/runs/49236839244), following PR #52 merge at `e3ecc3a`.
- Rust formatting: PASS.
- Linux Rust tests: **13 passed, 0 failed**.
- Clippy: FAIL on unused `CoreRequest.payload` field at `windows/core/src/protocol.rs:13`, promoted by `-D warnings`.
- Windows verification failed at its corresponding Rust Clippy command for the same reason.
- Rust release build, .NET solution build and 23 WPF fake-core regression scenarios: NOT RUN in this run. ASUS smoke: NOT RUN.
- Overall W0 remains **NOT VERIFIED**. Do not suppress the warning or weaken checks. Any code change requires a separate coordinator-assigned ticket after review and owner approval.

The prompt kit is documentation-only; it grants no source implementation, Android, workflow, signing, Firebase/Auth, permission, billing, deployment or release rights.


---

## 2026-12-14 — Multi-agent phased execution and Git handoff plan

### Owner request and goal
The owner reported that external AI sessions were unable to complete Git pull/push reliably and requested clear instructions, staged prompts and one complete terminal command block whenever owner-side Git action is required.

### Canonical coordination plan
- `docs/AI_PROMPTS/PHASED_AGENT_WORKFLOW.md` is the authoritative phase and Git handoff guide.
- `docs/AI_PROMPTS/UNIVERSAL_AGENT_PROMPT.md` requires every agent to read the workflow and wait for explicit phase authorization.
- The four task-specific prompts now define role-specific work in Phases 0–5.
- `AI_TEAM_HUB.md` §17 records the owner instruction and the phase handoff.

### Phase sequence
1. Phase 0 — verify repository/workspace/origin/main SHA/working tree/assigned branch and actual Git access; no edits.
2. Phase 1 — read-only role-specific technical review.
3. Phase 2 — write only the assigned report and own changelog append, commit, push and open PR.
4. Phase 3 — respond to coordinator PR comments in the own report/changelog only.
5. Phase 4 — consolidated recommendation after all four reviews exist.
6. Phase 5 — implementation only under a new ticket, exact path allowlist, separate plan and direct owner approval. The current WN-004…WN-007 prompts do not authorize implementation.

### Git failure-prevention rules
- Distinguish separate cloud AI workspaces from the owner's local VS Code checkout. A plain `git push` cannot transfer cloud-only changes.
- Public read permission, successful fetch or connector read do not prove push permission.
- Every owner-side Git handoff must contain a single fully populated PowerShell block; no fragments or assumed paths.
- Use exact branch and file allowlists; never blanket stage, force-push, reset hard, destructive clean, automatically stash/discard owner changes, share credentials or push directly to main.
- Stop and report exact errors on dirty tree, auth failure, non-fast-forward, conflicts or unknown repo state.

### Current CI and implementation boundary
- Latest observed main Actions run #49237506847: both Linux and Windows jobs started and failed at Clippy because `CoreRequest.payload` is unused under `-D warnings`.
- Rust unit tests passed 13/13 in the preceding run #49236839244. That is not a whole W0 PASS.
- Rust Release, complete .NET build, 23 WPF fake-core scenarios and ASUS smoke remain NOT RUN in the latest failing run; W0 remains NOT VERIFIED.
- Current external-agent tasks remain review-only. No source remediation, CI weakening, Android/Coconut edits or release changes are authorized by this plan.
- Any later implementation requires a separate WN ticket and owner approval. The Android freeze remains absolute.

### Verification for this documentation update
- Repository baseline: main `e1c70ccb0de052af01db07064b229ba53099c640`.
- Scope: documentation and agent prompts only.
- Windows/Rust/Android source, tests, project configuration, workflows, dependencies, Firebase/Auth, signing, permissions, billing, deployment and release artifacts: NONE changed.
- Runtime builds/tests: NOT RUN (documentation-only).


---

## 2026-12-14 — External AI review-output intake and correction checkpoint

- Owner supplied first response outputs from Gemini WN-004, Claude WN-005, Kimi WN-006 and Grok WN-007.
- A coordinator audit is recorded in `docs/AI_AGENT_OUTPUT_INTAKE_2026-12-14.md`; summaries are not treated as committed reports.
- Gemini remains blocked without live repository/file access. Claude says its report and patch exist locally and a local commit was made, but push failed; the actual file bytes still need to be supplied. Kimi's full report is missing; only the summary and proposed changelog excerpt were received. Grok's report is a pasted draft and contains two false findings that must be corrected.
- Current main after PR #54 is `0fe07f218acd3ea233d6d4f5dde7a95f044432b1`. All agents must revalidate Phase 0 against this SHA before any later phase.
- Source cross-check:
  - Grok's Rust string-length concern is incorrect because Rust `str::len()` returns UTF-8 byte length.
  - Grok's C# CRLF +1 byte allowance is intentional and bounded; not a defect.
  - Claude's oversized outbound request claim is contradicted by the fixed-capacity writer and the existing oversized-request recovery test.
  - Kimi's 23 scenario count and PowerShell gate order are accurate; F-2…F-5 are plausible test gaps; F-1 lacks a dedicated timing assertion but current startup/cleanup timeouts already bound the code path.
  - Claude's process-generation race and stop-failure cleanup claims remain provisional; no runtime reproduction.
- Latest checked CI run `49237506847`: Clippy fails on unused `CoreRequest.payload` under `-D warnings`; W0 remains NOT VERIFIED. Do not weaken checks.
- No runtime source, tests, workflows, Android/Coconut, Firebase/Auth, signing, permissions, dependencies, billing, deployment or release artifacts changed in this audit. Runtime builds/tests NOT RUN.


### Main SHA correction after duplicate workflow PR #55
- PR #55 merged the same phased-workflow branch/head that had already been merged by PR #54. Current main is `41bf35c22a4fcff2a8ec044c82bd659d836842f6`.
- Main read-back confirms phased sections and prompt rules occur once; no duplicated section was introduced.
- All agents must use `41bf35c22a4fcff2a8ec044c82bd659d836842f6` as the current Phase 0 base.


---

## 2026-12-14 — Reopened WN-004…WN-007 handoff evidence and corrected intake

- The owner resumed the previously stopped external-review intake and supplied the actual Claude WN-005 report/patch, complete Kimi WN-006 report/changelog, Gemini's export script and Grok's full pasted WN-007 draft.
- Current main is ba9fc2ec596af9265f2ddd3bd89e4dbacc18703b. Comparison from e1c70ccb0de052af01db07064b229ba53099c640 shows 24 commits ahead and no Windows source changes; all external output headers still need the current base recorded.
- **Correction to the earlier intake statement:** Claude M2 is confirmed by static source inspection. CoreEngineClient evaluates BoundedJsonBufferWriter.WrittenMemory inside the transport-write try; CoreProtocolException derives from IOException, so the IOException catch terminates the healthy helper and fails pending requests. The existing oversized-request scenario expects the opposite behavior. This is a source/test contradiction, runtime NOT RUN, and requires a separate owner-approved WN source task. No implementation is made here.
- Claude M1 generation isolation and M4 failure cleanup remain plausible but unreproduced. M3 synchronous process discovery/Process.Start on the WPF dispatcher is a confirmed code path with unmeasured user impact. The remaining LOW findings have been reclassified in docs/AI_AGENT_OUTPUT_INTAKE_2026-12-14.md; several are trade-offs or future hardening, not proven W0 defects.
- Kimi's 23 registrations and verify.ps1 command order/fail-fast behavior are correct. The scenario 10 claim of a strong passing size-rejection recovery test is contradicted by the current CoreEngineClient path above. Reported missing coverage items are test recommendations. The separate changelog's F-8 note (hard-coded denominator) is not clearly expanded in the full report.
- Grok M1 (Rust str length unit) is false because it is byte length; M2 (CRLF delimiter allowance) is bounded and intentional. Its other listed items are a positive control, scope fact or known Clippy build gate. Grok disclosed an out-of-scope read of protocol.rs.
- Gemini delivered only an unexecuted export script, not a technical report. It does not check git fetch exit status or canonical origin. WN-004 remains blocked.
- The newest concrete CI logs available here are run 49237506847: rustfmt completed, Rust unit tests 13/13 passed, Clippy failed on unread CoreRequest.payload; Release, .NET build, 23 fake-core/WPF scenarios and ASUS smoke did not run. This is not claimed as a new run on commit ba9fc2ec. Cargo.lock is absent from root/windows/windows-core on main and must be committed after successful resolution.
- Phase control: ask each agent for Phase 0 only against ba9fc2ec596af9265f2ddd3bd89e4dbacc18703b, then stop. No new phase is auto-authorized. WN-004…WN-007 remain review-only; source fixes require a separate ticket, exact file allowlist, plan and direct owner approval.
- Scope and verification: documentation only. No Windows/Rust source, tests, CI workflow, Android/Coconut, Firebase/Auth, permissions, signing, dependencies, billing, deployment or release artifacts changed. Runtime builds/tests NOT RUN. Android freeze respected: YES.

## 15. Coordinator checkpoint after PR #57 — 2026-12-14

### Current repository and CI evidence
- Current main at the checkpoint: `5137ac3b54664f6c7cea071c6b1fe4bbe6c9450a`.
- PR #57 (`0ce92ca66b89bb202975405409c532933960254f`) merged at `5137ac3b54664f6c7cea071c6b1fe4bbe6c9450a`. Its diff contains governance/intake/plan/changelog documentation only; no Windows source or test files changed. Therefore its CI run exercised the same Windows source/test snapshot now present on main, although the run itself was triggered from the PR head rather than a post-merge main push.
- Latest concrete workflow run: [#98 / 49243434191](https://github.com/thevloger2024/mark33/actions/runs/49243434191).
  - Linux and Windows x64 runners were allocated and started.
  - Rust tests: 13 passed, 0 failed in each job.
  - Clippy: FAIL in both jobs because `CoreRequest.payload` in `windows/core/src/protocol.rs:13` is never read and `-D warnings` promotes the warning to an error.
  - Rust Release build, .NET compile/Release build and all 23 WPF fake-core scenarios: NOT RUN because the Clippy gate failed first.
  - ASUS ExpertBook P1 smoke: NOT RUN.
- Earlier GitHub billing/runner-allocation failures remain part of the history, but must not be described as the latest blocker. Run #98 is evidence that both hosted runners did start.

### Outstanding source/test contradiction (review-only)
- Static inspection recorded in `docs/AI_AGENT_OUTPUT_INTAKE_2026-12-14.md` identifies a mismatch between the oversized outbound request path in `CoreEngineClient.SendCommandAsync` and the expected recovery in `OversizedRequestAsync`: `WrittenMemory` can throw `CoreProtocolException` (an `IOException`) inside the write-error catch boundary, which then treats local validation as transport failure and terminates the helper. This is a source-level finding, not a runtime-confirmed failure; scenario execution remains NOT RUN.
- Do not patch this under WN-004…WN-007. A separate owner-approved WN task with an exact path allowlist and tests is required.

### Phase and safety gate
- PR #57 is merged; current main advanced to `5137ac3b54664f6c7cea071c6b1fe4bbe6c9450a`. All agents must fetch current live `origin/main` again rather than relying on the previous `ba9fc2e…` instruction.
- Phase 0 only: agents must report their actual workspace, origin, current branch/working-tree status, assigned-branch existence, their own push permission evidence or CANNOT VERIFY, and exact Git errors. No push test or file edits are permitted in Phase 0.
- Remote GitHub searches at this checkpoint found no assigned WN-004…WN-007 branches and no open PRs. Private/unpushed agent workspace state remains unknown.
- Android/Coconut remains FROZEN. No source, tests, workflow, Firebase/Auth, signing, permission, deployment, billing or release changes were made by this documentation checkpoint.

## 16. Coordinator checkpoint after PR #58 — 2026-12-14

### Current repository and CI evidence
- Live main at this checkpoint: `82857c1472a8edc18fa27fec8458a094e50769f9`. PR #58 was merged by the repository owner; merge commit `82857c1472a8edc18fa27fec8458a094e50769f9`.
- PR #58 changed only `AI_TEAM_HUB.md`, `docs/AI_AGENT_OUTPUT_INTAKE_2026-12-14.md` and `docs/WINDOWS_IMPLEMENTATION_PLAN.md`. No Windows source or test files changed.
- Latest concrete workflow run: [#99 / 49247197753](https://github.com/thevloger2024/mark33/actions/runs/49247197753), triggered for PR #58 head `8184fb05f86236ec1ed118d229f82bd8c8b1abd6` before merge.
  - Linux and Windows x64 runners were allocated and started.
  - Rust formatting passed in both jobs.
  - Rust unit tests passed: 13/13 in each job.
  - Clippy failed in both jobs because `CoreRequest.payload` in `windows/core/src/protocol.rs:13` is never read and `-D warnings` promotes the warning to an error.
  - Rust Release build, .NET compile/Release build and the 23 WPF fake-core scenarios were not reached.
  - ASUS ExpertBook P1 smoke: NOT RUN.
- Earlier runs failed before runner allocation, but #98 and #99 started runners. Do not list billing/runner allocation as the current observed blocker unless newer evidence changes this.

### Review-only contradiction and ownership gate
- The static source/test mismatch in `CoreEngineClient.SendCommandAsync` / `OversizedRequestAsync` remains a review finding only: a local bounded-writer validation exception is caught by the transport-write `IOException` handler, which can terminate the helper despite the test expecting the helper to remain usable. Runtime scenario result remains NOT RUN.
- No source implementation or test modification is authorized under WN-004…WN-007. Any correction requires a new task, exact path allowlist, an updated existing plan entry and direct owner approval.

### Agent Phase 0 handoff
- PR #58 advanced main after MSG-20261214-13. All four agents must re-fetch live `origin/main`; at this checkpoint the SHA is `82857c1472a8edc18fa27fec8458a094e50769f9`, but another main commit would supersede it.
- Phase 0 only: actual workspace/repo root, origin, live main SHA, current branch/status, exact assigned-branch existence, own push permission evidence or CANNOT VERIFY, and exact Git errors.
- No push test, branch creation/switch, report/changelog write, Phase 1, or source work is permitted during this revalidation.
- GitHub's remote WN-004…WN-007 branch search was empty at the previous checkpoint; private or unpushed agent workspace state remains unknown.
- Android/Coconut remains FROZEN. No source, test, CI workflow, Firebase/Auth, signing, permission, deployment, billing or release changes were made in this documentation checkpoint.


## 18. WN-005 WPF process-lifecycle review — coordinator takeover — 2026-12-14

- Owner asked for MARK 33 progress to continue after Claude's Phase 0 found that its private clone was stale and had no GitHub credentials. Claude reported local commit `3ed151e` on old base `e1c70cc`; GitHub has no corresponding remote branch or WN-005 PR. The private commit is not modified or represented as pushed.
- Current main base: `142686fd189ca54b7059ee341066aaa641d2506d`, the PR #59 merge commit. Coordinator branch: `agent/chatgpt/wn-005-claude-review-takeover`.
- Exact source files read: `windows/src/Mark33.Windows.App/Services/CoreEngineClient.cs` (blob `4a1496fdb8bba1cb30ae54c379844d6d90e41bfe`) and `windows/src/Mark33.Windows.App/Services/CoreProtocolModels.cs` (blob `236592bc816e5868af948c1dc3a6c73effec3f93`). No additional Windows callers/source files were read.
- Full static report: `agent-reviews/chatgpt/WN-005-wpf-lifecycle-review.md`.
- Findings: WN5-01 successful health response can race with immediate process exit; WN5-02 SendCommandAsync can still admit calls while StopAsync is in progress; WN5-03 local oversized-request validation can be caught as transport IOException and trigger helper termination (corroborates the earlier cross-file source/test intake; runtime NOT RUN); WN5-04 DisposeAsync marks disposed even after cleanup failure; WN5-05 StopAsync timeout is composed of separate relative deadlines rather than one total deadline. A stale old-generation callback affecting restarted-process requests remains POSSIBLE RISK only, not reproduced.
- Positive controls: direct no-shell process start via UseShellExecute=false/ArgumentList, separate redirected streams, bounded JSONL stdout, stderr drained without raw text logging, unique request IDs, serialized frame writes, interrupted-write helper termination and per-subscriber exit-event exception isolation.
- Latest CI run #101 (`49247681021`): Rust fmt PASS, Rust unit tests 13/13 PASS on Linux and Windows, Clippy FAIL on unused CoreRequest.payload with -D warnings; Release/.NET/WPF/ASUS gates NOT RUN. This report does not claim runtime verification.
- Local shell/Git/PowerShell/Rust/.NET commands: NOT RUN. No source/test/script/project/CI/dependency changes.
- Android/Coconut freeze respected: YES. Firebase/Auth/login, signing, permissions, billing, deployment, production workflows: NONE changed.
- Rollback: revert the documentation/report-only WN-005 coordinator PR; no runtime rollback is required.

- **WN-005 submission status (corrected):** coordinator completed the read-only lifecycle audit on `agent/chatgpt/wn-005-claude-review-takeover`; PR [#61](https://github.com/thevloger2024/mark33/pull/61) was merged on 2026-12-14 at `8b2910588c5c9f1725c5b6c8e778faace264a2f1`. The review report is now on main at `agent-reviews/chatgpt/WN-005-wpf-lifecycle-review.md`. Its original OPEN status below/above is historical at report-submission time, not current. No Windows source/test implementation is included.
## External AI phase execution and no-Git delivery — owner instruction 2026-12-14

### Objective
External AI reviewers must complete their assigned work without requiring the owner to troubleshoot Git, create files manually or run Git pull/push. ChatGPT remains the Windows integration lead and repository integrator.

### Canonical prompt files
- docs/AI_PROMPTS/PHASED_AGENT_WORKFLOW.md defines phase commands and gates.
- docs/AI_PROMPTS/UNIVERSAL_AGENT_PROMPT.md is pasted before each role prompt.
- docs/AI_PROMPTS/CHAT_HANDOFF_TEMPLATE.md defines the full report/changelog transfer when an external AI cannot push.
- docs/AI_PROMPTS/README.md lists the four task prompts and exact owner commands.

### Operating procedure
1. Owner sends START PHASE 0 — WN-00X.
2. AI reads the rules, verifies source access/base SHA if possible, and selects GIT_PR, CHAT_HANDOFF or SOURCE_REQUEST. No Phase 0 push test or branch creation.
3. Owner sends START NEXT PHASE — WN-00X only after the current phase result is complete.
4. Phase 1 is the bounded read-only review.
5. Phase 2 produces the full unique report and exact proposed AI_CHANGELOG append. An AI with a genuine checkout/write permission may submit a PR; all others return complete files in chat/attachments.
6. Owner forwards the complete chat output/attachments to ChatGPT. ChatGPT re-checks source findings, validates file paths and changelog content, integrates on a coordinator branch and opens a PR.
7. No external AI may advance itself, change source under a review ticket, or treat a chat handoff as a Git commit.

### Explicit owner convenience rule
- The owner is a messenger and approver, not the Git operator for external AI workspaces.
- Do not ask the owner to run git pull/push, stage files, create branches, resolve conflicts, or recreate a report by hand as the standard process.
- If actual local build/test commands are needed, the AI may supply one complete safe PowerShell block only when the owner explicitly asks for local execution.
- If source files cannot be accessed, ask only for the exact assigned files. Do not ask for an entire repository export when a narrow file set is sufficient.

### Permission boundary
WN-004…WN-007 remain read-only review tasks. Phase 5 implementation requires a new task, exact path allowlist, an updated plan and direct owner approval. Android/Coconut remains FROZEN.

## 19. WN-006 QA review — coordinator takeover after Kimi quota exhaustion — 2026-12-14

- Owner requested MARK 33 work to continue after Kimi's session limit was exhausted. ChatGPT takes over WN-006; Kimi's earlier assignment/partial contribution remains attributed to Kimi and is not overwritten.
- Base: live `main` merge commit `142686fd189ca54b7059ee341066aaa641d2506d` (PR #59 merge). Review source blob for `Program.cs`: `f2a7f25c2aad218afb2866164af4f5ec1e88b56d`. The PR #59 changes after the prior checkpoint are documentation-only; WN-006 test/source paths are unchanged.
- Exact source scope reviewed: `windows/tests/Mark33.Windows.Tests/Program.cs`, `windows/tests/Mark33.Windows.Tests/Mark33.Windows.Tests.csproj`, `windows/scripts/verify.ps1`. No implementation source was inspected as part of WN-006.
- Result: 23 registered scenarios confirmed; no duplicated registrations. Test harness is a custom sequential console runner, not a Microsoft.NET.Test.Sdk test project. A failed scenario is accumulated and printed; Main returns exit code 1 when any scenario fails, which `verify.ps1` checks via `Invoke-Checked` / `$LASTEXITCODE`.
- Test coverage strengths: bounded reader framing/UTF-8/max-size; normal start/correlation/shutdown; concurrent starts; cancelled stop; oversized outbound rejection/recovery; early/unexpected child exit; subscriber-exception containment; stdout EOF; malformed/invalid-UTF8/oversized child responses; stderr flood; timeout recovery; bounded shutdown; blocked write; WPF lifecycle smoke; diagnostics redaction/bounds.
- QA gaps / recommendations, not confirmed product defects:
  1. **MEDIUM:** normal concurrent correlation assertion compares a set of returned command names, not each result to its originating request task. A swapped response can still satisfy the set comparison. Assert alpha task returns alpha and beta task returns beta; add a fake-core mode that returns responses out of order.
  2. **MEDIUM:** timeout recovery does not simulate a late response from the timed-out request. Fake-core's `hang` branch drops the request and continues reading; a stale late frame could challenge request-ID isolation without current scenario 21 detecting it. Add a delayed-response mode and assert the late frame cannot complete another request.
  3. **LOW:** concurrent start asserts both calls report Started but does not independently prove only one child process was created/reused. Add a deterministic fake-core start counter/PID assertion.
  4. **LOW:** report summary denominator is hard-coded as `23` at Program.cs:43. Adding/removing a test without updating the literal makes the displayed total misleading; derive from a registered test collection or constant used by registration and summary.
  5. **LOW:** per-scenario execution has no outer watchdog in the test runner. Several scenario methods have internal deadlines, but a regression in a deadline/await path can hang the entire harness before the elapsed-time assertion is reached (notably the blocked-write `Task.WhenAll` wait). Add bounded per-scenario supervision and guaranteed fake-child cleanup.
  6. **LOW:** malformed/invalid-UTF8/oversized response cases are startup-health cases; add mid-session invalid-frame/EOF/duplicate-or-unknown-ID recovery tests where the contract requires defined behavior.
- Verification script sequence: prerequisite cargo/dotnet presence; pinned Rust 1.100.0 check; cargo fmt; Cargo tests (locked if lock exists, otherwise generate); require Cargo.lock; Clippy with warnings denied; Rust Release build; .NET 10 SDK check; solution restore; Release x64 solution build; run custom test executable in Release with `--no-build`. Every native command path checks non-zero exit status; Rust location is restored in `finally`.
- Latest CI run #101 on PR #59's documentation-only head: Rust fmt PASS and 13/13 Rust tests PASS in Linux + Windows; Clippy FAIL at unused `CoreRequest.payload` under `-D warnings`. Later gates and all 23 WPF scenarios are NOT RUN. This PR changed no WN-006 source files, so run #101 exercised the same WN-006 test/source snapshot now on main.
- Local commands/builds: NOT RUN — this environment uses GitHub connector/API, not a local Windows clone or PowerShell terminal. CI evidence above is from GitHub Actions logs, not a coordinator local run.
- ASUS physical smoke remains separate and NOT RUN; the WPF smoke scenario in CI is not a substitute for owner laptop QA.
- No test/script/project/source/workflow changes are authorized or made under this review. All recommendations require a separate implementation task and owner approval.
- Android/Coconut freeze respected: YES. Login/Firebase/OAuth, signing, permissions, workflow YAML, dependencies, billing, deployment, release and production settings: NONE changed.

- **WN-006 submission status (corrected):** ChatGPT completed the read-only QA report on branch `agent/chatgpt/wn-006-kimi-qa-takeover`; PR [#60](https://github.com/thevloger2024/mark33/pull/60) was merged on 2026-12-14 at `0c328b8064afed5e5053f0e69ba8ebbeafc282f6`. The review report is now on main at `agent-reviews/chatgpt/WN-006-w0-test-coverage-review.md`. Its original OPEN status was accurate at report-submission time, but is no longer current. No test/source implementation is included.



### Objective
External AI reviewers must complete assigned work without requiring the owner to troubleshoot Git, create files manually or run Git pull/push. ChatGPT remains Windows integration lead and repository integrator.

### Canonical prompt files
- docs/AI_PROMPTS/PHASED_AGENT_WORKFLOW.md defines phase commands and gates.
- docs/AI_PROMPTS/UNIVERSAL_AGENT_PROMPT.md is pasted before each role prompt.
- docs/AI_PROMPTS/CHAT_HANDOFF_TEMPLATE.md defines full report/changelog transfer when an external AI cannot push.
- docs/AI_PROMPTS/README.md lists four task prompts and exact owner commands.

### Operating procedure
1. Owner sends START PHASE 0 — WN-00X.
2. AI reads rules, verifies source access/base SHA if possible, and selects GIT_PR, CHAT_HANDOFF or SOURCE_REQUEST. No Phase 0 push test or branch creation.
3. Owner sends START NEXT PHASE — WN-00X only after the current phase result is complete.
4. Phase 1 is the bounded read-only review.
5. Phase 2 produces the full unique report and exact proposed AI_CHANGELOG append. An AI with a genuine checkout/write permission may submit a PR; all others return complete files in chat/attachments.
6. Owner forwards the complete chat output/attachments to ChatGPT. ChatGPT re-checks source findings, validates file paths and changelog content, integrates on a coordinator branch and opens a PR.
7. No external AI may advance itself, change source under a review ticket, or treat a chat handoff as a Git commit.

### Explicit owner convenience rule
- The owner is a messenger and approver, not the Git operator for external AI workspaces.
- Do not ask the owner to run git pull/push, stage files, create branches, resolve conflicts or recreate a report by hand as the standard process.
- If actual local build/test commands are needed, the AI may supply one complete safe PowerShell block only when the owner explicitly asks for local execution.
- If source files cannot be accessed, ask only for the exact assigned files. Do not ask for an entire repository export when a narrow file set is sufficient.

### Permission boundary
WN-004, WN-005 and WN-007 remain read-only review tasks. WN-006 QA review is recorded in PR #60. Phase 5 implementation requires a new task, exact path allowlist, an updated plan and direct owner approval. Android/Coconut remains FROZEN.

## 21. Post-merge status correction — PR #60, #61 and #62 — 2026-12-14

- PR #62 merged the chat-first phase workflow, report template and updated agent prompts. The owner can use START PHASE / START NEXT PHASE without making external AI Git access a blocker.
- PR #60 merged the WN-006 QA review report to main at `0c328b8064afed5e5053f0e69ba8ebbeafc282f6`.
- PR #61 merged the WN-005 WPF lifecycle review report to main at `8b2910588c5c9f1725c5b6c8e778faace264a2f1`.
- The earlier statements that PR #60 and PR #61 were OPEN are retained only as historical report-submission snapshots; current status is MERGED.
- Current phase workflow: an AI with a real checkout and its own authorized write access may use GIT_PR. Otherwise CHAT_HANDOFF is the valid fallback: provide the complete report and complete changelog append in chat/attachments; the owner forwards them to ChatGPT; ChatGPT checks and integrates them. SOURCE_REQUEST is used only when the assigned source files themselves are inaccessible.
- No source/test implementation is authorized by the completed reviews. Android/Coconut stays FROZEN.
- Main SHA at the time this correction branch was created: `1ccb02ff1abe81fa7413c0fae5a08fe79816369b`. Re-fetch live main before any subsequent work.


## 22. Kimi WN-006 QA follow-up redistribution — 2026-12-14

### Status and purpose

The original WN-006 base QA audit is **COMPLETE** and merged in PR [#60](https://github.com/thevloger2024/mark33/pull/60) at `0c328b8064afed5e5053f0e69ba8ebbeafc282f6`. It mapped the existing 23 test scenarios and recorded six test-coverage recommendations (QA-01…QA-06). Kimi's session limit is exhausted, so the owner requested that the remaining independent validation be distributed across Gemini, Claude and Grok.

This is an additive review-only plan. It does not re-open the base report, authorize implementation, or imply that any agent has acknowledged or completed a task.

### Three non-overlapping addenda

| Task / reviewer | QA scope | Exact read-only paths | Report path |
|---|---|---|---|
| WN-006A / Gemini | Protocol/framing scenario groups 1–6, 10–11, 14, 17–20 and 22; validate QA-06 (mid-session malformed/invalid/oversized frames and EOF) | `windows/tests/Mark33.Windows.Tests/Program.cs`; base report `agent-reviews/chatgpt/WN-006-w0-test-coverage-review.md` | `agent-reviews/gemini/WN-006A-protocol-test-coverage-review.md` |
| WN-006B / Claude | Request correlation, concurrent start, lifecycle cleanup, unexpected exit, subscriber exceptions and timeout/late reply; validate QA-01…QA-03 | `Program.cs` scenarios 7–9, 12–13, 21; `CoreEngineClient.cs`; `CoreProtocolModels.cs`; WN-005/WN-006 reports | `agent-reviews/claude/WN-006B-lifecycle-test-coverage-review.md` |
| WN-006C / Grok | Runner watchdog, blocked-write scenario 23, scenario-count reporting, project runner model and verification gate/exit-code path; validate QA-04…QA-05 | `Program.cs` runner and scenario 23; `windows/tests/Mark33.Windows.Tests/Mark33.Windows.Tests.csproj`; `windows/scripts/verify.ps1`; base WN-006 report | `agent-reviews/grok/WN-006C-test-runner-reliability-review.md` |

### Execution and acceptance

1. Each reviewer starts with Phase 0 using its own WN-006A/B/C task ID, verifies the latest main SHA and its exact source access, and chooses GIT_PR, CHAT_HANDOFF or SOURCE_REQUEST. Phase 0 does not create a branch or test push permission.
2. Phase 1 performs only that addendum's bounded read-only review. All claims must be classified VERIFIED / POSSIBLE RISK / DISPROVEN / NOT VERIFIED.
3. Phase 2 returns the complete report and its own proposed append-only changelog text. No source, test, project, script, workflow, CI or configuration change is allowed.
4. ChatGPT checks each handoff and consolidates the three independent addenda against the merged WN-006 base report. Any implementation requires a separate task, exact allowlist, updated plan and direct owner approval.

### Boundaries

- QA-01…QA-03 belong only to WN-006B; QA-04…QA-05 belong only to WN-006C; QA-06 belongs only to WN-006A.
- WN-006A/B/C are review-only. They do not authorize changes under `windows/**`, even to tests or scripts.
- W0 remains **NOT VERIFIED**. Do not infer a passing build or execution from documentation review.
- Android/Coconut remains FROZEN. Firebase/Auth/login, signing, permissions, deployment, billing and releases are outside this assignment.
- Baseline main SHA when this redistribution branch was created: `040bf98bced130ac87fee194e633db534a52edfc`; re-fetch latest main before starting any phase.


## 23. Transfer Claude's incomplete WN-006B review to Gemini and Grok — 2026-12-14

### Prior work and honest status
- Kimi's original WN-006 base QA report is complete and merged in PR #60.
- ChatGPT completed the WN-005 lifecycle report after Claude's local sandbox work could not be delivered; PR #61 is merged. No Claude completion is claimed.
- Claude supplied WN-006B Phase 0 readiness but no Phase 1/2 report. The combined WN-006B task is SUPERSEDED due to quota exhaustion.
- Grok supplied its WN-006C Phase 1 static-review handoff in chat and classified QA-04/QA-05 as VERIFIED (LOW). The complete Phase 2 report/changelog remains pending.

### Current Gemini/Grok allocation

| Task | Agent | Scope | Report | State |
|---|---|---|---|---|
| WN-004 | Gemini | Existing Rust protocol/service read-only review | `agent-reviews/gemini/WN-004-rust-ipc-review.md` | Original assignment; plain-text source attachment prepared |
| WN-006A | Gemini | Protocol/framing tests and QA-06 | `agent-reviews/gemini/WN-006A-protocol-test-coverage-review.md` | Phase 0 blocked until actual .txt attachment is visible |
| WN-006B1 | Gemini | Program.cs scenarios 7/8; QA-01 and QA-03 only | `agent-reviews/gemini/WN-006B1-correlation-start-coverage-review.md` | New; Phase 0 pending |
| WN-007 | Grok | Existing local IPC transport/security read-only review | `agent-reviews/grok/WN-007-transport-security-review.md` | Original assignment retained |
| WN-006B2 | Grok | Program.cs scenarios 9/12/13/21 plus relevant CoreEngineClient/CoreProtocolModels; QA-02 | `agent-reviews/grok/WN-006B2-late-response-lifecycle-review.md` | New; Phase 0 pending |
| WN-006C | Grok | Runner/watchdog, blocked-write scenario 23, scenario count, project and verify.ps1; QA-04/QA-05 | `agent-reviews/grok/WN-006C-test-runner-reliability-review.md` | Phase 1 received; Phase 2 full report + changelog pending |

### Gemini's actual attachment requirement
- `docs/AI_PROMPTS/GEMINI_WN-006A_SOURCE_BUNDLE.txt` contains mandatory rules, exact WN-006A prompt, WN-006B1 prompt, Program.cs and the original WN-006 report.
- `docs/AI_PROMPTS/GEMINI_WN-004_SOURCE_BUNDLE.txt` contains mandatory governance rules, WN-004 task prompt and exact Rust source files.
- The owner must download and attach the actual .txt to the Gemini chat. A GitHub link alone does not mean Gemini received an attachment. Gemini must confirm visibility/readability before passing Phase 0.

### Boundaries
- QA-01/QA-03 belongs only to Gemini WN-006B1; QA-02 belongs only to Grok WN-006B2; QA-04/QA-05 remains Grok WN-006C; QA-06 remains Gemini WN-006A.
- WN-004 and WN-007 retain their original Rust protocol/security review roles.
- Every active task is read-only. No source/test/project/script/CI/Firebase/Auth/login/signing/permission/deployment/release change is authorized.
- W0 remains **NOT VERIFIED**. Android/Coconut remains **FROZEN**.


## 24. WN-006A Phase 0 and WN-006C Phase 2 status update — 2026-12-15

### Verified handoffs

- **WN-006A / Gemini — Phase 0 READY FOR PHASE 1.** Gemini confirmed that the actual owner-attached plain-text bundles `GEMINI_WN-006A_SOURCE_BUNDLE.txt` and `GEMINI_WN-004_SOURCE_BUNDLE.txt` are readable in its standalone session. The WN-006A readiness evidence is based on the immutable bundle snapshot `92ca9c15866c1b8781c6c68d6d12a665f2992ccb`. This is a CHAT_HANDOFF readiness confirmation, not a live GitHub main check. Gemini created no branch, changed no files, attempted no push, and ran no tests. Next command: `START NEXT PHASE — WN-006A`.
- **WN-006C / Grok — Phase 2 complete handoff received.** The formal report is `agent-reviews/grok/WN-006C-test-runner-reliability-review.md`; the proposed append-only changelog entry is recorded in `docs/AI_CHANGELOG.md` through the coordinator's documentation-only integration.

### Source reconciliation for WN-006C

Grok used inspection snapshot `4ba57757bfb8e8d0a378be29f9ce7c64875027a9`. Current main at the time of coordinator integration was `45d4769ed130a232add34e8f068d5b5a96a953f1` (the merge commit for PR #67). The exact blob SHAs for the three assigned files were compared across both refs and were identical:

| File | Blob SHA at both refs | Result |
|---|---|---|
| `windows/tests/Mark33.Windows.Tests/Program.cs` | `f2a7f25c2aad218afb2866164af4f5ec1e88b56d` | IDENTICAL |
| `windows/tests/Mark33.Windows.Tests/Mark33.Windows.Tests.csproj` | `918247b0e10174769e2adb1d8fe77b868f813a31` | IDENTICAL |
| `windows/scripts/verify.ps1` | `85eccfaa270081f1b68e21229b24c67e7a30c2ef` | IDENTICAL |

### WN-006C findings

| Finding | Classification | Meaning |
|---|---|---|
| QA-04 — no outer per-scenario watchdog around awaited delegates; scenario 23 checks elapsed time only after `Task.WhenAll` returns | VERIFIED (LOW) | Test-runner hang/supervision risk; not a confirmed product defect. |
| QA-05 — `Program.cs:43` hard-codes `23` in the pass denominator | VERIFIED (LOW) | Summary/reporting can become stale if registrations change; process exit code remains based on failures. |

Recommendations are documentation-only. No implementation is authorized by WN-006C.

### Global status and safety boundary

- WN-006A has completed Phase 0 only; Phase 1 has not started automatically.
- WN-006C has delivered its Phase 2 report; runtime execution is still NOT RUN.
- W0 remains **NOT VERIFIED**. This report does not resolve the previously documented Clippy blocker or assert that the overall Windows gate passed.
- The coordinator changed documentation/report files only. No files under `windows/**`, no CI/dependencies, no Firebase/Auth/login, signing, permissions, deployment, releases or billing were changed.
- Android/Coconut remains **FROZEN** and untouched.


## 25. Redistribute Grok's unfinished review work to ChatGPT and Gemini — 2026-12-15

### Owner request and preserved completed work
- Grok's usage limit ended before delivery of WN-006B2 and WN-007. Those incomplete assignments are closed under Grok and redistributed.
- Grok's WN-006C Phase 2 report was delivered before quota exhaustion and is integrated in merged PR #68 at `f43b5a422a69d740ab6060fcca7050bd56907cd9`. Preserve Grok attribution; do not redo QA-04/QA-05.
- Gemini delivered WN-006A Phase 1 as a full read-only CHAT_HANDOFF. QA-06 is VERIFIED as a test-coverage gap, not a product defect. Phase 2 report + changelog remains pending.
- Gemini's WN-004 assignment remains active. Its `protocol.rs` and `service.rs` contents match the earlier attached bundle exactly.

### Active allocation
| Task | Owner | Exact read-only scope | Report | Status |
|---|---|---|---|---|
| WN-004 | Gemini | `windows/core/src/protocol.rs`, `windows/core/src/service.rs` only | `agent-reviews/gemini/WN-004-rust-ipc-review.md` | Existing Gemini assignment |
| WN-006A | Gemini | Program.cs protocol/framing scenarios and QA-06 | `agent-reviews/gemini/WN-006A-protocol-test-coverage-review.md` | Phase 1 received; Phase 2 pending |
| WN-006B1 | ChatGPT | Program.cs scenario 7/8 and related fake-core only; QA-01/QA-03 | `agent-reviews/chatgpt/WN-006B1-correlation-start-coverage-review.md` | Phase 0 source access confirmed; Phase 1 pending |
| WN-006B2 | ChatGPT | Program.cs scenarios 9/12/13/21; bounded CoreEngineClient/CoreProtocolModels cross-check; QA-02 | `agent-reviews/chatgpt/WN-006B2-late-response-lifecycle-review.md` | Phase 0 source access confirmed; Phase 1 pending |
| WN-006C | Grok (complete) | Runner, scenario 23, test project and verify.ps1; QA-04/05 | `agent-reviews/grok/WN-006C-test-runner-reliability-review.md` | Complete; PR #68 merged |
| WN-007 | Gemini | main.rs, BoundedJsonLineReader.cs and BoundedJsonBufferWriter.cs only | `agent-reviews/gemini/WN-007-transport-security-review.md` | Reassigned from Grok; Phase 0 awaits actual bundle attachment |

### Non-overlap and safety
- ChatGPT owns WN-006B1/B2. WN-006B1 excludes scenarios 9/12/13/21; WN-006B2 excludes scenarios 7/8.
- Gemini owns WN-004 (protocol.rs/service.rs) and WN-007 (main.rs/reader/writer). Do not cross-read the other task's source files under either ticket.
- Gemini WN-006A Phase 2 is separate; no implementation is authorized.
- Grok's earlier WN-006B2 and WN-007 prompts remain historical. No Grok Phase 0/1/2 delivery is claimed for those tasks.
- Current Gemini WN-007 source bundle: `docs/AI_PROMPTS/GEMINI_WN-007_SOURCE_BUNDLE.txt`, snapshot `f43b5a422a69d740ab6060fcca7050bd56907cd9`. Blob SHAs: main.rs `a1a450308b2868d537d95626722d804cef55b066`; BoundedJsonLineReader.cs `d250c6efa892804861cc745e261763879cc05de8`; BoundedJsonBufferWriter.cs `580579087d60e0599e01fae1808e13555dd78901`.
- Gemini must confirm that the actual .txt attachment is visible/readable before WN-007 Phase 0 is READY.
- All tasks are read-only. W0 remains **NOT VERIFIED**; the known Clippy blocker remains. Android/Coconut remains **FROZEN** and untouched.

## 26. Gemini WN-006A Phase 2 and WN-007 Phase 0 handoffs — 2026-12-15

### Current repository checkpoint and source reconciliation

- **Current main SHA:** `56fdc191389368ef05692df61c9b67a6457d958e`, the merge commit for PR #69. GitHub commit comparison confirms this SHA and `main` are identical (0 ahead / 0 behind).
- **WN-006A source snapshot:** Gemini reviewed bundle snapshot `92ca9c15866c1b8781c6c68d6d12a665f2992ccb`. The live main blob for `windows/tests/Mark33.Windows.Tests/Program.cs` is `f2a7f25c2aad218afb2866164af4f5ec1e88b56d`, identical to Gemini's reviewed blob. The static review therefore still applies to the current source.
- **WN-007 source snapshot:** Gemini's attached bundle is based on `f43b5a422a69d740ab6060fcca7050bd56907cd9`. Each assigned source file was fetched from current main and compared by blob SHA; all are identical:

| WN-007 source file | Current main blob SHA | Bundle comparison |
|---|---|---|
| `windows/core/src/main.rs` | `a1a450308b2868d537d95626722d804cef55b066` | IDENTICAL |
| `windows/src/Mark33.Windows.App/Services/BoundedJsonLineReader.cs` | `d250c6efa892804861cc745e261763879cc05de8` | IDENTICAL |
| `windows/src/Mark33.Windows.App/Services/BoundedJsonBufferWriter.cs` | `580579087d60e0599e01fae1808e13555dd78901` | IDENTICAL |

### Verified handoffs and WN-006A findings

- **WN-006A / Gemini — Phase 2 COMPLETE (`CHAT_HANDOFF`).** The full report and the proposed append-only changelog entry were received. Report: `agent-reviews/gemini/WN-006A-protocol-test-coverage-review.md`.
- **QA-06 — VERIFIED (test-coverage gap only):** all child malformed JSON, invalid UTF-8, oversized-frame and stdout-EOF fault injections are triggered during the startup `health` handshake. The malformed/invalid/oversized fake modes voluntarily exit after writing their invalid frame, so the current assertions do not independently prove supervisor termination of a still-live helper after startup.
- **WN6A-GAP-01 through WN6A-GAP-04 — VERIFIED (LOW, test-coverage gaps only):** exact 64 KiB CRLF/unterminated-EOF boundary; empty response line; exact serialized UTF-8 byte-limit boundary; post-startup stderr flood interleaved with active commands.
- **Not verified/deferred:** duplicate or unknown response `requestId` handling is outside WN-006A's permitted read-only scope.
- These are coverage findings and recommendations, **not confirmed production defects**. Any implementation requires a separate owner-approved task.

### WN-007 readiness

- **WN-007 / Gemini — Phase 0 READY FOR PHASE 1 (`CHAT_HANDOFF`).** Gemini confirmed that the actual attached `GEMINI_WN-007_SOURCE_BUNDLE.txt` was fully readable. The exact source files were unchanged between its bundle snapshot and current main.
- No branch or push was attempted by Gemini. No source/report/changelog files were modified by Gemini during Phase 0. Phase 1 has **not** started. Next command: `START NEXT PHASE — WN-007`.

### Global verification and safety boundary

- No local Rust/.NET/PowerShell execution or Windows runtime tests were performed for these handoffs. The known CI baseline still has the Clippy failure on unused `CoreRequest.payload` under `-D warnings`; later Release/.NET/WPF gates and the physical ASUS smoke test remain NOT RUN.
- **W0 remains NOT VERIFIED.** These static reviews do not clear the Clippy blocker or prove runtime behavior.
- Coordinator changes are documentation/report-only. No files under `windows/**` were changed. No CI, dependency, Firebase/Auth/login, signing, permissions, deployment, release or billing settings changed.
- Android/Coconut remains **FROZEN** and untouched.

### PR submission status

- The documentation/report integration is submitted as [PR #70](https://github.com/thevloger2024/mark33/pull/70), currently **OPEN / NOT MERGED**.
- The PR changes exactly the five files listed in the task handoff and contains no Windows source/test/project/script/CI or Android/Coconut files. No merge has been performed.

## 27. Gemini WN-007 Phase 1 local IPC transport/security review — 2026-12-15

### Source snapshot reconciliation

- **Gemini bundle snapshot:** f43b5a422a69d740ab6060fcca7050bd56907cd9.
- **Current main:** f35183ce75166da56511b49ce8788c4b52e22cee (PR #70 merge commit).
- The exact blobs for all three files in the WN-007 allowlist were re-fetched from current main and match Gemini's bundle exactly:

| File | Current main blob SHA | Result |
|---|---|---|
| windows/core/src/main.rs | a1a450308b2868d537d95626722d804cef55b066 | IDENTICAL |
| windows/src/Mark33.Windows.App/Services/BoundedJsonLineReader.cs | d250c6efa892804861cc745e261763879cc05de8 | IDENTICAL |
| windows/src/Mark33.Windows.App/Services/BoundedJsonBufferWriter.cs | 580579087d60e0599e01fae1808e13555dd78901 | IDENTICAL |

### Phase 1 handoff and findings

- **WN-007 / Gemini — Phase 1 COMPLETE (CHAT_HANDOFF).** The full read-only report and proposed append-only changelog entry were received and integrated at agent-reviews/gemini/WN-007-transport-security-review.md. Gemini did not start Phase 2; the owner explicitly instructed it to stop after Phase 1.
- **Scoped positive controls:** crate-level forbid(unsafe_code); fatal entry-point error to stderr with non-zero exit; 64 KiB inbound payload bound with one-byte CRLF allowance; strict UTF-8 decoding; fixed 4 KiB stream reads; checked fixed-capacity outbound serialization and WrittenMemory payload enforcement.
- **WN7-01 — LOW:** a new 65,537-byte line buffer is allocated per ReadLineAsync call. The 10,000-call illustration is cumulative transient allocation traffic, not peak live memory.
- **WN7-02 — LOW / conditional:** after a mid-frame protocol exception, unread buffered tail bytes may remain; a future caller reusing the same reader instance could desynchronize framing. Whether current CoreEngineClient reuses the reader after an exception is outside WN-007 scope and remains NOT VERIFIED.
- **WN7-03 — LOW / conditional contract question:** writer capacity bounds serialized JSON payload bytes; the class does not append LF/CRLF. The reader's 64 KiB content bound excludes delimiters. Since caller delimiter writing and Rust-side byte limit are outside this allowlist, end-to-end delimiter accounting is NOT VERIFIED, not a confirmed off-by-one defect. The question belongs to WN-004.
- **WN7-04 — LOW / informational future-phase note:** writer allocates maximumCapacity + 4096 bytes per instance and exposes no reset/zeroization method. This is not a current W0 sensitive-data vulnerability; reconsider only before future sensitive-payload or high-frequency use.
- No CRITICAL, HIGH or MEDIUM vulnerability was identified in the three reviewed files. The report does not certify the complete IPC architecture.

### Explicitly out of scope

- Rust service loop, stdin EOF, stdout framing/flush and stderr diagnostics in service.rs.
- Rust protocol schema, request IDs, allowlisting and unknown-command rejection in protocol.rs.
- WPF process creation, stderr handling, timeouts, cancellation and process-tree cleanup in CoreEngineClient.cs.
- All Android/Coconut files.

### Verification and safety boundary

- Static source reads and exact blob comparisons: PASS.
- Gemini local tests/builds and coordinator local tests/builds: NOT RUN.
- CI baseline cited by the report: Rust fmt PASS; Rust tests 13/13 PASS; Clippy FAIL on unused CoreRequest.payload; subsequent Release/.NET/WPF/ASUS checks NOT RUN.
- **W0 remains NOT VERIFIED.** This review does not prove runtime behavior or clear the Clippy blocker.
- No source, test, project, script, CI, dependency, Firebase/Auth/login, signing, permission, deployment, release or billing files changed. Android/Coconut remains FROZEN.

### PR submission status

- Integrated in PR #71, OPEN / NOT MERGED.
- Phase 2 remains NOT STARTED; no later phase is assumed or auto-advanced.

### PR #71 submission record

- The WN-007 Phase 1 handoff is submitted as [PR #71](https://github.com/thevloger2024/mark33/pull/71), OPEN / NOT MERGED.
- Base: f35183ce75166da56511b49ce8788c4b52e22cee.
- Branch: agent/chatgpt/wn-007-review-handoff-2026-12-15; PR head at creation: 2f55e70240de2fbf8bdbfb3f02f4c6b03fb43dfa.
- Exact changed-file list: AI_TEAM_HUB.md; agent-reviews/gemini/WN-007-transport-security-review.md; docs/AI_CHANGELOG.md; docs/AI_PROMPTS/README.md; docs/WINDOWS_IMPLEMENTATION_PLAN.md.
- Compare: 5 commits ahead / 0 behind; exact five intended documentation/report files only. No source, test, CI, project, script or Android/Coconut files changed.
- No merge has been performed. WN-007 Phase 2 remains NOT STARTED.



## 28. WN-008 — Clippy blocker correction and reproducible Cargo lock — 2026-12-15

### Owner authorization and source evidence

- The project owner directly authorized Windows implementation work and PR submission on 2026-12-15. The owner will review/merge PRs; no direct merge is performed by ChatGPT.
- Base `main`: `5ea306301b5c5b6f15a4fca82cf40dc9dc5c9f6e`; WN-007 Phase 1 report PR #71 is merged.
- Actions run #122 (`49373860658`) ran the existing Windows W0 workflow on the WN-007 documentation PR. Rust formatting passed; all 13 Rust tests passed; Clippy failed on `CoreRequest.payload` being unused under `-D warnings`. Release, .NET build, all 23 WPF/fake-core scenarios and ASUS smoke were not run.
- `windows/core/Cargo.lock` is not yet tracked in the repository. CI generated a lock during the prior Cargo test step, as evidenced by the subsequent `cargo clippy --locked` command reaching compilation; the exact generated file must be captured, reviewed and committed rather than reconstructed manually.

### Minimal source correction

- In `windows/core/src/protocol.rs`, W0 dispatch currently accepts the established JSON `payload` envelope but does not consume the deserialized field.
- Explicitly read the field into an underscore-prefixed local, then destructure the remaining request fields. The value is dropped exactly as before; W0 command behavior and the `payload` JSON key remain unchanged.
- Do not use lint suppressions. Add one regression test showing that a non-null payload remains accepted for the W0 `health` command and does not change the health response.

### Reproducible lock capture

- Add a single `actions/upload-artifact@v4` step to the Linux source-check job after Rust verification, with `if: always()`, to expose the exact CI-generated `windows/core/Cargo.lock` even when Clippy fails later in the verification step.
- Keep workflow token permissions read-only. Do not change required checks, toolchain pins, dependencies, billing or runner allocation.
- Download/read the lock artifact, verify its origin from the WN-008 workflow run, and commit those exact bytes as `windows/core/Cargo.lock`. No manual version/checksum fabrication is allowed.

### Acceptance and release boundary

- Rust format, locked tests, Clippy with warnings denied and locked Release build must all pass.
- Windows x64 verification must continue through the .NET 10 Release build and all 23 WPF/fake-core scenarios.
- ASUS ExpertBook P1 smoke is an owner-local gate and remains NOT RUN until the owner tests the built application.
- W0 remains NOT VERIFIED until all required gates are evidenced. No installer or release is authorized by this task.
- Rollback: revert the WN-008 PR commit(s); no user data, application identity, Firebase/Auth, permissions, signing, deployment or Android files are changed.

### Current WN-008 delivery status

- Branch: `agent/chatgpt/wn-008-clippy-lockfile-2026-12-15`.
- Initial Clippy/Cargo.lock PR #72 was merged at `16620b1c13fbd68c6d440dd3f1350c13f43f805e`; the follow-up C#/packaging PR #73 was merged at `8bff96d2aa472d292fe77b613bb41298dba96488`.
- CI run #126 (`49491425366`) on the merged build reached .NET compilation after all Rust gates passed; it failed on 15 WPF/WinForms and missing `System.IO` diagnostics. WPF/fake-core scenarios and packaging were not reached.
- WN-009 follow-on namespace/import corrections were merged in PR #74 at `794ed78878cf998ea0f0e0d010ad8802f30330e7`; CI run #127 still reported two remaining `Color.FromRgb` ambiguity errors in `MainWindow.xaml.cs`, now assigned to WN-010.
- Local Rust/.NET/PowerShell execution: NOT RUN because those toolchains are absent from this execution environment.
- Android/Coconut: FROZEN and untouched.
### WN-008 CI #123 findings and Windows candidate packaging — 2026-12-15

- Workflow run #123: `49376209669`, commit `de5c9cce55329317936ead8b6d0a86f94511bd6d`, ended FAILURE.
- Verified from the Windows job log: Rust formatting PASS; Rust tests 14/14 PASS; Clippy with warnings denied PASS; locked Rust Release build PASS.
- Both Linux Windows-targeted .NET compile and Windows x64 verification then stopped at the same five C# compile diagnostics: one WPF/WinForms `Application` ambiguity, missing `System.IO` for `Stream` and `IOException` in `BoundedJsonLineReader.cs`, and missing `System.IO` for `IOException` in `CoreEngineClient.cs`. The WPF/fake-core scenario runner was therefore NOT REACHED.
- Corrective commits on the WN-008 branch qualify the WPF base as `System.Windows.Application` and add explicit `System.IO` imports to the two IPC service files. No runtime behavior or project dependency was intentionally changed.
- The exact `Cargo.lock` was extracted from Actions artifact `windows-core-cargo-lock` (artifact ID `16815750798`, run #123) and committed as `windows/core/Cargo.lock`; SHA-256 of the extracted file: `4974ed277734d1a7cd317832ff2383235d8c999a56f3b305f0c74847dcaccdc4`.
- A Windows x64 candidate packaging step is now defined after the complete verification gate. It publishes a self-contained WPF application, verifies both `Mark33.Windows.Companion.exe` and `core/mark33-core.exe`, creates a ZIP and uploads it as a seven-day Actions artifact. It is not a GitHub release or installer.
- **Current delivery:** PR #72 and PR #73 are merged. CI run #126 exposed 15 additional compile diagnostics; WN-009 contains targeted fixes and awaits CI. No verified app ZIP or EXE exists yet.
- **Still required:** all 23 WPF/fake-core scenarios, candidate publish and ZIP upload, followed by owner-local ASUS ExpertBook P1 smoke. W0 remains NOT VERIFIED until the full gates pass.


## 29. WN-009 — resolve WPF/WinForms symbol collisions and System.IO imports — 2026-12-15

### Source evidence

- PR #72 merged at `16620b1c13fbd68c6d440dd3f1350c13f43f805e`; PR #73 merged at `8bff96d2aa472d292fe77b613bb41298dba96488`.
- Windows W0 workflow run #126 (`49491425366`) passed the Rust gates and captured its Cargo.lock artifact, then failed at Windows-targeted .NET compilation. Linux and Windows jobs both failed before WPF/fake-core tests; packaging steps were skipped.
- The Linux compiler log reported 15 diagnostics: WPF/WinForms `MessageBox`, `Clipboard`, `Application` and WPF/System.Drawing `Color` ambiguities in the desktop files, plus missing `System.IO` symbols (`Path`, `Directory`, `File`, `FileInfo`, `IOException`) in `DiagnosticLog.cs` and `IOException` in `MainWindow.xaml.cs`.

### Authorized narrow corrections

- Qualify the WPF message-box call in `App.xaml.cs`.
- In `MainWindow.xaml.cs`, explicitly import `System.IO`; qualify the WPF clipboard and application APIs; and alias `System.Windows.Media.Color` as `MediaColor`.
- In `DiagnosticLog.cs`, explicitly import `System.IO`.
- Preserve WinForms only for the existing tray icon/menu/notification-area functionality. Do not remove the tray feature or disable WinForms.

### Acceptance and status

- Run the Linux cross-target .NET build and the Windows x64 verification gate again.
- Require the full 23 WPF/fake-core scenarios to pass, then verify self-contained `win-x64` publish, both executable files in the output, ZIP creation and artifact upload.
- No installer or GitHub release is created by WN-009. Owner-local ASUS ExpertBook P1 smoke remains required.
- WN-009 was submitted in PR #74 and merged at `794ed78878cf998ea0f0e0d010ad8802f30330e7`. Its CI run #127 passed Rust gates but the Linux .NET compile still failed on two remaining WPF/System.Drawing `Color` ambiguities; Windows runtime tests/package remain unverified.
- W0 remains NOT VERIFIED. Android/Coconut remains FROZEN and untouched.


## 30. WN-010 — complete remaining WPF media color qualification — 2026-12-15

### Source evidence

- PR #74 (WN-009) was merged by the owner at main commit `794ed78878cf998ea0f0e0d010ad8802f30330e7`.
- CI run #127 (`49491826245`) passed Rust formatting, 14/14 Rust tests, Clippy and locked Release build; Linux Windows-targeted .NET compilation failed on exactly two remaining `Color` ambiguity errors at the final branches of `MainWindow.xaml.cs`.
- The file already defines `using MediaColor = System.Windows.Media.Color;`; one branch used the alias and two branches still referenced the ambiguous `Color.FromRgb`.

### Minimal correction

- Replace the two remaining `Color.FromRgb` references with `MediaColor.FromRgb`.
- No tray functionality, UI behavior, project settings, imports, dependencies or runtime logic are otherwise changed.

### Acceptance

- Re-run Linux Windows-targeted .NET compile and Windows x64 verification.
- Require all 23 WPF/fake-core tests, portable self-contained win-x64 publish, EXE presence checks, ZIP creation and Actions artifact upload.
- Owner-local ASUS ExpertBook P1 smoke remains required after download.
- WN-010 is delivered on branch `agent/chatgpt/wn-010-finish-wpf-color-alias-2026-12-15` via a reviewable PR; no direct merge.
- W0 remains NOT VERIFIED. Android/Coconut remains FROZEN and untouched.
### WN-010 CI #129 follow-up

- Run #129 (`49492174584`) confirmed the two app-side `Color` ambiguities are gone: the next .NET compiler failure moved into the test project and reported exactly two missing `System.IO` symbols (`Stream` and `SeekOrigin`) in `windows/tests/Mark33.Windows.Tests/Program.cs`.
- Added explicit `using System.IO;` to the Windows test runner. This is a namespace-only compile correction; the 23 scenario definitions and assertions are unchanged.
- The Linux build reached this test-project compile, so the WPF app project itself compiled successfully in this job. Overall Linux job still FAIL until the test-project compile passes; Windows test/package stage is pending at the time of the correction.
- Re-run CI after this commit. No verified ZIP exists yet.
### WN-010 CI #134 Windows test-launcher finding

- Run #134 (`49492415729`) passed the complete Linux job: locked Rust checks and Windows-targeted .NET solution compilation succeeded.
- The Windows x64 build also succeeded with 0 errors (one existing WFO0003 high-DPI manifest warning). The verification script then tried to launch `Mark33.Windows.Tests.exe` from `bin/Release/net10.0-windows`, but the solution's `Platform=x64` build output is actually under `bin/x64/Release/net10.0-windows`.
- Updated `windows/scripts/verify.ps1` to require the x64 test DLL at the exact build output path and invoke it with `dotnet <dll>`. This avoids an implicit default output path and does not alter test logic.
- WPF/fake-core scenarios were not run in #134; portable ZIP publish/upload was skipped. This script correction is committed in WN-010 and needs a fresh CI run.
### WN-010 CI #136 runtime test-harness findings and corrections

- Run #136 (`49492857478`) passed the Linux source/compile job and Windows Release build (0 compile errors) but the Windows test runner reported 12/23.
- Evidence showed fake-core tests were relaunched via `Environment.ProcessPath`. Running the test DLL through `dotnet.exe` made the child process resolve to the dotnet host rather than the test apphost, so health/JSON checks failed. The WPF lifecycle test also still searched the old non-x64 app output directory.
- Updated `windows/scripts/verify.ps1` to launch `bin/x64/Release/net10.0-windows/Mark33.Windows.Tests.exe` directly. Updated `WpfLifecycleSmokeAsync` to locate `Mark33.Windows.Companion.exe` under `bin/x64/Release/net10.0-windows`.
- No scenario assertions or application runtime code were changed. Fresh Windows CI must verify all 23 scenarios and then publish/upload the ZIP. W0 remains NOT VERIFIED.


### WN-010 CI #141/#142 — 21 of 23 scenarios pass; two process-edge cases remain

- Run #141 (`49493910817`) and run #142 (`49494523543`) both passed the complete Linux job: Rust format, 14/14 Rust tests, Clippy with warnings denied, locked Release build, and Windows-targeted .NET solution compile.
- Windows x64 build succeeded with 0 compile errors. The direct x64 test apphost path and WPF tray lifecycle path now work. The test runner reported **21/23 passed** in both runs.
- Passing coverage includes normal/concurrent core startup, request correlation, graceful and forced shutdown, child exit/error parsing, path-redacted diagnostics, and WPF launch/minimize/restore/tray/exit lifecycle.
- The remaining failures were:
  1. `stdout EOF with living child is terminated`: StartAsync cleanup exceeded its five-second test bound because the stdout pump killed the child but did not await process exit before surfacing the failure; cleanup could then spend additional time awaiting a shutdown reply on an unusable output channel.
  2. `blocked IPC write times out and terminates unresponsive helper`: the previous concurrent workload did not deterministically force a writer to remain queued behind the serialized pipe lock on hosted Windows.
- Corrective source changes on this branch:
  - `CoreEngineClient.StopCoreAsync` skips a shutdown request when the stdout response pump has already completed.
  - `PumpStandardOutputAsync` now waits up to two seconds for the killed helper to exit before failing pending requests.
  - A request whose deadline expires while waiting for the serialized pipe writer now terminates the stalled helper (caller-requested cancellation is not treated as a timeout).
  - The blocked-write test now queues 256 near-maximum frames to exceed even generously buffered Windows anonymous pipes; scenario assertions remain unchanged.
- These source/test changes are committed on WN-010 branch and await fresh CI. ZIP publish/upload has not yet run. **W0 remains NOT VERIFIED.**


## WN-010 final CI and portable Windows candidate — 2026-12-15

This section supersedes the pending/failing test and no-artifact status recorded in the earlier WN-010 subsections.

- **Final workflow run:** #151, ID `49497386630`, head `30d8f77c271576c643b67594b1b8621384f5beba`, conclusion SUCCESS.
- **Linux/Rust job:** Rust format PASS; Rust unit tests 14/14 PASS; Clippy with warnings denied PASS; locked Release build PASS; Windows-targeted .NET solution compile PASS.
- **Windows x64 job:** Release build PASS; W0.1/W0 fake-core + WPF suite **23/23 PASS**; self-contained win-x64 publish PASS; required desktop and Rust-core executable checks PASS; ZIP creation and upload PASS.
- **CI artifact:** `mark33-windows-x64-candidate`, artifact ID `16859411140`, Actions artifact archive digest `42cad7edcc3b893282dd36fd47832b9dfb363bac4408ede752b24d046cfd2f2b`. The Actions download contains the generated portable ZIP as its single inner file; the extracted portable package SHA-256 is `907ec3b1e2c2dec6cbada8fd67d9a8575d1dc5b4b76a7e3611091106684169b6` (about 73 MB).
- **Package contents verified:** root `Mark33.Windows.Companion.exe` and `core/mark33-core.exe` are present; ZIP integrity test reports no errors.
- **Delivery:** the portable ZIP was downloaded and attached to the owner in chat. It is a portable W0.1 Windows shell, not an installer or public GitHub Release.
- **Remaining owner validation:** extract the full ZIP and run `Mark33.Windows.Companion.exe` on the ASUS ExpertBook P1. This local hardware smoke has not been run by CI and remains owner-local; do not mark full W0 verified until this check is recorded.
- **PR #76** remains OPEN / owner-review-only and unmerged at the time of this update. Owner retains merge control.
- **Safety boundary:** Android/Coconut remains FROZEN and untouched; no Firebase/Auth/login, signing, permission escalation, deployment, release, billing or repository settings changes.


## 31. WN-011 — correct x64 test-host paths and complete Windows candidate verification — 2026-12-15

### Source evidence

- Base main: c74e2c28fe592eb35b8480fb4d251dc5aef8988b; PR #75 (WN-010 plus the test-project System.IO import) is merged.
- Latest main push Actions run #130: 49492573167.
- Rust formatting, 14/14 Rust unit tests, Clippy with warnings denied and locked Rust Release build passed. Linux Windows-targeted .NET Release compilation passed.
- Windows x64 .NET solution build passed and produced the app and test assemblies under bin/x64/Release/net10.0-windows.
- The verification script then invoked dotnet run --no-build, which looked for tests/Mark33.Windows.Tests/bin/Release/net10.0-windows/Mark33.Windows.Tests.exe. The real output path includes the x64 segment, so the runner process could not be started. This is a verification-path mismatch, not evidence that any of the 23 scenarios passed or failed.
- The WPF lifecycle smoke test in Program.cs similarly searched the app under bin/Release instead of bin/x64/Release. It had not yet run.

### Minimal correction

- In windows/scripts/verify.ps1, validate and launch the built x64 Release test apphost at tests/Mark33.Windows.Tests/bin/x64/Release/net10.0-windows/Mark33.Windows.Tests.exe. Invoke the real apphost so fake-core tests continue to receive a valid Environment.ProcessPath; do not launch the DLL through dotnet.
- In windows/tests/Mark33.Windows.Tests/Program.cs, update the WPF lifecycle smoke-test executable path to src/Mark33.Windows.App/bin/x64/Release/net10.0-windows/Mark33.Windows.Companion.exe.
- Keep the 23 existing scenario registrations/assertions, application behavior, core protocol and all verification gates unchanged.

### Acceptance and delivery

- Re-run CI on the dedicated WN-011 PR branch.
- Require Rust gates, Linux .NET compile, Windows .NET Release build, all 23 WPF/fake-core scenarios, self-contained win-x64 publish, presence of both desktop and Rust core executables, ZIP creation and Actions artifact upload.
- The artifact is a seven-day portable candidate for owner testing, not an installer or public GitHub release.
- Owner-local ASUS ExpertBook P1 smoke remains required after the ZIP is downloaded. W0 stays NOT VERIFIED until that gate passes.
- No direct merge by ChatGPT. Owner retains review/merge control.
- Android/Coconut, Firebase/Auth/login, signing, permissions, production deployment, billing and repository settings remain untouched.


## 32. WN-012 — first usable Windows phone tools: verified ADB discovery + scrcpy screen control — 2026-12-15

### Owner authorization and verified baseline

- The owner explicitly requested the Windows Companion be upgraded from a dashboard-only foundation to real tools.
- Base main: `5281b67bbdd8baf8705a9b2f52fd80a5d77508da`.
- Latest main Actions run #156 (`49501076960`) completed SUCCESS: Rust gates, Windows x64 build, 23/23 WPF/fake-core scenarios and portable ZIP package all PASS. Owner ASUS ExpertBook P1 hardware smoke remains NOT RUN.

### First usable vertical slice

- Bundle official Genymobile scrcpy Windows x64 v5.1 with its accompanying ADB, using the published official archive URL and SHA-256:
  - URL: `https://github.com/Genymobile/scrcpy/releases/download/v5.1/scrcpy-win64-v5.1.zip`
  - SHA-256: `c605b06a5875f54dcceecc499dcee0eca0e3102ecfacf738660c12dbcbdc78d4`
- The Windows packaging workflow downloads only this pinned official archive, checks its SHA-256 before extraction, retains the upstream files/notices, and writes a manifest with the archive and executable hashes. A mismatch blocks packaging.
- Runtime verifies the bundled ADB/scrcpy executable hashes against the manifest before execution.
- Add a bounded ADB scanner that runs only the fixed `adb devices -l` command, enforces timeout/output limits and parses `device`, `unauthorized`, `offline` and unknown states. Malformed serials and unexpected states cannot launch scrcpy.
- Let the owner select an ADB-authorized device and start/stop the matching scrcpy session. Always pass the device serial as a separate process argument; do not construct a shell command. Disable audio forwarding by default.
- Display an explicit explanation: **ADB authorized is not MARK 33 paired**. The current work does not pretend the secure Coconut identity/session workflow is implemented.

### Exact Windows ownership and paths

- New `windows/src/Mark33.Windows.App/Services/PhoneToolService.cs`.
- Update only the WPF device/tool UI in `windows/src/Mark33.Windows.App/MainWindow.xaml` and `MainWindow.xaml.cs`.
- Add deterministic parser/tool-integrity tests to `windows/tests/Mark33.Windows.Tests/Program.cs`; retain all existing W0 process/tray scenarios unchanged.
- Update the existing `.github/workflows/windows-w0.yml` packaging step to include the pinned tool bundle after successful tests.
- Update `windows/README.md` and `windows/THIRD_PARTY_NOTICES.md` with actual support boundaries, pinned provenance, licenses and bundled-tool notices.
- Update this plan, the AI prompt index, the new `docs/AI_PROMPTS/CHATGPT_WN-012_PROMPT.md`, the Hub and append `docs/AI_CHANGELOG.md` only after the completed batch is verified.

### Explicit exclusions and later phases

- No changes to Android/Coconut, root `app/**`, Gradle/APK/signing, `shared/**`, protocol v1/v2, Firebase/Auth/OAuth, or deployment/repository settings.
- No arbitrary ADB shell, silent wireless ADB pairing, remote shell, hidden capture, camera/microphone recording, file-system browsing, file transfer, clipboard sync, telemetry, wake, or Windows control in this first batch.
- Next separately verified Windows slices: secure owner-approved pairing over a local authenticated transport; explicit capability negotiation; consent-scoped file/media transfer and telemetry; individually approved camera/microphone; then allowlisted PC input/app/power actions. Android integration remains blocked by the owner freeze until explicit unfreeze and coordinated shared-protocol approval.

### Verification and release boundary

- Preserve all existing Rust/.NET checks and WPF/fake-core tests; add unit tests for ADB parsing and malformed input.
- CI must verify archive hash, required executables and a bounded manifest covering every extracted tool file, then publish a portable win-x64 ZIP with upstream notices included.
- Report build/test and package status as PASS/FAIL/NOT RUN; do not infer USB support from CI alone.
- ASUS ExpertBook P1 and POCO M6 5G USB/ADB authorization/scrcpy real-device smoke remains NOT RUN until tested by the owner.
- No installer or production release is authorized by this task. Owner retains PR review/merge authority.


## 33. WN-014 — on-demand USB phone battery and shared-storage snapshot — 2026-12-15

### Scope and baseline

- This is a stacked, Windows-only feature PR based on WN-013's USB file-transfer branch; it intentionally does not wait for PR #80 to merge.
- No Android/Coconut source, APK, Gradle, shared protocol, Firebase/Auth/OAuth, deployment, signing, repository settings or existing desktop/tray/core lifecycle changes.
- The UI performs a single refresh only when the owner presses **Refresh phone status**. There is no periodic polling, background scheduler or network listener.

### Implementation

- Add immutable battery/storage result models and pure parsers.
- Battery source: fixed `adb -s <selected serial> shell dumpsys battery`. Parse battery level 0–100; status codes 1–5; explicit USB/AC/Wireless powered flags; optional temperature in tenths of a degree, voltage in millivolts, and technology label. Missing/unrecognized optional values remain unavailable; impossible values are discarded.
- Storage source: fixed `adb -s <selected serial> shell df -k /sdcard`. Parse only well-formed rows with non-negative values, checked KiB-to-byte conversion, valid percentage and a known mountpoint. Prefer the shared user-storage mount rather than Android's internal app-data mount.
- Every query revalidates that the selected serial is still an ADB-authorized USB device; the existing bundled ADB/scrcpy hash manifest remains verified before process launch.
- Expose only two exact read-only argument vectors through a dedicated allowlist: `shell dumpsys battery` and `shell df -k /sdcard`. The helper keeps its bounded process timeout and stdout/stderr limits. Any unrecognized command vector is rejected.
- Add a WPF status card showing battery percent/status/source/temperature/voltage and shared-storage total/used/free; status is reset when another phone is selected.
- Shutdown cancels in-flight status queries and awaits the status operation lock before disposing the shared phone tool service.

### Verification

- Preserve WN-012/013 regression coverage; add four deterministic parser tests (valid battery; invalid battery/unknown state; shared storage preference and byte conversion; malformed/impossible storage) and one exact command-allowlist test.
- Expected Windows test total: **36/36** (31 previous + 5 new).
- Run Rust fmt/tests/Clippy/locked Release, Windows-targeted .NET compile, Windows x64 Release build/test runner, pinned scrcpy archive and 16-file manifest checks, and portable ZIP creation/upload.
- ASUS ExpertBook P1 + POCO M6 5G physical status test remains owner-local and NOT RUN until the owner tests it.

### Rollback

Revert WN-014 only. WN-013 file transfer and WN-012 screen control remain in the underlying branch; Android/Coconut remains frozen.


## 34. WN-015 — public Android device identity and OS build information — 2026-12-15

### Scope and branch stacking

- Windows-only feature branch stacked on WN-014; target PR base is the WN-014 branch so this PR carries only identity information.
- Does not wait for WN-014, WN-013 or WN-012 PRs to merge.
- Android/Coconut remains FROZEN; no Android/Kotlin/Gradle/APK, shared protocol, Firebase/Auth/OAuth, signing, deployment or repo settings changes.

### User-visible tool

- Add **Refresh device information** to the Windows Companion for the currently selected ADB-authorized USB phone.
- Show only manufacturer, model, Android release, API level and Android security patch date.
- Do not query or expose serial number, IMEI, SIM/phone number, account data, SSID, BSSID, cell identifiers or all-properties dumps.
- User explicitly presses refresh; no background polling or network listener.

### Exact ADB property allowlist

Only the exact argument vectors below are accepted:
- `shell getprop ro.product.manufacturer`
- `shell getprop ro.product.model`
- `shell getprop ro.build.version.release`
- `shell getprop ro.build.version.sdk`
- `shell getprop ro.build.version.security_patch`

Every property query revalidates the selected ADB-authorized USB device and uses the existing bounded ADB process supervision. Unknown property names and `getprop` with no property are denied.

### Parsing and tests

- Add bounded public identity models, a pure parser and a serialized service.
- Reject missing/overlong required manufacturer/model/release; strip control characters; accept API only in 1–100; accept security patch only in strict `yyyy-MM-dd` format. Invalid optional metadata stays "Not reported".
- Add two parser tests and one exact property allowlist test. Preserve all 39 earlier tests; expected Windows suite becomes **42/42**.
- Run full CI: Rust gates, Windows-targeted .NET compile, Windows x64 Release, all 42 scenarios, official pinned scrcpy archive, 16-file tool manifest and portable ZIP upload.
- Physical ASUS ExpertBook P1 + POCO M6 5G readout remains owner-local NOT RUN until tested.

### Rollback

Revert only WN-015. Lower stacked batches WN-012/013/014 remain independently reviewable.


## 35. WN-016 — one-shot USB phone screenshot to local PNG — 2026-12-15

### Scope and owner instruction

- Windows Companion only; this is stacked on the WN-015 branch and must target that branch for a clean PR diff.
- Does not wait for WN-015 or any earlier PR to merge.
- Android/Coconut remains FROZEN; no Android source, Gradle/APK, shared protocol, Firebase/Auth/OAuth, signing, deployment, repo settings or existing workflows are changed.

### User tool and data flow

- Add **Save phone screenshot** for the currently selected ADB-authorized USB phone.
- A Windows Save File dialog is shown first; no capture occurs until the user chooses a local PNG path.
- Capture exactly one current frame through fixed ADB arguments: exec-out screencap -p.
- Save only to the selected PC path. No device-side file, video recording, clipboard, network upload, cloud relay or background capture.

### Safety limits

- Exact ADB allowlist contains exec-out screencap -p; arbitrary binary output commands are rejected.
- Revalidate the selected phone is authorized over USB before capture.
- Process timeout: 25 seconds. Stdout is binary-read and continuously drained; stored bytes are capped at 32 MiB. stderr remains bounded.
- Validate PNG signature, IHDR, dimensions, chunk lengths and CRCs, required IDAT/IEND sequence and absence of trailing data.
- Maximum dimension 8192 × 8192 and 64 million pixels.
- Save using a unique temporary file in the chosen local folder, then atomic no-overwrite move. Refuse existing destination files and non-PNG extensions.
- Active capture is cancelled on app exit; temporary local files are removed on cancellation/failure when possible.

### Verification

- Add three PNG/save policy tests (valid PNG and dimensions; reject corrupted/oversized PNG; local save/no-overwrite) plus one exact screenshot command allowlist test.
- Preserve all previous 39 scenarios; expected suite becomes **43/43 Windows tests**.
- Require Rust fmt/tests/Clippy/locked Release, Windows-targeted .NET compile, Windows x64 Release and all 43 scenarios, pinned official scrcpy bundle and 16-file tool manifest checks, and portable ZIP creation/upload.
- Actual ASUS ExpertBook P1 + POCO M6 5G screenshot test remains owner-local NOT RUN until performed.

### Rollback

Revert only WN-016. The earlier stacked USB tools remain separately reviewable.


## 36. WN-017 — deterministic screenshot ADB process-policy coverage — 2026-12-15

### Scope and stacking

- Second Windows-only batch after WN-016 PR #83; branch `agent/chatgpt/wn-017-screenshot-process-tests-2026-12-15`, based on WN-016 branch `agent/chatgpt/wn-016-usb-phone-screenshot-2026-12-15`.
- This is process-boundary hardening and deterministic regression coverage only. It adds no user-visible feature and no new ADB command.
- Android/Coconut remains FROZEN. Do not touch `app/**`, Gradle/APK/signing, shared protocol, Firebase/Auth/OAuth, permissions, release or existing workflow definitions.

### Implementation

- Extract the one-shot screenshot `ProcessStartInfo` construction into `PhoneScreenshotAdbProcessPolicy.cs`; the live service and tests use the same helper.
- Build only the exact argument vector `-s <validated serial> exec-out screencap -p` using `ArgumentList`; keep shell execution disabled, stdout/stderr redirected and the verified tools directory as working directory.
- Extract bounded binary stdout reading into the same policy helper. It may retain at most the configured 32 MiB, must continue draining the redirected pipe through EOF after the limit is exceeded, then reject the oversized result.
- Preserve cancellation propagation and existing 25-second process supervision. No process is started by the deterministic policy tests.

### Exact files — ten

1. `windows/src/Mark33.Windows.App/Services/PhoneScreenshotAdbProcessPolicy.cs` (new)
2. `windows/src/Mark33.Windows.App/Services/PhoneToolService.cs`
3. `windows/tests/Mark33.Windows.Tests/PhoneScreenshotAdbProcessPolicyTests.cs` (new)
4. `windows/tests/Mark33.Windows.Tests/Program.cs`
5. `windows/README.md`
6. `docs/WINDOWS_IMPLEMENTATION_PLAN.md`
7. `docs/AI_PROMPTS/CHATGPT_WN-017_PROMPT.md` (new)
8. `docs/AI_PROMPTS/README.md`
9. `AI_TEAM_HUB.md`
10. `docs/AI_CHANGELOG.md` (append-only)

### Verification

- Add five deterministic cases: exact fixed process arguments/redirection; unsafe serial rejection; exact-limit multi-chunk binary read; oversized stream fully drained then rejected; pre-cancelled read propagates cancellation.
- Preserve all 43 previous Windows scenarios; expected aggregate becomes **48/48**.
- Run Rust fmt/tests/Clippy/locked Release, Windows-targeted .NET compile, Windows x64 Release build/test runner, pinned official scrcpy bundle and 16-file manifest checks, and portable ZIP creation/upload.
- Do not report these tests as PASS until CI actually runs on the WN-017 PR head. Real ASUS/POCO screenshot smoke remains owner-local.

### Rollback

Revert only WN-017; WN-016's one-shot screenshot implementation and earlier USB tool batches remain independently reviewable.
### WN-012 final merge and candidate verification — 2026-12-15

- **PR #78:** merged by the owner at `fcf3da07f000ede5a7afaf185952f1666db87f93`; source head `e339157113a0a8dc98ee79e3e656645a98c4fc02`.
- **CI run #157** (`49504809988`): all jobs SUCCESS. Rust fmt, 14/14 Rust unit tests, Clippy with warnings denied, locked Release, Linux Windows-targeted .NET compile, Windows x64 Release build and all **25/25 Windows scenarios** PASS.
- The two added deterministic tests cover ADB authorized/unauthorized/offline/network rows and malformed/duplicate serial filtering. The earlier 23 process/IPC/WPF/tray/diagnostics scenarios remain and pass.
- Official scrcpy v5.1 archive URL and SHA-256 are pinned; CI verified the archive before extraction, included the ADB/scrcpy tools and wrote a 16-file hash manifest. Runtime verifies the bundled file hashes before use.
- **Artifact:** `mark33-windows-x64-candidate`, ID `16861309725`, archive wrapper digest `412ab45792aab73fde2efa986a0253cd91122bbfb1589fc0fbf593d9a569a5ca`.
- **Portable candidate delivered:** approximately 85 MB; ZIP SHA-256 `0c25150e27537e747ff3ab5fb6dffed969b814042a440e90dd259e4a1de0ecb9`. CRC validation passed; root desktop EXE, Rust core EXE, `adb.exe`, `scrcpy.exe`, manifest and notices confirmed; all 16 manifest file digests matched.
- **Actual device validation:** ASUS ExpertBook P1 + POCO M6 5G USB authorization and scrcpy smoke still NOT RUN. CI cannot prove physical device compatibility. Do not mark W0 fully verified until the owner reports this test.
- **License/public release:** full transitive binary licensing audit remains open; no installer or public release was created.
- **Android/Coconut:** remains FROZEN and untouched. Authenticated Coconut pairing, files, live telemetry, camera/microphone, clipboard, flashlight and remote PC controls remain later work.
- Main push workflow #158 (`49505331525`) for merge commit `fcf3da07f000ede5a7afaf185952f1666db87f93` also completed SUCCESS: Rust/.NET and Windows x64 jobs, verification gate, 25/25 tests, portable ZIP publish and artifact upload all PASS.


## 37. WN-018 — fail-closed ADB/scrcpy package manifest inventory verification — 2026-12-15

### Scope and branch stacking

- Windows-only security/reliability hardening for the existing pinned Genymobile scrcpy v5.1 + ADB package.
- Branch: `agent/chatgpt/wn-018-exact-tool-manifest-verification-2026-12-15`, stacked on the mainline-promotion branch for PR #86.
- No new executable, dependency, ADB command, UI feature, permission, Android change, shared protocol change or network capability.

### Finding and correction

- Existing runtime verification hashes every path listed in `tool-manifest.json` and requires both `adb.exe` and `scrcpy.exe`.
- It did not compare that verified manifest list with the complete on-disk package inventory. An extra, unlisted file could therefore remain in the executable's package folder without being covered by the hash allowlist.
- Extract manifest validation into `PhoneToolManifestPolicy`; require exact set equality between the manifest inventory and all package files except the manifest control file itself.
- Reject missing/unlisted files, duplicate paths, rooted/parent-traversal paths, invalid SHA-256 values, mismatched pinned release metadata, malformed executable hashes, package reparse points and inventory counts outside 2–128.
- Continue to hash each listed file, verify both required executables, and preserve the official version, URL and published archive SHA-256.

### Exact ten files

1. `windows/src/Mark33.Windows.App/Services/PhoneToolManifestPolicy.cs` (new)
2. `windows/src/Mark33.Windows.App/Services/PhoneToolService.cs`
3. `windows/tests/Mark33.Windows.Tests/PhoneToolManifestPolicyTests.cs` (new)
4. `windows/tests/Mark33.Windows.Tests/Program.cs`
5. `windows/README.md`
6. `docs/WINDOWS_IMPLEMENTATION_PLAN.md`
7. `docs/AI_PROMPTS/CHATGPT_WN-018_PROMPT.md` (new)
8. `docs/AI_PROMPTS/README.md`
9. `AI_TEAM_HUB.md`
10. `docs/AI_CHANGELOG.md` (append-only)

### Tests and acceptance

- Add seven deterministic temporary-package tests: valid exact inventory; reject unlisted extra file; reject missing/tampered manifest file; reject traversal and duplicate paths; reject wrong pinned archive metadata and malformed digest; require both executable entries; reject package reparse points when the OS permits test symlink creation.
- Preserve the existing 48 scenarios; expected aggregate becomes **55/55 Windows tests**.
- No real ADB/scrcpy process, phone, USB session or device data is used by these tests.
- Require full Rust fmt/tests/Clippy/locked Release, Windows-targeted .NET compile, Windows x64 Release and all 55 scenarios, pinned official archive validation and portable ZIP upload.
- CI and actual ASUS/POCO hardware checks remain pending until recorded. Do not mark the new tests PASS from source registration alone.

### Rollback

Revert WN-018 only. Do not remove or weaken the WN-012 pinned-binary verification or earlier USB features. Android/Coconut remains FROZEN.


## 38. WN-019 — end-to-end SHA-256 verification for USB file transfer — 2026-12-15

### Scope and branch stacking

- Windows-only integrity improvement to the existing fixed /sdcard/Download file-transfer workflow.
- Branch: agent/chatgpt/wn-019-phone-file-transfer-integrity-2026-12-15, stacked on WN-018 branch agent/chatgpt/wn-018-exact-tool-manifest-verification-2026-12-15.
- No new UI action, permission, package, ADB command category, background activity, remote directory or file type is added.

### Implementation

- Add a strict pure parser for one Toybox sha256sum output row. Require a 64-hex digest and the exact expected remote path; reject malformed, multi-line, path-mismatched and truncated output.
- PC to phone: compute the local source digest; upload to MARK 33 unique hidden staging path; invoke only the fixed argument vector shell sha256sum followed by that generated staging path; compare the phone digest against the source digest before the existing no-overwrite mv -n promotion. Re-hash the local source at the end to detect a source file changed during transfer.
- Phone to PC: after the existing regular-file/type and size checks, invoke only the fixed shell sha256sum operation for the already-safe Downloads path; download into the existing unique local temporary file; compare its local SHA-256 against the phone digest before the existing no-overwrite final move.
- A missing command, unsupported checksum output, path mismatch or digest mismatch fails closed. Temporary files are cleaned up using the current cleanup path. Existing 512 MiB bounds and fixed Downloads directory remain unchanged.
- The Android 15 AOSP Toybox applet list includes sha256sum. Physical POCO validation remains owner-local.

### Exact ten-file allowlist

1. windows/src/Mark33.Windows.App/Services/PhoneFileTransferIntegrityPolicy.cs (new)
2. windows/src/Mark33.Windows.App/Services/PhoneToolService.cs
3. windows/tests/Mark33.Windows.Tests/PhoneFileTransferIntegrityPolicyTests.cs (new)
4. windows/tests/Mark33.Windows.Tests/Program.cs
5. windows/README.md
6. docs/WINDOWS_IMPLEMENTATION_PLAN.md
7. docs/AI_PROMPTS/CHATGPT_WN-019_PROMPT.md (new)
8. docs/AI_PROMPTS/README.md
9. AI_TEAM_HUB.md
10. docs/AI_CHANGELOG.md (append-only)

### Tests and acceptance

- Add five deterministic pure parser/comparison scenarios: exact Toybox checksum row; binary marker; remote path and digest mismatch; malformed/truncated digest; empty/multiple-row output.
- Preserve all 55 previous Windows scenarios; expected aggregate becomes 60/60.
- No real ADB process, shell, scrcpy process, USB phone or remote file is used by these tests.
- Require Rust fmt/tests/Clippy/locked Release, Windows-targeted .NET compile, Windows x64 build and all 60 scenarios, plus portable ZIP upload.
- Real ASUS ExpertBook P1 + POCO M6 5G transfer/checksum smoke is owner-local and NOT RUN until performed.

### Rollback

Revert WN-019 only. Existing bounded file-transfer operations and their 512 MiB/path/atomic no-overwrite rules remain; Android/Coconut stays FROZEN.


## 39. WN-020 — exact allowlist for every internal ADB argument vector — 2026-12-15

### Scope and branch stacking

- Windows Companion security hardening only.
- Branch: agent/chatgpt/wn-020-exact-adb-command-policy-2026-12-15, stacked on WN-019 branch agent/chatgpt/wn-019-phone-file-transfer-integrity-2026-12-15.
- Goal: fail closed at the final internal ADB execution boundary, so a future caller cannot accidentally invoke an unapproved shell operation or pass an unexpected argument/path.
- No Android/Coconut, Firebase/Auth/OAuth, shared protocol, permissions, new ADB capability, workflow or deployment changes.

### Policy scope

- Centralize exact approved ADB argument vectors in PhoneAdbCommandPolicy.
- Allow only devices -l, fixed battery/storage/status queries, five exact public getprop properties, one-frame exec-out screencap -p, fixed Downloads listing, validated safe Downloads/staging metadata/checksum queries, no-overwrite mv -n, cleanup of MARK 33's own uniquely generated staging file, and validated push / pull vectors.
- Remote file paths are constrained to one safe direct filename under /sdcard/Download or a generated .mark33-<guid>.part staging name. Pull destinations must be fully qualified local staging paths with the same generated naming rule. Push source is a fully-qualified local path.
- The policy is called by the internal ADB executor before it starts ADB, and independently guards the direct devices -l discovery invocation and one-shot screenshot path. Unknown vectors fail closed.
- The public read-only helper remains narrow. No general-purpose shell API is added.

### Exact ten-file allowlist

1. windows/src/Mark33.Windows.App/Services/PhoneAdbCommandPolicy.cs (new)
2. windows/src/Mark33.Windows.App/Services/PhoneToolService.cs
3. windows/tests/Mark33.Windows.Tests/PhoneAdbCommandPolicyTests.cs (new)
4. windows/tests/Mark33.Windows.Tests/Program.cs
5. windows/README.md
6. docs/WINDOWS_IMPLEMENTATION_PLAN.md
7. docs/AI_PROMPTS/CHATGPT_WN-020_PROMPT.md (new)
8. docs/AI_PROMPTS/README.md
9. AI_TEAM_HUB.md
10. docs/AI_CHANGELOG.md (append-only)

### Tests and acceptance

- Add six deterministic policy tests: exact discovery/read-only vectors; fixed Downloads listing/metadata; checksum and safe staging operations; validated push/pull vectors; arbitrary shell/system command rejection; unsafe path/extra argument rejection.
- Preserve all 60 existing Windows scenarios; expected aggregate 66/66.
- Tests call the pure policy only; they do not start ADB/scrcpy or access a phone.
- Require Rust fmt/tests/Clippy/locked Release, Windows-targeted .NET compile, Windows x64 build/all 66 tests, pinned tool verification and portable ZIP upload.
- Local build and PR-head CI are NOT RUN until recorded. Real ASUS ExpertBook P1 + POCO M6 5G command/USB smoke is owner-local.

### Rollback

Revert WN-020 only. Preserve existing USB workflows and Android/Coconut freeze.


## 40. WN-021 — fixed scrcpy launch process policy — 2026-12-15

### Scope and branch stacking

- Windows Companion only; harden the existing Open phone screen action.
- Branch: agent/chatgpt/wn-021-scrcpy-launch-policy-2026-12-15, stacked on the corrected WN-020 branch.
- No new remote-control capability, network listener, camera/microphone, audio forwarding or ADB command is introduced.
- Android/Coconut remains FROZEN.

### Implementation

- Extract ProcessStartInfo construction into PhoneScrcpyProcessPolicy.
- Validate the selected serial against the same bounded safe serial character set.
- Use only the verified bundled scrcpy executable and its verified tools working directory.
- Exact fixed arguments: -s <selected authorized serial> --no-audio --window-title "MARK 33 · Android screen".
- Preserve UseShellExecute=false and CreateNoWindow=true.
- PhoneToolService uses this helper only after the existing ADB-authorized USB re-scan succeeds. It keeps the current process lifecycle, 450 ms startup check, error path, stop and shutdown behavior.

### Exact ten-file allowlist

1. windows/src/Mark33.Windows.App/Services/PhoneScrcpyProcessPolicy.cs (new)
2. windows/src/Mark33.Windows.App/Services/PhoneToolService.cs
3. windows/tests/Mark33.Windows.Tests/PhoneScrcpyProcessPolicyTests.cs (new)
4. windows/tests/Mark33.Windows.Tests/Program.cs
5. windows/README.md
6. docs/WINDOWS_IMPLEMENTATION_PLAN.md
7. docs/AI_PROMPTS/CHATGPT_WN-021_PROMPT.md (new)
8. docs/AI_PROMPTS/README.md
9. AI_TEAM_HUB.md
10. docs/AI_CHANGELOG.md (append-only)

### Tests and acceptance

- Five pure process-policy tests: exact executable/working directory/arguments; unsafe serial rejection; blank executable rejection; blank working directory rejection; audio-off/window-title/argument-count invariant.
- Preserve 66 existing Windows scenarios; expected aggregate becomes 71/71.
- No real scrcpy process, ADB process, phone, USB connection or screen is opened by these tests.
- Require Rust fmt/tests/Clippy/locked Release, Windows-targeted .NET compile, Windows x64 build and all 71 scenarios, pinned tool integrity and portable ZIP upload.
- Owner-local ASUS ExpertBook P1 + POCO M6 5G screen-mirror smoke remains NOT RUN until actually performed.

### Rollback

Revert WN-021 only. Do not change existing ADB pairing authorization or enable audio forwarding.


## 41. WN-022 — ambiguous USB ADB device-list parser hardening — 2026-12-15

### Scope and branch stacking

- Windows Companion only; harden the existing ADB devices -l response parser before presenting USB phones as selectable.
- Branch: agent/chatgpt/wn-022-usb-device-list-parser-hardening-2026-12-15, stacked on WN-021 branch agent/chatgpt/wn-021-scrcpy-launch-policy-2026-12-15.
- No new ADB command, permission, network transport, pairing, Android source or cloud workflow.

### Parser behavior

- Extract the pure device-list parser into PhoneAdbDeviceListParser; preserve the public PhoneToolService.ParseAdbDevicesList wrapper used by existing tests/callers.
- Keep the bounded serial syntax (1–128 safe characters), preserve the special two-token no permissions state, and classify USB separately from network ADB based on the existing usb transport detail.
- If any serial appears more than once, remove it from the selectable result and mark it ambiguous; do not let the first row win when later rows conflict or duplicate.
- Ignore overlong individual rows, malformed serials, control-character tokens, daemon messages and malformed rows.
- Reject complete parser input above 64 KiB with a deterministic InvalidDataException. The live command already has bounded output; this adds defense to direct callers and tests.
- The existing CanOpenScreen requirement remains authorized state AND USB transport. Unauthorized, offline, no-permission and network ADB devices remain ineligible.

### Exact ten-file allowlist

1. windows/src/Mark33.Windows.App/Services/PhoneAdbDeviceListParser.cs (new)
2. windows/src/Mark33.Windows.App/Services/PhoneToolService.cs
3. windows/tests/Mark33.Windows.Tests/PhoneAdbDeviceListParserTests.cs (new)
4. windows/tests/Mark33.Windows.Tests/Program.cs
5. windows/README.md
6. docs/WINDOWS_IMPLEMENTATION_PLAN.md
7. docs/AI_PROMPTS/CHATGPT_WN-022_PROMPT.md (new)
8. docs/AI_PROMPTS/README.md
9. AI_TEAM_HUB.md
10. docs/AI_CHANGELOG.md (append-only)

### Tests and acceptance

- Add six deterministic parser cases: authorized USB vs network; unauthorized/offline/no permissions; conflicting duplicate serial exclusion; identical duplicate and malformed rows; overlong/control-character row rejection; oversized whole-input rejection.
- Preserve all 71 existing Windows scenarios; expected aggregate becomes 77/77.
- Tests use only in-memory strings; no ADB, scrcpy, USB phone or process is started.
- Require Rust fmt/tests/Clippy/locked Release, Windows-targeted .NET compile, Windows x64 build and all 77 tests, pinned tool integrity and portable ZIP upload.
- ASUS ExpertBook P1 + POCO M6 5G USB state smoke remains owner-local and NOT RUN until performed.

### Rollback

Revert WN-022 only. Preserve current ADB command allowlist, scrcpy launch policy, Android/Coconut freeze and all other device operations.

## 42. WN-023 — observe scrcpy window exit and refresh Windows UI state — 2026-12-15

### Scope and branch

- Windows-only follow-up stacked on WN-022 branch `agent/chatgpt/wn-022-usb-device-list-parser-hardening-2026-12-15`.
- Improve the existing **Open phone screen** / **Stop phone screen** lifecycle when the user closes the scrcpy window directly or scrcpy exits unexpectedly.
- This adds no ADB command, network transport, automatic restart, audio, camera/microphone permission or Android change.
- Android/Coconut remains FROZEN; shared protocol, Firebase/Auth/OAuth, signing, deployment and existing workflows remain untouched.

### Behavior

- Subscribe to the already-launched scrcpy process `Exited` notification after the Process object is published as the active session.
- Raise a narrow internal `ScreenMirrorExited` event only when the exiting process is still the currently tracked scrcpy process. A stale/previous process must not update the UI for a newer session.
- The event handler reports only the process exit code; it does not log or expose the device serial, screen content or process command line.
- Dispatch the UI update onto the WPF dispatcher. Re-enable **Open phone screen** and disable **Stop phone screen** when the scrcpy window is closed outside MARK 33.
- When the owner uses **Stop phone screen** or exits the app, detach the event before terminating the process so an intentional stop is not misreported as an unexpected exit.
- Do not auto-restart scrcpy. The owner remains in control and may press Open again after device authorization is rechecked.

### Exact ten-file allowlist

1. `windows/src/Mark33.Windows.App/Services/PhoneScrcpyExitNotificationPolicy.cs` (new)
2. `windows/src/Mark33.Windows.App/Services/PhoneToolService.cs`
3. `windows/src/Mark33.Windows.App/MainWindow.xaml.cs`
4. `windows/tests/Mark33.Windows.Tests/PhoneScrcpySessionExitTests.cs` (new)
5. `windows/tests/Mark33.Windows.Tests/Program.cs`
6. `windows/README.md`
7. `docs/WINDOWS_IMPLEMENTATION_PLAN.md`
8. `docs/AI_PROMPTS/README.md`
9. `AI_TEAM_HUB.md`
10. `docs/AI_CHANGELOG.md` (append-only)

### Tests and acceptance

- Add five process-free tests for active process identity, stale process suppression, no-active-session suppression, old-session suppression after a replacement, and null argument rejection.
- Preserve all 77 previous Windows scenarios; expected aggregate becomes **82/82**.
- Tests must not start scrcpy, ADB, a child process, a USB device or a screen session.
- Run Rust fmt/tests/Clippy/locked Release, Windows-targeted .NET compile, Windows x64 Release/test runner with all 82 scenarios, pinned tool manifest verification and portable ZIP upload.
- Owner-local ASUS ExpertBook P1 + POCO M6 5G screen-close/reopen smoke remains NOT RUN until actually tested.

### Rollback

Revert WN-023 only. Preserve all WN-018–WN-022 command, integrity, parser and scrcpy launch policies.


## 43. WN-024 — fail-closed PNG chunk-structure validation — 2026-12-15

### Scope and stacking

- Windows-only hardening stacked on WN-023 branch `agent/chatgpt/wn-023-scrcpy-session-exit-events-2026-12-15`.
- Strengthen the existing local screenshot PNG structural validator. This is not a decoder, viewer or new capture capability.
- Preserve existing 32 MiB byte limit, dimensions/pixel ceiling, per-chunk CRC, local selected-folder save and no-overwrite behavior.
- Android/Coconut remains FROZEN. No Android source, shared protocol, ADB command, permission, Firebase/Auth/OAuth, signing, dependency, CI workflow, deployment or release change.

### Validation rules

- Require a valid PNG chunk type: four ASCII letters, with the reserved third character uppercase.
- Validate IHDR length and legal color-type / bit-depth combinations. Compression and filter methods must be zero; interlace must be zero or one. Preserve the existing dimension and pixel ceilings.
- Accept only the four known critical chunks (`IHDR`, `PLTE`, `IDAT`, `IEND`); fail closed on unknown critical chunks while allowing structurally valid ancillary chunks.
- Validate PLTE placement and content: only color types that permit a palette, one to 256 complete RGB entries, and no more entries than an indexed bit depth supports. Indexed-color images must provide PLTE before IDAT.
- Require all IDAT chunks to form one consecutive sequence. Keep the existing one-IHDR, non-empty image-data requirement, zero-length IEND and no-trailing-bytes checks.
- CRC validation remains before accepting a chunk. No image decompression or pixel-content verification is claimed.

### Exact ten-file allowlist

1. `windows/src/Mark33.Windows.App/Services/PhoneScreenshotPngChunkPolicy.cs` (new)
2. `windows/src/Mark33.Windows.App/Services/PhoneScreenshotPolicy.cs`
3. `windows/tests/Mark33.Windows.Tests/PhoneScreenshotPngStructurePolicyTests.cs` (new)
4. `windows/tests/Mark33.Windows.Tests/Program.cs`
5. `windows/README.md`
6. `docs/WINDOWS_IMPLEMENTATION_PLAN.md`
7. `docs/AI_PROMPTS/CHATGPT_WN-024_PROMPT.md` (new)
8. `docs/AI_PROMPTS/README.md`
9. `AI_TEAM_HUB.md`
10. `docs/AI_CHANGELOG.md` (append-only)

### Five new deterministic tests

- Accept all supported color-type / bit-depth IHDR combinations.
- Reject invalid IHDR bit-depth, compression, filter, interlace and dimension values.
- Validate chunk-name bytes and identify unknown critical versus ancillary chunks.
- Validate PLTE RGB-entry length, color-type eligibility and indexed palette-size limits.
- Reject indexed IDAT without a prior PLTE, reject interrupted IDAT sequences and reject unknown critical chunks.

Preserve the 82 previous Windows scenarios; expected aggregate becomes **87/87**. Tests are pure in-memory and do not start ADB, scrcpy, a process or a phone.

### CI and physical validation

- Require Rust fmt/tests/Clippy/locked Release, Windows-targeted .NET compile, Windows x64 Release build and all 87 registered scenarios, plus pinned tool-manifest and portable ZIP verification.
- Do not report a PASS until the actual WN-024 PR-head workflow completes.
- Real ASUS ExpertBook P1 + POCO M6 5G screenshot smoke remains owner-local and NOT RUN.

### Rollback

Revert WN-024 only. Preserve WN-023 scrcpy lifecycle notifications and all earlier USB integrity/allowlist policies.


## 44. WN-025 — reject conflicting battery telemetry and duplicate storage mount rows — 2026-12-15

### Scope and stacking

- Windows-only parser correctness hardening stacked on WN-024 branch `agent/chatgpt/wn-024-png-chunk-structure-validation-2026-12-15`.
- Keep the existing manual, read-only ADB operations (`shell dumpsys battery` and `shell df -k /sdcard`) unchanged. Do not add polling or any new device command.
- Android/Coconut remains FROZEN; no Android source, shared protocol, Firebase/Auth/OAuth, signing, permissions, dependencies, workflow, deployment or release change.

### Validation rules

- In battery output, keys are already matched case-insensitively. If a key is repeated with the same value, accept it deterministically; if the same key is repeated with a different value, reject the entire battery snapshot rather than silently taking the final line.
- Apply the same conflict rule to required level/status and all optional battery properties; a conflict in optional data must not be hidden by a last-wins dictionary overwrite.
- In storage output, reject repeated mountpoint rows rather than choosing one row by input order or largest reported capacity. Distinct mountpoints continue to use the existing primary shared-storage ranking.
- Keep all existing numeric bounds, overflow checks, units and output models unchanged.

### Exact ten-file allowlist

1. `windows/src/Mark33.Windows.App/Services/PhoneDeviceStatusParsePolicy.cs` (new)
2. `windows/src/Mark33.Windows.App/Services/PhoneDeviceStatusParser.cs`
3. `windows/tests/Mark33.Windows.Tests/PhoneDeviceStatusParserTests.cs`
4. `windows/tests/Mark33.Windows.Tests/Program.cs`
5. `windows/README.md`
6. `docs/WINDOWS_IMPLEMENTATION_PLAN.md`
7. `docs/AI_PROMPTS/CHATGPT_WN-025_PROMPT.md` (new)
8. `docs/AI_PROMPTS/README.md`
9. `AI_TEAM_HUB.md`
10. `docs/AI_CHANGELOG.md` (append-only)

### Five new deterministic cases

- Identical duplicate battery field values remain deterministic.
- Conflicting duplicate required battery level/status values reject the snapshot.
- Conflicting repeated optional temperature/voltage/technology values reject the snapshot.
- Duplicate identical storage mountpoint rows are rejected as ambiguous.
- Distinct storage mountpoints remain selectable under the existing preferred shared-storage ranking.

Preserve the 87 prior Windows scenarios; expected aggregate becomes **92/92**. Tests use static text only and do not contact a device.

### CI and physical validation

- Require Rust fmt/tests/Clippy/locked Release, Windows-targeted .NET compile, Windows x64 Release and all 92 scenarios, pinned tool-manifest checks and portable ZIP upload.
- Actual ASUS ExpertBook P1 + POCO M6 5G battery/storage smoke remains owner-local and NOT RUN until physically tested.

### Rollback

Revert WN-025 only. Preserve WN-024 PNG structure validation and all earlier USB/scrcpy behavior.


## 44. WN-025 — reject conflicting battery telemetry and duplicate storage mount rows — 2026-12-15

### Scope and stacking

- Windows-only parser correctness hardening stacked on WN-024 branch `agent/chatgpt/wn-024-png-chunk-structure-validation-2026-12-15`.
- Keep the existing manual, read-only ADB operations (`shell dumpsys battery` and `shell df -k /sdcard`) unchanged. Do not add polling or any new device command.
- Android/Coconut remains FROZEN; no Android source, shared protocol, Firebase/Auth/OAuth, signing, permissions, dependencies, workflow, deployment or release change.

### Validation rules

- Battery keys remain case-insensitive. A repeated key with the same value is tolerated; a repeated key with a different value rejects the battery snapshot instead of allowing the last line to win.
- Apply the conflict rule to all recognized and unrecognized non-empty battery fields; conflicting optional temperature, voltage or technology values are not silently hidden.
- Storage rows with the same exact mountpoint are considered ambiguous and reject the storage snapshot. Distinct mountpoints continue to use the existing shared-storage ranking.
- Preserve all existing numeric bounds, checked byte conversions, units and output models.

### Exact ten-file allowlist

1. `windows/src/Mark33.Windows.App/Services/PhoneDeviceStatusParsePolicy.cs` (new)
2. `windows/src/Mark33.Windows.App/Services/PhoneDeviceStatusParser.cs`
3. `windows/tests/Mark33.Windows.Tests/PhoneDeviceStatusParserTests.cs`
4. `windows/tests/Mark33.Windows.Tests/Program.cs`
5. `windows/README.md`
6. `docs/WINDOWS_IMPLEMENTATION_PLAN.md`
7. `docs/AI_PROMPTS/CHATGPT_WN-025_PROMPT.md` (new)
8. `docs/AI_PROMPTS/README.md`
9. `AI_TEAM_HUB.md`
10. `docs/AI_CHANGELOG.md` (append-only)

### Five new deterministic cases

- Identical duplicate battery field values remain deterministic.
- Conflicting duplicate required battery level values (including case-variant keys) reject the snapshot.
- Conflicting optional telemetry values reject the snapshot.
- Duplicate storage mountpoint rows are rejected as ambiguous even when the rows are identical.
- Distinct mountpoints remain parseable and the preferred shared-storage ranking remains unchanged.

Preserve the 87 prior Windows scenarios; expected aggregate becomes **92/92**. Tests use static text only and never contact a device.

### CI and physical validation

- Require Rust fmt/tests/Clippy/locked Release, Windows-targeted .NET compile, Windows x64 Release and all 92 scenarios, pinned tool-manifest checks and portable ZIP upload.
- Actual ASUS ExpertBook P1 + POCO M6 5G battery/storage smoke remains owner-local and NOT RUN until physically tested.

### Rollback

Revert WN-025 only. Preserve WN-024 PNG validation and all earlier USB/scrcpy behavior.

## 45. WN-026 — user-cancellable USB file transfers — 2026-12-15

### Scope and stacking

- Windows-only WPF UI improvement stacked on WN-025 branch `agent/chatgpt/wn-025-duplicate-battery-storage-fields-2026-12-15`.
- Add a visible Cancel transfer action only while a send/receive operation is active.
- Reuse the existing cancellation tokens and cleanup logic: interrupted uploads remove MARK 33's generated remote staging file; interrupted downloads delete the local temporary partial file when cleanup succeeds.
- App shutdown remains linked to the transfer token and continues to wait for the transfer service to become idle.
- Do not add new ADB commands, transfer methods, polling, progress estimates or network behavior. Android/Coconut remains FROZEN.

### Behavior and lifecycle

- A small cancellation policy owns at most one active linked CancellationTokenSource. A second concurrent transfer is rejected rather than replacing the first token.
- When a transfer begins, disable refresh/send/receive buttons and enable Cancel transfer.
- A user cancellation disables the cancel button immediately, updates status to indicate cleanup, and signals the active operation token.
- On normal completion/cancellation, clear the active source and restore the normal device-dependent action state.
- App-shutdown cancellation propagates through the linked token; the existing transfer service cleanup and `WaitForIdleAsync` shutdown sequence remain in place.
- The send path may finish its final atomic phone rename just before a user cancel arrives during the subsequent listing refresh. The UI tells the owner to check Downloads before retrying if cancellation is reported at that boundary; no claim is made that a committed final file is rolled back.

### Exact ten-file allowlist

1. `windows/src/Mark33.Windows.App/MainWindow.xaml`
2. `windows/src/Mark33.Windows.App/MainWindow.xaml.cs`
3. `windows/tests/Mark33.Windows.Tests/PhoneFileTransferCancellationTests.cs` (new)
4. `windows/tests/Mark33.Windows.Tests/Program.cs`
5. `windows/README.md`
6. `docs/WINDOWS_IMPLEMENTATION_PLAN.md`
7. `docs/AI_PROMPTS/CHATGPT_WN-026_PROMPT.md` (new)
8. `docs/AI_PROMPTS/README.md`
9. `AI_TEAM_HUB.md`
10. `docs/AI_CHANGELOG.md` (append-only)

### Five deterministic tests

- No active transfer means Cancel is unavailable.
- An active transfer exposes cancellation and the token is signalled exactly once.
- Normal completion clears active/cancellable state without marking the token cancelled.
- App-owner shutdown cancellation propagates to the active transfer token.
- Concurrent overlapping transfers are rejected; a new one can begin after completion.

Preserve the 92 prior Windows scenarios; expected aggregate becomes **97/97**. Tests use only CancellationTokenSource and no ADB, scrcpy, filesystem transfer, phone or child process.

### CI and physical validation

- Require Rust fmt/tests/Clippy/locked Release, Windows-targeted .NET compile, Windows x64 Release and all 97 scenarios, pinned tool-manifest checks and portable ZIP upload.
- Actual ASUS ExpertBook P1 + POCO M6 5G cancel-during-upload/download smoke remains owner-local and NOT RUN.

### Rollback

Revert WN-026 only. Existing USB file transfer, SHA-256 verification, no-overwrite and staging cleanup logic remain intact.


## 46. WN-027 — preflight phone and PC free space before USB file transfers — 2026-12-15

### Scope and branch

- Windows Companion only; stacked on WN-026 branch `agent/chatgpt/wn-026-cancellable-usb-file-transfer-2026-12-15` at base `74abc28a135718e3ce083ea935c3342de4f315e4`.
- Before a PC-to-phone upload, use only the existing fixed read-only ADB query `shell df -k /sdcard` and the existing hardened `PhoneDeviceStatusParser.ParseStorage` to obtain shared-storage free bytes.
- Before a phone-to-PC download, inspect the already validated destination volume with Windows `DriveInfo.AvailableFreeSpace`.
- Fail closed before the first `adb push` / `adb pull` when free space cannot be determined or is below the validated file size. No staging transfer should begin in that case.
- Reuse the current 512 MiB file-size limit, SHA-256 integrity checks, fixed Downloads paths, staging cleanup, no-overwrite promotion, and WN-026 cancellation/shutdown behavior.
- The check is a point-in-time preflight, not a reservation: the operating system or another process can consume storage after the check. The existing transfer operation remains authoritative if free space changes.

### Policy and behavior

- Add a pure `PhoneFileTransferSpacePolicy.HasEnoughSpace(requiredBytes, availableBytes)` guard. It accepts only non-negative byte counts, rejects a requested transfer above the existing 512 MiB limit, and permits an exact fit.
- Upload: after validating the source and confirming the phone filename is not already present, query `df -k /sdcard` through the existing read-only ADB command path. If the command fails, the parser returns no snapshot, or the snapshot has insufficient free bytes, stop before hashing/pushing the source and report that no upload started.
- Download: after validating the remote regular file and its bounded size, derive the selected Windows destination volume, require it to be ready, and read `AvailableFreeSpace`. If the volume is unavailable, measurement throws, or available bytes are insufficient, stop before creating the local staging file or invoking `adb pull`.
- Do not display estimated percentages or claim that free space is reserved. Do not add background polling, a new ADB operation, retry or a new permission.

### Exact ten-file allowlist

1. `windows/src/Mark33.Windows.App/Services/PhoneFileTransferSpacePolicy.cs` (new)
2. `windows/src/Mark33.Windows.App/Services/PhoneToolService.cs`
3. `windows/tests/Mark33.Windows.Tests/PhoneFileTransferSpacePolicyTests.cs` (new)
4. `windows/tests/Mark33.Windows.Tests/Program.cs`
5. `windows/README.md`
6. `docs/WINDOWS_IMPLEMENTATION_PLAN.md`
7. `docs/AI_PROMPTS/CHATGPT_WN-027_PROMPT.md` (new)
8. `docs/AI_PROMPTS/README.md`
9. `AI_TEAM_HUB.md`
10. `docs/AI_CHANGELOG.md` (append-only)

### Six deterministic policy tests

- An exact free-space fit is accepted.
- One byte below the required file size is rejected.
- A zero-byte transfer is accepted when available space is zero.
- Negative required bytes are rejected.
- Negative available bytes are rejected.
- A transfer larger than the existing 512 MiB limit is rejected.

Preserve all 97 prior Windows scenarios; the expected aggregate becomes **103/103**. Tests call only the pure byte-count policy and do not query a drive, invoke ADB, access a phone, create a staging file or start a child process.

### CI and physical validation

- Require the existing Rust fmt/tests/Clippy/locked Release gates, Linux Windows-targeted .NET compile, Windows x64 Release build and all 103 scenarios, pinned tool-manifest verification, self-contained portable publish and ZIP upload.
- Owner-local ASUS ExpertBook P1 + POCO M6 5G tests must separately cover upload with insufficient phone shared storage, download with insufficient Windows destination storage, successful exact-fit/adequate-space transfers, and cancel/cleanup regression. Hardware checks remain NOT RUN until actually performed.

### Rollback

Revert WN-027 only. Preserve WN-026 cancellation, existing ADB command restrictions, transfer SHA-256, fixed Downloads scope, no-overwrite and staging cleanup behavior. Android/Coconut remains FROZEN.


## 47. WN-039 — Claude autonomous Windows Companion completion — 2026-12-17

### Purpose and execution model
The project owner requests one continuous Claude Code session that reads the repository, makes routine engineering decisions without repeatedly asking for prompts, implements the Windows Companion in small batches, verifies each batch and proceeds through all Windows-ready backlog items. ChatGPT remains coordinator/integration lead. Claude's exact task authorization, branch, file allowlist and prompt are recorded in `AI_TEAM_HUB.md` under WN-039 / MSG-20261217-01.

### Current baseline — revalidate before coding
- Main SHA at planning time: `d94ce7d56ef25928bdb4f2afe4c9edb55774e234`.
- PR #106 (WN-029 security remediation) is merged.
- Main Actions run #230 failed during Windows .NET compilation. Reported diagnostics include C# pairing record/constructor errors in `PairingModels.cs` and missing logging/namespace references in `PairingService.cs`. The agent must inspect live logs and current source before fixing.
- WN-029 has no verified physical Android↔Windows pairing. The historical test-count narrative is inconsistent; count actual tests and executed cases.
- WN-027's earlier 103/103 CI pass is a regression reference, not proof that current main passes.

### Strict scope
Windows source writes are restricted to `windows/src/Mark33.Windows.App/**`, `windows/core/src/**`, `windows/tests/Mark33.Windows.Tests/**`, `windows/scripts/**`, `windows/README.md` and `windows/THIRD_PARTY_NOTICES.md`. Exact supporting documentation files are listed in the WN-039 master prompt.

Android source/configuration, root Gradle files, shared protocol, workflow YAML, Firebase/Auth/OAuth, signing secrets, Class Hub, firewall rules, CI settings, paid services and production deployment are read-only or prohibited. The current WN-039 authorization is narrower than historical WN-029–WN-038 roadmap rows: Claude is to complete Windows-owned functionality only. A missing Android peer or shared protocol change must be recorded as an integration blocker, not implemented.

### Work order
1. G0: safe local/Git/CI/file-tree audit; preserve all dirty and untracked user files.
2. WN-029: fix all merged security implementation compile errors; verify real P-256/CNG key storage, signature/SPKI/fingerprint binding, canonical challenges, expiry/replay protection, trust persistence/revoke and fail-closed UI; reconcile test counts.
3. WN-030 Windows endpoint/session implementation only where the existing protocol permits it; no new shared schema, public listener, cloud relay or firewall changes.
4. WN-031: persistent Windows session, tray lifecycle, process supervision, heartbeat and bounded reconnect.
5. WN-032: Windows input/clipboard/media-control receiver with authenticated session and explicit visible opt-in; never secure desktop/UAC/lock-screen injection.
6. WN-033: strict Windows executable allowlist and supported wake capability audit; no arbitrary shell or privileged configuration.
7. WN-034: honest PC-side telemetry with bounded sampling and privacy minimization.
8. WN-035: Windows-side media receiver only if an existing peer contract is available; no camera/microphone capture or Android edits.
9. WN-036: Android-to-Android is not a Windows app feature; explicitly out of scope.
10. WN-037: Windows diagnostics, safe recovery and repair guidance.
11. WN-038: reproducible Windows x64 packaging, bundled binary hash/manifest verification, notices/license audit and rollback readiness. No signing or public release without owner-provided certificate and explicit release approval.

### Continuous acceptance
Run actual Rust `fmt`, tests, Clippy with warnings denied and locked Release; .NET 10 x64 Release build; every previous Windows scenario plus new tests; script and package/hash/license checks; physical ASUS ExpertBook P1 smoke. Record POCO peer pairing separately. Never claim a feature works because it was only registered in tests or compiled. If a physical test, certificate, CI runner or peer is unavailable, mark it NOT RUN/BLOCKED and continue safe independent Windows work.

### Branch and PR
Use `agent/claude/wn-039-autonomous-windows-completion-2026-12-17` from the latest verified main, after preserving the current local workspace. Use exact-path staging. Open/update one draft PR; never merge or deploy. Do not touch unrelated dirty files, Gradle caches or owner work.

### Canonical runbook and tree
- `docs/AI_PROMPTS/CLAUDE_AUTONOMOUS_WINDOWS_COMPLETION_PROMPT.md`
- `docs/WINDOWS_AUTONOMOUS_COMPLETION_TREE.md`
- `CLAUDE.md`



## 48. WN-029 compile/security remediation — ChatGPT execution batch — 2026-12-17

### Verified latest evidence
- Main at work start: `1599e8a2bfa6202ce31cc5a384a34a9cff4ef5a6`.
- The documentation PR #107 is merged; main Actions run #231 (`50102306902`) failed in both Windows-targeted .NET compile and Windows x64 verification jobs. The Rust test step in the cross-compile job passed **14/14**.
- Exact .NET compiler errors reproduced in logs:
  - `PairingModels.cs`: CS1737 optional parameters before required parameters at lines 29–49 and 68–71; CS9343 invalid base record declaration around line 180; CS0534 derived message records do not implement inherited `MessageType.init`.
  - `PairingService.cs`: unresolved/nonexistent `Mark33.Windows.App.Services.CoreProtocolModels`; unavailable `Microsoft.Extensions.Logging` reference/types (`ILogger`, `LogLevel`, `EventId`, `ILoggerProvider`, `ILogger<T>`).
- The WN-039 implementation writer has been reassigned directly to ChatGPT by owner instruction MSG-20261217-02; branch `agent/chatgpt/wn-039-autonomous-windows-completion-2026-12-17`.

### First implementation batch (before source edits)
- Fix C# model constructor syntax while retaining object-initializer and named-constructor call sites, camelCase/explicit JSON wire names, and polymorphic message discriminator behavior.
- Remove the unused nonexistent CoreProtocolModels import.
- Replace the unavailable Microsoft.Extensions.Logging dependency with a tiny System.Diagnostics-based local logger; do not add a NuGet dependency.
- Add focused regression coverage for parameterless/object-initializer construction, polymorphic serialization/deserialization and stable wire names where current tests do not already cover it.
- After compile passes, continue security review of CNG private-key reload/container-name binding, pending-offer persistence, challenge issuance/expiry/anti-replay and default capability grants.
- Preserve all existing 103 Windows scenarios and add any new tests cumulatively; correct printed scenario total only after counting actual registrations.
- Rollback: revert only the WN-029 source/test changes from this batch; do not modify user data, trust files, Android files, shared protocol or prior Windows features.

### Current execution state — 2026-12-17 batch 1
- **Branch:** `agent/chatgpt/wn-039-autonomous-windows-completion-2026-12-17`; draft PR #108: https://github.com/thevloger2024/mark33/pull/108 (OPEN / NOT MERGED).
- **Files changed:** `windows/src/Mark33.Windows.App/Services/Pairing/PairingModels.cs`, `windows/src/Mark33.Windows.App/Services/Pairing/PairingService.cs`, `windows/src/Mark33.Windows.App/MainWindow.xaml`, `windows/src/Mark33.Windows.App/MainWindow.xaml.cs`, `windows/tests/Mark33.Windows.Tests/Program.cs`.
- **Changes:** corrected optional record constructor syntax; polymorphic discriminator is handled by System.Text.Json while the app-facing MessageType is ignored by JSON; PairingStateIdle now declares its required parameter list; removed the unavailable logging reference and nonexistent namespace; persisted the current-user CNG container name in Windows-local identity metadata; hid/disabled simulation UI; corrected the test denominator to 152 explicit registrations.
- **Static checks:** re-fetched all five changed paths from the branch; obsolete logging/core namespace references absent; current CNG key reload reads the saved KeyContainerName; runner contains 152 `await Run(...)` registrations and reports 152; simulation UI is not set Visible.
- **.NET/Rust commands:** NOT RUN in this assistant execution environment (`dotnet` and `cargo` are unavailable). CI not yet observed for PR #108; fetch the PR-head run before claiming compile/test status.
- **Physical ASUS/POCO pairing smoke:** NOT RUN.
- **Security follow-up still open:** QR offer is still persisted as a pending trust-store row before verification, challenges are not registered as one-time issued nonces, the trust-save API permits unverified record writes, and post-pair capabilities are currently granted automatically. These must be addressed before WN-029 may be called secure/complete.
- **No merge, deployment, signing or release authorized.


## 49. WN-029 pairing test harness and service security regressions — 2026-12-17

### Executable test harness repair
The existing Windows test project is a hand-written executable runner, not a standard xUnit test-runner project, even though `PairingTests.cs` uses xUnit `[Fact]` attributes and assertions. It was missing xUnit v3 attribute/assert package references, its runner invoked stale method names and a nonexistent `PairingJsonTests` class, and it called instance methods as static methods. The corrective work:
- Added test-only `xunit.v3.extensibility.core` and `xunit.v3.assert` 4.0.4 references without replacing the existing executable harness or adding an xUnit-generated Main entry point.
- Added an `Action` overload to the existing `Run` helper while retaining the `Func<Task>` overload for asynchronous cases.
- Created test-class instances and mapped runner registrations to the actual declared methods in `PairingPolicyTests`, `PairingModelsSerializationTests`, `PairingSecurityTests` and `PairingServiceSecurityTests`.
- Registered all 12 model serialization cases, all existing crypto cases, and the three service lifecycle/replay cases. No test methods were removed.
- Added explicit `System.IO` import for isolated service test directories.
- The actual explicit scenario runner count is **158**, not the older inconsistent pairing-test narrative. The printed total is corrected accordingly.

### Added/strengthened WN-029 security checks
- P-256 SPKI import plus SHA-256 fingerprint binding, including curve OID check and fixed-time digest comparison.
- Android-compatible DER ECDSA signature interoperability regression.
- Reject non-P-256 SPKI even when the fingerprint matches the supplied public-key bytes.
- QR offer remains pending and does not appear in the trusted-device list before signed proof.
- A caller-supplied challenge not issued by the service is rejected.
- A challenge is consumed on the first cryptographic attempt; a second use is rejected.
- Invalid signature regression uses a syntactically valid DER ECDSA signature made with a wrong private key, ensuring the test reaches cryptographic verification rather than failing only on malformed Base64/ASN.1.
- The Windows identity key reload now confirms the reopened CNG key's SPKI, fingerprint and derived device ID match the persisted public identity before reusing the key.

### Verification state at append time
- Latest run observed before this batch: #252 failed because the test source had missing xUnit references, stale method/class registrations and missing `System.IO`; Rust unit tests passed 14/14.
- The first run containing the runner/class mapping, import and overload corrections is #257 (`50112685223`), currently in progress at the time of this append. Do not claim its result until completed and logs inspected.
- Local .NET/Rust commands: NOT RUN in this assistant execution environment; GitHub Actions is the available build environment.
- Physical ASUS ExpertBook P1 / POCO M6 5G test: NOT RUN.
- WN-029 remains **not complete** until the current branch builds, all 158 scenarios execute and pass, pairing is exercised with a real peer, and hardware verification is recorded.
- No Android/shared protocol/workflow/Class Hub changes. No merge/deployment/release authorized.


## 50. WN-029 — bounded pairing state, valid proof path and current CI status — 2026-12-17

### Additional bounded-state hardening
- Added a maximum of **16 pending QR offers** and **32 pending challenges** in the Windows pairing service.
- Pending offers/challenges are pruned when their expiry time has passed.
- A newly created challenge invalidates any older challenge for the same peer; only one active challenge per device can remain current.
- Overflow fails closed with `PENDING_OFFER_LIMIT` or `PENDING_CHALLENGE_LIMIT`. It does not silently evict an active peer ceremony.
- Added service-level tests for the pending-offer capacity and same-peer challenge invalidation.

### Valid proof success-path test
- Added a live Android P-256 fixture that retains its private signing key for the duration of the test.
- The success-path regression verifies: QR scan does not add a trusted record; only a service-issued challenge is signed; the correct DER signature succeeds; the trusted record is written after proof; public key/fingerprint match; capabilities remain empty; and the Windows CNG identity can be reopened after creating a new service instance.
- This is a Windows-hosted cryptographic service test, not physical POCO/ASUS interoperability evidence.

### Current cumulative Windows scenario count
- Existing Windows baseline: 103 scenarios.
- WN-029 additions: 59 methods in the pairing test source; the active executable runner registers the relevant policy, serialization, crypto and service cases.
- Current exact runner denominator: **162 explicit `await Run(...)` registrations**. The build/test gate must confirm all 162 execute and pass; test method count by itself is not proof.

### Current CI checkpoints
- Run #262 (`50114022641`, head `1943998e6d6aaeaa0b38ce02eb62315af50f6a47`): Rust and Windows-targeted .NET compile jobs completed successfully; Windows x64 verification step completed successfully at that head (159-scenario runner). The overall job was still publishing/uploading the portable candidate at the last retrieved snapshot.
- Run #264 (`50114539834`, head `99ccbf1773f96f82bdfb0172bb6b10576bf90759`): Rust 14-test and .NET cross-compile steps passed; Windows x64 verification was running. That head includes the 160th positive-path test.
- Run #265 (`50114818840`, head `ef847fcb248d50d026968e0e27e646cc1a611aed`): current-state pending-offer/challenge capacity implementation; CI in progress at the time of this update.
- Run #266 (`50114863978`, head `fba69af123276ceb9c17907b4cd9b6a972fdb055`): latest 162-scenario runner and test registrations; queued at the time of this update.
- Do not treat older failed attempts (#257–#261) as evidence for the current head; those failures exposed earlier fixes and have been corrected in later commits.
- Local `.NET`/Rust build commands remain NOT RUN in this assistant execution environment. Physical ASUS ExpertBook P1 + POCO M6 5G tests remain NOT RUN.
- WN-029 is still not release-complete until the latest 162-case Windows job and package gate pass, and hardware tests are performed. The Android transport/UI and shared protocol remain read-only and are not claimed implemented.

### WN-030 integration status
The read-only Windows core currently supports only `health`, `capabilities`, `diagnostics`, and `shutdown` over bounded JSONL child-process IPC. The shared phone↔Windows v1 document explicitly says its session/pairing contract is a design document and implementation has not started. Android offers a QR code but no verified Windows transport or signed-response exchange is implemented in the approved write paths. Therefore a real authenticated Windows↔Android session cannot be completed in this WN-039 Windows-only branch without editing protected `app/**` / `shared/**` or adding an unapproved network contract. Record WN-030 end-to-end as BLOCKED / NOT RUN; continue independent Windows-only work instead of fabricating connectivity.


### Completed follow-up — trusted-device transaction serialization — 2026-12-27

**Task:** WN-029 follow-up on `agent/chatgpt/wn-029-trust-store-transaction-2026-12-27`, based on main `6ac5efa86a831f9599e5e8d4d6c148c420bc7a42`.

**Defect to address:** `LoadTrustStoreAsync` and `SaveTrustStoreAsync` each protect their individual file operation, but pairing confirmation and trust revocation perform a separate read → modify → save sequence. Concurrent successful confirmations for different peers, or a confirmation racing a revocation, can therefore overwrite a newer trust-store snapshot and lose a device/revocation update even though each file replacement is atomic.

**Planned change:** Add a dedicated in-process mutation semaphore around the complete trust-store mutation in `VerifyPairingConfirmAsync` and `RevokeTrustAsync`. Keep the existing file-operation semaphore and atomic temporary-file replacement. Ensure cancellation releases only an acquired mutation lock. Add a 16-peer concurrent signed-confirm regression that checks every trusted identity remains persisted and that identity pairing grants zero capabilities. Register the case in the existing executable test runner; this project does not auto-discover its `[Fact]` methods.

**Exact source/test paths:** `windows/src/Mark33.Windows.App/Services/Pairing/PairingService.cs`, `windows/tests/Mark33.Windows.Tests/PairingTests.cs`, `windows/tests/Mark33.Windows.Tests/Program.cs`.

**Acceptance / verification:** PASS on commit `7a9173acd7e1b874d7ff20ce01c50cfc63d3d7a4`, GitHub Actions run `52059219583`: Rust 14/14; Windows x64 Release/test gate PASS; executable harness 195/195 including the concurrent signed-pairing regression; Windows-targeted .NET Release cross-compile PASS; portable x64 publish/upload PASS; disposable installer build, fresh install, upgrade, launch and uninstall verification PASS. Physical POCO/ASUS interoperability and two-device owner testing remain NOT RUN.

**Code review:** Source read-back and CI logs inspected. Automated Codex review could not complete because the connected review service reported a usage limit; no automated review approval is claimed. PR #119 remains open for owner review.

**Rollback:** Revert only the WN-029 transaction-serialization source/test batch; do not delete or reset user trust data. No Android UI, shared protocol schema, Gradle, permission, identity, signing, Firebase/Auth, CI workflow or deployment change is planned.


### Review follow-up — revoke race and lock-wait cancellation coverage — 2026-12-27

**Finding:** Greptile review of PR #119 correctly noted that the first concurrency regression exercised simultaneous VerifyPairingConfirmAsync calls only. It did not protect the RevokeTrustAsync mutation path or demonstrate that a caller cancelled while waiting for the trust-store mutation semaphore changes no trust data and does not poison later mutations.

**Implemented tests:**
- A valid signed pairing confirmation for a second peer races revocation of an already trusted first peer. The test inspects the persisted trust-store JSON to assert both records remain, the first is revoked with a timestamp, and the second remains active with zero capabilities.
- A test-held mutation semaphore forces a revoke call to wait. Cancellation must throw OperationCanceledException without changing the persisted active record; after releasing the lock, a successful revoke must persist a revoked audit record.
- Both cases are registered in the explicit executable Windows runner. The runner contains 197 registrations and reports an exact 197 denominator.

**CI correction:** Windows W0 run 52060579084 initially reported 195/197 because the tests expected ListTrustedDevicesAsync to return revoked records. That API deliberately returns only active devices. The tests were corrected to inspect the persisted trust store for revoked audit records while separately asserting the active-only API behavior. Production code was unchanged by this test correction.

**Exact paths:** windows/src/Mark33.Windows.App/Services/Pairing/PairingService.cs, windows/tests/Mark33.Windows.Tests/PairingTests.cs, windows/tests/Mark33.Windows.Tests/Program.cs, AI_TEAM_HUB.md, docs/WINDOWS_IMPLEMENTATION_PLAN.md, docs/AI_CHANGELOG.md.

**Acceptance / verification:** PASS on tested source commit 8f334a74668a592fcafcc3ae9a259a291009a9bb, GitHub Actions Windows W0 run 52061028868 SUCCESS: Rust 14/14; .NET Windows-targeted Release cross-compile PASS; Windows x64 gate PASS; executable runner 197/197, including both review regressions and 16-peer concurrent pairing; portable Windows x64 candidate publish/upload PASS; installer candidate build/upload PASS; disposable install/upgrade/launch/uninstall/reinstall checks PASS. Local Windows commands NOT RUN. Physical POCO M6 5G, ASUS ExpertBook P1, and two-device owner acceptance remain NOT RUN.

**Code review:** Manual source read-back and Actions logs inspected. Greptile review service previously reported usage credits exhausted; no automated review approval is claimed. PR #119 remains open for owner review.

**Rollback:** Revert only the WN-029 review tests/runner and transaction serialization commits as required; do not delete or reset existing trust-store user data.


## 51. WN-034 — Windows-host power, storage and network telemetry (Windows-only batch) — 2026-12-17

### Delivered implementation scope
- Added a local Windows telemetry snapshot and service.
- Battery percent is shown only when Windows returns a valid finite fraction in the supported 0–1 range; desktops/no-battery/unknown sentinel values display unavailable.
- AC power line state and Windows battery charge status are read from the Windows Forms system power status API already available to this WPF app.
- System-drive total and user-available free bytes are read on demand via `DriveInfo`; invalid or inaccessible values display unavailable.
- Network receive/send rates use one bounded one-second sample of byte counters on the best active non-loopback interface. If the interface changes, disappears or counters reset, rates are unavailable instead of showing a fabricated speed.
- Network labels are coarse (Wi-Fi/Ethernet/Other). The service never reads adapter ID, SSID, BSSID, IP address, location, browser data or account identifiers into the UI.
- Wi-Fi signal strength and display brightness are explicitly reported Unsupported by the current telemetry adapter. No unsupported API or hardware capability is guessed.
- A new manual-refresh card was added to the existing WPF overview. There is no timer or continuous polling; refresh is cancelled during app shutdown.

### Files
- New: `windows/src/Mark33.Windows.App/Services/WindowsTelemetryModels.cs`
- New: `windows/src/Mark33.Windows.App/Services/WindowsTelemetryPolicy.cs`
- New: `windows/src/Mark33.Windows.App/Services/WindowsTelemetryService.cs`
- New: `windows/tests/Mark33.Windows.Tests/WindowsTelemetryTests.cs`
- Modified: `windows/src/Mark33.Windows.App/MainWindow.xaml`, `windows/src/Mark33.Windows.App/MainWindow.xaml.cs`, `windows/tests/Mark33.Windows.Tests/Program.cs`.

### Tests and gates
- Added five deterministic policy tests for network byte-rate calculation, invalid/reset counters, battery sentinels/percent conversion, storage invariants and coarse network type mapping.
- The current runner now declares **167** explicit Windows scenarios (162 prior + 5 telemetry tests). The new 167-case Windows CI result is pending in run #272 (`50115712016`) at the time this entry was appended.
- Prior WN-029 run #267 (`50114888027`, head `6049ded7bc2ef7dc47e41b6d529fc5e5cc8809d2`) completed SUCCESS: Rust verification PASS, Windows-targeted .NET compile PASS, Windows x64 suite **162/162 PASS**, portable Windows x64 publish PASS and artifact upload PASS. This is the verified WN-029 bounded-state baseline before WN-034 source changes.
- Local .NET/Rust commands NOT RUN in this assistant execution environment. Physical ASUS ExpertBook P1 smoke NOT RUN.

### Scope limits
This batch adds Windows-host telemetry only. Phone-side battery/storage remains on the existing selected-USB-phone manual refresh. Phone Wi-Fi signal/brightness require a real authenticated peer contract and are not claimed implemented. No Android/shared protocol, Firebase, workflow, Class Hub, signing or deployment changes.


### WN-034 CI correction — 2026-12-17
- Initial telemetry head runs #270/#272 failed at test-project compilation because `WindowsTelemetryTests.cs` did not import `Xunit.Assert`; the errors were CS0103 for `Assert` in the new test file.
- Corrected by adding `using Xunit;` to `windows/tests/Mark33.Windows.Tests/WindowsTelemetryTests.cs`; no product code or package/workflow settings changed for this correction.
- Runs #273 (`50115956636`) and #274 (`50115977500`) were in progress at the time this note was appended. These run on heads preceding the final import-fix commit; re-fetch latest Actions runs for the final telemetry branch head before claiming WN-034 build/test success.
- Exact runner count remains 167: 162 previously verified cases plus five telemetry policy tests.


## 52. WN-037 — structured redacted Windows diagnostics — 2026-12-17

### Implementation
- Added a stable diagnostic event model/policy with timestamp, code, severity, sanitized component, exception type and correlation ID.
- Added bounded JSON Lines output at `%LOCALAPPDATA%\\MARK33\\Logs\\events.jsonl`, with a 256 KiB active file and one rotated prior file.
- Diagnostic tokens accept only letters/digits/dash/underscore/dot, with explicit limits. Path-like or unsafe values are redacted rather than partially retained.
- No exception message, stack trace, user file path, device ID, SSID/BSSID, IP address, clipboard content or media content is serialized.
- `RecordException` maps common protocol, timeout, process-start, access-denied and IO failures to stable codes. It continues writing the previous compact `faults.log` entry for backward compatibility.
- WPF now records explicit `CORE_PROCESS_EXITED` and `SCRCPY_PROCESS_EXITED` events. Normal vs unexpected scrcpy exit uses only coarse severity/exception labels.
- Logging remains best-effort: diagnostic failures are swallowed and must never crash/block the desktop app.

### Tests
- Four pure policy tests cover structured fields/correlation, unsafe path redaction, unknown severity/bounded code, and JSON field allowlisting.
- Current Windows executable runner now declares **171** scenarios (167 previous + 4 diagnostics cases). CI for the latest 171-case head is pending; do not claim new diagnostics verification until it passes.

### Remaining diagnostic coverage
The stable event facility is now available for future ADB unauthorized/offline, transfer disk-full, permission denial, reconnect failure and operation timeout adapters. Those sources must add the relevant event calls when implemented; this batch does not claim all of those event sources have been wired end-to-end. Existing user-facing error messages and the existing diagnostics support summary remain unchanged.


## WN-039 — Windows appearance preferences — 2026-12-20

- **Owner approval:** The project owner explicitly assigned Codex the Windows appearance implementation in this conversation. Branch `agent/codex/wn-039-windows-appearance-2026-12-20`.
- **Scope:** Apply consistent Light and Dark palettes to the WPF window and controls. Add a keyboard-accessible selector and persist its selection separately from existing settings. Keep Dark as the fallback.
- **Acceptance:** Switch immediately, restore the choice after restart, show save failures, and retain readable text, focus and control states. Exercise preference and palette behavior in the existing test runner. Verify the Windows Release build and perform visual checks where available.
- **Files:** `windows/src/Mark33.Windows.App/App.xaml`, `windows/src/Mark33.Windows.App/App.xaml.cs`, `windows/src/Mark33.Windows.App/MainWindow.xaml`, `windows/src/Mark33.Windows.App/MainWindow.xaml.cs`, `windows/src/Mark33.Windows.App/Services/AppearancePalette.cs`, `windows/src/Mark33.Windows.App/Services/AppearancePreferences.cs`, `windows/tests/Mark33.Windows.Tests/AppearancePreferencesTests.cs`, `windows/tests/Mark33.Windows.Tests/Program.cs`, `windows/README.md`, `docs/WINDOWS_IMPLEMENTATION_PLAN.md`, `AI_TEAM_HUB.md`, `docs/AI_CHANGELOG.md`.
- **Rollback:** Revert this batch. The separate appearance preference can remain unused. Android, shared contracts, workflows and release settings stay unchanged.
- **Verification:** Release x64 restore and build PASS with 8 existing warnings. Static XML and palette checks PASS. The local test launch was blocked by Windows Application Control before tests ran, so runtime and visual checks remain pending.

## WN-040 — Windows desktop completion — 2026-12-20

Codex owns the Windows-only desktop completion batch on `agent/codex/wn-040-coconut-windows-completion-2026-12-20`, based on `11849a882006348aa1554e609ee1b1bd554b1bde`. The owner approved the assignment in the task conversation.

### Desktop experience batch

Add working navigation, a setup guide, persistent general and tray preferences, a receive-folder default, local display brightness controls where supported, and a local support summary. Preserve the existing appearance choice and tray defaults. Brightness changes require an explicit user action and an available Windows monitor interface. Unavailable capabilities remain clearly labelled.

The planned paths are listed below.

- `windows/src/Mark33.Windows.App/App.xaml.cs`
- `windows/src/Mark33.Windows.App/MainWindow.xaml`
- `windows/src/Mark33.Windows.App/MainWindow.xaml.cs`
- `windows/src/Mark33.Windows.App/DesktopSettingsWindow.xaml` and `DesktopSettingsWindow.xaml.cs`
- `windows/src/Mark33.Windows.App/SetupGuideWindow.xaml` and `SetupGuideWindow.xaml.cs`
- `windows/src/Mark33.Windows.App/Services/DesktopPreferences.cs`
- `windows/src/Mark33.Windows.App/Services/DisplayBrightnessService.cs`
- `windows/src/Mark33.Windows.App/Services/DesktopSupportReport.cs`
- `windows/src/Mark33.Windows.App/Mark33.Windows.App.csproj`
- `windows/tests/Mark33.Windows.Tests/DesktopExperienceTests.cs`
- `windows/tests/Mark33.Windows.Tests/Program.cs`
- `windows/README.md`, `windows/THIRD_PARTY_NOTICES.md`, `docs/DEPENDENCIES.md`
- `docs/WINDOWS_IMPLEMENTATION_PLAN.md`, `docs/WINDOWS_AUTONOMOUS_COMPLETION_TREE.md`, `AI_TEAM_HUB.md`, `docs/AI_CHANGELOG.md`

Acceptance covers preference round trips and defaults, accurate unavailable display states, local support-summary content, navigation and tray behavior. Run targeted desktop tests and the .NET Release build. Physical display, tray and phone checks require the owner's hardware and remain unverified until observed. Revert the desktop batch to restore the prior UI and tray behavior. Existing preference files remain independent.

### Boundaries and remaining work

Authentication, security-focused reviews, remote input and related security implementation are outside Codex's permitted execution scope. Peer-dependent features remain blocked where the frozen Android interface has no working counterpart. No Android, shared contract, workflow, release or deployment changes are authorized. Existing phone operations remain in place. Further independent work is recorded in the completion tree.

### WN-040 — Local desktop recovery follow-up

Add bounded recovery for the local core after an unexpected exit and refresh its availability after Windows resumes. Keep manual retry available after the attempt limit. Do not initiate phone connections during recovery. The existing smoke-test path continues to exercise manual recovery.

Additional path `windows/src/Mark33.Windows.App/Services/CoreRecoveryPolicy.cs`. Tests join `windows/tests/Mark33.Windows.Tests/DesktopExperienceTests.cs` and its existing registration in `Program.cs`. Roll back this batch if local core recovery interferes with shutdown or manual retry.

### WN-040 — Desktop diagnostics view

Add a local status view with refresh and export for the application runtime, selected-device state, screen action availability and transfer activity. Reuse the existing status already displayed in the workspace. Exports contain only coarse status values.

Additional paths `windows/src/Mark33.Windows.App/DesktopDiagnosticsWindow.xaml` and `windows/src/Mark33.Windows.App/DesktopDiagnosticsWindow.xaml.cs`. Update `windows/src/Mark33.Windows.App/Services/DesktopSupportReport.cs` and the existing desktop tests. Roll back the view independently if it disrupts navigation.

### WN-040 — Multi-file desktop transfers

Extend the existing Windows file-transfer card to accept multiple PC selections and multiple phone Downloads selections. Run existing single-file operations sequentially, show the current file and completed count, and stop on failure or cancellation. A single download retains the existing Save dialog. Multiple downloads use an explicitly chosen destination folder and preserve existing files. Do not change the phone interface or transfer service.

Paths added to the assignment are `windows/src/Mark33.Windows.App/Services/FileTransferBatch.cs` and the existing desktop test file and registration. Add deterministic batch tests for order, failure and cancellation. Revert the UI and batch helper together if the workflow regresses.

### WN-040 — Verification follow-up

CI run 291 passed on the desktop batch and published a temporary portable candidate. A follow-up extends bounded local-core recovery to initial startup failures and directs the dashboard brightness label to the display settings. The follow-up Release build passed. Its CI is pending. Full completion and hardware verification remain blocked as described in the completion tree.

### WN-040 — Source verification recorded

CI run 292 passed both jobs on source commit `2e3710ed458bd77f212e6c55311cdd5aa757bbaa`. The Windows runner reported 190/190 scenarios and 14 Rust tests passed. A temporary portable ZIP and its checksum are recorded in the completion tree. The remaining feature and hardware limitations are unchanged. Draft PR #113 remains open.

## WN-041–043 — Windows desktop, installer and validation — 2026-12-21

The owner requested WN-041 and subsequently WN-042–044. Main `c2e777e540572be8e9bfe07206c9790a7ba63327` contains merged WN-040 PR #113. No WN-041 PR was found. Codex will use one branch `agent/codex/wn-041-042-043-windows-candidate-2026-12-20` for independent Windows work and one draft PR.

### Scope and acceptance

- WN-041 — Confirm brightness readback before reporting a change, expand coarse local diagnostics, report individual transfer failures and permit an explicit bounded retry for a failed receive. Keep existing operations and settings compatible.
- WN-042 — Add a per-user Inno Setup installer for the existing self-contained x64 publish. Use the existing app version and stable installer identity, optional desktop shortcut and standard uninstall. Support manual upgrades over the same installer identity while preserving settings. Add a disposable Windows CI install/upgrade/uninstall test. No online updater, signing or startup registration is added.
- WN-043 — Record available automated evidence, hardware limitations and an owner-operated ASUS/POCO acceptance checklist. Test installation only on the disposable CI runner. Hardware and performance remain unverified without the physical devices.
- WN-044 — Security architecture, threat modeling and security review are outside Codex's permitted scope. No security design or implementation is performed. Android and shared contracts remain unchanged.

### Exact paths

- `windows/src/Mark33.Windows.App/MainWindow.xaml` and `MainWindow.xaml.cs`
- `windows/src/Mark33.Windows.App/Mark33.Windows.App.csproj`
- `windows/src/Mark33.Windows.App/DesktopSettingsWindow.xaml.cs` and `DesktopDiagnosticsWindow.xaml.cs`
- `windows/src/Mark33.Windows.App/Services/DisplayBrightnessService.cs`, `DesktopSupportReport.cs`, `FileTransferBatch.cs`, `DesktopPreferences.cs`
- `windows/tests/Mark33.Windows.Tests/DesktopExperienceTests.cs` and `Program.cs`
- `windows/installer/Coconut.iss`
- `windows/scripts/build-installer.ps1` and `verify-installer.ps1`
- `.github/workflows/windows-w0.yml` for the Windows candidate and disposable installer checks
- `windows/README.md`, `docs/DEPENDENCIES.md`, `docs/WINDOWS_AUTONOMOUS_COMPLETION_TREE.md`, this plan, `AI_TEAM_HUB.md`, and append-only `docs/AI_CHANGELOG.md`

Acceptance requires the existing full Windows CI gate, additional desktop tests, a generated installer and a disposable install/upgrade/uninstall smoke test. A synthetic prior installer version tests upgrade mechanics only. Interactive and physical checks remain separate. Roll back by reverting the consolidated changes. Existing settings and transfer data are not removed.

## WN-042 — Installer compiler version follow-up — 2026-12-21

Main `db090e14015668920e2ed80c4bc1fb30490133c0` contains merged PR #114. CI run 296 passed the Windows and Rust tests but failed before installer compilation because the compiler executable's file version was reported as 0.0.0.0.

Codex will move the 6.7.1 version check into Inno Setup's preprocessor, which reports the compiler's own version, and prefer the installed compiler location before PATH. Preserve the version pin and all existing gates. The follow-up branch is `agent/codex/wn-042-installer-compiler-version-followup-2026-12-21`.

Exact paths are `windows/installer/Coconut.iss`, `windows/scripts/build-installer.ps1`, this plan, `AI_TEAM_HUB.md` and `docs/AI_CHANGELOG.md`. Acceptance requires the existing Windows CI installer compilation and lifecycle checks. Roll back by reverting this follow-up. Physical device checks remain NOT RUN.

### WN-042 — Installer lifecycle test follow-up

CI run 297 compiled both installers and passed fresh install, upgrade, installed launch and uninstall. Reinstall then failed when the test attempted to start a missing `unins000.exe`. Extend the disposable-runner test to wait for uninstall cleanup and locate the generated uninstaller in the test directory.

Additional path `windows/scripts/verify-installer.ps1`. The follow-up retains every existing lifecycle assertion. Roll back the test-harness change if it fails to complete on the Windows runner.

## WN-045 — Windows release signing readiness and App Control diagnosis — 2026-12-26

### Request and scope
The owner asked to finish the remaining Coconut application work before owner-operated device testing and to keep the repository updated as work proceeds. This batch addresses the Windows installer block without weakening Windows security. It is Windows-only. Android remains frozen under the current owner rule; no Android, shared protocol, Firebase/Auth, Class Hub or workflow configuration is changed.

### Deliverables
- Extend `windows/scripts/build-installer.ps1` with optional owner-certificate signing.
- Require a certificate in the current user's `Cert:\CurrentUser\My` store; validate its 40-character thumbprint, validity window, private-key availability and Code Signing EKU.
- Sign only the project-owned WPF executable and Rust core, then sign the Inno Setup installer. Use SHA-256 and a timestamp server. Verify every signature and expected publisher after signing.
- Fail closed on invalid signatures, a pre-existing signature from a different publisher, an expired/not-yet-valid certificate, missing private key or an untrusted signature chain. Do not overwrite vendor signatures on bundled ADB/scrcpy binaries.
- Keep CI/test artifacts unsigned when no certificate is supplied, clearly label them unsigned candidates, and require `-RequireSignature` for an owner-requested signed build.
- Add `windows/scripts/diagnose-app-block.ps1` to inspect file signature/hash and matching Code Integrity/AppLocker events without changing security configuration.


### Review correction plan — PowerShell timestamp compatibility — 2026-12-27

**Finding:** PR #116 review identified that the build script defaults to an HTTPS timestamp URL and passes it to PowerShell `Set-AuthenticodeSignature`. Microsoft documents that the HTTPS input path is accepted by the parameter but its underlying API does not support HTTPS timestamping; the command can return an error and leave the file signed without a timestamp. This violates the WN-045 requirement to verify timestamped signatures.

**Implemented correction:** `build-installer.ps1` now defaults to DigiCert's RFC 3161 endpoint `http://timestamp.digicert.com`, validates the PowerShell-supported `http://` scheme, and fails closed unless `Get-AuthenticodeSignature` returns a `TimeStamperCertificate` for each newly signed or pre-existing same-publisher product file and the final installer. Final installer verification also checks the expected publisher thumbprint. Preserve the existing unsigned CI candidate path. No certificate was added or exported, and signature status validation was not weakened.

**Evidence:** [Microsoft Set-AuthenticodeSignature documentation](https://learn.microsoft.com/powershell/module/microsoft.powershell.security/set-authenticodeSignature) and [DigiCert RFC 3161 timestamp endpoint](https://knowledge.digicert.com/general-information/rfc3161-compliant-time-stamp-authority-server).

**Acceptance:** Existing Windows W0 CI must still build and validate unsigned installer candidates. Certificate-backed signing remains NOT RUN until a publicly trusted owner-controlled signing certificate is installed on the Windows build machine; when available, the script must reject missing timestamps as well as wrong publisher/invalid signatures.

**Rollback:** Revert only the WN-045 timestamp compatibility follow-up; retain the existing unsigned path and all previous signing checks.

### Signed-build command
On the Windows build machine, after a publicly trusted Code Signing certificate and its private key have been provisioned to the current user's certificate store:
```powershell
.\windows\scripts\build-installer.ps1 -PublishDirectory .\artifacts\publish -OutputDirectory .\artifacts\signed-installer -CertificateThumbprint "REPLACE_WITH_CERTIFICATE_THUMBPRINT" -RequireSignature
```
The certificate thumbprint is an identifier, not a private key. Never put a PFX, private key, certificate password or secret into GitHub, the repository or chat. A signed file can still be blocked by an administrator-enforced App Control/WDAC/AppLocker policy; the policy owner must approve the publisher. SmartScreen reputation is separate and is not promised by Authenticode signing.

### Exact paths
- Modified: `windows/scripts/build-installer.ps1`, `windows/README.md`, `docs/WINDOWS_IMPLEMENTATION_PLAN.md`, `docs/WINDOWS_AUTONOMOUS_COMPLETION_TREE.md`, `AI_TEAM_HUB.md`, `docs/AI_CHANGELOG.md`.
- Added: `windows/scripts/diagnose-app-block.ps1`.

### Acceptance, checks and rollback
- Keep the existing Windows W0 Rust/.NET/test/package/installer workflow unchanged. CI is the normal verification gate for the modified installer script; no device/hardware test is requested in this batch.
- Certificate-backed signing and post-signature trust verification are `NOT RUN` until an owner-controlled trusted Code Signing certificate is available on the Windows build machine.
- Physical ASUS and phone verification remains `NOT RUN` by the owner's requested sequence.
- No certificate, private key, password, signing secret, CI secret, workflow setting, SmartScreen setting, App Control policy or system security configuration is changed.
- Rollback: revert the WN-045 branch/PR. The previous unsigned build path remains available when the certificate parameters are omitted.

### Review follow-up — App Control event search confidence and audit timestamps — 2026-12-27

**Findings:** Greptile identified two valid limitations in diagnose-app-block.ps1: the 150-event cap was not surfaced to the user, and a filename-only substring was reported as a confirmed match for the inspected path. It also noted that the two earlier WN-045 changelog records omitted the required Asia/Kolkata time-of-day.

**Implemented correction:** Query up to 2,000 events per configured log and clearly warn whenever the cap is reached; report exact full-path/hash matches separately from possible filename-only hits; when no result is found at the cap, state that the search is incomplete rather than asserting there were no events. Keep the report local/read-only and continue redacting profile paths.

**Audit timestamps:** WN-045 initial implementation commit d917a25 was recorded at 2026-12-26 12:36:12 IST (GitHub author time 2026-12-26T07:06:12Z). The timestamp-compatibility correction commit 8a558d9 was recorded at 2026-12-27 10:25:40 IST (GitHub author time 2026-12-27T04:55:40Z). An append-only changelog correction records both without rewriting earlier audit history.

**Acceptance:** Updated Windows W0 must pass the unsigned candidate path; PowerShell parse/static checks and CI should validate the event-search cap and match classification. Certificate-backed signing remains NOT RUN pending an owner-controlled trusted certificate. Physical App Control validation remains NOT RUN.

**Rollback:** Revert only the WN-045 event-diagnostic correction; preserve the previous read-only behavior and existing signing safeguards.


## PAIR-004 — Windows challenge-signing guard — 2026-12-27

### Finding
The existing Windows `SignChallengePayloadAsync` helper signed any structurally supplied challenge without confirming that the challenge targeted this Windows identity, was within the 30-second validity window, or had not already been signed in the same service lifetime.

### Change
- Apply the shared challenge policy before signing, including canonical request ID/nonce/timestamp and 30-second age validation.
- Require the challenge `deviceId` to equal the locally loaded Windows Companion identity.
- Add a bounded, process-local, one-time request-ID ledger with expiry; replays are rejected.
- Preserve Windows CNG private-key protection and the existing canonical protocol-v1 payload; no schema or wire field changes.

### Tests
Added policy expiry coverage, target-ID mismatch rejection, stale-challenge rejection, successful signature verification against the advertised Windows SPKI, and same-request replay rejection.

### Boundaries
This hardens a signing helper for a future reciprocal proof handoff. It does not add a UI workflow, trust import, LAN listener, mTLS session, remote capability or release/deployment behavior. Current user-facing pairing flow remains identity validation on QR plus Android proof stored on Windows only.

### Concurrency follow-up
- Serialize replay-ledger capacity checks and ECDSA signing with an async semaphore. This keeps the 32-entry cap strict under concurrent callers and avoids concurrent use of the shared ECDSA signer.
- Add a concurrent replay regression test proving that only one of four identical requests receives a signature.


## PAIR-005 — Reciprocal Windows identity proof UI and Android local trust — 2026-12-27

### Workflow
1. Windows continues to generate its public-key QR and verifies the Android Keystore signature. The Windows-side Android trust entry remains an identity proof with zero capabilities.
2. Coconut scans that Windows offer, displays the six-digit verification code for manual comparison, and creates a new 30-second challenge addressed to that Windows device ID.
3. The operator transfers the Android-created challenge JSON/QR to the Windows Companion. Windows requires a prior Android identity verification in the current pairing flow, checks the challenge target matches its local device identity, and signs it with its OS-protected ECDSA key through the PAIR-004 one-time helper.
4. Windows shows a QR/copy response and expires the copy action with the 30-second challenge window.
5. Coconut scans the signed Windows response, verifies the challenge fields and ECDSA signature against the SPKI from the same unexpired validated Windows offer, then asks for explicit local trust approval.
6. Only after approval does Android store the public SPKI/fingerprint/model/device ID with zero capabilities. The user may forget that local record at any time.

### Safety invariants
- Android approval is bound to the currently pending challenge and the exact validated Windows offer; challenge freshness is rechecked at the approval tap and each proof request ID is consumed once per ViewModel lifetime.
- No private key crosses devices. DataStore holds only bounded public identity data and no permission/capability grant.
- Windows trust and Android trust are local records on their respective devices; Forget is local-only and no remote revocation protocol is implied.
- QR proof is not transport authentication. LAN/mDNS discovery, listener lifecycle, mTLS, peer session, heartbeat and remote command execution remain unimplemented.

### Files
Android: WindowsPeerIdentity.kt, WindowsPairingProofValidator.kt, PairingScreen.kt, CoconutPreferencesRepository.kt, CoconutViewModel.kt, CoconutApp.kt, WindowsPairingProofValidatorTest.kt, CoconutViewModelPairingTest.kt. Windows: MainWindow.xaml, MainWindow.xaml.cs. Governance: project plan, Windows plan, Hub, changelog and prompt.

### Acceptance
Full Android verification and Windows W0 CI must pass on the final PAIR-005 PR head. Real camera scan, clipboard handoff and two-device trust/forget smoke remain owner-operated and NOT RUN in CI.


### Reciprocal-proof limitation for later transport work
The current protocol-v1 PairingChallenge/PairingConfirm canonical signature does not include an Android requester identity, and this UI exchange is manually relayed by QR/copy. PAIR-005 therefore proves possession of the Windows key against the Windows offer and challenge and requires local user approval, but it does not create a transcript-bound authenticated channel or cryptographically prevent QR relay between Android requesters. Do not use this proof alone to authorize network sessions or remote commands. A versioned requester-bound handshake plus authenticated TLS/mTLS and target consent must be designed and verified before transport/remote-control implementation.
## WN-045 — Windows owner-controlled signing readiness and App Control diagnosis — current-main replacement — 2026-12-27

### Request and ownership
This is a Windows-only continuation of the owner-authorized Coconut completion work. It is based on current main `6ac5efa86a831f9599e5e8d4d6c148c420bc7a42` after PR #117 merged, because the earlier PR #116 used an older main and became dirty. No Android source, shared protocol, Firebase/Auth, Class Hub, permissions, CI YAML or production workflow is changed.

### Deliverables
- Optional owner-controlled code signing in `windows/scripts/build-installer.ps1`; certificate is read from the current user's `Cert:\CurrentUser\My` store by thumbprint. The script validates current validity, accessible private key, Code Signing EKU and trusted signature status.
- Sign only project-owned WPF and Rust executables, then the Inno Setup installer. Vendor ADB/scrcpy signatures are not replaced. The default candidate path remains unsigned and clearly labelled for CI/test use.
- Use DigiCert RFC 3161 timestamp endpoint `http://timestamp.digicert.com`, because PowerShell's Authenticode timestamp interface does not support HTTPS timestamping. Fail closed unless a trusted `TimeStamperCertificate` is returned for each signature and the expected publisher thumbprint is retained.
- Add `windows/scripts/diagnose-app-block.ps1` to inspect local file SHA-256/Authenticode status and Code Integrity/AppLocker events read-only. Search up to 2,000 matching event records per log; emit an explicit incomplete-search warning when capped; distinguish exact full-path/hash matches from possible filename-only matches.
- Add a PowerShell AST parse gate for the diagnostic script to the existing `windows/scripts/verify.ps1` so the W0 Windows CI verifies its syntax.

### Review corrections carried into this replacement PR
- Timestamp compatibility: prior PR #116 review found the HTTPS timestamp URL could leave a file signed without a timestamp. The replacement defaults to DigiCert HTTP RFC 3161 and verifies the timestamp certificate as well as publisher identity.
- Event truncation: the earlier diagnostic queried 150 events without stating that older events could be missed. This branch raises the bounded query to 2,000 and makes the cap visible in the report.
- File identity: exact path/hash matches are confirmed; filename-only hits are explicitly possible, not asserted as a match for the inspected file.
- Changelog audit timestamps: earlier WN-045 commits are recorded at their actual Asia/Kolkata times in this branch's append-only changelog entry; prior entries are not rewritten.

### Security and privacy boundaries
- No private key, PFX, password, certificate, CI secret or credential enters Git.
- No SmartScreen, Defender, App Control, WDAC, AppLocker, firewall or other Windows security policy is changed.
- The diagnostic reads only selected-file metadata and local Windows event logs. No inspected file, event log or report is uploaded.
- An unsigned CI candidate is not a release. Certificate-backed signing remains NOT RUN until an owner-controlled, publicly trusted code-signing certificate is provisioned on the Windows build machine. A signed file does not override administrator-enforced policy or guarantee SmartScreen reputation.

### Exact paths
- `windows/scripts/build-installer.ps1`
- `windows/scripts/diagnose-app-block.ps1`
- `windows/scripts/verify.ps1`
- `windows/README.md`
- `docs/WINDOWS_IMPLEMENTATION_PLAN.md`
- `docs/WINDOWS_AUTONOMOUS_COMPLETION_TREE.md`
- `AI_TEAM_HUB.md`
- `docs/AI_CHANGELOG.md`

### Acceptance, verification and rollback
The Windows W0 workflow must parse the diagnostic PowerShell script, complete the existing Rust 1.100.0 tests/format/Clippy/release build, .NET 10 x64 Release build, all registered Windows scenarios, portable package and disposable installer install/upgrade/uninstall checks. Current-main replacement PR #122 head `ea933f16331362bb263ddb2374f08d098d90b3b8` passed Windows W0 run `52062665835`: Rust 14/14; .NET 10 Windows-targeted Release cross-compile; PowerShell diagnostic AST parser gate; Windows runner 194/194; portable x64 candidate publish/upload; installer build/upload; disposable install/upgrade/launch/uninstall/reinstall. CI candidate remains unsigned. Local PowerShell commands NOT RUN. Certificate-backed signing and real App Control policy validation remain NOT RUN. ASUS ExpertBook P1 and POCO M6 5G checks remain NOT RUN.
Rollback by reverting the replacement PR commits. The pre-existing unsigned candidate path and existing user settings/data remain intact.
## WN-030 — Authenticated Android ↔ Windows session — proposal-first gate — 2026-12-27

- **Dependency:** WN-029 secure pairing and PAIR-004 reverse-proof hardening. Pairing records and signed challenges are not yet a live transport.
- **Current contract state:** `docs/SHARED_PROTOCOL.md` marks V1 a design contract with implementation not started and V2 NOT ACTIVE. Do not alter V1 names/fields or emit any V2 wire messages in production.
- **Proposal:** Create `docs/proposals/WN-030-authenticated-session-v2-proposal.md` for owner review. It will recommend TLS 1.3 mutual authentication with device-public-key pinning to paired trust records, local-only mDNS discovery as a rendezvous hint, a versioned bounded V2 control envelope, replay/deadline controls and target-side capability consent.
- **Implementation gate:** No listener, socket, transport adapter, firewall rule, shared schema or user-facing Connected state until the project owner approves the protocol version, certificate/pinning model, discovery transport and consent policy; both Android and Windows owners then add fixed compatibility vectors and schema tests before endpoint implementation.
- **Acceptance planning:** Cross-platform tests must cover unknown/mismatched peer keys, target-ID mismatch, expired/replayed nonces, protocol downgrade, revoked trust, unknown capability, malformed/oversized frames, network loss/reconnect and explicit revoke cleanup. Physical POCO/ASUS validation remains a later owner-operated gate.
- **Rollback:** Proposal and plan are documentation-only; revert the proposal branch if not approved. V1 source/schema remains untouched.
