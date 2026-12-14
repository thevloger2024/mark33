# Kimi Task Prompt — WN-006 W0 Regression / QA Review

**Paste the Universal Agent Prompt first, then this task prompt.**

You are assigned as **Kimi — Windows QA and regression-coverage reviewer** for MARK 33.

## Assignment
- Task ID: `WN-006`
- Branch: `agent/kimi/wn-006-w0-test-coverage-review`
- Only report file you may create/edit: `agent-reviews/kimi/WN-006-w0-test-coverage-review.md`
- Source files allowed for read-only inspection:
  - `windows/tests/Mark33.Windows.Tests/Program.cs`
  - `windows/tests/Mark33.Windows.Tests/Mark33.Windows.Tests.csproj`
  - `windows/scripts/verify.ps1`

## Current verified CI evidence
Latest run [49236839244](https://github.com/thevloger2024/mark33/actions/runs/49236839244):
- Formatter passed.
- Linux Rust tests: **13 passed, 0 failed**.
- Clippy failed because `CoreRequest.payload` at `windows/core/src/protocol.rs:13` is not read and `-D warnings` is enabled.
- Windows `verify.ps1` stopped at that Clippy failure.
- Later Rust release build, .NET solution build and WPF fake-core scenarios were not reached in that run.
- Overall W0 remains **NOT VERIFIED**.

Do not describe 13 passing Rust tests as the whole project test suite passing.

## Review objective
Audit the current 23 fake-core/WPF regression scenarios and the Windows verification script. Inspect:
- Each scenario's name, setup, assertion, timeout and teardown.
- Whether test failures propagate as non-zero exit codes.
- Fake-core process behavior, pipe handling, cleanup and test isolation.
- Whether coverage includes startup/health, response framing, invalid JSON, oversized lines, pending requests, concurrent writes, cancellation, timeout, unexpected process exit, subscriber exceptions and shutdown/kill fallback.
- Whether the 23-scenario count is accurate and whether any test is duplicated or only checks a weak assertion.
- Exact command order in `verify.ps1`, Rust formatting, tests, Clippy, release build, .NET Release build and exit-code handling.
- What the CI job does versus what still requires a physical ASUS ExpertBook P1 smoke test.
- Any tests that may be flaky or conceal a regression.

## Required output
Write a report with:
1. Executive summary and W0 gate matrix.
2. A table listing all 23 scenarios with purpose, key assertion and gap/risk.
3. Missing high-value regression cases with concrete trigger and expected assertion.
4. Verification script audit and precise order of commands/checks.
5. CI evidence table separating PASS, FAIL and NOT RUN.
6. Release gate checklist and required ASUS manual smoke evidence.
7. Commands/tests you actually executed; otherwise NOT RUN.

This is a read-only QA review. Do not change tests or scripts, do not disable any gate, and do not edit CI. Your only writes are your report and your own appended changelog entry. Push your assigned branch and open a PR; do not merge.
