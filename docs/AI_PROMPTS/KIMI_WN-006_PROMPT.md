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
Read the latest results from AI_TEAM_HUB.md and docs/WINDOWS_IMPLEMENTATION_PLAN.md at the start of Phase 1. Old Actions run numbers in earlier chat messages or this prompt are historical only. Separate each result into PASS / FAIL / NOT RUN, and never describe 13 Rust unit tests as the complete W0 suite.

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

This is a read-only QA review. Do not change tests or scripts, do not disable any gate, and do not edit CI. Your only writes are your report and your own appended changelog entry. Use GIT_PR only when genuine write access exists; otherwise deliver the complete report and changelog in CHAT_HANDOFF. The coordinator handles GitHub integration.


## Phase controls and delivery — mandatory

Follow docs/AI_PROMPTS/PHASED_AGENT_WORKFLOW.md and docs/AI_PROMPTS/CHAT_HANDOFF_TEMPLATE.md.

The owner controls phases with these exact commands:
- START PHASE 0 — WN-006
- START PHASE 1 — WN-006
- START PHASE 2 — WN-006 — CHAT HANDOFF
- START NEXT PHASE — WN-006
- REVISE PHASE 2 — WN-006

Use your own task ID in place of WN-006. START NEXT PHASE advances only one phase and only after the previous phase has a complete deliverable. Never auto-advance.

### Phase 0 — readiness/source access only
- Read the mandatory repository rules and identify your workspace type.
- Verify current main SHA and assigned files if accessible. If not, mark SHA UNKNOWN and explain why.
- Choose GIT_PR, CHAT_HANDOFF or SOURCE_REQUEST.
- No branch creation, no push test, no report/source edits, and no repeated git pull/push attempts.
- Push permission is not a condition for starting the review.

### Phase 1 — your assigned review only
- Inspect only the exact source paths named in this task.
- Produce the complete finding matrix/report content as private analysis.
- Do not edit source/tests or start implementation.
- Mark every unrun command/test NOT RUN.

### Phase 2 — complete report delivery
- Deliver the full report at the exact assigned report path and a complete proposed append-only docs/AI_CHANGELOG.md section.
- Use GIT_PR only if you genuinely have a working MARK 33 checkout and your own authorized push access.
- Otherwise use CHAT_HANDOFF: include the complete report and changelog contents in chat or attach the actual files. Label NOT COMMITTED / NOT PUSHED / NO PR.
- Do not ask the owner to run git pull, git push, create a branch, stage files or create a PR. The owner forwards your full output to ChatGPT; the coordinator handles repository integration.

### Phase 3 — report corrections only
- Map every coordinator/owner comment to VERIFIED / POSSIBLE RISK / DISPROVEN / NOT VERIFIED and state what changed.
- Revise only your own report and your own proposed changelog entry.
- Use the same GIT_PR or CHAT_HANDOFF delivery rule. No source implementation.

### Phase 4 and Phase 5
- Phase 4 consolidation is coordinated by ChatGPT and starts only when requested.
- Phase 5 implementation is NOT AUTHORIZED by this review prompt. It needs a new task ID, exact source allowlist, written plan and direct owner approval.

### Hard delivery rule
A push failure must not erase completed work. Switch to CHAT_HANDOFF and return both complete files. Do not give a summary instead of the actual report, do not use ellipses, and do not make the owner solve Git setup. If the source itself is inaccessible, list only the exact missing paths and use SOURCE_REQUEST.

After this phase, stop and wait for the owner's next command.