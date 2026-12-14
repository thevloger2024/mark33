# ChatGPT Coordinator Task — WN-006B1 Correlation and Concurrent-Start QA Review

- Task: WN-006B1
- Owner/reviewer: ChatGPT (GPT-6), coordinator takeover
- Base main SHA: f43b5a422a69d740ab6060fcca7050bd56907cd9
- Report: `agent-reviews/chatgpt/WN-006B1-correlation-start-coverage-review.md`
- Read-only scope: `windows/tests/Mark33.Windows.Tests/Program.cs` scenario 7 (`NormalProcessAsync`) and scenario 8 (`ConcurrentStartAsync`) plus only their directly related fake-core code; reference `agent-reviews/chatgpt/WN-006-w0-test-coverage-review.md` QA-01/QA-03 only.

## Questions
1. Does scenario 7 prove each task receives its own response, or only that the unordered set contains alpha/beta? Could an out-of-order fake response expose a swapped-response bug?
2. Does scenario 8 prove exactly one child process was created and supervised, or only that both callers received Started?
3. Separate test gaps from product defects. Classify VERIFIED / POSSIBLE RISK / DISPROVEN / NOT VERIFIED. Do not label a product defect VERIFIED without source proof.

Deliver a complete report with exact lines, test assertions, classification, severity and deterministic test recommendations. Commands/tests not actually run must be NOT RUN.

Boundaries: do not inspect WN-006B2 scenarios 9/12/13/21; do not review WN-006C (complete in PR #68), WN-005 or the base WN-006 audit. No source/test/project/script/CI/Android/Auth/signing/permissions/deployment/release changes. Review-only; implementation requires a separate owner-approved WN task.
