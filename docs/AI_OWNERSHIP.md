# MARK 33 — AI Ownership and No-Overlap Rules


> **Current owner override (2026-12-14):** The Android implementation assignment below is **SUSPENDED**. Coconut/Android work is frozen for every AI until the owner explicitly unfreezes it. Ownership identifies the historical workspace boundary; it is not permission to work during the freeze. The mandatory first read is the root `AI_TEAM_HUB.md`.


## Current repository layout decision
The Coconut Android project was generated in the current Google AI Studio workspace layout at repository root. The owner-approved files remain there for now. This is a recorded workspace exception; it is not permission for ChatGPT to edit Android files or for Google AI Studio to edit Windows files.

## Assigned responsibilities

| Agent | Exclusive implementation ownership | Must not modify |
|---|---|---|
| Google AI Studio | Root Android workspace: app/**, settings.gradle.kts, build.gradle.kts, gradle.properties, gradle/**, gradlew, metadata.json, root THIRD_PARTY_NOTICES.md; any future android/** only after a coordinated migration | windows/**, shared/**, docs/** except appending its own AI_CHANGELOG entry, root governance |
| ChatGPT | windows/** | All Google AI Studio Android-owned files listed above, shared/**, Android app source |
| Documentation maintainer (ChatGPT) | docs/** and project governance | Platform implementation source owned by the other agent |
| Both agents | Read shared/** | Write shared/** only after a coordinated, documented proposal |

## Android / Google AI Studio contract
- Implement and maintain the native Coconut Android application in the current root workspace: app/** and its root Gradle configuration files listed above.
- Do not move the project into android/**, rename the Gradle root, or relocate generated assets unless the owner approves a separate migration plan.
- Do not edit windows/**, Windows solution/project files, Rust code, Windows scripts, installer or Windows dependencies.
- Do not edit README.md, AGENTS.md, plans/rules or shared contracts. Append only your own factual entry to docs/AI_CHANGELOG.md after a work batch.
- Use docs/ as requirements; do not implement a web/PWA/React substitute.
- Append an accurate Google AI Studio entry to docs/AI_CHANGELOG.md after each completed change batch.

## Windows / ChatGPT contract
- Implement Windows companion, tray, installer, Rust core, ADB and scrcpy orchestration only under windows/**.
- Never modify the Android root workspace or app source. Do not move, format or clean its files.
- Do not change shared protocol messages/fields without coordination.
- Documentation changes are performed by the documentation maintainer and recorded in the single AI_CHANGELOG.
- Append an accurate ChatGPT entry to docs/AI_CHANGELOG.md after each completed Windows work batch.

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
Google AI Studio must not generate, rewrite, format or delete Windows projects, installers, scripts or Windows dependencies. ChatGPT must not rewrite, format, move or delete Android app source or the current Android root workspace. Neither may clean up the other's directories.
