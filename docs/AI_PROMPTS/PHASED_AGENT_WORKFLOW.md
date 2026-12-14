# MARK 33 — Phased AI Agent Workflow and Git Handoff Rules

**Canonical repository:** `thevloger2024/mark33`  
**Current owner phase:** Gemini WN-004, Claude WN-005, Kimi WN-006 and Grok WN-007 are review-only.  
**Coordinator:** ChatGPT (GPT-6); **final approval:** project owner.  
**Android/Coconut:** FROZEN until the owner explicitly unfreezes it.

This is mandatory for every agent. Read `AI_TEAM_HUB.md` first, then `AGENTS.md`, `PROJECT_SAFETY_RULES.md`, `docs/AI_OWNERSHIP.md`, `docs/QUALITY_GATES.md`, `docs/WINDOWS_IMPLEMENTATION_PLAN.md`, this document, the Universal Prompt and your matching task prompt.

## 1. Why Git push/pull has been failing

An AI chat, Google AI Studio workspace, Claude/Kimi/Grok session and the owner's VS Code folder may be **different working environments**. A change made in one environment does not automatically appear in another.

- `git pull` downloads commits from a remote branch into the current local branch. It does not upload an AI Studio/Claude cloud workspace's unpushed files.
- `git push` uploads commits already present on the current local branch. It cannot upload files that exist only in another AI's separate workspace.
- Public GitHub read access does not guarantee write access. Each agent must use its own authenticated GitHub identity and confirm actual permissions.
- Commands outside the MARK 33 repository fail with `not a git repository`.
- A dirty working tree, missing remote, wrong branch, missing commit, rejected credentials, non-fast-forward update or merge conflict must be diagnosed—not bypassed.
- A GitHub API/connector read success or a successful fetch is not proof that the same AI can push. Only a successful push of the agent's own committed branch proves push capability.

**Hard rule:** Never say “just run git push” or “just run git pull”. Explain which environment contains the changes, which branch is involved, what the command does, and provide one complete PowerShell block tailored to the real state.

## 2. Required collaboration model

Each agent must state which workflow it uses:

**Workflow A — agent can edit and push its own Git workspace.** The agent reads latest `origin/main`, creates/uses only its assigned branch, writes only authorized paths, commits, pushes that branch and opens a PR. It reports exact branch, commit SHA, PR URL and verification.

**Workflow B — agent cannot push, but can transfer a patch.** The agent must not claim a push/PR. It supplies:
1. the complete unified patch (or complete replacement content for every authorized file);
2. exact target file paths and base commit SHA;
3. one complete PowerShell script for the owner to paste once into the VS Code terminal at the MARK 33 repo root. The script validates repo, origin, branch and clean/staged state; applies the supplied patch or uses changes already present; verifies the exact file allowlist; runs `git diff --cached --check`; commits only approved paths; pushes the assigned branch; and creates a PR with `gh` if available;
4. a clear stop condition if the patch cannot safely be transferred in one block.

**Workflow C — agent can only review, with no Git write or patch transfer.** It returns findings as text labelled NOT COMMITTED / NOT PUSHED / NO PR. The coordinator decides how to record them. It must not pretend a report exists in GitHub.

Never ask the owner to paste tokens, passwords, private keys, signing keys or credential files into a chat. Never ask to borrow another person's identity or disable account security.

## 3. Phase gates — start one phase at a time

The owner explicitly authorizes each phase, e.g. **“START PHASE 0 — WN-004”**. After completing it, stop and report evidence. Do not start the next phase automatically. The owner will say **“START NEXT PHASE — WN-004”** or name a later phase.

| Phase | Name | Allowed work | Completion evidence |
|---|---|---|---|
| 0 | Repository access and Git readiness | Read mandatory rules; identify workspace, origin, latest main SHA, working-tree state, branch and actual access. Create/use only the assigned branch. No edits. | Exact main SHA, branch, origin (no secrets), clean/dirty status, fetch result, push capability status, literal Git error if blocked. |
| 1 | Assigned technical review | Read only the source files listed in the agent ticket. Build a finding matrix/test-gap analysis. No source/test edits; no unrelated files. | Findings with file/line/function, trigger, expected/actual behavior, severity, impact and recommendation; tests labelled PASS/FAIL/NOT RUN truthfully. |
| 2 | Report, changelog and PR submission | Write only the agent's assigned report plus its own append-only changelog entry. Commit on assigned branch, push and open PR. | Both exact files in diff; branch/commit; PR URL; test evidence; no extra files. |
| 3 | Review feedback and report correction | Address coordinator/owner comments only in own report and own changelog append; no implementation. Refresh branch safely. | Updated PR diff and reply mapping every comment to action or reason. |
| 4 | Consolidated recommendation | After all four reports exist, compare findings, remove duplicates/conflicts, rank risks and propose owner decisions. No source edits. | Consolidated proposal with evidence, dependencies/order, risk, acceptance criteria and rollback. |
| 5 | Separately authorized implementation | **Not authorized by current WN-004…WN-007 prompts.** Requires a new task ID, exact file allowlist, one writer, implementation plan and direct owner approval. | Separate implementation PR, required tests, complete diff review and documented owner decision. |

Finishing a phase is not permission for the next phase. “Continue”, “next phase” or “fix it” applies only to the task/phase being discussed. If that is unclear, ask one concise question rather than editing files.

### Phase 0 — mandatory repository/Git checks

1. Confirm the workspace is the actual repository `thevloger2024/mark33`, not a ZIP, generated copy or another MARK repo.
2. Confirm the canonical `origin` points to `thevloger2024/mark33`. Do not silently change the owner's remote.
3. Fetch `origin` and identify exact `origin/main` SHA. Never rely on an old prompt's SHA.
4. Inspect `git status --short --branch` before switching/pulling. If uncommitted or staged owner changes exist, stop; never stash, discard, reset or clean them without approval.
5. Use only the exact assigned branch. Never overwrite another agent's branch or create a replacement branch over existing work.
6. Report whether this environment can read/write GitHub. Public visibility, connector reads and successful fetches do not prove push permission.
7. If fetch, branch checkout, push or PR creation fails, stop at that step and report the literal sanitized error plus the Workflow B handoff. Do not retry with another identity or ask for a token.

### Phase 0 — owner's one-paste VS Code branch setup example

The agent must substitute the exact assigned branch before giving this block to the owner. Run only in the VS Code terminal opened at the MARK 33 repository root. It aborts on a dirty tree, wrong remote or failed Git operation; it does not delete/stash owner files.

```powershell
$ErrorActionPreference = 'Stop'
$taskBranch = 'agent/REPLACE-WITH-EXACT-ASSIGNED-BRANCH'

$repoRoot = (& git rev-parse --show-toplevel 2>$null)
if ($LASTEXITCODE -ne 0 -or -not $repoRoot) { throw 'This terminal is not inside a Git repository. Open the MARK 33 folder in VS Code and retry.' }
Set-Location $repoRoot

$origin = (& git remote get-url origin)
if ($LASTEXITCODE -ne 0 -or $origin -notmatch '(github\.com[:/]thevloger2024/mark33)(\.git)?$') {
  throw "Wrong or missing origin remote. Expected thevloger2024/mark33; found: $origin"
}

$dirty = @(& git status --porcelain)
if ($LASTEXITCODE -ne 0) { throw 'Could not read Git status.' }
if ($dirty.Count -gt 0) {
  $dirty | ForEach-Object { Write-Host $_ }
  throw 'Working tree/index is not clean. Stop; do not stash, reset or discard these changes.'
}

& git fetch origin --prune
if ($LASTEXITCODE -ne 0) { throw 'git fetch failed. Stop and report the exact authentication/network error.' }

& git switch main
if ($LASTEXITCODE -ne 0) { throw 'Could not switch to local main. Do not force-switch; report the error.' }

& git pull --ff-only origin main
if ($LASTEXITCODE -ne 0) { throw 'main could not be fast-forwarded safely. Stop; do not reset or force-pull.' }

$mainSha = (& git rev-parse origin/main)
if ($LASTEXITCODE -ne 0) { throw 'Could not identify origin/main SHA.' }
Write-Host "Verified origin/main: $mainSha"

$localBranch = @(& git branch --list $taskBranch)
$remoteBranch = @(& git ls-remote --heads origin $taskBranch)
if ($LASTEXITCODE -ne 0) { throw 'Could not check the assigned remote branch.' }

if ($localBranch.Count -gt 0) {
  & git switch $taskBranch
  if ($LASTEXITCODE -ne 0) { throw 'Could not switch to the existing assigned branch.' }
  if ($remoteBranch.Count -gt 0) {
    & git pull --ff-only origin $taskBranch
    if ($LASTEXITCODE -ne 0) { throw 'Assigned branch is not a safe fast-forward. Stop; do not rebase/reset/force-push.' }
  }
}
elseif ($remoteBranch.Count -gt 0) {
  & git switch --track -c $taskBranch "origin/$taskBranch"
  if ($LASTEXITCODE -ne 0) { throw 'Could not check out the existing remote task branch.' }
}
else {
  & git switch -c $taskBranch origin/main
  if ($LASTEXITCODE -ne 0) { throw 'Could not create the assigned branch from latest origin/main.' }
}

& git merge-base --is-ancestor origin/main HEAD
if ($LASTEXITCODE -ne 0) { throw 'The assigned branch does not contain latest origin/main. Stop; coordinator must reconcile it safely.' }

Write-Host "READY — branch: $(& git branch --show-current)"
Write-Host "Repository: $repoRoot"
Write-Host "Origin: $origin"
& git status --short --branch
if ($LASTEXITCODE -ne 0) { throw 'Could not verify final branch status.' }
if (Get-Command gh -ErrorAction SilentlyContinue) {
  & gh auth status
  if ($LASTEXITCODE -ne 0) { Write-Warning 'GitHub CLI is not authenticated. Do not paste a token; use approved browser sign-in or ask the coordinator.' }
} else {
  Write-Host 'GitHub CLI (gh) is not installed. Git push may use configured Git Credential Manager browser sign-in; PR can be opened on GitHub after push.'
}
```

This is an example, not a blind command to run. The AI must verify the branch and current Git state first. If the branch diverged or the workspace is dirty, stop rather than attempting recovery.

## 4. One-paste rule when the owner must push an agent's changes

If the agent asks the owner to finish Git submission from VS Code, it must provide **one complete, fully populated PowerShell block** in that same message—never separate commands. The block must:
- verify repository root and expected origin;
- verify the exact assigned branch and safe remote state;
- show changed files and refuse any path outside the task allowlist;
- stage only explicit paths (never `git add .`);
- run `git diff --cached --check`;
- commit with exact message and push with `git push -u origin <assigned-branch>`;
- create PR with `gh pr create` if `gh` is installed/authenticated, otherwise print the exact GitHub compare URL;
- stop on any non-zero command and preserve user files.

It must explain why the owner must run it and confirm the actual files are already in the owner's VS Code workspace. If work exists only in the agent's cloud workspace, include the complete patch or safe file-transfer method in the same handoff. Asking the owner to push an unchanged local folder is prohibited.

## 5. Git failure handling

| Error / condition | Correct response | Forbidden response |
|---|---|---|
| `not a git repository` | Confirm VS Code opened the MARK 33 repo root. | Guess a path or use another MARK repo. |
| Authentication failed / permission denied | Verify the agent's own GitHub identity/write permission; use approved Git Credential Manager/browser sign-in. | Ask for PAT/password, borrow credentials or change permissions. |
| Repository not found | Check exact origin and account authorization. | Create a replacement repo or rename origin. |
| `src refspec ... does not match any` | Check assigned branch exists and contains the intended commit. | Push `main` or create a dummy commit. |
| Remote branch missing | Fetch/list branches; create assigned branch from latest main only if absent. | Pull a branch that was never pushed. |
| Non-fast-forward / diverged branch | Stop, report local and remote SHAs; coordinator reconciles. | Force-push, hard reset or rewrite history. |
| Merge conflict | Stop and list conflicted paths. | Resolve blindly with `ours/theirs` or discard changes. |
| Dirty/staged unrelated files | Stop and list exact paths. | Stash/discard, stage all, or include another agent's files. |
| Cloud workspace differs from VS Code | Supply full patch and one paste-ready PowerShell handoff; state no remote push occurred. | Claim plain `git push` transfers cloud-only files. |

Never use `git push --force`, `git reset --hard`, `git clean -fd`, blanket `git add .`, or unreviewed recovery commands.

## 6. Current agents and boundaries

- **Gemini / WN-004:** Rust parser and JSON Lines service review.
- **Claude / WN-005:** WPF child-process lifecycle review.
- **Kimi / WN-006:** W0 regression tests and `verify.ps1` QA review.
- **Grok / WN-007:** local IPC transport and security review.

Each reads only its own source scope. During Phases 2/3, its only writes are its unique report and own append-only changelog entry. No other reports or Windows source/test implementation may be edited.

## 7. Current technical gate

Latest checked main run [49237506847](https://github.com/thevloger2024/mark33/actions/runs/49237506847): Linux and Windows runners started, but both jobs failed at Clippy because `CoreRequest.payload` in `windows/core/src/protocol.rs` is unused and `-D warnings` is enabled. The preceding Rust test step passed 13/13 in run #49236839244; that is not a whole-project PASS. Rust Release, full .NET build, 23 WPF fake-core scenarios and ASUS smoke remain NOT RUN in the latest failed run. **W0 remains NOT VERIFIED.**

The four current tasks may report this finding, not fix it. After all reports are reviewed, the coordinator may propose a narrow, owner-approved remediation ticket. Only separate direct owner approval authorizes implementation.

## 8. Phase completion checklist

Every phase response must include task ID/phase, exact main SHA, actual workspace and branch, exact files read/changed, literal sanitized Git results/errors, tests PASS/FAIL/NOT RUN, commit SHA/PR only if verified, and Android freeze respected: YES. Do not mark an agent active, report merged, push successful or phase complete without observable evidence.


### Required shape of the one-paste publish block

The agent must return a **fully populated** version of this script only after it has confirmed the actual report/changelog changes are present in the owner's local working tree. Replace every example value and path; do not send this template with placeholders to the owner.

```powershell
$ErrorActionPreference = 'Stop'
$taskBranch = 'agent/REPLACE-WITH-EXACT-ASSIGNED-BRANCH'
$allowedPaths = @(
  'agent-reviews/REPLACE-WITH-OWN-REPORT.md',
  'docs/AI_CHANGELOG.md'
)
$commitMessage = 'review(mark33): REPLACE-WITH-TASK-ID short topic'
$prTitle = 'review(mark33): REPLACE-WITH-TASK-ID short topic'
$prBody = 'Task ID, read confirmation, base SHA, exact files, findings, tests PASS/FAIL/NOT RUN, Android freeze respected: YES.'

$repoRoot = (& git rev-parse --show-toplevel 2>$null)
if ($LASTEXITCODE -ne 0 -or -not $repoRoot) { throw 'Not inside the MARK 33 Git repository.' }
Set-Location $repoRoot
$origin = (& git remote get-url origin)
if ($LASTEXITCODE -ne 0 -or $origin -notmatch '(github\.com[:/]thevloger2024/mark33)(\.git)?$') { throw "Unexpected origin: $origin" }
$currentBranch = (& git branch --show-current)
if ($LASTEXITCODE -ne 0 -or $currentBranch -ne $taskBranch) { throw "Wrong branch. Expected $taskBranch; found $currentBranch" }

$dirtyPaths = @(
  (& git diff --name-only)
  (& git diff --cached --name-only)
  (& git ls-files --others --exclude-standard)
) | Where-Object { $_ } | Sort-Object -Unique
$unexpected = @($dirtyPaths | Where-Object { $_ -notin $allowedPaths })
if ($unexpected.Count -gt 0) {
  $unexpected | ForEach-Object { Write-Host "UNEXPECTED: $_" }
  throw 'Changes outside the task allowlist exist. Nothing was staged or pushed.'
}

& git fetch origin --prune
if ($LASTEXITCODE -ne 0) { throw 'Fetch failed. Stop and report the exact error.' }

$committedPaths = @(& git diff --name-only origin/main...HEAD) | Where-Object { $_ } | Sort-Object -Unique
$unexpectedCommitted = @($committedPaths | Where-Object { $_ -notin $allowedPaths })
if ($unexpectedCommitted.Count -gt 0) {
  $unexpectedCommitted | ForEach-Object { Write-Host "COMMITTED OUTSIDE ALLOWLIST: $_" }
  throw 'Existing branch commits contain files outside the task allowlist. Nothing was pushed.'
}

& git merge-base --is-ancestor origin/main HEAD
if ($LASTEXITCODE -ne 0) { throw 'This branch does not contain current origin/main. Stop; no automatic rebase/reset.' }

if ($dirtyPaths.Count -gt 0) {
  & git add -- $allowedPaths
  if ($LASTEXITCODE -ne 0) { throw 'Could not stage the allowlisted files.' }
  $staged = @(& git diff --cached --name-only)
  $unexpectedStaged = @($staged | Where-Object { $_ -notin $allowedPaths })
  if ($unexpectedStaged.Count -gt 0) { throw 'Unexpected staged file detected; stop.' }
  if ($staged.Count -eq 0) { throw 'No allowlisted changes were staged.' }
  & git diff --cached --check
  if ($LASTEXITCODE -ne 0) { throw 'git diff --cached --check failed; do not commit.' }
  & git diff --cached --stat
  & git commit -m $commitMessage
  if ($LASTEXITCODE -ne 0) { throw 'Commit failed. Stop and report the exact error.' }
}

& git push -u origin $taskBranch
if ($LASTEXITCODE -ne 0) { throw 'Push failed. Do not force-push; report exact error.' }

if (Get-Command gh -ErrorAction SilentlyContinue) {
  & gh auth status
  if ($LASTEXITCODE -eq 0) {
    & gh pr view $taskBranch --json url
    if ($LASTEXITCODE -ne 0) {
      & gh pr create --base main --head $taskBranch --title $prTitle --body $prBody
      if ($LASTEXITCODE -ne 0) { throw 'Push succeeded but PR creation failed. Report push and PR status separately.' }
    }
  } else {
    Write-Host 'Push succeeded. gh is not authenticated; open the PR manually in GitHub.'
    Write-Host "https://github.com/thevloger2024/mark33/compare/main...$taskBranch?expand=1"
  }
} else {
  Write-Host 'Push succeeded. gh is not installed; open the PR manually in GitHub.'
  Write-Host "https://github.com/thevloger2024/mark33/compare/main...$taskBranch?expand=1"
}
```

This publish script assumes the owner already has the actual changes in this repo and has approved submitting exactly the allowlisted files. If the code/report changes are only in another AI's cloud workspace, the AI must deliver/apply the complete patch first. The script does not download cloud-only files.
