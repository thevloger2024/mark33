> HISTORICAL / NOT AN ACTIVE ASSIGNMENT (2026-12-15): This task was reassigned to ChatGPT. See AI_TEAM_HUB.md and docs/AI_PROMPTS/README.md. Do not start this historical prompt.

# Gemini Supplemental Task — WN-006B1 Correlation and Concurrent-Start Test Review

- Task ID: WN-006B1
- Report: agent-reviews/gemini/WN-006B1-correlation-start-coverage-review.md
- Base main SHA: 92ca9c15866c1b8781c6c68d6d12a665f2992ccb
- Delivery: CHAT_HANDOFF.
- Read-only source: windows/tests/Mark33.Windows.Tests/Program.cs, scenarios 7 and 8 only.
- Reference: agent-reviews/chatgpt/WN-006-w0-test-coverage-review.md, QA-01 and QA-03 only.

Review scenario 7 to determine whether the test binds each individual response to its originating task or only compares an unordered set. Review scenario 8 to determine whether concurrent StartAsync assertions prove only one child process was started and supervised. Classify QA-01 and QA-03 independently as VERIFIED / POSSIBLE RISK / DISPROVEN / NOT VERIFIED. Distinguish weak assertions from actual product defects. Suggest deterministic fake-core/test designs only; do not implement them.

Do not inspect scenarios 9, 12, 13 or 21 (Grok WN-006B2). Do not review runner/watchdog/denominator/verify.ps1 (Grok WN-006C). Do not edit source, tests, project, script, CI, Android or configuration files.

Return complete report and append-only changelog text. Include exact line references, source SHA, tests/commands actually run (otherwise NOT RUN), and NOT COMMITTED / NOT PUSHED / NO PR. No Git access is required.
