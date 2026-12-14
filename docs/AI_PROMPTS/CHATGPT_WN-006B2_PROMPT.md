# ChatGPT Coordinator Task — WN-006B2 Late-Response and Process-Lifecycle QA Review

- Task: WN-006B2
- Owner/reviewer: ChatGPT (GPT-6), coordinator takeover after Grok quota exhaustion
- Base main SHA: f43b5a422a69d740ab6060fcca7050bd56907cd9
- Report: `agent-reviews/chatgpt/WN-006B2-late-response-lifecycle-review.md`
- Read-only scope:
  - `windows/tests/Mark33.Windows.Tests/Program.cs` scenarios 9, 12, 13 and 21 plus only their directly related fake-core modes.
  - `windows/src/Mark33.Windows.App/Services/CoreEngineClient.cs` only pending-request, timeout/cancellation, process-exit and cleanup methods needed.
  - `windows/src/Mark33.Windows.App/Services/CoreProtocolModels.cs` only relevant request/response models.
  - References: WN-006 report QA-02 and WN-005 report for context only.

## Questions
1. Scenario 21: does the fake core drop the timed-out request or emit a delayed response? Could a stale response be mistaken for a later request? Cross-check timeout/pending-request behavior in assigned CoreEngineClient methods.
2. Scenario 9: with a pre-cancelled StopAsync token, is process termination verified or only IsRunning?
3. Scenario 12: are pending request failure, exit data and exactly-one notification checked?
4. Scenario 13: can a throwing event subscriber block later subscribers, and what cleanup is asserted?
5. Separate test gap from product defect. A product defect is VERIFIED only when the assigned implementation source proves it.

Deliver a complete report with exact lines/methods, classification, deterministic test recommendations, source SHAs and honest tests/commands. Static inspection is not runtime verification.

Boundaries: do not inspect scenarios 7/8 (WN-006B1); do not redo WN-005/WN-006; do not review runner/watchdog/denominator/verify.ps1 (WN-006C is complete in PR #68). No source/test/project/script/CI/Android/Auth/login/signing/permission/deployment/release changes. Review-only; implementation requires a new owner-approved task.
