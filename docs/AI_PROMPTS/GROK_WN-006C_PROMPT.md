# Grok Task Prompt — WN-006C Test-Runner and Verification Reliability Addendum

**Use after the Universal Agent Prompt.** This is a supplemental assignment for Grok in addition to its existing WN-007 role. It does not replace WN-007's IPC security review.

## Assignment

- Task ID: `WN-006C`
- Role: test-runner reliability, project configuration and verification-script reviewer.
- Branch in GIT_PR mode only: `agent/grok/wn-006c-test-runner-reliability`
- Only report file: `agent-reviews/grok/WN-006C-test-runner-reliability-review.md`
- Read-only source paths:
  - `windows/tests/Mark33.Windows.Tests/Program.cs` (runner wrapper and the blocked-write scenario only)
  - `windows/tests/Mark33.Windows.Tests/Mark33.Windows.Tests.csproj`
  - `windows/scripts/verify.ps1`
- Read-only reference report: `agent-reviews/chatgpt/WN-006-w0-test-coverage-review.md`
- Do not edit the reference report or any source/test/project/script/CI file.

## Why this task exists

The original WN-006 QA audit was completed by the coordinator and merged as PR [#60](https://github.com/thevloger2024/mark33/pull/60). Do not repeat the whole audit. This addendum validates only harness supervision, test-count reporting and the real verification path.

## Exact review scope

- Inspect the custom runner's registration, per-scenario execution wrapper, failure collection and final exit-code behavior in `Program.cs`.
- Inspect scenario 23 only for whether its `Task.WhenAll`/timeout arrangement can leave the overall harness unbounded.
- Inspect the project file to confirm the executable/test-runner model and the settings that influence the actual `dotnet run` invocation.
- Inspect `verify.ps1` for preflight, pinned toolchain checks, formatting, unit tests, Clippy, Release build, .NET restore/build, scenario execution, exit-code propagation and cleanup.
- Validate WN-006 findings **QA-04 and QA-05**: absence of an outer per-scenario watchdog/guaranteed cleanup and hard-coded scenario denominator. Classify each VERIFIED / POSSIBLE RISK / DISPROVEN / NOT VERIFIED.
- Do not review IPC framing, parser cases or WPF request-correlation recommendations (WN-006A/B). Do not inspect workflow YAML or change CI.

## Required report

1. Executive summary and confidence.
2. Runner/project/verification execution map.
3. QA-04 and QA-05 classifications with exact source lines and triggering sequences.
4. Distinguish a real hang risk from a merely missing test/reporting convenience.
5. Minimal safe test-runner or reporting recommendations; no implementation.
6. Exact files read, base SHA, commands/tests actually run, and PASS/FAIL/NOT RUN evidence.



## Phase controls and delivery — mandatory

Follow `docs/AI_PROMPTS/PHASED_AGENT_WORKFLOW.md` and `docs/AI_PROMPTS/CHAT_HANDOFF_TEMPLATE.md`.

Owner commands for this supplemental task:
- `START PHASE 0 — WN-006C`
- `START NEXT PHASE — WN-006C`
- `START PHASE 2 — WN-006C — CHAT HANDOFF`
- `REVISE PHASE 2 — WN-006C`

Replace WN-006C with this prompt's exact task ID. Each command advances exactly one phase. Do not auto-advance.

- Phase 0: readiness and exact read-only source access only. No branch creation, push test, edits or report creation.
- Phase 1: complete the narrowly bounded review. Do not implement or change tests.
- Phase 2: return the complete report and complete proposed append-only changelog entry. CHAT_HANDOFF is valid when Git access is unavailable.
- Phase 3: revise only your own report/changelog based on coordinator feedback.
- Phase 4 is coordinator-led consolidation and requires an explicit owner command.
- Phase 5 implementation is NOT AUTHORIZED. It needs a separate task, exact path allowlist, updated plan and direct owner approval.

In CHAT_HANDOFF, include the complete report and complete changelog text, exact paths, actual source/base SHA or UNKNOWN, evidence, tests as PASS/FAIL/NOT RUN, and label GIT STATUS as NOT COMMITTED / NOT PUSHED / NO PR. Never ask the owner to run Git commands. Do not claim a commit, push or PR unless GitHub verifies it.

**Android/Coconut remains FROZEN.** Do not inspect or touch Android files, APKs, Gradle, signing, Firebase/Auth/OAuth, permissions, CI/distribution or device-pairing behavior. Preserve the Windows Rust + WPF architecture, security boundaries and existing workflows.

