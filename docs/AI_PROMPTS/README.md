# MARK 33 — AI Agent Copy/Paste Prompt Kit

**Repository:** [thevloger2024/mark33](https://github.com/thevloger2024/mark33)  
**Project:** MARK 33 Windows Companion + Coconut Android (Android currently frozen)  
**Prompt owner:** ChatGPT coordinator  
**Status:** Active — first-stage Windows review assignments

## How to use

For each AI session:
1. Paste `UNIVERSAL_AGENT_PROMPT.md` first.
2. Paste only that AI's matching task prompt below.
3. Ask the agent to acknowledge the repository rules and start its assigned review.
4. Do not give an agent another AI's task prompt or report path.

| Agent | Task | Prompt | Assigned report |
|---|---|---|---|
| Gemini | WN-004 — Rust core / IPC review | [GEMINI_WN-004_PROMPT.md](GEMINI_WN-004_PROMPT.md) | `agent-reviews/gemini/WN-004-rust-ipc-review.md` |
| Claude | WN-005 — WPF process lifecycle review | [CLAUDE_WN-005_PROMPT.md](CLAUDE_WN-005_PROMPT.md) | `agent-reviews/claude/WN-005-wpf-lifecycle-review.md` |
| Kimi | WN-006 — W0 test / QA review | [KIMI_WN-006_PROMPT.md](KIMI_WN-006_PROMPT.md) | `agent-reviews/kimi/WN-006-w0-test-coverage-review.md` |
| Grok | WN-007 — IPC security review | [GROK_WN-007_PROMPT.md](GROK_WN-007_PROMPT.md) | `agent-reviews/grok/WN-007-transport-security-review.md` |

Universal prompt: [UNIVERSAL_AGENT_PROMPT.md](UNIVERSAL_AGENT_PROMPT.md)

## Current execution boundary

These four assignments are **review-and-report only**. They permit reading their exact source scope and writing only the unique report plus an append-only entry in `docs/AI_CHANGELOG.md`. They do **not** permit edits to Windows source or tests, shared protocol, CI/workflow, dependencies, Android/Coconut, Firebase/Auth, signing, permissions, installation, deployment or releases.

The owner-controlled Android freeze remains absolute until a direct owner instruction unfreezes it.

## Current W0 CI evidence (2026-12-14)

- Run [49236839244](https://github.com/thevloger2024/mark33/actions/runs/49236839244) allocated Linux and Windows runners.
- Rust formatting check passed after PR #52.
- Linux Rust unit tests: **13 passed, 0 failed**.
- Clippy then failed because `CoreRequest.payload` is not read (`windows/core/src/protocol.rs:13`), and the workflow uses `-D warnings`.
- Windows verification stopped at the corresponding Rust Clippy gate for the same issue.
- The .NET build, Rust release build and WPF fake-core regression scenarios were not reached in that run. W0 is still **NOT VERIFIED**.
- No AI may silence the warning, weaken Clippy, skip the test or modify the workflow to obtain a green status. Any proposed source fix needs a separate task and coordinator/owner approval.

## Acknowledgement rule

An assignment is not started merely because this prompt was pasted. The agent must actually read the hub/rules, provide an accurate read-confirmation and submit its own report PR. Never claim another AI has read or accepted a task without observable evidence.
