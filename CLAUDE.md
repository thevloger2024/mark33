# Claude Code — MARK 33 repository entry rules

This file is a workspace entry point, not blanket authorization to change the project.

## Mandatory first actions
1. Read `AI_TEAM_HUB.md` first.
2. Read `AGENTS.md`, `PROJECT_SAFETY_RULES.md`, `docs/AI_OWNERSHIP.md`, and the relevant plan, architecture, protocol, quality-gate and prompt files.
3. Inspect the actual local repository root, origin, current branch, `git status --short`, latest `origin/main`, open PRs and latest CI before editing.
4. Never infer that an old prompt, task row or merged PR proves a feature currently builds or works.

## Ownership boundary
- The default project workstream is the Windows Companion (C#/.NET 10 WPF + Rust core).
- Android/Coconut paths and root Android build/configuration files are frozen unless a newer explicit owner instruction clearly authorizes them. For the current autonomous Windows workstream, Android is strictly read-only.
- `shared/**`, `.github/workflows/**`, Firebase/Auth/OAuth, signing/release secrets, Class Hub, repository settings, budgets, firewall rules and production deployment are not included in the current Windows workstream.
- Preserve the existing WPF/Rust architecture, device workflows, package identity, app data and rollback path.

## Autonomous task entry
When the owner explicitly says **RUN AUTONOMOUS WINDOWS COMPLETION**, read and follow:
`docs/AI_PROMPTS/CLAUDE_AUTONOMOUS_WINDOWS_COMPLETION_PROMPT.md`

That prompt is the single execution runbook for the Windows-only portions of WN-029 through WN-038. It permits Claude to make ordinary engineering decisions inside its exact allowlist and continue through ready subtasks without repeatedly asking for non-essential product choices. It does not authorize Android edits, protected settings, destructive actions, PR merges or production releases.

Do not start the roadmap merely because this file exists. The explicit owner command is required.

## Git and workspace safety
- Work on the task branch named in the runbook; never commit directly to `main`.
- Never force-push, rewrite history, use `git reset --hard`, `git clean -fd`, blanket `git add -A`, or discard/stash unfamiliar changes.
- Inspect every modified/untracked file first. Preserve user work and caches; isolate the task in a separate worktree if the current checkout is dirty.
- Stage exact approved paths only. Open a draft PR and stop before merge.
- Do not use unrestricted permission-bypass modes. Use normal Claude Code permission controls and approve only the safe repository/build/test actions necessary for this task.
