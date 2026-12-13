# MARK 33 — AI Ownership and No-Overlap Rules

## Assigned responsibilities

| Agent | Exclusive implementation ownership | Must not modify |
|---|---|---|
| Google AI Studio | android/** | windows/**, root build config, shared/** contracts |
| ChatGPT | windows/** | android/** |
| Project documentation maintainer (ChatGPT in this planning stage) | docs/** and root governance | Platform source owned by the other agent |
| Both agents | Read shared/** | Write shared/** only after a coordinated, documented change proposal |

## Android / Google AI Studio contract
- Implement native Android Kotlin + Jetpack Compose only under android/.
- Use the documents in docs/ as requirements, not as permission to edit Windows code.
- Do not create a web/PWA/React substitute.
- Do not rename packages, move folders or change shared protocol structures without recording a proposal.
- Append an accurate Google AI Studio entry to docs/AI_CHANGELOG.md after each completed change batch.

## Windows / ChatGPT contract
- Implement Windows companion, tray, installer, ADB and scrcpy orchestration only under windows/.
- Never modify android/**. If an Android interface change is necessary, propose it in a separate request and update the shared contract only after coordination.
- Append an accurate ChatGPT entry to docs/AI_CHANGELOG.md after each completed change batch.

## Branch and merge rules
- Google AI Studio branch: agent/google-ai-studio/<task>.
- ChatGPT branch: agent/chatgpt/<task>.
- Do not allow simultaneous writes to the same branch or same file.
- Never force-push. Do not merge another agent's branch without reviewing the diff and running tests.
- Each PR/merge description must list changed files, tests and residual risks.
- The central changelog is sequentially appended by one agent at a time to avoid conflicts.

## Cross-agent interface
The only approved cross-platform code interface is shared/contracts/. It contains the protocol version, message names, required fields, capabilities and error codes. Both platforms must implement the same contract. An interface change requires:
1. A short proposal explaining compatibility impact.
2. Review/approval by the owner.
3. A versioned schema update.
4. Coordinated Android/Windows implementation and tests.

## No interference
Google AI Studio must not generate, rewrite, format or delete Windows projects, installers, scripts, documentation ownership files or shared contracts. ChatGPT must not rewrite, format or delete Android sources. Neither may "clean up" the other's directories.
