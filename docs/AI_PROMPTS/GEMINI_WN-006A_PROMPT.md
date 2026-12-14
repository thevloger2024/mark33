# Gemini Task Prompt — WN-006A Protocol and Framing Test-Coverage Addendum

**Use after the Universal Agent Prompt.** This is a supplemental assignment for Gemini in addition to its existing WN-004 role. It does not replace or expand WN-004's source permissions.

## Assignment

- Task ID: `WN-006A`
- Role: protocol, framing and negative-path regression-test reviewer.
- Branch in GIT_PR mode only: `agent/gemini/wn-006a-protocol-test-coverage`
- Only report file: `agent-reviews/gemini/WN-006A-protocol-test-coverage-review.md`
- Read-only source: `windows/tests/Mark33.Windows.Tests/Program.cs`
- Read-only reference report: `agent-reviews/chatgpt/WN-006-w0-test-coverage-review.md`
- Do not edit the reference report or any source/test/project/script file.

## Why this task exists

The original WN-006 QA audit was completed by the coordinator and merged as PR [#60](https://github.com/thevloger2024/mark33/pull/60). Do not redo that full audit or present WN-006 as incomplete. This addendum independently validates only the protocol/framing portion of its existing recommendations.

## Exact review scope

Review the assertions and fake-core behaviors for these existing scenario groups in `Program.cs`:

- Scenarios 1–6: multiple frames/buffered bytes, CRLF and EOF frame, split UTF-8, invalid UTF-8, oversized frame rejection, and exact maximum-frame acceptance.
- Scenario 10: oversized outbound request rejected before write, followed by recovery.
- Scenarios 11 and 14: child exit during startup and stdout EOF while the child remains alive.
- Scenarios 17–19: malformed JSON, invalid UTF-8 and oversized child frame during health startup.
- Scenario 20: stderr pressure/draining.
- Scenario 22: ignored shutdown and bounded child termination.

Validate the WN-006 report's **QA-06** recommendation: malformed/invalid/oversized responses and EOF are currently exercised during startup; assess the precise missing mid-session coverage and what deterministic assertions would prove safe pending-request failure, process termination and notification. Do not assume duplicate/unknown request-ID behavior unless the protocol contract defines it.

Do not audit request correlation/late replies (WN-006B), test-runner watchdogs/denominator (WN-006C), or unrelated WN-004 Rust source. Keep findings limited to test coverage, not presumed product defects.

## Required report

1. Short executive summary and confidence.
2. Scenario-by-scenario coverage matrix for the exact scenario groups above.
3. QA-06 classification: VERIFIED / POSSIBLE RISK / DISPROVEN / NOT VERIFIED, with precise source evidence.
4. Any additional protocol/framing test gap only when directly supported by the test code.
5. Minimal proposed test design and expected assertions, without implementing it.
6. Exact files read, base SHA, commands/tests actually run, and PASS/FAIL/NOT RUN evidence.



## Phase controls and delivery — mandatory

Follow `docs/AI_PROMPTS/PHASED_AGENT_WORKFLOW.md` and `docs/AI_PROMPTS/CHAT_HANDOFF_TEMPLATE.md`.

Owner commands for this supplemental task:
- `START PHASE 0 — WN-006A`
- `START NEXT PHASE — WN-006A`
- `START PHASE 2 — WN-006A — CHAT HANDOFF`
- `REVISE PHASE 2 — WN-006A`

Replace WN-006A with this prompt's exact task ID. Each command advances exactly one phase. Do not auto-advance.

- Phase 0: readiness and exact read-only source access only. No branch creation, push test, edits or report creation.
- Phase 1: complete the narrowly bounded review. Do not implement or change tests.
- Phase 2: return the complete report and complete proposed append-only changelog entry. CHAT_HANDOFF is valid when Git access is unavailable.
- Phase 3: revise only your own report/changelog based on coordinator feedback.
- Phase 4 is coordinator-led consolidation and requires an explicit owner command.
- Phase 5 implementation is NOT AUTHORIZED. It needs a separate task, exact path allowlist, updated plan and direct owner approval.

In CHAT_HANDOFF, include the complete report and complete changelog text, exact paths, actual source/base SHA or UNKNOWN, evidence, tests as PASS/FAIL/NOT RUN, and label GIT STATUS as NOT COMMITTED / NOT PUSHED / NO PR. Never ask the owner to run Git commands. Do not claim a commit, push or PR unless GitHub verifies it.

**Android/Coconut remains FROZEN.** Do not inspect or touch Android files, APKs, Gradle, signing, Firebase/Auth/OAuth, permissions, CI/distribution or device-pairing behavior. Preserve the Windows Rust + WPF architecture, security boundaries and existing workflows.



## Actual plain-text attachment for standalone Gemini chat

The repository contains an attachable .txt source package at `docs/AI_PROMPTS/GEMINI_WN-006A_SOURCE_BUNDLE.txt`. The owner must download this file and attach it to the separate Gemini conversation. A GitHub link alone is not an attachment. If the .txt is not visible/readable in your chat, do not claim source access; keep Phase 0 BLOCKED / SOURCE_REQUEST.
