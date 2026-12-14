> HISTORICAL / NOT AN ACTIVE ASSIGNMENT (2026-12-15): Grok did not complete this task before its quota ended. This scope is now assigned to ChatGPT. See AI_TEAM_HUB.md and docs/AI_PROMPTS/README.md. Do not start this historical prompt.

# Grok Task Prompt — WN-006B2 Late-Response and Process-Lifecycle Test Review

Task: WN-006B2. Report: agent-reviews/grok/WN-006B2-late-response-lifecycle-review.md. Delivery: CHAT_HANDOFF.

The original WN-006 base QA report is complete in PR #60. Claude's combined WN-006B task is superseded because its quota ended before Phase 1/2 delivery. Gemini owns WN-006B1 (QA-01/QA-03, scenarios 7/8). You own QA-02 and lifecycle test assertions only. Your WN-006C Phase 1 review from chat is preserved separately; do not repeat QA-04/QA-05 here.

Read only:
- windows/tests/Mark33.Windows.Tests/Program.cs — scenarios 9, 12, 13 and 21, and related fake-core modes.
- windows/src/Mark33.Windows.App/Services/CoreEngineClient.cs — only pending-request, timeout/cancellation, process-exit and cleanup methods needed.
- windows/src/Mark33.Windows.App/Services/CoreProtocolModels.cs — relevant request/response models.
- References: agent-reviews/chatgpt/WN-006-w0-test-coverage-review.md (QA-02) and agent-reviews/chatgpt/WN-005-wpf-lifecycle-review.md (context only; do not redo WN-005).

Answer:
1. QA-02/scenario 21: does fake core drop the timed-out request or emit a delayed response? Could a stale response be mistaken for a later request?
2. Scenario 9: with pre-cancelled StopAsync, is process termination verified or only IsRunning?
3. Scenario 12: are pending request failure, exit data and one notification verified?
4. Scenario 13: does a throwing event subscriber block later subscribers; what cleanup is asserted?
5. Separate test gap from product defect. Classify findings VERIFIED / POSSIBLE RISK / DISPROVEN / NOT VERIFIED; only mark a product defect VERIFIED when source proves it.

Required: executive summary; scenario matrix; QA-02 classification with exact lines/methods; deterministic test recommendations; exact files/source SHA; commands/tests PASS/FAIL/NOT RUN; complete proposed append-only changelog. State NOT COMMITTED / NOT PUSHED / NO PR unless GitHub verifies.

Do not review scenarios 7/8 (Gemini WN-006B1), runner/watchdog/denominator/verify.ps1 (your WN-006C), or redo WN-005/WN-007. No source/test/project/script/CI/Android/Firebase/Auth/login/signing/permissions/deployment/release changes. Android/Coconut remains FROZEN.
