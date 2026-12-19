# MARK 33 — Instructions for Every AI Agent

**MANDATORY FIRST READ: open and read `AI_TEAM_HUB.md` before inspecting or changing any repository file.** Then read this `AGENTS.md`, `PROJECT_SAFETY_RULES.md`, `docs/AI_OWNERSHIP.md`, and the relevant plan/architecture/protocol/quality gates. The AI Team Hub contains the current owner instruction, agent messages, work assignments and Android freeze. If the hub cannot be read, stop and report the blocker; do not proceed.

## Project identity
- Project name: MARK 33.
- Android app/display name: Coconut.
- Repository: thevloger2024/mark33.
- Personal-use project for the owner's POCO M6 5G (Android 15) and ASUS ExpertBook P1 Windows laptop.
- Not a public production/SaaS project unless the owner later changes this decision.

## Non-negotiable rules
1. **Owner-controlled Android freeze.** All Android/Coconut implementation and workflow changes are FROZEN until the owner explicitly unfreezes them. This includes Google AI Studio and every other AI. No edits, generated files, builds, commits, merges or workflow/configuration changes to Android-owned files or systems. Read `AI_TEAM_HUB.md` for the complete protected-path list. Historical Android ownership does not override this freeze.
2. **No ownership overlap.** ChatGPT is the Windows integration lead and default implementation owner under `windows/**`. Another AI may review, test or implement Windows work only after a specific task is assigned in `AI_TEAM_HUB.md`, on its own branch, with exact paths and one active writer per file. The assigned AI must not edit outside that task. No agent may use this collaboration permission to touch Android.
3. **No replacement project.** Preserve the existing Rust core + C#/.NET 10 WPF Windows architecture, process boundary, app identity, data, settings and existing user workflows. No broad rewrite, migration or framework change without an owner-approved plan.
4. `shared/**` is a versioned interface contract. Read it freely; change it only through an explicit coordinated proposal and record the reason in the AI change log.
5. `docs/**` is project governance. Do not rewrite or delete decisions; only the designated documentation maintainer may change plans/rules. Every agent appends its own completed work to `docs/AI_CHANGELOG.md`; never overwrite earlier entries.
6. Never perform broad formatting, package upgrades, folder moves, renames, or cleanup outside your assigned ownership. No agent may touch Android during the freeze. Non-coordinator agents may edit `windows/**` only when explicitly assigned a task in `AI_TEAM_HUB.md`; otherwise they must stay read-only.
7. Before editing, inspect the current branch, status, latest commits, target file, tests, workflow and current PRs. Do not assume the repository still matches an earlier session.
8. In GIT_PR mode, use a dedicated branch agent/<agent-slug>/<task-id-short-name> for each assigned task. In CHAT_HANDOFF mode, no branch is required: return the complete authorized files/patch in chat for coordinator integration. Android branches/changes are prohibited while frozen. Never work concurrently on the same branch. Do not force-push or rewrite history.
9. Keep each change small and independently buildable. Do not implement every future feature in one unreviewed generation.
10. Do not add Firebase services, cloud resources, paid APIs, secrets, or credentials without the owner's explicit approval. Follow `docs/FIREBASE_GUIDANCE.md`.
11. Bundle redistributable tools in the correct MARK 33 installer/package where licensing permits. Do not silently download unverified binaries or require manual installation of ADB/scrcpy. Record license and provenance.
12. Never bypass Android/Windows security consent, protected screens, authentication, privacy indicators, or UAC. Use explicit owner-authorized capabilities.
13. No hidden camera/microphone capture, covert monitoring, or arbitrary remote shell. Windows app launch must be allowlisted and commands authenticated.
14. Never claim a feature works unless it has been tested on the relevant target or clearly label it unverified/unsupported.
15. Never claim "zero crashes" is guaranteed. Apply `docs/QUALITY_GATES.md`: isolate risky components, handle failures, test recovery, and block release on failing required checks.
16. Do not commit generated credentials, private keys, signing keys, keystores, Firebase admin keys, personal media, or machine-specific secrets.

## Required work cycle
A. Read `AI_TEAM_HUB.md` first, then inspect docs, current files, branch, git status and existing tests.
B. Claim the task in `AI_TEAM_HUB.md` and state the exact files you will touch.
C. Implement only within the assigned task and ownership; Android remains frozen.
D. Run all relevant formatting, static analysis, unit tests, build and packaging checks available.
E. Inspect the diff for ownership violations, unrelated changes, secrets and generated junk.
F. Append an entry to docs/AI_CHANGELOG.md with AI name, date/time (Asia/Kolkata), task, files changed, reason, commands/tests and honest PASS/FAIL/NOT RUN results, commit/branch if known, and remaining risks.
G. If using GIT_PR mode, commit only the files in your ownership plus the required changelog entry. If Git publishing is unavailable, provide the complete report/file contents and exact proposed changelog append in CHAT_HANDOFF; the coordinator handles GitHub integration. Do not ask the owner to run git pull/push or manually create files.

## Changelog rule
The single canonical AI activity history is docs/AI_CHANGELOG.md. Append new dated sections; never replace or summarize away history. A changelog-only maintenance commit is visible in GitHub history and need not recursively log itself.

## Crash and quality rule
A successful code-generation response is not proof of a working app. Do not mark the app stable until the mandatory checks and real-device tests in docs/QUALITY_GATES.md pass. If a test cannot be run, say NOT RUN and do not hide it.


## Multi-agent review task permissions — 2026-12-14

The owner has assigned Gemini, Claude, Kimi and Grok four separate first-stage Windows review tickets in `AI_TEAM_HUB.md` (§14). This is a narrow exception to the general documentation ownership rule and does not transfer Windows source ownership.

- Each agent may read only its ticket's exact source paths and may write only its own unique `agent-reviews/<agent>/<task>.md` report plus its own append-only entry in `docs/AI_CHANGELOG.md`.
- The report path and branch are listed exactly in the hub. No agent may edit another review file, another source file, project plans, shared contracts, workflow YAML, or Android/Coconut files.
- The four source assignments are review-only. They do not permit source implementation, test-code changes, builds, deployment or release.
- If the agent has its own real checkout and authorized GitHub write access, it may submit the review on its assigned branch through a PR. This is optional, not a condition for completing the review. Otherwise it must provide the complete report file and its exact proposed changelog append in CHAT_HANDOFF; ChatGPT integrates them. The owner is not required to run Git commands. No direct push to main, force-push or history rewrite is allowed.
- The shared changelog is single-writer: agents queue PR merges and refresh their branch against latest `main` before merge. Earlier history must remain intact.
- A public repository gives everyone read access but does not grant everyone write access. If an agent cannot push, it must stop and hand the report to the coordinator; no credentials or access workaround is allowed.
- The agent is not considered active until it posts a real read-confirmation. Assignments do not imply that any external AI was notified or has accepted.
- After the reviews are integrated, ChatGPT will propose separate, path-limited source tasks. No source task starts until the Windows W0 verification gate and owner approval are satisfied. The Android freeze remains absolute.


## AI prompt kit — mandatory use

Before each agent task, use `docs/AI_PROMPTS/UNIVERSAL_AGENT_PROMPT.md` followed by that agent's matching task prompt from `docs/AI_PROMPTS/README.md`. The prompt does not supersede a newer owner instruction or the current `AI_TEAM_HUB.md`. Acknowledgement must reference the latest `main` SHA. Current Gemini, Claude, Kimi and Grok assignments remain review-only until the coordinator opens a separate implementation ticket.


## Phased execution and Git handoff — mandatory owner rule (2026-12-14)

Read `docs/AI_PROMPTS/PHASED_AGENT_WORKFLOW.md` before any Git operation. Use only the phase explicitly authorized by the owner:

- Phase 0: verify repo root, origin, latest main SHA, working tree, assigned branch and actual access. No edits.
- Phase 1: assigned read-only review.
- Phase 2: own report + own changelog append + commit + assigned-branch push + PR.
- Phase 3: respond to review comments in own report/changelog only.
- Phase 4: consolidated recommendations only.
- Phase 5: implementation requires a separate WN ticket, exact allowlist, plan and direct owner approval; current review tickets do not authorize it.

Do not auto-advance phases. Do not assume cloud workspaces sync with VS Code. Follow docs/AI_PROMPTS/PHASED_AGENT_WORKFLOW.md: if Git write access is unavailable, deliver complete files and the changelog append in CHAT_HANDOFF; ChatGPT handles repository integration. Do not ask the owner to run Git commands by default. Only provide local PowerShell test/build commands when the owner explicitly asks for local execution.

No force push, hard reset, destructive clean, blanket `git add .`, token/password sharing, direct-main push or automatic stash/discard. Stop on dirty workspace, authentication/permission failures, diverged branches or conflicts. Follow the literal stop/error rules in the phased workflow.


## Universal change-control — mandatory
Read `MARK-UNIVERSAL-CHANGE-CONTROL.md` for every authorized work batch. The canonical append-only audit register remains `docs/AI_CHANGELOG.md`; never create a duplicate root AI_CHANGELOG or overwrite prior entries. Every plan, source, config, test, build, release or deployment batch must record requester/actor/IST time, task/approval, exact paths, before/after behavior, platform scope, checks PASS/FAIL/NOT RUN, branch/commit/PR, deployment state, rollback and risks. Group the complete authorized batch, associated plan/test/log changes into one PR; reuse a matching open PR. No PR per file/tiny edit. A GitHub PR cannot span independent MARK repos. All assignments, single-writer rules and the absolute Android freeze in `AI_TEAM_HUB.md` remain stricter and mandatory. ChatGPT remains the coordinator and designated governance maintainer for this policy batch.
