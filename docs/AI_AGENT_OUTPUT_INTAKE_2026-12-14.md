# MARK 33 — External AI Output Intake and Technical Triage

**Date:** 2026-12-14 (Asia/Kolkata)  
**Coordinator:** ChatGPT (GPT-6)  
**Latest main reviewed:** `0fe07f218acd3ea233d6d4f5dde7a95f044432b1`  
**Purpose:** Preserve and triage the first outputs supplied by Gemini, Claude, Kimi and Grok. This is an intake/audit record, not an assertion that any agent's report has been accepted, committed or merged.

## 1. Overall intake result

| Agent | Output received | Actual GitHub delivery verified | Intake status |
|---|---|---|---|
| Gemini / WN-004 | Blocker statement and proposed PowerShell export script | No assigned branch, commit, report or PR verified | BLOCKED — review not started |
| Claude / WN-005 | Narrative review summary; claimed local report, patch and local commit `3ed151e` | No remote branch/PR or actual report/patch attachment available in this intake | PARTIAL — technical claims require full artifact review |
| Kimi / WN-006 | Review summary and proposed changelog append | No report/patch attachment, remote branch or PR verified | PARTIAL — summary only |
| Grok / WN-007 | Full report draft embedded in the supplied text | No report file, changelog commit, remote branch or PR verified | DRAFT ONLY — correction required |

**Important:** “Output received” is not the same as “report committed”. No external-agent report is recorded as merged or complete by this intake. The only attached artifact was the Grok text draft. Claude's report/patch were mentioned as cards by the agent, but their file contents were not attached in this conversation. Kimi supplied a summary and a proposed changelog entry, not the complete report file.

## 2. Main/phase context

- The agent outputs generally refer to base `e1c70ccb0de052af01db07064b229ba53099c640`.
- PR #54 subsequently merged documentation-only phase/Git workflow updates to `main`, producing `0fe07f218acd3ea233d6d4f5dde7a95f044432b1`.
- PR #54 changed only governance/prompt documentation. The Windows source files reviewed below were not changed by PR #54; nevertheless every agent must revalidate Phase 0 against the latest main before submitting a report or PR.
- Current required workflow: Phase 0 Git/workspace readiness → Phase 1 bounded review → Phase 2 report/changelog/PR → Phase 3 review response → Phase 4 consolidated recommendations. Phase 5 implementation requires a new task and direct owner approval.
- Current WN-004…WN-007 tickets remain review-only. Android/Coconut remains frozen.

## 3. Gemini WN-004 — intake

### What Gemini reported
- It could see only a static archive listing, not file contents.
- Its archive snapshot was at `81000fd063bf49743a19ed8f7a484f54cb542e95`, which is stale relative to current main.
- It said it could not fetch current main, inspect PR/Actions or push in that chat environment.
- It proposed a PowerShell script that fetches `origin/main` and exports repository docs and Windows source into two text bundles under `%TEMP%\mark33-review`.

### Triage
- This is an access/workspace blocker, not a technical review. No WN-004 source finding has been produced.
- The proposed script is not a Git push solution and does not create a branch, commit, report or PR. It only fetches and exports files.
- The script does not check the exit code from `git fetch` or verify that `origin` is the canonical MARK 33 remote before reading `origin/main`. It should not be presented as a universal one-paste script without those checks.
- ChatGPT has independently read the current scoped source files through the connected GitHub repository, so asking the owner to generate and upload two large bundles is not currently necessary for coordinator-side source verification.
- If Gemini's environment cannot access GitHub at all, it must stop at Phase 0 and say so. It must not claim WN-004 review complete.

**Status:** BLOCKED — NOT STARTED.  
**Required next evidence:** phase-0 workspace/access result from a Git-connected session, or an explicit confirmation that the agent remains read-only/no-repo and cannot proceed.

## 4. Claude WN-005 — intake and claim triage

### What Claude reported
Claude claimed:
- Base main `e1c70cc`.
- Local branch `agent/claude/wn-005-wpf-lifecycle-review`.
- Local commit `3ed151e`.
- Push failed with `could not read Username for 'https://github.com'`.
- It claimed it created `agent-reviews/claude/WN-005-wpf-lifecycle-review.md` and a `WN-005-wpf-lifecycle-review.patch`, but those file bytes were not present in the current conversation attachment list.
- No source/tests were changed; static review only; tests NOT RUN.
- Summary: no CRITICAL/HIGH; four MEDIUM and eleven LOW points.

### Current-source cross-check
The relevant source was fetched from current main. The following initial classifications apply to the summary only; they do not replace a line-by-line review of the missing report.

1. **Oversized outbound request kills a healthy core — DISPROVEN by current source/test.**  
   `BoundedJsonBufferWriter.WrittenMemory` throws when the serialized request exceeds the configured wire limit. `SendCommandAsync` accesses `WrittenMemory` before writing to stdin. The existing `OversizedRequestAsync` scenario expects rejection and then sends a second valid request, asserting the core still responds. This is not a confirmed defect; remove or correct the claim unless a different reproducible scenario is supplied.

2. **Old-process cleanup can fail new-process requests — POSSIBLE, NOT CONFIRMED.**  
   `_pending` is instance-wide, and process-exit/pump completion paths call `FailPending`. Lifecycle operations are serialized and `StopCoreAsync` awaits the old stdout/stderr tasks before clearing the process reference, which reduces the obvious overlap. A remaining delayed old-process exit callback crossing a restart generation would need a concrete sequence/test before the claim is accepted. Recommend a generation-scoped regression test, not a source change under this review ticket.

3. **Synchronous process discovery/start can run on the WPF UI thread — CODE PATH CONFIRMED; USER IMPACT UNMEASURED.**  
   `MainWindow.OnLoaded` and the retry click handler call `StartCoreAsync` on the WPF dispatcher and await `CoreEngineClient.StartAsync`. The latter performs executable discovery/File.Exists and `Process.Start` synchronously before its first health-response await when the lifecycle lock is immediately available. This is a plausible UI-hitch risk; record timing evidence before calling it a user-visible freeze or assigning MEDIUM severity.

4. **StopCoreAsync cleanup may abort on termination/wait errors — FAILURE PATH EXISTS; IMPACT NEEDS PRECISE REPRO.**  
   If termination fails while the process is still alive, `StopCoreAsync` can throw before the final pump joins, pending cleanup, process dispose and field reset. A subsequent start can still observe a running process and return “already running”. The report must specify which operating-system failure triggers this path, expected state, observed state and recovery. Keep severity provisional until reproduced or otherwise proven.

- The reported eleven LOW findings were not individually supplied in the summary, so they cannot be assessed here.
- Claude also disclosed that `docs/AI_OWNERSHIP.md` and `docs/WINDOWS_IMPLEMENTATION_PLAN.md` were not fully read. This means the mandatory read-confirmation was incomplete at the time of that review.

**Status:** PARTIAL — summary received; report/patch bytes needed; no remote push/PR verified.  
**Required next evidence:** attach the exact Markdown report and patch, then revalidate its base against current main and audit every finding. Do not ask the owner to push an unchanged local folder.

## 5. Kimi WN-006 — intake and QA claim triage

### What Kimi reported
- Base main `e1c70ccb`.
- It said the 23-scenario count is accurate, failure exit codes propagate, and `verify.ps1` gate order/toolchain pins are correct.
- It supplied five named gaps (F-1…F-5), mentioned four further low-severity gaps (F-6…F-9) without details in the summary, and supplied a proposed changelog append.
- It reported no GitHub credentials and no push/PR. The complete QA report itself was not attached.

### Current-source cross-check
1. **23 scenarios — VERIFIED.**  
   Current `windows/tests/Mark33.Windows.Tests/Program.cs` contains exactly 23 `Run(...)` registrations and prints the same `23 - failures` denominator.

2. **verify.ps1 gate order and fail-fast helper — VERIFIED.**  
   Current script enforces the pinned Rust version, then runs format → Rust tests → Cargo.lock existence → Clippy with warnings denied → Rust Release build → .NET SDK version → restore → Release build → WPF test executable. `Invoke-Checked` throws on non-zero `$LASTEXITCODE`; the script uses `$ErrorActionPreference = "Stop"`.

3. **F-1 — tests do not assert elapsed time for scenarios labelled “promptly”: PARTIALLY VALID TEST GAP.**  
   The test methods do not add their own stopwatch assertion for malformed/invalid-UTF8/oversized child startup. However, `StartAsync` already gives its health request a 4-second timeout and its cleanup has bounded waits/kill fallback. Therefore the test is not unbounded in the current implementation. Reclassify as an explicit timing-regression assertion gap (likely LOW), not as proof that a hung child can pass forever.

4. **F-2 — stderr-flood coverage is narrow: VALID TEST GAP.**  
   The fake core emits a 1 MiB stderr flood on the health command and then returns a health response. The scenario proves startup is not blocked by that flood; it does not test a flood after startup or while later requests are in flight.

5. **F-3 — mismatched/unknown response request ID case is not explicitly tested: VALID TEST GAP.**  
   The stdout pump completes a pending request only when `_pending.TryRemove(requestId, ...)` succeeds; an unknown/late ID is ignored. A regression test for unknown IDs and preserving other pending requests would be useful. No current defect is established by the test omission.

6. **F-4 — missing executable test absent: VALID TEST GAP.**  
   `StartAsync` returns a failed start result when no executable path exists, but the current 23 registrations do not explicitly exercise a missing/invalid executable.

7. **F-5 — concurrent start does not independently count child processes: VALID TEST GAP.**  
   The current test verifies both concurrent calls report success and then stops the client; it does not independently record that exactly one child process was launched.

8. **F-6…F-9 — NOT ASSESSED.**  
   The summary did not provide the descriptions. The full QA report is needed before these are accepted or logged.

### CI correction
Kimi's CI summary cites run `49236839244`. The newer main run `49237506847` also allocated Linux/Windows runners and failed at Clippy for unused `CoreRequest.payload` under `-D warnings`. Rust tests 13/13 passed in the preceding run; that does not make W0 a PASS. Release build, full .NET build, 23 runtime scenarios and ASUS smoke remain NOT RUN in the latest failed run. W0 remains **NOT VERIFIED**.

**Status:** PARTIAL — useful QA summary; complete report missing; no remote branch/PR verified.  
**Required next evidence:** attach the full `WN-006` Markdown report, including F-6…F-9 details and the full 23-scenario table, then revalidate against latest main.

## 6. Grok WN-007 — intake and technical correction

### What Grok supplied
A complete draft report in the pasted text, but no report file/patch/changelog commit, remote branch or PR. Grok also stated that it had no push credentials.

### Finding corrections

1. **M-1 — Rust character length vs UTF-8 byte length: FALSE FINDING.**  
   In Rust, `str::len()` returns the byte length of the UTF-8 string, not the Unicode scalar/character count. The service first validates raw bytes as UTF-8, then passes `&str` to `parse_request`; `input.len()` is therefore byte-oriented. Remove this finding.

2. **M-2 — C# reader +1 CR byte: NOT A DEFECT.**  
   The reader explicitly reserves one extra byte for a CR immediately before LF. At the max payload boundary it accepts CR, then strips it when LF arrives; `DecodeLine` rejects any logical line still over the configured maximum. This is a bounded CRLF delimiter allowance, not an unbounded or accepted oversized payload. Reclassify as an intentional design note. A maximum-size CRLF boundary test may be added as a future test-only suggestion, but no current code defect is shown.

3. **L-1 static exception text — POSITIVE CONTROL, NOT A LOW-SEVERITY FINDING.**  
   Move to the positive-controls section.

4. **L-2 main.rs does not launch processes — SCOPE FACT, NOT A SECURITY FINDING.**  
   `main.rs` delegates to `service::run()`; the Rust entry point itself does not construct a child process. This does not prove the whole WPF launch path has no shell issue. State only what the scoped file demonstrates.

5. **L-3 unused payload/Clippy — REAL BUILD GATE, NOT AN IPC SECURITY VULNERABILITY.**  
   `CoreRequest.payload` is deserialized but intentionally ignored by dispatch today; Clippy with `-D warnings` fails. Keep the warning visible and route any fix through a separate approved task. Do not suppress it under WN-007.

6. **Scope note:** the report says supporting Rust protocol bounds were inspected. `windows/core/src/protocol.rs` is outside the exact WN-007 source allowlist. Disclose this additional read in the report; do not read further outside scope without coordinator approval.

### Valid observations from the draft
- The Rust entry point writes top-level errors to stderr and delegates protocol handling to the service.
- The C# reader uses strict UTF-8 and fixed bounded storage.
- The C# writer allocates a fixed maximum plus scratch allowance and enforces the on-wire maximum through `WrittenMemory`.
- The review did not execute builds, tests or Clippy; mark all runtime commands NOT RUN.
- The current draft's “no High findings” should remain provisional until the corrected report is reviewed alongside Claude's process-lifecycle review.

**Status:** DRAFT ONLY — needs correction and resubmission by Grok; no remote push/PR verified.

## 7. Consolidated assessment

### No confirmed high/critical defect from the supplied summaries
None of the supplied outputs demonstrates a reproducible CRITICAL or HIGH security/crash issue. This is not a claim that the whole app has no such defect; the source reviews are limited and runtime tests were not executed.

### Confirmed build/verification blocker
- Latest checked main Actions run `49237506847`: Linux and Windows jobs failed at Clippy because `CoreRequest.payload` is unused and warnings are errors.
- W0 remains NOT VERIFIED. Do not weaken Clippy or change the workflow to manufacture a green run.

### Best current review follow-ups
- Claude: verify old-process event isolation across restart generations; add a specific fault-path test/analysis for StopCore termination failure; classify synchronous startup as a measured UI-hitch risk rather than a proven freeze.
- Kimi: preserve F-2…F-5 as test-gap recommendations; downgrade F-1 to an explicit timing assertion gap; provide details for F-6…F-9.
- Grok: remove M-1/M-2 as defects and move positive notes out of the findings list; disclose the out-of-scope protocol file read.
- Gemini: no technical findings yet; resolve repository/read access or remain blocked.

## 8. What is needed before the reports can be integrated

- Claude: provide actual `WN-005-wpf-lifecycle-review.md` and `WN-005-wpf-lifecycle-review.patch` file contents/attachments. The short summary and abbreviated local commit SHA are not enough to review or apply safely.
- Kimi: provide the full `WN-006` report with all scenario rows and F-6…F-9, not just the summary/changelog proposal.
- Grok: resubmit the corrected WN-007 report using its exact permitted report path and include its own changelog append. No coordinator should label the draft as Grok's committed report.
- Gemini: obtain the latest repo at current main or explicitly stop with a Phase 0 blocker. Its older archive snapshot must not be used as the review base.
- All agents: since PR #54 changed the mandatory workflow after their cited base, perform/reconfirm Phase 0 against latest main `0fe07f218acd3ea233d6d4f5dde7a95f044432b1` before Phase 1/2 handoffs. Do not auto-advance phases.

## 9. Safety and scope

- This intake audit is documentation only.
- No Windows source/tests, Rust code, shared protocol, workflows, dependencies, Firebase/Auth/login, permissions, signing, APK, Android source, billing, deployment or release artifacts changed.
- Android/Coconut freeze respected: YES.
- No agent credentials were requested or used. No local owner file, local branch or user working tree was touched.
- Builds/runtime tests for this intake: NOT RUN.


## 10. Post-intake main advancement — 2026-12-14 08:04 UTC

- After this intake was drafted, PR #55 was merged from the same branch/head as PR #54 (`agent/chatgpt/phased-agent-git-workflow-2026-12-14`, head `1637b55892dbfcb6719bbd3b7f6eadf783c009ba`). It produced main commit `41bf35c22a4fcff2a8ec044c82bd659d836842f6` after PR #54's `0fe07f218acd3ea233d6d4f5dde7a95f044432b1`.
- Main read-back of `AI_TEAM_HUB.md`, `AGENTS.md`, `docs/AI_CHANGELOG.md`, `docs/WINDOWS_IMPLEMENTATION_PLAN.md`, and the prompt kit shows the phased workflow sections/entries occur once; no duplicate section was introduced by the second merge.
- PR #56 was opened against the then-current main base `41bf35c22a4fcff2a8ec044c82bd659d836842f6` and the audit branch is not behind main.
- **Current Phase 0 base for all four external agents must now be `41bf35c22a4fcff2a8ec044c82bd659d836842f6`, not `0fe07f...` or `e1c70cc`.**
