# Claude Task Prompt — WN-006B Request-Correlation and Lifecycle Test-Coverage Addendum

**Use after the Universal Agent Prompt.** This is a supplemental assignment for Claude in addition to its existing WN-005 role. It does not reopen or replace the completed WN-005 report.

## Assignment

- Task ID: `WN-006B`
- Role: concurrency, request-correlation, timeout and process-lifecycle test reviewer.
- Branch in GIT_PR mode only: `agent/claude/wn-006b-lifecycle-test-coverage`
- Only report file: `agent-reviews/claude/WN-006B-lifecycle-test-coverage-review.md`
- Read-only source paths:
  - `windows/tests/Mark33.Windows.Tests/Program.cs`
  - `windows/src/Mark33.Windows.App/Services/CoreEngineClient.cs`
  - `windows/src/Mark33.Windows.App/Services/CoreProtocolModels.cs`
- Read-only reference reports:
  - `agent-reviews/chatgpt/WN-006-w0-test-coverage-review.md`
  - `agent-reviews/chatgpt/WN-005-wpf-lifecycle-review.md`
- Do not edit either reference report or any source/test/project/script file.

## Why this task exists

The original WN-006 QA audit was completed by the coordinator and merged as PR [#60](https://github.com/thevloger2024/mark33/pull/60). Do not redo its full 23-scenario inventory or treat it as pending. This addendum independently validates the request/lifecycle test recommendations against the current test assertions and the existing WPF supervisor behavior.

## Exact review scope

Review only these scenario groups and related fake-core behavior:

- Scenario 7: concurrent request correlation and whether each task is checked against its own expected response.
- Scenario 8: concurrent StartAsync calls and whether the test proves one child process is reused.
- Scenarios 9, 12 and 13: cancelled stop cleanup, unexpected child exit with a pending request, and subscriber-exception isolation.
- Scenario 21: timeout recovery and whether a late response from request A could be confused with request B.
- Relevant request tracking, cancellation and process lifecycle methods in the two listed WPF source files, solely to establish the behavior the tests should prove.

Validate WN-006 findings **QA-01, QA-02 and QA-03**. For each one classify VERIFIED / POSSIBLE RISK / DISPROVEN / NOT VERIFIED. Distinguish a weak test assertion from a verified product defect. In particular, state whether the current fake core can emit a delayed stale response and whether the test would detect a swapped response.

Do not review Program.cs runner watchdogs, scenario-count output, project configuration, or verify.ps1 (WN-006C). Do not re-audit the entire WN-005 lifecycle report.

## Required report

1. Executive summary and confidence.
2. Exact expected-vs-actual assertion matrix for scenarios 7, 8, 9, 12, 13 and 21.
3. QA-01/02/03 evidence-based classification and line/method references.
4. Minimal deterministic fake-core/test designs for any confirmed coverage gaps; no implementation.
5. Any test findings that materially contradict the WN-006 base report.
6. Exact files read, base SHA, commands/tests actually run, and PASS/FAIL/NOT RUN evidence.



## Phase controls and delivery — mandatory

Follow `docs/AI_PROMPTS/PHASED_AGENT_WORKFLOW.md` and `docs/AI_PROMPTS/CHAT_HANDOFF_TEMPLATE.md`.

Owner commands for this supplemental task:
- `START PHASE 0 — WN-006B`
- `START NEXT PHASE — WN-006B`
- `START PHASE 2 — WN-006B — CHAT HANDOFF`
- `REVISE PHASE 2 — WN-006B`

Replace WN-006B with this prompt's exact task ID. Each command advances exactly one phase. Do not auto-advance.

- Phase 0: readiness and exact read-only source access only. No branch creation, push test, edits or report creation.
- Phase 1: complete the narrowly bounded review. Do not implement or change tests.
- Phase 2: return the complete report and complete proposed append-only changelog entry. CHAT_HANDOFF is valid when Git access is unavailable.
- Phase 3: revise only your own report/changelog based on coordinator feedback.
- Phase 4 is coordinator-led consolidation and requires an explicit owner command.
- Phase 5 implementation is NOT AUTHORIZED. It needs a separate task, exact path allowlist, updated plan and direct owner approval.

In CHAT_HANDOFF, include the complete report and complete changelog text, exact paths, actual source/base SHA or UNKNOWN, evidence, tests as PASS/FAIL/NOT RUN, and label GIT STATUS as NOT COMMITTED / NOT PUSHED / NO PR. Never ask the owner to run Git commands. Do not claim a commit, push or PR unless GitHub verifies it.

**Android/Coconut remains FROZEN.** Do not inspect or touch Android files, APKs, Gradle, signing, Firebase/Auth/OAuth, permissions, CI/distribution or device-pairing behavior. Preserve the Windows Rust + WPF architecture, security boundaries and existing workflows.

