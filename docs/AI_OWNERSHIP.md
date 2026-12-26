# MARK 33 — AI Ownership and No-Overlap Rules


> **Current owner override (2026-12-26):** The owner directly unfreezes Coconut/Android and assigns ChatGPT the active cross-platform completion effort. The former 2026-12-14 freeze is superseded. ChatGPT is the single active Android writer on the task/branch recorded in `AI_TEAM_HUB.md`; Google AI Studio remains the historical workspace generator but must not write concurrently.


## Current repository layout decision
The owner-approved files remain there for now. Android work is now authorized only for ChatGPT's current completion task/branch in `AI_TEAM_HUB.md`; the existing root layout must not be migrated. Other agents must not write overlapping Android paths.

## Assigned responsibilities

| Agent | Exclusive implementation ownership | Must not modify |
|---|---|---|
| Google AI Studio | Historical Android workspace generation; no active writes during ChatGPT's current completion assignment | Android files in the current ChatGPT task; unassigned Windows files; shared contracts/root governance |
| ChatGPT | `windows/**` plus owner-authorized Android completion work on the dedicated branch/task in `AI_TEAM_HUB.md` | Uncoordinated `shared/**` schema changes, other MARK repos, Android work outside the active owner-authorized task |
| Documentation maintainer (ChatGPT) | docs/** and project governance | Platform implementation source owned by the other agent |
| Both agents | Read shared/** | Write shared/** only after a coordinated, documented proposal |

## Android / Google AI Studio contract — historical workspace; ChatGPT currently assigned

- The owner directly authorized ChatGPT to resume Android implementation and release-readiness work on 2026-12-26.
- The active writer and exact branch/task are recorded in `AI_TEAM_HUB.md`; no parallel Google AI Studio edits may touch the same Android paths.
- Android source remains in the current root `app/**` workspace. Do not migrate it to another folder or replace the native Kotlin/Compose architecture.
- Preserve package identity, existing Debug update identity when the local owner key exists, preferences and user data. Release signing must use an owner-controlled external key only.
- Do not alter Firebase/Auth, cloud services, Class Hub deployment or existing auth flows unless separately approved.
- Google AI Studio can provide read-only reviews or separately assigned non-overlapping work only after a task is recorded in `AI_TEAM_HUB.md`.

## Windows / ChatGPT contract
- ChatGPT is the Windows integration lead and default implementation owner under `windows/**`, and the active cross-platform completion coordinator for the owner-authorized Android task.
- Other AIs may contribute code, tests or reviews only for an exact task assigned in `AI_TEAM_HUB.md`, on a dedicated branch, with one active writer per file.
- Modify Android source only within the current owner-authorized completion task/branch; do not move, format or clean unrelated Android files.
- Do not change shared protocol messages/fields without a coordinated proposal and owner approval.
- Documentation changes are performed by the documentation maintainer and recorded in the single `AI_CHANGELOG`.
- Every agent appends an accurate entry to `docs/AI_CHANGELOG.md` after each completed batch.

## Branch and merge rules
- Google AI Studio branch: agent/google-ai-studio/<task>.
- ChatGPT branch: agent/chatgpt/<task>.
- Do not allow simultaneous writes to the same branch or file.
- Never force-push. Do not merge another agent's branch without reviewing the diff and running tests.
- Each PR/merge description must list changed files, tests and residual risks.
- The central changelog is sequentially appended by one agent at a time to avoid conflicts.

## Cross-agent interface
The only approved cross-platform code interface is shared/contracts/ plus docs/SHARED_PROTOCOL.md. It contains the protocol version, message names, required fields, capabilities and error codes. Both platforms must implement the same contract. An interface change requires:
1. A short proposal explaining compatibility impact.
2. Review/approval by the owner.
3. A versioned schema update.
4. Coordinated Android/Windows implementation and tests.


## Cross-agent Windows assistance — current approval boundary

- ChatGPT remains the Windows integration lead and default implementation owner for `windows/**`.
- Google AI Studio, Gemini, Claude, Copilot or another AI may help with a Windows task only when the task is explicitly assigned by the coordinator in `AI_TEAM_HUB.md`. The ticket must name the agent, exact files, branch, acceptance tests and reviewer.
- The assigned agent may work only on its ticket and may not overlap an active writer. It must use a dedicated branch and open a PR; no direct pushes to `main`.
- Other agents may provide read-only reviews without a code assignment. They must record their findings as a message in the hub or in the assigned PR.
- Every completed batch must list every exact file in `docs/AI_CHANGELOG.md`, including documentation, tests and generated artifacts, and report PASS / FAIL / NOT RUN honestly.
These historical review permissions remain narrow. They do not grant overlapping source writes. The current Android unfreeze is only the ChatGPT task recorded in `AI_TEAM_HUB.md`; any separate AI assignment must identify distinct exact files and acceptance tests.

## No interference
ChatGPT may edit the current Android root workspace only under the owner-authorized completion task/branch. All other agents remain read-only unless explicitly assigned non-overlapping files.


## Multi-agent allocation — 2026-12-14 owner request

The following first-stage role assignments are now recorded in `AI_TEAM_HUB.md` (§14). They are deliberately non-overlapping and review-only:

| Agent | Responsibility | Source paths allowed for review | Unique report write path |
|---|---|---|---|
| Gemini | Rust core / IPC | `windows/core/src/protocol.rs`, `windows/core/src/service.rs` | `agent-reviews/gemini/WN-004-rust-ipc-review.md` |
| Claude | WPF process lifecycle | `windows/src/Mark33.Windows.App/Services/CoreEngineClient.cs`, `windows/src/Mark33.Windows.App/Services/CoreProtocolModels.cs` | `agent-reviews/claude/WN-005-wpf-lifecycle-review.md` |
| Kimi | W0 test / QA coverage | `windows/tests/Mark33.Windows.Tests/Program.cs`, `windows/tests/Mark33.Windows.Tests/Mark33.Windows.Tests.csproj`, `windows/scripts/verify.ps1` | `agent-reviews/kimi/WN-006-w0-test-coverage-review.md` |
| Grok | IPC transport / security | `windows/core/src/main.rs`, `windows/src/Mark33.Windows.App/Services/BoundedJsonLineReader.cs`, `windows/src/Mark33.Windows.App/Services/BoundedJsonBufferWriter.cs` | `agent-reviews/grok/WN-007-transport-security-review.md` |

These four tasks authorize reading the listed source files only. They do not grant implementation rights under `windows/**`. Each agent's only permitted writes are its exact report path and an append-only entry in `docs/AI_CHANGELOG.md`; branch and PR requirements remain mandatory. Source implementation is a later, separately approved phase after W0 verification. ChatGPT remains the Windows integration lead. Android/Coconut is still frozen for all agents.

## Chat-first delivery fallback — owner instruction 2026-12-14

- Git branch/PR is the preferred publication path only for an AI that has its own actual MARK 33 checkout and authorized write access.
- A separate AI chat/cloud workspace must not be forced to use git pull/push or be treated as blocked because it cannot push.
- For review tasks, the fallback deliverable is the complete assigned report plus the exact proposed append-only AI_CHANGELOG section, returned as attachments or full chat content using docs/AI_PROMPTS/CHAT_HANDOFF_TEMPLATE.md.
- For a separately approved implementation task, the fallback is the complete patch or exact changed-file contents plus test evidence; source changes remain prohibited until the direct owner-approved task exists.
- The owner forwards the output to ChatGPT. ChatGPT verifies it, integrates the files on a dedicated coordinator branch, updates the canonical changelog and opens a PR.
- No AI may claim a commit, push, PR or merge in CHAT_HANDOFF mode. The output remains NOT COMMITTED / NOT PUSHED / NO PR until coordinator integration is verified.
- The owner must not be asked to run git pull/push, create branches, stage files, resolve conflicts or manually reconstruct an AI report as the normal delivery process.

## Current single-writer record — 2026-12-26

The owner asked ChatGPT to re-check all Coconut source, fix defects and complete all environments/workflows. ChatGPT is the active single writer for `agent/chatgpt/release-readiness-2026-12-26` and follow-up ChatGPT branches listed in the Team Hub. No other agent should push Android source to that branch or overlapping files.
