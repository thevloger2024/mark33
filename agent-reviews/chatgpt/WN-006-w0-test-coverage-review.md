# MARK 33 — WN-006 W0 Regression / QA Coverage Review

- **Task:** WN-006
- **Reviewer:** ChatGPT (GPT-6), coordinator takeover after the owner reported Kimi's session quota was exhausted
- **Review date:** 2026-12-14 (Asia/Kolkata)
- **Phase:** coordinator-performed QA review and report handoff; no implementation
- **Repository:** `thevloger2024/mark33`
- **Base main SHA:** `142686fd189ca54b7059ee341066aaa641d2506d` (PR #59 merge)
- **Environment:** GitHub connector/API. No local clone, terminal, `.git` folder or local working-tree status is available in this environment. GitHub profile is `thevloger2024`; repository metadata reports `admin=true`, `push=true`. The dedicated remote branch was created from the stated base SHA.
- **Branch:** `agent/chatgpt/wn-006-kimi-qa-takeover`
- **Files reviewed (exact WN-006 read-only scope):**
  - `windows/tests/Mark33.Windows.Tests/Program.cs` — blob `f2a7f25c2aad218afb2866164af4f5ec1e88b56d`
  - `windows/tests/Mark33.Windows.Tests/Mark33.Windows.Tests.csproj`
  - `windows/scripts/verify.ps1`
- **Writes in this task:** this report, the WN-006 coordinator handoff in `AI_TEAM_HUB.md`, the WN-006 audit checkpoint in `docs/WINDOWS_IMPLEMENTATION_PLAN.md`, and the matching append-only `docs/AI_CHANGELOG.md` entry. No Windows source, test, project or script file was modified.

## 1. Executive summary

The current harness has **23 registered scenarios** (Program.cs lines 18–40); the count is accurate at this base. It is a custom sequential console test runner rather than a Microsoft.NET.Test.Sdk project. Each scenario is run through a shared wrapper; exceptions are recorded and the process returns exit code 1 if any scenario fails (lines 42–66). The PowerShell verification script checks the native process exit code after each command.

The harness already covers useful W0 fundamentals: bounded JSONL framing, UTF-8 behavior, child startup and shutdown, request timeouts, blocked writes, stdout EOF, malformed/oversized child output, stderr pressure, notification handling, diagnostics redaction and a WPF smoke-mode launch.

**No product defect is confirmed by this test-only scope.** The main findings are weaknesses in what the current tests prove, not evidence that the production code is failing. In particular, the concurrent-correlation assertion is permutation-invariant, the timeout scenario never emits a late response, and the concurrent-start test does not count child processes.

## 2. All 23 registered scenarios

| # | Registration / scenario | Purpose and assertion | QA note |
|---:|---|---|---|
| 1 | Line 18 — multiple JSONL frames and buffered bytes | Reads two newline-delimited frames from a stream delivering two-byte chunks, then expects EOF. | Good basic multi-frame/buffer test. |
| 2 | Line 19 — CRLF and unterminated EOF frame | Normalizes CRLF and returns a final non-newline-terminated frame before EOF. | Good CRLF and final-frame coverage. |
| 3 | Line 20 — split UTF-8 sequence | Reads a multibyte coconut emoji delivered one byte at a time. | Good decoder-boundary coverage. |
| 4 | Line 21 — invalid UTF-8 rejected | Expects `CoreProtocolException` for malformed UTF-8 bytes. | Good negative decoder test. |
| 5 | Line 22 — oversized frame rejected before decode | Supplies one byte beyond the configured maximum and expects rejection during read. | Good over-limit test; it tests the reader directly. |
| 6 | Line 23 — maximum frame accepted | Accepts a frame of exactly `MaximumLineBytes` followed by LF. | Good boundary acceptance test. |
| 7 | Line 24 — normal child start, correlation and shutdown | Starts a fake helper, sends alpha/beta concurrently, checks OK responses and command-name set, then checks graceful shutdown and exit event. | Correlation weakness: set comparison does not verify each result against its originating task. See QA-01. |
| 8 | Line 25 — concurrent starts reuse one supervised core | Calls `StartAsync` twice concurrently and expects both results to report Started. | Does not assert that only one OS child was created. See QA-03. |
| 9 | Line 26 — cancelled stop still cleans up child | Starts the helper, passes an already-cancelled token to StopAsync and checks it is no longer running. | Useful cleanup-after-cancellation case. |
| 10 | Line 27 — oversized outbound request rejected before write | Sends a too-large payload, expects `CoreProtocolException`, then sends a small command and checks it succeeds. | Good local rejection/recovery intent; runtime scenario remains NOT RUN due CI gate. |
| 11 | Line 28 — child exit before response fails startup | Fake helper exits during health startup; Start must fail and IsRunning must be false. | Good early-exit case. |
| 12 | Line 29 — unexpected child exit notifies supervisor once and fails pending request | A running helper exits during a request; the request must fail, notification must include exit code 17 and occur once. | Good pending-request and one-notification check. |
| 13 | Line 30 — process-exit subscriber exceptions are contained | First event subscriber throws; a later subscriber must still be called; pending request must fail and helper must stop. | Good event-isolation case. |
| 14 | Line 31 — stdout EOF with living child is terminated | Helper closes stdout but remains alive; startup must fail, helper must stop and elapsed time must be under five seconds. | Good EOF / bounded cleanup case. |
| 15 | Line 32 — WPF launch/minimize/restore/tray/exit lifecycle | Launches the Release WPF executable with `--w0-smoke-test`, applies a 30-second wait deadline and checks exit code 0. | Useful app smoke-mode entry point. The outer harness observes process exit code; it is not physical ASUS user-session QA. |
| 16 | Line 33 — safe diagnostics summary redacts paths and bounds fields | Checks a path is redacted, newline injection does not create a field, safe capability remains and output is under 2,048 chars. | Good privacy/output-bound test. |
| 17 | Line 34 — malformed child JSON fails startup promptly | Fake helper emits malformed JSON for health; startup must fail and helper must stop. | Startup-only malformed-frame case. |
| 18 | Line 35 — invalid child UTF-8 fails startup promptly | Fake helper emits invalid UTF-8 for health; startup must fail and helper must stop. | Startup-only invalid-encoding case. |
| 19 | Line 36 — oversized child frame fails startup promptly | Fake helper emits a response larger than the reader limit; startup must fail and helper must stop. | Startup-only over-limit response case. |
| 20 | Line 37 — child stderr is drained under pressure | Fake helper writes a 1 MiB stderr flood during health; startup must still succeed, then stop. | Good pipe-drain pressure case. |
| 21 | Line 38 — request timeout does not poison next request | A `hang` request times out after 150 ms; a subsequent command must return successfully. | The fake core discards the timed-out request rather than replying late; it does not test stale-frame isolation. See QA-02. |
| 22 | Line 39 — ignored shutdown is bounded and terminates child | Fake helper ignores shutdown; StopAsync uses a 200 ms grace value and must finish under six seconds with no running child. | Good forced-shutdown fallback case. |
| 23 | Line 40 — blocked IPC write times out and terminates unresponsive helper | Sends 64 large requests to a helper that stops reading after health; all must be interrupted, elapsed time under five seconds and helper stopped. | Strong pressure scenario. The outer elapsed assertion occurs only after Task.WhenAll completes, so a regression that never completes the tasks could hang the harness. See QA-04. |

## 3. Findings and recommended coverage improvements

These are **test coverage findings only**. None establishes a production defect.

### QA-01 — MEDIUM — Concurrent response correlation assertion can miss swapped results

- **Location:** `Program.cs:132–143`.
- **Trigger:** Two concurrent requests receive each other's responses because request-to-pending-task correlation is wrong.
- **Current assertion:** It collects both returned command names into a HashSet and checks that the set equals alpha/beta.
- **Gap:** A swap still produces the set {alpha, beta}, so the assertion passes even though each caller may receive the other caller's result.
- **Minimal test improvement:** Keep the individual tasks and assert that the alpha task's response contains alpha and the beta task's response contains beta. Add a fake-core mode that deliberately replies out of order so the test proves correlation is independent of response order.
- **Impact:** A regression in the core W0 request-correlation guarantee could escape this scenario.

### QA-02 — MEDIUM — Timeout recovery does not inject a late response

- **Location:** `Program.cs:427–444`; fake-core `hang` branch at `Program.cs:662–665`.
- **Trigger:** The first request times out, but the child later emits that request's response after another request has become pending.
- **Current behavior in test fake:** The `hang` branch simply continues its read loop without sending any response. The next request gets an immediate response.
- **Gap:** This verifies that a timed-out request does not block a later ordinary request, but not that a late response is discarded and cannot complete another pending request.
- **Minimal test improvement:** Add a deterministic delayed-response mode: delay response A past A's deadline, send request B, then emit A's stale frame and B's frame. Assert B receives only B's response and no pending request is completed by A's stale frame.
- **Impact:** Late-frame isolation is an important asynchronous IPC regression case.

### QA-03 — LOW — Concurrent start does not prove single-process reuse

- **Location:** `Program.cs:156–162`.
- **Trigger:** Two concurrent StartAsync calls both report Started even if a future implementation accidentally spawns more than one helper.
- **Current assertion:** Only checks that both results are Started.
- **Minimal test improvement:** Add a fake-core spawn counter or deterministic process identity observation and assert exactly one child is created and supervised.
- **Impact:** The scenario title promises one supervised core, but its assertions do not independently prove that invariant.

### QA-04 — LOW — No outer per-scenario watchdog

- **Location:** `Program.cs:52–66`, especially the direct `await test()`; `Program.cs:477–488` for the blocked-write scenario.
- **Trigger:** A future bug causes an awaited helper operation or Task.WhenAll to never complete despite the intended internal deadline.
- **Current assertion:** The blocked-write elapsed-time check occurs after `Task.WhenAll`; it cannot run until all tasks return.
- **Minimal test improvement:** Add bounded per-scenario supervision with a clear timeout failure and guaranteed child-process cleanup. The supervising timeout must not abandon a live fake helper.
- **Impact:** A hung scenario could hold a CI runner rather than producing a bounded, diagnostic test failure.

### QA-05 — LOW — Scenario count is hard-coded in summary

- **Location:** `Program.cs:43`.
- **Trigger:** A developer adds or removes a Run registration but forgets to update the literal denominator.
- **Current assertion/output:** `23 - failures.Count` and `/23` are hard-coded. The process exit code still correctly depends on `failures.Count`, but the printed total can become misleading.
- **Minimal test improvement:** Store scenario delegates/names in one collection and derive the denominator from its count, or use a single shared constant for registration and summary.

### QA-06 — LOW — Invalid/malformed child frames are tested only during health startup

- **Location:** `Program.cs:395–417`; fake-core startup responses at lines 598–620.
- **Trigger:** After a successful health handshake, the helper emits malformed JSON, invalid UTF-8, an oversized line, or EOF while a normal request is pending.
- **Current coverage:** Each malformed/invalid/oversized helper mode is triggered by the `health` command, so startup rejects it.
- **Minimal test improvement:** Add mid-session bad-frame and EOF cases with explicit assertions for pending-request failure, helper termination and supervisor notification. Add duplicate/unknown request-ID frames only where the protocol contract defines expected handling.
- **Impact:** Startup fail-closed behavior is covered; runtime-session fail-closed behavior is less directly demonstrated by this test file.

## 4. Test runner and project configuration audit

### Custom test runner

- `Main` registers 23 named scenarios in a fixed order (lines 18–40).
- `Run` executes each scenario sequentially, prints PASS on success, catches exceptions and records the scenario name/type/message on failure (lines 52–66).
- After all scenarios it prints passed/23, writes each failure to stderr and returns 0 only when the failure list is empty (lines 42–49).
- Because it is a custom executable, standard `dotnet test` discovery is not the mechanism used here. The verification script intentionally uses `dotnet run` against this project.
- Each helper process is launched by using the test apphost itself with `--fake-core` and a deterministic mode (lines 505–509). Fake-core behavior is implemented in the same file (lines 579–690). The WPF smoke mode launches the Release app as a separate process and waits up to 30 seconds (lines 338–393).
- Scenarios are sequential, which reduces inter-test contention. They create fresh client instances; no parallel test runner is configured in this project.
- The main harness does not apply a single global or per-test watchdog around every `Run` call. Some scenarios have explicit command/stop deadlines; others depend on the product method's own bounded behavior.

### Project file

`Mark33.Windows.Tests.csproj` is an executable targeting `net10.0-windows`, with Windows targeting enabled, WPF and Windows Forms enabled, nullable/implicit usings enabled and x64 platform targeting. It references `Mark33.Windows.App.csproj`. It does not declare Microsoft.NET.Test.Sdk or a unit-test framework; the custom Main is therefore the test entry point. This matches the `dotnet run` invocation in `verify.ps1`.

## 5. Verification script audit

Source: `windows/scripts/verify.ps1`.

1. **Preflight:** sets `$ErrorActionPreference = "Stop"`; computes Windows/Rust/solution/test paths; checks `cargo` and `dotnet` commands exist (lines 1–28).
2. **Pinned Rust:** changes to `windows/core`, reads `rustc --version` and requires Rust 1.100.0 (lines 30–35).
3. **Rust formatting:** `cargo fmt --all -- --check` (line 38).
4. **Rust tests:** runs `cargo test --locked --all-targets` if Cargo.lock exists, otherwise `cargo test --all-targets` (lines 40–47).
5. **Lock presence:** fails if Cargo.lock was not generated/present after the test run (lines 49–51).
6. **Clippy:** `cargo clippy --locked --all-targets --all-features -- -D warnings` (line 53).
7. **Rust Release:** `cargo build --locked --release` (line 54).
8. **.NET SDK:** changes to Windows root, reads `dotnet --version` and requires a 10.x SDK (lines 60–67).
9. **Restore:** `dotnet restore Mark33.Windows.sln` (line 69).
10. **Release x64 build:** `dotnet build Mark33.Windows.sln --configuration Release -p:Platform=x64 --no-restore` (line 70).
11. **Execute regression harness:** `dotnet run --project <tests csproj> --configuration Release --no-build` (line 71). A non-zero harness exit propagates through `Invoke-Checked`.
12. **Success banner:** printed only after all prior operations complete (lines 79–81).

The `Invoke-Checked` helper runs the native command and checks `$LASTEXITCODE`, throwing on non-zero (lines 8–20). The pinned-Rust and .NET version commands also check the exit code directly. The Rust and Windows working directories are restored in `finally` blocks. This is a sensible fail-fast order: a Clippy failure intentionally prevents Release build, .NET build and the WPF harness from being counted as passing.

**Conditional reproducibility note:** on a checkout without Cargo.lock, the script intentionally performs an unlocked initial Cargo test resolution and creates a lock file before using locked Clippy/Release commands. The test script checks that the lock file exists after resolution; it does not itself prove that the lock file was tracked/committed in the repository. The repository's documented lock-file policy should therefore remain part of the release/CI review.

## 6. CI evidence and W0 gate matrix

Latest concrete evidence checked for this audit is **GitHub Actions run #101 / `49247681021`**, triggered on PR #59's documentation-only head `ae4417568728d07f87697ce114af19706e04b6c4`. PR #59 merged to main at `142686fd189ca54b7059ee341066aaa641d2506d`. The PR changed documentation paths only, so the WN-006 test/project/script snapshot exercised by run #101 is the same snapshot present on current main.

| Gate | Run #101 result | Evidence / interpretation |
|---|---|---|
| Linux Rust formatting | PASS | `cargo fmt --all -- --check` completed. |
| Linux Rust unit tests | PASS — 13/13 | `cargo test` reports 13 passed, 0 failed. |
| Linux Clippy | FAIL | `CoreRequest.payload` is never read; `-D warnings` promotes it to an error. Windows-targeted .NET compile was skipped after this gate. |
| Windows Rust formatting | PASS | Windows verification advanced past formatting. |
| Windows Rust unit tests | PASS — 13/13 | `cargo test --all-targets` reports 13 passed, 0 failed. |
| Windows Clippy | FAIL | Same unused `CoreRequest.payload` warning promoted to error. |
| Rust Release build | NOT RUN | Clippy stops the fail-fast script first. |
| .NET restore / solution Release x64 build | NOT RUN | Windows script stops at Clippy; Linux cross-compile step was skipped after Rust gate failure. |
| All 23 fake-core/WPF scenarios | NOT RUN | `dotnet run` is after the Clippy and .NET build gates. |
| Physical ASUS ExpertBook P1 smoke | NOT RUN | Requires owner laptop session; no such run is represented by Actions. |

**Status: W0 remains NOT VERIFIED.** The 13 passing Rust unit tests are not evidence that the WPF test executable or the whole W0 suite passed. The current observed blocker is Clippy, not runner allocation/billing.

## 7. Release gate checklist and ASUS manual smoke evidence

Before a W0 PASS is claimed, the repository should have successful evidence for:

- [ ] Rust 1.100.0 exact toolchain check and Rust formatting.
- [ ] Rust unit tests and Clippy with warnings denied.
- [ ] Locked Rust Release build.
- [ ] .NET 10 SDK, solution restore and Release x64 build.
- [ ] All 23 current WPF/fake-core scenarios plus any newly accepted coverage tests.
- [ ] ASUS ExpertBook P1 smoke against the same recorded commit/build.
- [ ] Review of the final diff, lock file and generated artifacts.

The ASUS smoke should record commit SHA, Windows version/build, .NET runtime, build configuration and timestamp, with sanitized evidence for:
- app launch and core health/diagnostics snapshot;
- minimize to tray, restore and explicit exit;
- restart/retry behavior after a core stop where applicable;
- local diagnostics privacy/redaction and absence of request payloads;
- no phone pairing, ADB/scrcpy or cross-device behavior being implied by the W0 smoke.

The internal `--w0-smoke-test` scenario in CI is useful, but it is not a substitute for the physical ASUS user-session smoke.

## 8. Commands and test execution record

- **Remote inspection executed:** GitHub connector file reads of the exact three WN-006 source files and required governance/prompt documents; GitHub Actions run/job/step/log inspection for run #101; PR #59 metadata/merge check; branch creation from the current main SHA.
- **Local shell/Git commands:** NOT RUN — no local terminal or clone is available in this environment.
- **Local PowerShell verification script:** NOT RUN.
- **Local Rust formatting/tests/Clippy/Release:** NOT RUN.
- **Local .NET restore/build and WPF scenarios:** NOT RUN.
- **CI partial evidence:** run #101 as documented in §6.
- **Android/Coconut freeze respected:** YES.
- **No source/test/script/CI/Firebase/Auth/signing/permission/deployment/release changes:** YES.

## 9. Final QA recommendation

Treat QA-01 and QA-02 as the highest-value test additions before the W0 gate is declared complete. QA-03 through QA-06 are worthwhile hardening recommendations. Do not change tests or loosen gates under this review ticket. Any implementation must be recorded as a separate WN task, added to the existing Windows plan, assigned an exact path allowlist and explicitly approved by the owner.
