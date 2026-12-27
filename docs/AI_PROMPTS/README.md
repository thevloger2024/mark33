# MARK 33 — AI Agent Prompt Kit

**Repository:** thevloger2024/mark33  
**Coordinator:** ChatGPT (GPT-6).  
**Owner:** final authority.  
**Android/Coconut:** Unfrozen only for ChatGPT under owner message `MSG-20261226-02` / `AND-001`; ChatGPT is the single active source writer. Other agents remain read-only unless separately authorized.

## One-shot autonomous Windows completion (owner-authorized 2026-12-17)

For the local Claude Code session, the owner may use one prompt for the complete Windows-only workstream instead of sending a new WN prompt after every batch:

1. Read the root `CLAUDE.md` and `AI_TEAM_HUB.md`.
2. Send the exact start command: `RUN AUTONOMOUS WINDOWS COMPLETION — read docs/AI_PROMPTS/CLAUDE_AUTONOMOUS_WINDOWS_COMPLETION_PROMPT.md in full and execute it end-to-end; do not ask me for another task prompt.`
3. Claude must use the exact scope and branch, execute all ready Windows subtasks sequentially, update the plan/tree/changelog, and open a draft PR. No PR merge, Android/shared-protocol edits, Class Hub work, signing or production release is authorized.
4. Keep the laptop, network, Claude Code and FCC session active. The prompt does not run as a cloud/background job if the local process stops.

Master prompt: [CLAUDE_AUTONOMOUS_WINDOWS_COMPLETION_PROMPT.md](CLAUDE_AUTONOMOUS_WINDOWS_COMPLETION_PROMPT.md)  
Execution tree: [../WINDOWS_AUTONOMOUS_COMPLETION_TREE.md](../WINDOWS_AUTONOMOUS_COMPLETION_TREE.md)

**WN-039 exception:** the one-shot autonomous Windows command above explicitly authorizes Claude to auto-advance through all ready Windows subtasks in one active session. This overrides the step-by-step phase rule below for WN-039 only. All historical/review assignments continue to use the phased workflow.

## Send these instructions to an AI

1. Paste docs/AI_PROMPTS/UNIVERSAL_AGENT_PROMPT.md.
2. Paste exactly one task prompt from the table below.
3. Tell the agent to read docs/AI_PROMPTS/PHASED_AGENT_WORKFLOW.md and docs/AI_PROMPTS/CHAT_HANDOFF_TEMPLATE.md.
4. Start with START PHASE 0 — <TASK-ID>.
5. After the phase result is complete, send START NEXT PHASE — <TASK-ID>.
6. Continue one phase at a time. The AI must not auto-advance.

**Important:** Git push/pull is not required for an external AI. If it cannot safely publish a branch/PR, it must provide the complete report/file and changelog entry in chat or as an attachment. Forward that full output to ChatGPT. Do not run Git commands yourself just to transfer an AI report.

## Prompt files

| Agent | Task | Prompt | Assigned report |
|---|---|---|---|
| Gemini | WN-004 — Rust core / IPC review | [GEMINI_WN-004_PROMPT.md](GEMINI_WN-004_PROMPT.md) | agent-reviews/gemini/WN-004-rust-ipc-review.md |
| Claude | WN-005 — WPF process lifecycle review | [CLAUDE_WN-005_PROMPT.md](CLAUDE_WN-005_PROMPT.md) | agent-reviews/claude/WN-005-wpf-lifecycle-review.md |
| Kimi (historical; no active assignment) | Original WN-006 base QA audit — completed by ChatGPT in merged PR #60 | [KIMI_WN-006_PROMPT.md](KIMI_WN-006_PROMPT.md) (historical only) | agent-reviews/chatgpt/WN-006-w0-test-coverage-review.md |
| Gemini | WN-006A — protocol/framing test-coverage addendum | [GEMINI_WN-006A_PROMPT.md](GEMINI_WN-006A_PROMPT.md) | agent-reviews/gemini/WN-006A-protocol-test-coverage-review.md |
| Claude (inactive; quota exhausted) | WN-006B combined assignment — superseded/incomplete | [CLAUDE_WN-006B_PROMPT.md](CLAUDE_WN-006B_PROMPT.md) (historical only) | no active report |
| ChatGPT (coordinator) | WN-006B1 — correlation/concurrent-start QA-01 and QA-03 | [CHATGPT_WN-006B1_PROMPT.md](CHATGPT_WN-006B1_PROMPT.md) | `agent-reviews/chatgpt/WN-006B1-correlation-start-coverage-review.md` |
| ChatGPT (coordinator) | WN-006B2 — late-response/process-lifecycle QA-02 | [CHATGPT_WN-006B2_PROMPT.md](CHATGPT_WN-006B2_PROMPT.md) | `agent-reviews/chatgpt/WN-006B2-late-response-lifecycle-review.md` |
| Grok (completed; historical) | WN-006C — test-runner/verification reliability addendum | [GROK_WN-006C_PROMPT.md](GROK_WN-006C_PROMPT.md) | agent-reviews/grok/WN-006C-test-runner-reliability-review.md (PR #68 merged) |
| Gemini | WN-007 — local IPC transport/security review | [GEMINI_WN-007_PROMPT.md](GEMINI_WN-007_PROMPT.md) | `agent-reviews/gemini/WN-007-transport-security-review.md` (PR #71 merged) |
| ChatGPT | WN-008 — resolve W0 Rust Clippy blocker and capture exact Cargo.lock | [CHATGPT_WN-008_PROMPT.md](CHATGPT_WN-008_PROMPT.md) | PR #72 merged; exact Cargo.lock committed; PR #73 merged with first C# and portable packaging fixes |
| ChatGPT | WN-009 — resolve WPF/WinForms compile diagnostics | PR #74 merged; first C# namespace/import corrections | `App.xaml.cs`, `MainWindow.xaml.cs`, `DiagnosticLog.cs`; preserve existing tray functionality |
| ChatGPT | WN-010 — finish Windows x64 build/test and portable candidate | Active branch; Rust/.NET builds pass; latest CI #142 reports 21/23 Windows scenarios | `CoreEngineClient.cs`, `Program.cs`, `verify.ps1`; process cleanup, deterministic blocked-write pressure, x64 apphost/tray smoke paths |

The original WN-006 base report is complete and merged in PR #60. Claude's combined WN-006B task is superseded; ChatGPT owns WN-006B1 (QA-01/QA-03) and WN-006B2 (QA-02). Gemini WN-006A Phase 2 is complete: QA-06 and WN6A-GAP-01…04 are verified test-coverage gaps only. Gemini WN-007 Phase 1 read-only report is complete and source-reconciled; PR #71 is MERGED at 5ea306301b5c5b6f15a4fca82cf40dc9dc5c9f6e. Phase 2 has NOT STARTED because the owner instructed Gemini to stop after Phase 1. ChatGPT's WN-008 PRs #72 and #73 are merged. WN-009 is merged in PR #74. WN-010 is the current Windows x64 verification task. Rust/.NET build and 21/23 Windows scenarios pass; two process-supervision edge cases are being corrected. W0 remains NOT VERIFIED until 23/23, ZIP packaging and owner-local ASUS smoke pass. Grok WN-006C is complete; QA-04/QA-05 are VERIFIED (LOW) by static review only. W0 remains NOT VERIFIED.
| ChatGPT | WN-011 — correct x64 test-host and WPF smoke paths; verify 23 scenarios and portable ZIP | [CHATGPT_WN-011_PROMPT.md](CHATGPT_WN-011_PROMPT.md) | `windows/scripts/verify.ps1`, `windows/tests/Mark33.Windows.Tests/Program.cs`; Windows verification and candidate artifact only |
| ChatGPT | WN-010 — finish remaining WPF media color alias errors | COMPLETE — PR #75 merged at `c74e2c28fe592eb35b8480fb4d251dc5aef8988b`; app and test project now compile | `MainWindow.xaml.cs`, `windows/tests/Mark33.Windows.Tests/Program.cs` |
| ChatGPT | WN-012 — first usable Windows phone tools: verified ADB discovery + scrcpy screen view/control | COMPLETE — PR #78 merged at `fcf3da07f000ede5a7afaf185952f1666db87f93`; CI #157 and main #158 SUCCESS; hardware smoke pending | `PhoneToolService.cs`, WPF device UI, tests, pinned scrcpy packaging and notices |
| ChatGPT | WN-013 — bounded USB phone ↔ Windows Downloads file transfer | IN PROGRESS — PR #80 open; CI #160 PASS (31/31 tests and portable candidate); latest cleanup commit not separately verified yet | `PhoneFileTransferService.cs`, safe transfer policy, WPF UI and tests |
| ChatGPT | WN-014 — on-demand USB phone battery + shared-storage status | IN PROGRESS — PR #81 stacked on WN-013; manual refresh, exact read-only ADB allowlist; Android/Coconut frozen | `PhoneDeviceStatusService.cs`, parsers, WPF status card and tests |
| ChatGPT | WN-015 — public Android model/version/security-patch snapshot | IN PROGRESS — PR #82 stacked on WN-014; five exact public `getprop` fields; no unique device identifiers; XAML parse fix pushed after CI #163 failure | `PhoneDeviceIdentityService.cs`, parsers, WPF identity card and tests |
| ChatGPT | WN-016 — one-shot USB phone screenshot to local PNG | IN PROGRESS — stacked on WN-015; fixed `exec-out screencap -p`, bounded PNG validation and no-overwrite local save | `PhoneScreenCaptureService.cs`, PNG policy, WPF screenshot action and tests |
| ChatGPT | WN-017 — deterministic screenshot ADB process-policy coverage | COMPLETE — PR #84 merged into WN-016 stack; CI #184 SUCCESS (48/48 and portable ZIP); awaiting main promotion PR #86 | `PhoneScreenshotAdbProcessPolicy.cs`, `PhoneToolService.cs`, screenshot process-policy tests and runner |
| ChatGPT | WN-018 — fail-closed ADB/scrcpy package-manifest inventory verification
| ChatGPT | WN-019 — end-to-end SHA-256 verification for USB file transfer | IN PROGRESS — stacked on WN-018; compares phone-side checksum with PC source/download before safe promotion; five deterministic parser cases | PhoneFileTransferIntegrityPolicy.cs, PhoneToolService.cs, transfer checksum tests and runner | | IN PROGRESS — PR branch stacked on mainline-promotion PR #86; exact on-disk inventory match and seven deterministic tests | `PhoneToolManifestPolicy.cs`, `PhoneToolService.cs`, manifest policy tests and runner |
| ChatGPT | WN-020 — exact allowlist for every internal ADB argument vector | IN PROGRESS — stacked on WN-019; final ADB executor, discovery and screenshot guards use fixed argument/path policy; six deterministic tests | PhoneAdbCommandPolicy.cs, PhoneToolService.cs, command-policy tests and runner |
| ChatGPT | WN-021 — fixed scrcpy launch process policy | IN PROGRESS — stacked on corrected WN-020; fixed serial, verified executable/working directory, audio off, fixed window title; five deterministic no-process tests | PhoneScrcpyProcessPolicy.cs, PhoneToolService.cs, scrcpy policy tests and runner |
| ChatGPT | WN-022 — ambiguous USB ADB device-list parser hardening | PR #91 OPEN — corrected CI #203 SUCCESS (77/77 + portable candidate); owner merge pending | PhoneAdbDeviceListParser.cs, PhoneToolService.cs, parser tests and runner |
| ChatGPT | WN-023 — scrcpy window-exit notification and UI-state refresh | MERGED — PR #92; CI #207 SUCCESS (82/82 + portable candidate); owner-local device smoke pending | PhoneScrcpyExitNotificationPolicy.cs, PhoneToolService.cs, MainWindow.xaml.cs, lifecycle tests and runner |
| ChatGPT | WN-024 — fail-closed screenshot PNG chunk-structure validation | MERGED — PR #93; CI #208 SUCCESS (87/87 + portable candidate); owner-local screenshot smoke pending | PhoneScreenshotPngChunkPolicy.cs, PhoneScreenshotPolicy.cs, PNG tests and runner |
| ChatGPT | WN-025 — duplicate telemetry and storage mount parser hardening | MERGED — PR #94 / mainline promotion #96; main CI #217 SUCCESS (92/92 + portable candidate) | PhoneDeviceStatusParsePolicy.cs, PhoneDeviceStatusParser.cs, telemetry tests and runner |
| ChatGPT | WN-026 — user-cancellable USB phone file transfers | MERGED into WN-025 feature stack via PR #97; CI #214 SUCCESS (97/97 + portable candidate); not yet in main | MainWindow.xaml, MainWindow.xaml.cs, PhoneFileTransferCancellationTests.cs and runner |
| ChatGPT | WN-027 — preflight phone and PC free space before USB file transfers | MERGED via PR #100 (WN-026 stack) and PR #101 (main); CI #221 SUCCESS — 103/103 + portable artifact; physical smoke pending | PhoneFileTransferSpacePolicy.cs, PhoneToolService.cs, six free-space policy tests and runner |
| Claude | WN-028 — independent read-only review of merged WN-027 storage preflight | OWNER-APPROVED; Phase 0 readiness, then Phase 1 review; CHAT_HANDOFF only | [CLAUDE_WN-028_PROMPT.md](CLAUDE_WN-028_PROMPT.md); report handoff path `agent-reviews/claude/WN-028-wn027-storage-preflight-review.md` |
| ChatGPT | WN-015 — public Android model/version/security-patch snapshot | IN PROGRESS — stacked on WN-014; only five exact public `getprop` fields; no unique device identifiers | `PhoneDeviceIdentityService.cs`, parsers, WPF identity card and tests |
| ChatGPT | WN-014 — on-demand USB phone battery + shared-storage status | IN PROGRESS — stacked Windows-only branch; manual refresh, exact read-only ADB allowlist; Android/Coconut frozen | `PhoneDeviceStatusService.cs`, parsers, WPF status card and tests |
| ChatGPT | WN-012 — first usable Windows phone tools: verified ADB discovery + scrcpy screen view/control | COMPLETE — PR #78 merged at `fcf3da07f000ede5a7afaf185952f1666db87f93`; CI #157 SUCCESS, 25/25 tests, portable tool bundle delivered; hardware smoke pending | `PhoneToolService.cs`, WPF device UI, tests, pinned scrcpy packaging and notices |

The original WN-006 base report is complete and merged in PR #60. Claude's combined WN-006B task is superseded; ChatGPT owns WN-006B1 (QA-01/QA-03) and WN-006B2 (QA-02). Gemini WN-006A Phase 2 is complete: QA-06 and WN6A-GAP-01…04 are verified test-coverage gaps only. Gemini WN-007 Phase 1 read-only report is complete and source-reconciled; PR #71 is MERGED at 5ea306301b5c5b6f15a4fca82cf40dc9dc5c9f6e. Phase 2 has NOT STARTED because the owner instructed Gemini to stop after Phase 1. ChatGPT's WN-008 PRs #72 and #73 are merged; WN-009 is merged in PR #74; WN-010 source/test compile corrections are merged in PR #75. Latest run #130 passes Rust and .NET compilation but Windows test execution still stops at an x64 output-path mismatch. WN-011 fixes the test apphost and WPF smoke paths. W0 remains NOT VERIFIED until all 23 scenarios and the portable candidate ZIP pass. Grok WN-006C is complete; QA-04/QA-05 are VERIFIED (LOW) by static review only. W0 remains NOT VERIFIED.

## Canonical workflow docs

- [PHASED_AGENT_WORKFLOW.md](PHASED_AGENT_WORKFLOW.md) — exact phase definitions, owner commands, Git modes and safe fallbacks.
- [UNIVERSAL_AGENT_PROMPT.md](UNIVERSAL_AGENT_PROMPT.md) — shared rules for every AI.
- [CHAT_HANDOFF_TEMPLATE.md](CHAT_HANDOFF_TEMPLATE.md) — required complete-file format when the AI cannot push.
- Individual WN task prompts — exact review scope and acceptance criteria.

## Owner command reference

~~~text
START PHASE 0 — WN-004
START NEXT PHASE — WN-004
START PHASE 0 — WN-006A
START NEXT PHASE — WN-006A
START NEXT PHASE — WN-006B1
START NEXT PHASE — WN-006B2
START NEXT PHASE — WN-007
START PHASE 5 — WN-008
START NEXT PHASE — WN-004
START PHASE 2 — WN-006C — CHAT HANDOFF
START PHASE 2 — WN-004 — CHAT HANDOFF
REVISE PHASE 2 — WN-004
~~~

Use the matching task ID. START NEXT PHASE advances exactly one phase for the named task only after the previous phase has a complete deliverable. No later phase is automatic.

## Git and chat delivery rules

- Git PR mode is allowed only when the AI really has a working MARK 33 checkout and its own authorized write access.
- Chat handoff is a valid completion path, not a failed task.
- In chat handoff, the AI must provide the complete report, the complete append-only AI_CHANGELOG section, exact paths, base SHA/source snapshot and truthful test evidence.
- Do not accept a summary in place of a full report.
- Do not ask the owner to paste tokens, passwords, private keys or credential files.
- The owner only forwards the AI's complete output/attachment to ChatGPT. ChatGPT handles verification and repository integration.

## Permission boundaries

WN-004, WN-005, WN-007 and WN-006A/B1/B2/C are read-only reviews. WN-008 through WN-027 are Windows-only implementation tasks covered by the owner's explicit direction; WN-013 is stacked on WN-012 for safe USB file transfer, WN-014 on WN-013 for battery/storage, WN-015 on WN-014 for public device identity, and WN-016 on WN-015 for one-shot screenshot capture, and WN-017 on WN-016 for deterministic screenshot process-policy coverage, with WN-018 on the mainline-promotion branch to harden the pinned binary inventory, and WN-019 on WN-018 for end-to-end file-transfer SHA-256 checks, with WN-020 on WN-019 for exact command-vector allowlisting at the final internal ADB boundary, and WN-021 on WN-020 for the fixed scrcpy launch policy, and WN-022 on WN-021 for duplicate-safe USB ADB device-list parsing, and WN-023 on WN-022 for scrcpy process-exit notification and WPF state refresh, and WN-024 on WN-023 for PNG chunk-structure validation, and WN-025 on WN-024 for duplicate battery-field and storage-mount parser hardening, and WN-026 on WN-025 for user-cancellable USB file transfers, and WN-027 on WN-026 for phone/PC storage preflight before transfers. Do not wait for earlier PR merges; use branch-targeted PRs when necessary to avoid duplicating diffs. ChatGPT coordinates WN-006B1/B2; Gemini owns WN-004, WN-006A completion and WN-007. Grok's WN-006C is complete in merged PR #68. WN-017 adds no new ADB command or permission. WN-020 centralizes and restricts already-approved internal command vectors; it does not add a new device capability. No review task authorizes source/test, CI, dependency, Firebase/Auth/login, signing, permission, deployment, release or billing changes.

**Android/Coconut is currently authorized for ChatGPT only under owner message `MSG-20261226-02` / `AND-001`. This is a single-writer authorization, not a general write permission for other agents.**

## Current verification status

Consult the latest AI_TEAM_HUB.md and docs/WINDOWS_IMPLEMENTATION_PLAN.md for the current W0/CI status. Do not copy old SHA values or hard-coded Actions run numbers into a new report.

### WN-010 latest result — 2026-12-15

- CI workflow #151 (`49497386630`) succeeded: Rust gates, Linux .NET cross-compile, Windows x64 build, **23/23 WPF/fake-core scenarios**, portable self-contained publish and ZIP upload all PASS.
- Portable artifact `mark33-windows-x64-candidate` (Actions artifact ID `16859411140`) has been downloaded, inner ZIP extracted, ZIP integrity checked, and the root desktop EXE plus `core/mark33-core.exe` verified.
- The portable Windows ZIP has been delivered in the conversation. Owner ASUS ExpertBook P1 smoke remains required; Android/Coconut stays FROZEN.


## WN-028 — Claude independent review of WN-027

- Task prompt: [CLAUDE_WN-028_PROMPT.md](CLAUDE_WN-028_PROMPT.md)
- Role: Claude — read-only independent reviewer; ChatGPT remains WN-027 implementation owner.
- Report path: `agent-reviews/claude/WN-028-wn027-storage-preflight-review.md` (CHAT_HANDOFF only; Claude must not create or commit it).
- Exact comparison: WN-027 base `74abc28a135718e3ce083ea935c3342de4f315e4` to head `ecafcb0771deaea5a651ba14be42f9285c483153`; review only the four allowlisted changed paths and listed supporting context.
- Current main at assignment: `44b05b6563fcd8aa5dd5c96868dd5c5002d01c51`; WN-027 PR #100 and promotion PR #101 are merged. PR #100 CI #221 passed 103/103; physical device smoke remains NOT RUN.
- Delivery: CHAT_HANDOFF; no branch or push. Start at Phase 0 and wait for owner command before Phase 1.


## SESSION-001 — Truthful persistent-session probe state

- Task prompt: [CHATGPT_SESSION-001_PROMPT.md](CHATGPT_SESSION-001_PROMPT.md)
- Owner authorization: AND-001, MSG-20261226-02; ChatGPT is the sole active source writer.
- Branch: `agent/chatgpt/session-001-honest-probe-state-2026-12-27`; base main: `6ac5efa86a831f9599e5e8d4d6c148c420bc7a42`.
- Scope: rename local retry probes accurately, remove the unused heartbeat interval field, update dashboard/readiness copy and regression tests. No network transport or protocol changes.


## PAIR-004 — Windows reverse-proof signing guard

- Task prompt: [CHATGPT_PAIR-004_PROMPT.md](CHATGPT_PAIR-004_PROMPT.md)
- Owner authorization: AND-001 / MSG-20261226-02; ChatGPT is the single active source writer.
- Branch: `agent/chatgpt/pair-004-windows-challenge-signing-guard-2026-12-27`, stacked on SESSION-001 branch head `14360eaeb0ab03946372f1c9d8683c4382e2a1e8`.
- Scope: Validate challenge target, freshness and one-time signing before Windows CNG signature creation. No wire protocol change or transport implementation.


## PAIR-005 — Reciprocal Windows identity proof and Android local trust

- Task prompt: CHATGPT_PAIR-005_PROMPT.md
- Owner authorization: AND-001 / MSG-20261226-02; ChatGPT is the sole active source writer.
- Branch: agent/chatgpt/pair-005-reciprocal-windows-proof-2026-12-27, stacked on PAIR-004 head d7373a6ec69643c817b067b1c746d3e1c0f33435.
- Scope: Verify Windows ECDSA proof against the validated QR SPKI; explicit Android local trust/forget of public identity; WPF reciprocal proof QR/copy. Zero remote capabilities; no LAN or mTLS implementation.


**PAIR-005 boundary:** The reverse QR proof is key-possession evidence plus local user-approved public identity storage. Current protocol-v1 challenge proof is not requester-bound or an authenticated/relay-resistant channel; no live session, mTLS, or remote actions are implied.
