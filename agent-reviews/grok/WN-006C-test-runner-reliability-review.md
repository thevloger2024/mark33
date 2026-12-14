# WN-006C — Test-Runner and Verification Reliability Review

- **Task ID:** WN-006C
- **Agent:** Grok
- **Role:** Test-runner reliability, project configuration and verification-script reviewer
- **Date:** 2026-12-15 (Asia/Kolkata)
- **Base main SHA:** `45d4769ed130a232add34e8f068d5b5a96a953f1`
- **Source snapshot used for inspection:** `4ba57757bfb8e8d0a378be29f9ce7c64875027a9` (the three scoped file blobs were independently verified identical on current main)
- **Delivery:** CHAT_HANDOFF, coordinator-integrated for review (no agent commit/push)
- **Android freeze respected:** YES

## 1. Executive summary and confidence

The MARK 33 W0 test harness is a custom sequential console executable (`OutputType=Exe`) that registers 23 scenarios, runs them one-by-one through a shared wrapper, records failures, and returns a non-zero process exit code on any failure. The PowerShell verification script (`verify.ps1`) is a fail-fast gate that checks the pinned toolchains, runs Rust formatting/tests/Clippy/Release, restores and builds the .NET solution, and finally executes the harness using `dotnet run`.

**No production defect is confirmed.** The two findings are test-harness reliability/reporting gaps only.

**Confidence:** High for static analysis of the assigned source files. Runtime execution of the 23 scenarios and `verify.ps1` was **NOT RUN** in the agent environment or during this coordinator integration.

## 2. Source snapshot reconciliation

Grok reported inspecting snapshot `4ba57757bfb8e8d0a378be29f9ce7c64875027a9`. The coordinator compared the exact file contents and blob SHAs at that snapshot with current `main` at `45d4769ed130a232add34e8f068d5b5a96a953f1`:

| Scoped file | Blob SHA at inspection snapshot | Blob SHA on current main | Result |
|---|---|---|---|
| `windows/tests/Mark33.Windows.Tests/Program.cs` | `f2a7f25c2aad218afb2866164af4f5ec1e88b56d` | `f2a7f25c2aad218afb2866164af4f5ec1e88b56d` | IDENTICAL |
| `windows/tests/Mark33.Windows.Tests/Mark33.Windows.Tests.csproj` | `918247b0e10174769e2adb1d8fe77b868f813a31` | `918247b0e10174769e2adb1d8fe77b868f813a31` | IDENTICAL |
| `windows/scripts/verify.ps1` | `85eccfaa270081f1b68e21229b24c67e7a30c2ef` | `85eccfaa270081f1b68e21229b24c67e7a30c2ef` | IDENTICAL |

The current main SHA is the merge commit for PR #67. Thus the reviewed runner, project configuration and verification script did not change between Grok's inspection snapshot and current main.

## 3. Runner / project / verification execution map

| Component | Observed behavior | Source location |
|---|---|---|
| Scenario registration | Exactly 23 `Run(...)` registrations; scenarios are awaited sequentially in a fixed order. | `Program.cs:1–40` |
| Shared `Run` wrapper | Awaits `test()` directly, prints PASS or catches and records the exception. No outer per-scenario timeout or cancellation token surrounds the delegate. | `Program.cs:52–66` |
| Final summary | Uses the literal `23 - failures.Count` and `/23`. Process exit code is still based on `failures.Count == 0`. | `Program.cs:42–49` |
| Scenario 23 | Creates 64 concurrent requests and awaits `Task.WhenAll(requests)`; elapsed-time and cleanup assertions occur only after that await returns. | `Program.cs:446–489` |
| Test project | Executable host, Windows-targeted .NET 10, x64, WPF enabled, app project reference; no Microsoft.NET.Test.Sdk package. | `Mark33.Windows.Tests.csproj:1–19` |
| Verification script | Checks Cargo/.NET availability and pinned versions; runs Rust fmt, tests, Clippy and Release build, then .NET restore, Release x64 build and `dotnet run --no-build`. `Invoke-Checked` throws on non-zero native exit; working directories are restored in `finally`. | `verify.ps1:1–75` |

## 4. QA-04 and QA-05 classifications

### QA-04 — No outer per-scenario watchdog / guaranteed cleanup

**Classification: VERIFIED (LOW)**

- **Exact locations:** Shared `Run` wrapper at `Program.cs:52–66`; scenario 23 at `Program.cs:446–489`, especially `Task.WhenAll(requests)` at line 477 and the elapsed-time assertion at lines 483–485.
- **Trigger sequence:** A future regression causes one or more of the 64 concurrent `SendCommandAsync` calls (or another awaited operation inside a scenario) never to complete despite the product-level deadline. `Task.WhenAll` never returns, so the outer elapsed-time assertion is never reached and the harness process can hang.
- **Impact:** A hung scenario can hold a CI runner rather than producing a bounded, diagnostic failure.
- **Distinction:** This is a genuine low-severity harness-supervision risk, not evidence of a current product defect. Product methods already carry their own deadlines; the identified gap is the test runner's outer supervision layer.
- **Minimal recommendation (no implementation):** Add bounded per-scenario supervision with a clear timeout failure and best-effort child-process cleanup. The implementation must not abandon a live fake helper when the supervising timeout fires.

### QA-05 — Scenario count is hard-coded in the summary

**Classification: VERIFIED (LOW)**

- **Exact location:** `Program.cs:43`.
- **Trigger:** A developer adds or removes a `Run(...)` registration and forgets to update the hard-coded denominator.
- **Impact:** The printed total can become misleading. The process exit code remains correct because it is based on `failures.Count`.
- **Minimal recommendation (no implementation):** Derive the denominator from one collection of scenario delegates/names or a shared constant used for both registration and summary.

## 5. Positive controls observed

- The harness registers and awaits scenarios sequentially.
- The wrapper records exceptions and continues to the final summary.
- The process exit code reflects whether failures were recorded.
- The PowerShell gate checks native command exit codes and restores its working directories in `finally` blocks.
- The project file models the harness as an executable host rather than relying on the conventional unit-test SDK.

## 6. Commands / tests actually run

| Command / check | Result |
|---|---|
| Static inspection of `Program.cs`, the test project, `verify.ps1` and the reference WN-006 report via GitHub API | PASS |
| Coordinator comparison of the three scoped file blobs between `4ba57757bfb8e8d0a378be29f9ce7c64875027a9` and current main `45d4769ed130a232add34e8f068d5b5a96a953f1` | PASS — all three identical |
| Local compilation, `dotnet run`, execution of any of the 23 scenarios, or `verify.ps1` | NOT RUN |

## 7. Residual risk and scope boundary

- QA-04 and QA-05 are the only findings in this addendum.
- IPC framing/parser cases and request-correlation/late-response coverage (QA-01, QA-02, QA-03 and QA-06) are outside this report.
- No source, test, project, script or CI change was performed.
- **W0 remains NOT VERIFIED overall.** Static review does not replace the Windows x64 verification gate; the previously recorded Clippy blocker remains unresolved.

## 8. Conclusion

The test runner and verification script form a coherent fail-fast W0 gate. Two low-severity harness improvements—outer per-scenario supervision and a dynamic scenario count—would further strengthen reliability and reporting. Neither finding establishes a current product defect, and neither authorizes implementation under this review-only task.

- **Git status from Grok:** NOT COMMITTED / NOT PUSHED / NO PR.
- **Coordinator integration:** report and documentation updates are proposed on a separate documentation-only branch and PR; no merge is performed here.
- **Android/Coconut:** FROZEN and untouched.
