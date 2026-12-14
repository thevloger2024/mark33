# MARK 33 — AI Agent Prompt Kit

**Repository:** `thevloger2024/mark33`  
**Project:** MARK 33 Windows Companion + Coconut Android (Android frozen).  
**Coordinator:** ChatGPT (GPT-6).  
**Owner:** final authority.

## Mandatory usage order

1. Paste/read `UNIVERSAL_AGENT_PROMPT.md`.
2. Paste/read exactly one matching task prompt below.
3. Read `PHASED_AGENT_WORKFLOW.md`.
4. Tell the agent: **START PHASE 0 — <TASK-ID>**.
5. Wait for evidence and completion report. Only then say **START NEXT PHASE — <TASK-ID>**.

Do not ask an agent to do every phase in one prompt. Each phase has a separate gate and completion evidence. No phase automatically authorizes the next.

## Agent task prompts

| Agent | Task | Prompt | Assigned report |
|---|---|---|---|
| Gemini | WN-004 — Rust core / IPC review | [GEMINI_WN-004_PROMPT.md](GEMINI_WN-004_PROMPT.md) | `agent-reviews/gemini/WN-004-rust-ipc-review.md` |
| Claude | WN-005 — WPF process lifecycle review | [CLAUDE_WN-005_PROMPT.md](CLAUDE_WN-005_PROMPT.md) | `agent-reviews/claude/WN-005-wpf-lifecycle-review.md` |
| Kimi | WN-006 — W0 test / QA coverage review | [KIMI_WN-006_PROMPT.md](KIMI_WN-006_PROMPT.md) | `agent-reviews/kimi/WN-006-w0-test-coverage-review.md` |
| Grok | WN-007 — IPC transport/security review | [GROK_WN-007_PROMPT.md](GROK_WN-007_PROMPT.md) | `agent-reviews/grok/WN-007-transport-security-review.md` |

## The phases

Read [PHASED_AGENT_WORKFLOW.md](PHASED_AGENT_WORKFLOW.md) before work:

- **Phase 0 — Repository/Git readiness:** confirm correct workspace, origin, main SHA, clean status, assigned branch and real access. No source/report edits.
- **Phase 1 — Bounded review:** inspect only that agent's allowed source files. No implementation.
- **Phase 2 — Report + changelog + PR:** create only own report and own changelog append, then push the assigned branch and open PR. If the agent cannot push, it must give one fully populated PowerShell block and complete patch for the owner to run once in VS Code.
- **Phase 3 — Review comments:** respond to coordinator feedback in own report/changelog only.
- **Phase 4 — Consolidated recommendation:** compare all four reports, prioritize findings and propose safe actions. No source edits.
- **Phase 5 — Implementation:** requires a new task, exact path allowlist, written plan and direct owner approval. Current four prompts do not authorize it.

## Git rules — read before asking the owner to run commands

- Separate AI/cloud workspaces do not automatically sync with the owner's VS Code folder.
- `git pull` downloads remote commits to the current local branch; `git push` uploads commits already present in that local branch.
- Public repo access is not the same as push access. Each AI uses its own authenticated identity.
- Never request tokens/passwords, force push, hard reset, destructive clean, blanket `git add .` or direct-main push.
- When the owner needs to run commands, send **one complete PowerShell block**, with exact branch and paths, preflight checks, commit, push and PR creation—not fragments.
- If changes exist only in the agent's cloud workspace, transfer a complete patch first. A plain `git push` from an unchanged VS Code folder will not transfer cloud-only files.

## Current permission boundary

These four agents are assigned review-only work. Each may read only its listed source scope and write only its own unique review report plus its own append-only `docs/AI_CHANGELOG.md` entry. No Windows source/tests, CI, dependencies, auth, Firebase, signing, permission, deployment or release changes.

**Android/Coconut remains frozen for all AIs until the owner explicitly unfreezes it.**

## Latest technical gate

Latest main CI run: [49237506847](https://github.com/thevloger2024/mark33/actions/runs/49237506847). Linux and Windows jobs failed at Clippy because `CoreRequest.payload` is unused and `-D warnings` treats the warning as an error. Rust unit tests were 13/13 PASS in the preceding run, but W0 remains **NOT VERIFIED**. Rust Release, .NET build, 23 fake-core scenarios and ASUS smoke remain NOT RUN in the latest failed run.
