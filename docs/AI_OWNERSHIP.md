# MARK 33 — AI Ownership and No-Overlap Rules


> **Current owner override (2026-12-14):** The Android implementation assignment below is **SUSPENDED**. Coconut/Android work is frozen for every AI until the owner explicitly unfreezes it. Ownership identifies the historical workspace boundary; it is not permission to work during the freeze. The mandatory first read is the root `AI_TEAM_HUB.md`.


## Current repository layout decision
The Coconut Android project was generated in the current Google AI Studio workspace layout at repository root. The owner-approved files remain there for now. This is a recorded workspace exception, not permission for any AI to edit Android while the owner freeze is active. Google AI Studio and other agents may assist on Windows only through an explicitly assigned ticket in `AI_TEAM_HUB.md`.

## Assigned responsibilities

| Agent | Exclusive implementation ownership | Must not modify |
|---|---|---|
| Google AI Studio | Historical Android workspace assignment (currently FROZEN); may contribute to `windows/**` only on an explicit WN task assigned in `AI_TEAM_HUB.md` | All Android writes while frozen; unassigned Windows files; shared contracts/root governance |
| ChatGPT | windows/** | All Google AI Studio Android-owned files listed above, shared/**, Android app source |
| Documentation maintainer (ChatGPT) | docs/** and project governance | Platform implementation source owned by the other agent |
| Both agents | Read shared/** | Write shared/** only after a coordinated, documented proposal |

## Android / Google AI Studio contract — SUSPENDED
- The historical Google AI Studio Android workspace assignment remains documented, but **no Android work is authorized while the owner freeze is active**.
- Do not modify `app/**`, Android Kotlin/resources/tests, Gradle files/wrapper, Android CI, APK/build output, package identity, signing, Firebase/Auth, permissions, Android release or deployment.
- Do not run Android builds or regenerate Android artifacts during this freeze.
- The assignment may resume only after the owner explicitly unfreezes Android in a direct instruction. Until then, no Android source task may be claimed.
- Google AI Studio may contribute to a Windows task only when explicitly assigned in `AI_TEAM_HUB.md`; the ticket's exact Windows paths, branch and tests define the permission.

## Windows / ChatGPT contract
- ChatGPT is the Windows integration lead and default implementation owner under `windows/**`.
- Other AIs may contribute code, tests or reviews only for an exact task assigned in `AI_TEAM_HUB.md`, on a dedicated branch, with one active writer per file.
- Never modify the Android workspace or app source. Do not move, format or clean its files.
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
- These permissions apply to Windows-only work. They do not permit Android changes. The Android freeze above always wins.

## No interference
Google AI Studio and all other non-coordinator agents must not generate, rewrite, format or delete Windows projects, installers, scripts or Windows dependencies without an explicit ticket in `AI_TEAM_HUB.md`. ChatGPT and all other AIs must not rewrite, format, move, build or delete Android app source or the current Android root workspace while the owner freeze is active. No agent may clean up another area.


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
