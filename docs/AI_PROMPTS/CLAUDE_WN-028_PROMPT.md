# WN-028 — Independent read-only review of WN-027 storage preflight

**Agent:** Claude (reviewer only)  
**Coordinator / Windows owner:** ChatGPT (GPT-6)  
**Repository:** thevloger2024/mark33  
**Task type:** Read-only review; CHAT_HANDOFF  
**Owner approval:** Explicitly approved on 2026-12-16.  
**Current main at assignment:** 44b05b6563fcd8aa5dd5c96868dd5c5002d01c51  
**WN-027 PR:** #100, merged into WN-026 stack; PR #101 promoted the stack to main.  
**WN-027 base:** 74abc28a135718e3ce083ea935c3342de4f315e4  
**WN-027 exact implementation head:** ecafcb0771deaea5a651ba14be42f9285c483153  
**WN-027 merge commit into WN-026:** a7147c413679834d6eff3a18585ed378906eb543  
**CI evidence:** PR #100 run #221 (ID 49588706104) SUCCESS; Windows x64 tests 103/103, Rust and .NET gates plus portable candidate completed. Owner physical ASUS/POCO smoke remains NOT RUN.

## 1. Mission

Independently review the WN-027 delta only. Determine whether the phone/PC available-space preflight is correct, fail-closed, correctly ordered relative to existing transfer stages, compatible with WN-026 cancellation and earlier integrity/no-overwrite protections, and adequately tested.

This is a review, not an implementation task. WN-027 remains owned by ChatGPT. Do not fix findings.

## 2. Mandatory use order

Read:
1. AI_TEAM_HUB.md
2. AGENTS.md
3. PROJECT_SAFETY_RULES.md
4. docs/AI_OWNERSHIP.md
5. docs/QUALITY_GATES.md
6. docs/WINDOWS_IMPLEMENTATION_PLAN.md
7. docs/AI_PROMPTS/PHASED_AGENT_WORKFLOW.md
8. docs/AI_PROMPTS/UNIVERSAL_AGENT_PROMPT.md
9. docs/AI_PROMPTS/CHAT_HANDOFF_TEMPLATE.md
10. This task prompt.

Then complete only the explicitly started phase.

## 3. Phase 0 — readiness first

On the current sparse checkout:
- Confirm repo root, current branch, local HEAD, fetched origin/main and git status.
- Fetch only the read-only PR ref if needed: git fetch origin refs/pull/100/head:refs/remotes/origin/pr-100. Fetching a ref may update Git objects/remote-tracking refs but must not change the working tree or checked-out branch.
- Verify that the WN-027 base and head commits above are available.
- Confirm exact diff boundary: git diff --no-ext-diff --no-renames 74abc28a135718e3ce083ea935c3342de4f315e4...ecafcb0771deaea5a651ba14be42f9285c483153 restricted to the four changed source/test paths below.
- Report whether all requested source files can be read. If not, use SOURCE_REQUEST and name only missing paths.
- Confirm CHAT_HANDOFF. Do not create a task branch or test Git write access.
- Report Phase 0 readiness and wait. Do not start Phase 1 until owner sends START NEXT PHASE — WN-028.

## 4. Exact changed-source paths to review

Read WN-027 versions at head ecafcb0771deaea5a651ba14be42f9285c483153 and compare against base 74abc28a135718e3ce083ea935c3342de4f315e4:

1. windows/src/Mark33.Windows.App/Services/PhoneFileTransferSpacePolicy.cs (new)
2. windows/src/Mark33.Windows.App/Services/PhoneToolService.cs (WN-027 delta only)
3. windows/tests/Mark33.Windows.Tests/PhoneFileTransferSpacePolicyTests.cs (new)
4. windows/tests/Mark33.Windows.Tests/Program.cs (six new registrations / count)

Read-only supporting context only:
- windows/src/Mark33.Windows.App/Services/PhoneFileTransferPolicy.cs
- windows/src/Mark33.Windows.App/Services/PhoneDeviceStatusParser.cs
- windows/src/Mark33.Windows.App/Services/PhoneDeviceStatusParsePolicy.cs
- windows/src/Mark33.Windows.App/Services/PhoneAdbCommandPolicy.cs
- windows/src/Mark33.Windows.App/Services/PhoneFileTransferIntegrityPolicy.cs
- windows/tests/Mark33.Windows.Tests/PhoneDeviceStatusParserTests.cs
- windows/tests/Mark33.Windows.Tests/PhoneFileTransferIntegrityPolicyTests.cs
- windows/tests/Mark33.Windows.Tests/PhoneFileTransferCancellationTests.cs

Do not inspect Android source. Do not broaden the source allowlist.

## 5. Review questions

Independently check with exact file/line/function references:

### Upload: PC → phone
- Does the code check phone shared-storage free bytes using only the existing approved fixed read-only df -k /sdcard command and existing hardened parser?
- Are parser/query failures, ambiguous or unknown storage results, negative/overflow values and insufficient capacity rejected before file hashing, staging, or adb push?
- Is the selected shared-storage mount chosen safely, with no false capacity from another mount?
- Are units and byte conversions correct at exact-fit and one-byte-short boundaries?

### Download: phone → PC
- Is the remote file validated as a regular file and bounded by the existing 512 MiB limit before querying/allocating?
- Is the actual destination volume determined correctly for ordinary drive paths, subfolders, removable volumes, UNC paths, unavailable drives and invalid paths?
- Does an unknown/unreadable destination fail before creating a staging file or running adb pull?
- Are capacity-query exceptions contained and reported without leaking sensitive paths/data?

### Cross-cutting / regression
- Is the check correctly described as point-in-time, not a reservation, with races/temporary-file overhead considered?
- Does the new code preserve WN-026 cancellation, cleanup, existing SHA-256 checks, no-overwrite promotion, fixed ADB command allowlist and file/path safety?
- Does it avoid new ADB commands, permissions, background polling, cloud dependencies or workflow changes?
- Are six unit tests meaningful and sufficient? Identify missing tests separately from confirmed defects, particularly service-ordering/fail-before-push/pull behavior, parser failures and platform path cases.
- Is runner count increment accurate, with all prior 97 scenarios preserved and six new tests registered exactly once?

Do not assume a risk is a defect. Distinguish confirmed defects, plausible risks, test gaps and non-issues. Do not force a finding if source inspection supports implementation.

## 6. Required Phase 1 report

For every finding:
- Severity: CRITICAL / HIGH / MEDIUM / LOW / INFO.
- Exact path and line/function.
- Trigger/precondition.
- Actual behavior and impact.
- Minimal recommendation, without implementing it.
- Evidence that makes finding reproducible.

Also provide:
- Files and exact diff reviewed.
- Positive invariants confirmed.
- Test coverage gaps (separate from defects).
- WN-026 regression assessment.
- Confidence level and remaining unknowns.
- Tests: NOT RUN (review-only task; do not run builds/tests).

## 7. Phase 2 delivery (only after separate owner command)

Use CHAT_HANDOFF. Return:
1. Complete report contents for agent-reviews/claude/WN-028-wn027-storage-preflight-review.md.
2. Complete proposed append-only entry for docs/AI_CHANGELOG.md.
3. Exact base/head SHAs and files reviewed.
4. Tests PASS/FAIL/NOT RUN truthfully.
5. Git status: NOT COMMITTED / NOT PUSHED / NO PR.

Do not modify or create either file locally. Return their complete contents in chat or attachments for ChatGPT to verify and integrate.

## 8. Absolute restrictions

- No source, test, prompt, plan, Hub, changelog or report edits by Claude.
- No build, unit tests, lint, packaging, device access or hardware testing.
- No PR review submission/comment, branch creation, commit, push, merge, reset, clean or checkout.
- No changes to GitHub Actions, billing, runners, dependencies, Firebase/Auth/OAuth, signing, permissions or deployment.
- No Android/Coconut, Gradle, APK, shared protocol or Google AI Studio workspace access.
- No implementation fixes. Findings are suggestions only.
- Never claim CI or device tests were executed by Claude. Cite owner-provided CI evidence as external evidence and keep owner hardware smoke as NOT RUN.

**Phase controller:** Start with START PHASE 0 — WN-028. After a complete Phase 0 report, wait for owner command before Phase 1.
