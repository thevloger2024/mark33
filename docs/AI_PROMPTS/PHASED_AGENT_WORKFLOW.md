# MARK 33 — Phased AI Workflow and Chat-First Delivery Rules

**Repository:** thevloger2024/mark33  
**Coordinator / Git integrator:** ChatGPT (GPT-6)  
**Final approval:** project owner  
**Current tasks:** Gemini owns WN-004, WN-006A Phase 2 delivery and WN-007; ChatGPT coordinator owns WN-006B1/B2. Grok's WN-006C was completed and merged in PR #68; Grok's uncompleted WN-006B2/WN-007 work was reassigned after its quota ended. Claude WN-005 is complete in PR #61; the original WN-006 QA base is complete in PR #60.  
**Android/Coconut:** Unfrozen only for ChatGPT under the owner's 2026-12-26 MSG-20261226-02 / AND-001 authorization; ChatGPT is the single active source writer, and other agents remain read-only unless separately authorized.

This is the single operational source of truth for phase commands and AI-to-repository handoff. Read AI_TEAM_HUB.md first, then AGENTS.md, PROJECT_SAFETY_RULES.md, docs/AI_OWNERSHIP.md, docs/QUALITY_GATES.md, docs/WINDOWS_IMPLEMENTATION_PLAN.md, this file, UNIVERSAL_AGENT_PROMPT.md and your matching task prompt.

## 1. The simple rule: agents do the work; ChatGPT handles Git

The owner should not have to troubleshoot four different AI Git environments.

- An AI chat, Google AI Studio, Claude/Kimi/Grok workspace and the owner's VS Code folder may be different environments.
- A Git pull only downloads commits into the current local branch. A Git push only uploads commits already present in that local branch. Neither transfers files from another AI's separate cloud workspace.
- Public GitHub read access does not prove branch-write permission.
- A GitHub connector that can read files does not prove that the external AI can commit or push.
- **No external AI must successfully push or pull for its task to count as delivered.** Git PR is preferred only when that AI genuinely has its own working repository and authorized write access.
- When Git is unavailable, the AI must return the complete report/files/patch in chat or as attachments. The owner forwards that output to ChatGPT. ChatGPT then verifies it and performs repository integration through its connected GitHub workflow.
- The owner is the messenger and approval authority, not the Git operator. Do not ask the owner to run Git commands by default.

Never claim a file was committed, pushed or merged unless GitHub confirms it. A chat handoff is a valid deliverable, but it must be labelled NOT COMMITTED / NOT PUSHED / NO PR until the coordinator integrates it.

## 2. Three delivery modes

At Phase 0, each agent must choose and report one mode.

### Mode A — GIT_PR

Use only when the AI has:
- a real working checkout of the canonical MARK 33 repository;
- the exact assigned task branch or a safe ability to create it;
- its own authenticated GitHub identity with verified permission to push;
- a clean or otherwise fully understood working tree.

In this mode, the AI may create its own task branch, make only authorized changes, commit, push and open a PR. Never write directly to main. Never test push permission with an empty or dummy push.

### Mode B — CHAT_HANDOFF (normal fallback; no Git blocker)

Use when the AI can read the assigned source files but cannot push, has no terminal, uses a separate cloud workspace, lacks a repository checkout, or cannot safely edit the repository.

The AI must continue the assigned phase. It must:
1. finish the requested review or work within its exact permission;
2. provide the complete contents of every deliverable file, with exact repository paths;
3. provide the complete proposed append-only docs/AI_CHANGELOG.md entry;
4. state the base SHA/source snapshot and all tests as PASS / FAIL / NOT RUN;
5. label delivery NOT COMMITTED / NOT PUSHED / NO PR;
6. stop and wait for the owner to forward the complete output to ChatGPT.

Do not ask the owner to run git pull, git push, apply a patch, create a branch, stage files or create a PR. ChatGPT handles those steps after receiving the deliverable. Do not omit parts of a report just to make the response shorter.

### Mode C — SOURCE_REQUEST (only when the source itself is inaccessible)

Use only when the AI cannot read the exact assigned source files from GitHub, its own workspace or existing attachments.

The AI must not invent findings or pretend it reviewed the files. It must list the exact missing paths and ask the owner/coordinator to attach or paste those files. Once supplied, proceed with the already-authorized phase. This is a source-visibility blocker, not a push-permission blocker.

## 3. Owner phase commands — exact and predictable

The owner controls each phase using these messages:

- START PHASE 0 — WN-004
- START PHASE 1 — WN-004
- START PHASE 2 — WN-004 — CHAT HANDOFF
- START NEXT PHASE — WN-004
- REVISE PHASE 2 — WN-004

Replace WN-004 with the exact task ID being discussed: WN-005, WN-007, WN-006A, WN-006B1, WN-006B2 or WN-006C.

Rules for interpreting commands:
1. START PHASE N starts only that named phase for that task.
2. START NEXT PHASE advances exactly one phase for the task named in the message, but only if the previous phase has a deliverable and no unresolved source/approval blocker.
3. If the previous phase is complete and Git push is unavailable, START NEXT PHASE automatically uses CHAT_HANDOFF. Do not retry Git or ask the owner to fix it.
4. If a phase is blocked because source files are missing, do not advance. Ask only for the exact missing files.
5. If a phase is complete, do not repeat it just because the owner says START NEXT PHASE.
6. Never auto-advance after a phase. Finish, provide evidence and wait.
7. The owner may explicitly request GIT_PR mode, CHAT_HANDOFF mode or a revision. If no delivery mode is specified, use GIT_PR only when it is already demonstrably available; otherwise use CHAT_HANDOFF.
8. "Continue" without a task ID or a clear phase must not cause a guess across tasks.

Every phase response ends with: PHASE RESULT, deliverable, Git status, blockers (if any), and the exact next command the owner can send.

## 4. Phase definitions and acceptance

| Phase | Name | What the AI does | Completion evidence |
|---|---|---|---|
| 0 | Readiness and source access | Read mandatory rules; identify task scope, current source/base if available, actual workspace and delivery mode. No source edits, report edits, branch creation or push tests. | READY FOR PHASE 1 or SOURCE_REQUEST; exact base SHA or UNKNOWN; GIT_PR / CHAT_HANDOFF / SOURCE_REQUEST. |
| 1 | Assigned review / analysis | Perform only the role-specific read-only source review. Produce findings, QA matrix or security analysis. No source/test implementation. | Complete review findings with exact file/line/function, trigger, expected/actual behavior, severity, recommendation and truthful test evidence. |
| 2 | Deliver report and changelog | Prepare the complete assigned report and exact proposed AI_CHANGELOG append. Publish via PR only in GIT_PR mode; otherwise return both complete files in chat/attachments. | GitHub PR verified OR complete CHAT_HANDOFF with all file contents. Not "done" on summary-only output. |
| 3 | Review comments / corrections | Answer coordinator comments and revise only the agent's own report/changelog deliverable. No source implementation. | Comment-by-comment disposition and complete corrected files or verified PR update. |
| 4 | Consolidated recommendation | Coordinator compares all reports, removes false/duplicate findings, ranks risks and proposes owner decisions. External agents contribute only when asked. | Consolidated, source-checked recommendation with owner decisions and next tasks. |
| 5 | Separately authorized implementation | Only after a new task ID, exact source allowlist, written plan, tests and direct owner approval. Not authorized by WN-004, WN-005, WN-007 or WN-006A/B1/B2/C. | Complete patch/PR, test evidence, regression review, changelog and owner acceptance. |

Phase 5 is never unlocked merely because an agent found a bug, Phase 4 made a recommendation, CI failed or the owner said "next phase" on a review-only task. It requires a separate direct implementation approval.

## 5. Phase 0 — readiness without Git deadlock

Phase 0 is not a demand that every external AI must clone, pull, branch or push.

The AI must report:
- task ID and assigned role;
- environment: repository clone, GitHub read-only connector, AI cloud workspace, or chat/attachment snapshot;
- whether it can read the exact assigned source files;
- the latest main SHA only if it actually verified it; otherwise write UNKNOWN and say why;
- assigned branch existence only if it can actually inspect GitHub;
- delivery mode: GIT_PR, CHAT_HANDOFF or SOURCE_REQUEST;
- literal sanitized error if a Git/source operation failed;
- explicit statement that push permission is not tested by attempting a push.

A read-only GitHub/source snapshot plus CHAT_HANDOFF is sufficient to start Phase 1. No need to create a task branch in Phase 0. If the terminal says "not a git repository", authentication fails, or no push permission is available, record the error once and use CHAT_HANDOFF. Do not spend repeated turns retrying pull/push.

If source cannot be read at all, use SOURCE_REQUEST and list each exact path needed. Do not ask the owner to upload the whole repository when only two or three files are needed.

## 6. Phase 1 — review rules

- Read only the exact source paths in the task-specific prompt, plus supporting files explicitly permitted there.
- Do not edit source, tests, workflow, shared protocol, Android or unrelated docs.
- Separate confirmed defects from possible risks, test gaps and recommendations.
- Cite file path plus line/function and give a concrete trigger, actual result, impact and minimal recommendation.
- State what was actually tested. Static inspection is not runtime verification.
- Do not suppress Clippy warnings, weaken tests or change the verification gate.
- If source is missing, stop with SOURCE_REQUEST; do not fill gaps by guessing.

## 7. Phase 2 — exact deliverable, not a summary

For the current review tasks, the authorized output files are exactly:
1. the agent's unique report path from AI_TEAM_HUB.md;
2. the agent's own append-only section proposed for docs/AI_CHANGELOG.md.

In CHAT_HANDOFF mode, use docs/AI_PROMPTS/CHAT_HANDOFF_TEMPLATE.md. Include complete text for both deliverables. Do not write "same as above", "...", "rest omitted", or claim that the report exists in GitHub.

If the report is too large for one message:
- create and attach the actual .md file if the chat platform supports attachments;
- otherwise send clearly numbered PART 1 OF N messages and continue until every file is complete;
- keep the exact file path at the start of each part;
- never truncate tables, findings, source references or the changelog entry.

The owner should only forward the complete response/attachment to ChatGPT. ChatGPT verifies the base, checks every finding against source, integrates the exact allowed paths on a dedicated coordinator branch, appends the handoff/integration evidence, and opens a PR. The coordinator must not attribute unverified work or tests to an agent.

## 8. Git rules when GIT_PR mode is genuinely available

- Confirm the real repository root and canonical origin before using Git.
- Fetch latest main only from the actual MARK 33 checkout; do not pull a branch that does not exist.
- Never edit main directly. Use the exact branch in the assigned task.
- Inspect the working tree before switching. Do not stash, reset, clean or overwrite unrelated work.
- Stage only explicit allowlisted paths; never use blanket git add.
- Run diff checks and relevant tests before commit.
- Commit and push only from the workspace that contains the actual file changes.
- Verify the branch head and PR URL on GitHub.
- On any permission/auth/divergence failure, stop Git operations and switch to CHAT_HANDOFF. Do not request tokens, credentials or another person's identity.

The owner should not be given a PowerShell publish block unless the owner explicitly asks to perform local Git actions. If the owner asks for a local test/build command, provide one complete safe block for that test only; do not turn a test request into a Git publishing task.

## 9. Chat relay and coordinator integration contract

The owner acts only as a messenger:
1. owner sends the phase command to the named AI;
2. AI completes exactly that phase;
3. if Git PR exists, AI returns verified PR URL and commit;
4. if not, AI returns complete files/patch and changelog in CHAT_HANDOFF format;
5. owner forwards that exact output/attachment to ChatGPT;
6. ChatGPT verifies and applies it to the correct repository branch/PR.

The owner must not manually create files, rename them, copy source files into folders, run git pull/push or resolve merge conflicts just to deliver an AI report. If an AI cannot attach a file, it must include complete copyable contents in chat.

## 10. Task boundaries and protected workflows

- Gemini WN-004: read only windows/core/src/protocol.rs and windows/core/src/service.rs.
- Claude WN-005: read only the assigned CoreEngineClient.cs and CoreProtocolModels.cs; any supporting caller read must be listed and justified.
- Original Kimi WN-006: base QA review completed by ChatGPT and merged as PR #60; do not restart it.
- Gemini WN-006A: read only `windows/tests/Mark33.Windows.Tests/Program.cs` for protocol/framing scenario coverage; report `agent-reviews/gemini/WN-006A-protocol-test-coverage-review.md`.
- Claude WN-006B: SUPERSEDED / INACTIVE due to session quota; no Phase 1/2 report was delivered.
- ChatGPT WN-006B1: read only `Program.cs` scenarios 7 and 8 plus directly related fake-core code and the merged WN-006 report; validate QA-01/QA-03; report `agent-reviews/chatgpt/WN-006B1-correlation-start-coverage-review.md`.
- ChatGPT WN-006B2: read only `Program.cs` scenarios 9, 12, 13 and 21 plus required pending-request/timeout/process-exit methods in `CoreEngineClient.cs`, relevant `CoreProtocolModels.cs` and WN-005/WN-006 reports; validate QA-02; report `agent-reviews/chatgpt/WN-006B2-late-response-lifecycle-review.md`.
- Grok WN-006C: read only `Program.cs` runner/blocked-write scope, the tests project file and `verify.ps1`; report `agent-reviews/grok/WN-006C-test-runner-reliability-review.md`.
- Gemini WN-007: read only `windows/core/src/main.rs`, `BoundedJsonLineReader.cs` and `BoundedJsonBufferWriter.cs`; report `agent-reviews/gemini/WN-007-transport-security-review.md`. Do not inspect WN-004's `protocol.rs` / `service.rs` for this task.
- Every reviewer may deliver only its own assigned report plus its own proposed AI_CHANGELOG append.
- WN-004, WN-005, WN-007 and WN-006A/B1/B2/C tasks do not permit Windows source/test changes, CI changes, dependencies, Firebase/Auth/login, permissions, signing, deployment, releases or billing changes. All WN-006 addenda are read-only audits only. Grok's remaining uncompleted tasks were reassigned; WN-006C is complete in PR #68.
- Preserve the existing Rust 1.100.0 + C#/.NET 10 WPF architecture and no-regression requirements.
- Android/Coconut implementation is authorized for ChatGPT only under owner message MSG-20261226-02 / AND-001; all other agents remain read-only unless separately authorized.

## 11. Required final response shape

Every phase response must end with:

- TASK / PHASE:
- DELIVERY MODE:
- BASE SHA / SOURCE SNAPSHOT:
- WORKSPACE / SOURCE ACCESS:
- EXACT FILES READ:
- EXACT FILES CHANGED OR DELIVERED:
- GIT STATUS: commit / push / PR only when verified; otherwise NOT COMMITTED / NOT PUSHED / NO PR.
- TESTS: PASS / FAIL / NOT RUN with actual evidence.
- BLOCKERS:
- NEXT OWNER COMMAND:
- ANDROID AUTHORIZATION RESPECTED: YES — ChatGPT single-writer authorization only.

The next owner command must be a single copyable command, for example START NEXT PHASE — WN-004. Do not ask multiple broad questions.