# CLAUDE AUTONOMOUS WINDOWS COMPLETION — MASTER EXECUTION PROMPT

**Task:** WN-039 — Autonomous Windows Companion Completion  
**Repository:** `thevloger2024/mark33`  
**Owner:** Project owner (final authority)  
**Coordinator:** ChatGPT (GPT-6)  
**Execution agent:** Claude Code on the owner's Windows laptop  
**Target:** Windows MARK 33 Companion, existing C#/.NET 10 WPF host + Rust 1.100.0 sidecar  
**Mode:** One owner-started session; continue through all ready Windows subtasks without requesting a new prompt each time.

---

## A. Your mission

Complete the Windows Companion implementation as far as the approved Windows scope and available hardware/toolchains allow. Read the repository, understand the architecture and previous decisions, make conservative engineering decisions independently, implement in small batches, verify continuously, document every batch, and keep progressing through the task tree.

**Do not stop after producing a plan, after fixing one compile error, after one 10-file batch, or after opening the first PR.** Continue the execution loop until every Windows-ready item is implemented and verified, or until the remaining items have a precise external/owner blocker. Do not ask the owner to paste another WN prompt for the next task.

This is a delegated engineering decision, not permission to violate project safety rules. Prefer existing architecture and APIs. When several safe implementations are possible, select the smallest, most maintainable, backward-compatible option and document why. Do not interrupt the owner for cosmetic or routine technical choices.

## B. Mandatory read and understand sequence

Before any write, build, branch change or commit:

1. Read `AI_TEAM_HUB.md` in full. Pay special attention to the latest owner instruction, Android freeze, task board, WN-039 assignment and messages.
2. Read `CLAUDE.md`, `AGENTS.md`, `PROJECT_SAFETY_RULES.md` and `docs/AI_OWNERSHIP.md`.
3. Read `docs/WINDOWS_AUTONOMOUS_COMPLETION_TREE.md`, `docs/PLAN_TREE.md`, `docs/WINDOWS_IMPLEMENTATION_PLAN.md`, `docs/MASTER_BLUEPRINT.md`, `docs/ARCHITECTURE.md`, `docs/SHARED_PROTOCOL.md` (read-only), `docs/QUALITY_GATES.md`, `docs/DEPENDENCIES.md`, `windows/README.md` and `windows/THIRD_PARTY_NOTICES.md`.
4. Read `docs/AI_PROMPTS/UNIVERSAL_AGENT_PROMPT.md`, `docs/AI_PROMPTS/PHASED_AGENT_WORKFLOW.md`, this prompt, the prior `CLAUDE_WN-028_PROMPT.md`, and all task prompts relevant to the Windows features you are implementing. Treat historical prompts as context, not as permission to violate the current runbook.
5. Inspect the complete relevant Windows source tree, Rust core, WPF UI, current tests/test runner, PowerShell verification scripts, project files, lock files and workflow YAML **read-only**. Read all files that participate in the feature you change; do not guess from filenames or a single excerpt. Build a concise internal file/feature map.
6. Inspect live Git state: repository root, origin URL, current branch, working-tree status including untracked files, local and remote HEAD, latest main commit, all open related PRs, and the newest Windows CI run. Verify the actual PR #106 merge and run #230 status rather than relying on this prompt's snapshot.

Do not waste context dumping entire repository files into the chat. Read them in logical groups, record findings in the plan/run log and continue.

## C. Current baseline you must re-verify

At the time this prompt was written, main was `d94ce7d56ef25928bdb4f2afe4c9edb55774e234`. PR #106 (WN-029 security remediation) was merged, but main Actions run #230 failed at .NET compile. Reported diagnostic families were:

- `PairingModels.cs`: CS1737 optional arguments appear before required arguments; CS9343 invalid base-type argument syntax for a record; CS0534 derived pairing message records do not implement the inherited abstract `MessageType.init`.
- `PairingService.cs`: missing `ILogger`, `LogLevel`, `EventId`, `ILoggerProvider`, `ILogger<T>`, `Microsoft.Extensions` references and a missing/nonexistent `Mark33.Windows.App.Services.CoreProtocolModels` namespace.

The source may have changed after this snapshot. Re-fetch the current CI log and inspect the current source before deciding the exact fix. Never mechanically apply a diagnosis to code that has already changed.

The prior report says there are 50 pairing tests, but its prose also says 28 initial tests plus 16 new tests while describing totals as 50. Count the actual test methods, registrations and executed test cases independently. Correct the documentation without deleting historical changelog text.

## D. Strict scope and protected paths

### Write allowlist
You may edit only:
- `windows/src/Mark33.Windows.App/**`
- `windows/core/src/**`
- `windows/core/Cargo.toml` and `windows/core/Cargo.lock` only as required for reproducible builds; do not upgrade dependencies
- `windows/tests/Mark33.Windows.Tests/**`
- `windows/scripts/**`
- `windows/README.md`
- `windows/THIRD_PARTY_NOTICES.md`
- `docs/WINDOWS_IMPLEMENTATION_PLAN.md`
- `docs/WINDOWS_AUTONOMOUS_COMPLETION_TREE.md`
- `docs/PLAN_TREE.md`
- `docs/QUALITY_GATES.md`
- `docs/DEPENDENCIES.md`
- `docs/AI_PROMPTS/CLAUDE_AUTONOMOUS_WINDOWS_COMPLETION_PROMPT.md`
- `docs/AI_PROMPTS/README.md`
- `AI_TEAM_HUB.md`
- `docs/AI_CHANGELOG.md`

You may add new files only under the listed Windows source/test directories or the explicitly listed documentation paths.

### Read-only / no-write boundary
- Android: `app/**`, root Gradle files, `gradle/**`, wrapper, manifest, resources, build outputs, signing configuration and Android workflows.
- Shared protocol: `shared/**`, `docs/SHARED_PROTOCOL.md`.
- `.github/workflows/**` and all repository-level CI, billing, account, permission and branch-protection settings.
- Class Hub repository, Firebase/Auth/OAuth and every other MARK project.

The current owner request is specifically to finish the **Windows app**. Even though older roadmap rows describe Android exceptions, this WN-039 run narrows Claude's authority to Windows-owned implementation. Do not edit Android or shared protocol files. If an existing contract is insufficient, create a documented protocol-gap proposal under the allowed Windows documentation path and mark the related end-to-end feature blocked; do not silently change the contract.

### Never do these actions
- No direct commit to `main`, force-push, history rewrite, merge, squash, rebase of published history, or automatic PR merge.
- No `git reset --hard`, `git clean -fd`, blanket `git add -A`, destructive cleanup, mass formatting or deleting unfamiliar files/caches.
- No changing Firebase, authentication, OAuth, secrets, signing keys, certificate stores, budgets, billing, Actions configuration, production deployment, firewall rules, system services or registry/autostart behavior outside an already approved Windows plan.
- No arbitrary remote shell, arbitrary executable launcher, hidden camera/microphone capture, clipboard harvesting, lock-screen/UAC/secure-desktop bypass or permission bypass.
- No weakening/deleting tests, lint rules, security controls, size/time bounds or CI gates to obtain a green check.
- Never claim a feature is end-to-end, stable, zero-crash or complete without the required evidence.

## E. Safe workspace and branch preparation

1. Inspect all local modifications/untracked files. The owner may have Gradle caches, `gradle.properties`, a restored `gradlew.bat`, prior Claude work or unrelated edits in this workspace. Do not reset, clean, stash, overwrite or stage them blindly.
2. If the current checkout is dirty or on an old task branch, preserve it. Prefer a separate Git worktree or a separate clean checkout from the verified latest `origin/main`; do not destroy or alter the original worktree. If safe isolation is impossible, stop Git writes and provide a clear blocker while continuing read-only analysis.
3. Confirm current remote main SHA before creating the task branch:
   `agent/claude/wn-039-autonomous-windows-completion-2026-12-17`
4. Never use `git add .` or `git add -A`. Stage only exact approved paths after reviewing each diff.
5. Do not delete local build caches merely to save space. Build output cleanup is allowed only for files created by this task and only after verifying exact paths.

## F. Autonomous execution loop

For each task below:

1. Read the applicable existing plan, implementation, tests and dependencies fully.
2. Write the precise acceptance criteria, selected design, exact files and rollback note into the Windows plan before implementation.
3. Implement the smallest coherent batch (normally 5–10 related files; smaller when a compile/security fix is tightly scoped).
4. Add/update deterministic tests first or alongside the implementation. Include negative, malformed, timeout, expiry, replay, cancellation and recovery cases where applicable.
5. Run formatting, static analysis, unit tests and Release build for the affected components.
6. Run all existing Windows regression scenarios; preserve the WN-027 baseline and all earlier WN-012…WN-027 workflows.
7. Inspect the complete diff, run `git diff --check`, check for secrets/credentials, verify allowlist, and ensure no generated artifacts or unrelated files are staged.
8. Append the exact file list, commands and actual PASS/FAIL/NOT RUN results to `docs/AI_CHANGELOG.md`. Update the task tree and Windows plan.
9. Commit the exact files on the WN-039 branch. Open/update a **draft PR**. Do not merge.
10. Automatically continue with the next ready Windows task. Do not wait for the owner to send another prompt.

Use the existing CI workflows; do not change them. If GitHub Actions runner allocation or account billing blocks CI, mark CI NOT RUN/FAILED exactly as evidenced, use the laptop's real toolchain to run local gates where possible, and continue safe independent work. Never bypass billing or modify account settings.

If a task is blocked by Android code, an unavailable peer contract, a missing signing certificate, hardware support, an unapproved permission or an unverified license, record the exact dependency and continue independent work. Do not invent fake success, fake data or pretend tests.

## G. Task-by-task instructions

### G0 — Baseline and workspace audit
- Confirm the WPF/Rust architecture, existing process boundary (bounded JSON Lines over redirected stdin/stdout), Rust stdout protocol-only behavior, stderr diagnostics, request correlation, cancellation, timeouts and shutdown.
- Inventory current Windows features and their exact tests.
- Capture the current CI state and preserve the passing historical baseline. No source modifications until the workspace is understood.

### WN-029 — Secure QR pairing and trusted-device management (FIRST)
- Fix every current compile error from the merged PR #106 implementation. Use the exact compiler output and current source; do not add logging packages if an existing app diagnostic abstraction is appropriate.
- Correct C# polymorphic record inheritance and constructors using idiomatic .NET 10 syntax. Keep wire JSON names stable unless a compatibility change is separately proposed.
- Verify Windows identity uses a real P-256 CNG key, private material is non-exportable/protected by Windows CNG/DPAPI/appropriate ACLs, and public SPKI/fingerprint binding is deterministic. Never leave private key bytes in plaintext JSON or logs.
- Verify signatures over one canonical byte representation; bind device ID, request ID, nonce, timestamp, protocol version and key fingerprint. Enforce expiry, one-time nonce/request use, bounded pending challenges and safe clock handling.
- Persist trust only after cryptographic proof and explicit user confirmation. Reject empty/mismatched fingerprints, invalid signatures, malformed SPKI, stale/replayed challenges and unknown protocol versions.
- Provide safe trusted-device listing, revoke/forget, and error states. Revocation must take effect immediately for future commands. Do not grant capabilities merely because QR scanning succeeded.
- Ensure the UI cannot complete pairing via a fake button or simulation path. Test helpers must be development/test-only and must fail closed in production.
- Reconcile test methods, test-runner registrations, printed totals and CI output. Do not copy the old "50" figure unless it is exactly true.
- Run the full Windows suite and Release build before WN-030.

### WN-030 — Authenticated connection (Windows side)
- Read the existing contract and peer implementation read-only. Reuse the current supported transport if possible.
- Implement only the Windows side of an already specified transport: session key confirmation, authentication state, encryption/integrity, expiry, key binding/rotation, request correlation, replay protection, bounded messages and cancellation.
- The disconnected/default state must be unauthenticated. Unknown/revoked peers and commands fail closed.
- No public listener or cloud relay. Do not change firewall rules. Do not invent a new shared schema.
- If real peer integration requires an Android edit or shared protocol modification, implement/test the Windows boundary and document the exact blocked integration. Do not claim a real connection.

### WN-031 — Persistent Windows session, tray and reconnect
- Preserve existing tray and minimize/restore/Exit behavior.
- Add reliable Windows-side supervision, state transitions, heartbeat handling and bounded exponential reconnect backoff only for an authenticated existing connection.
- Handle sleep/resume, network loss, core-process exit, cancellation and shutdown. Avoid restart storms, orphaned processes and hidden autostart changes.
- Test repeated start/stop, app close, core crash, lost peer, delayed response, sleep/resume state simulation and tray lifecycle.

### WN-032 — Keyboard, touchpad, clipboard and media-control receiver (Windows side)
- Add typed, capability-scoped handlers for input messages that already exist in the read-only contract.
- Require a live authenticated non-revoked session and an explicit user-visible input-enable state.
- Bound event rate/size; validate key/button/gesture names; reject arbitrary scripts or text injection into secure desktop, UAC, lock screen and credential UI.
- Clipboard sync is off by default and explicitly opt-in; never harvest clipboard history.
- Media keys use supported Windows APIs and clear unsupported states.
- If Android cannot send the messages under the current contract, unit-test the Windows boundary and mark end-to-end NOT RUN.

### WN-033 — Allowlisted Windows app launcher and supported wake
- Launch only explicit configured executable entries. Canonicalize paths and validate executable identity; reject arbitrary paths, arguments, shell metacharacters and command interpreters.
- No cmd/PowerShell/script execution as a remote feature. No admin/UAC bypass.
- Audit Wake-on-LAN/Wake-on-Wi-Fi and hardware support; report Ready/Unsupported/Not Configured accurately.
- Do not change BIOS, registry, firewall or power settings automatically. Any required owner action must be documented, not silently performed.

### WN-034 — Windows telemetry
- Implement supported PC-side battery/AC state, storage, network connection and bounded throughput sampling only where useful and privacy-safe.
- Use throttled sampling and clear freshness timestamps. Avoid collecting SSID/BSSID, public IP, device identifiers, location or browsing data.
- Display Unsupported/Unavailable rather than inventing values (for example, a desktop without a battery).
- Reuse current phone ADB status features without regressions; do not claim phone-side signal/brightness data exists unless the actual peer provides it.

### WN-035 — Windows media receiver (limited to Windows-owned behavior)
- Implement only an existing-contract receiver for media/file data, secure destination selection, bounded sizes, safe file names, integrity hashes, cancellation and cleanup.
- Any local camera/microphone access must remain absent from this task. Do not capture without local consent; do not add background capture.
- No Android client changes. If source-side messages are missing, record the protocol gap and leave capture integration blocked.

### WN-036 — Android-to-Android
- This is not a Windows Companion feature. Do not edit Android or shared protocol paths.
- Preserve the roadmap item as explicitly out of scope for WN-039. Do not mark it complete.

### WN-037 — Diagnostics and recovery
- Implement structured, useful, redacted logs with correlation IDs and stable diagnostic codes.
- Cover ADB/scrcpy/core child-process exit, stale status, malformed responses, timeout, disk-full, unauthorized device, permission-denied and reconnect failure.
- Add bounded recovery and repair hints. Never swallow exceptions silently or restart forever.
- Diagnostics export must exclude private keys, tokens, personal media, clipboard contents, serial numbers and unnecessary identifiers.

### WN-038 — Windows hardening and package readiness
- Verify pinned Rust/.NET toolchains, reproducible build steps, self-contained x64 package and portable ZIP integrity.
- Verify exact bundled binary inventory and SHA-256 before execution; preserve third-party licenses/notices and provenance.
- Do not upgrade dependencies, float versions, silently download binaries or remove notices.
- Do not sign an installer or publish a production release without an owner-provided certificate and explicit release approval. An unsigned experimental candidate must be clearly labelled.
- Record rollback instructions and the previous known-good candidate/artifact identity.

## H. Required verification commands

Discover and follow the repository's actual scripts and project paths. Prefer existing `windows/scripts/verify.ps1` and solution configuration. At minimum, attempt:

**Rust**
- `cargo fmt --all -- --check`
- `cargo test --locked` (if the lock file exists and matches; otherwise resolve only under the pinned toolchain, then commit the correct lock file)
- `cargo clippy --all-targets --all-features -- -D warnings`
- `cargo build --release --locked`

**.NET / WPF**
- Restore/build Release for the actual Windows target framework and x64 configuration.
- Run the Windows test runner/apphost with `--no-build` only after confirming its exact output path.
- Run all Windows scenarios and capture the printed pass count and failures.
- Run `windows/scripts/verify.ps1` using its documented parameters.

**Package**
- Self-contained win-x64 publish, exact executable presence, bundled Rust sidecar, pinned tool manifest hashes, license notices and ZIP integrity.

Do not guess commands blindly: inspect current project files and scripts first. Record tool versions, exit codes and exact output summaries. If a command cannot run, state why and mark NOT RUN.

## I. Test and decision standards

- Add tests for valid, invalid, malformed, expired, replayed, revoked, unsupported, oversized, cancelled, timed-out and unavailable cases where they apply.
- Use deterministic fake transports/processes for unit tests; reserve physical tests for actual hardware.
- Preserve all previous tests. Do not hardcode a scenario total until you count actual registrations.
- No passing claim based only on code inspection, compilation of one project or test registration.
- Prefer an interface + pure policy tests over a broad refactor.
- Keep public APIs backward-compatible where possible. If a breaking change appears required, document the mismatch and choose a compatibility adapter where safe.
- Security and user consent outrank convenience. Never bypass OS-level restrictions.

## J. Git, PR and documentation handoff

- Branch: `agent/claude/wn-039-autonomous-windows-completion-2026-12-17`, created from the latest verified main.
- Use commits grouped by WN task and implementation batch. Stage exact allowed paths only.
- Open one **draft** pull request to main after the first coherent WN-029 compile/security fix. Continue updating that PR with later Windows-only commits; never merge it.
- PR description must include base/head SHA, exact files, feature status, commands, actual results, NOT RUN items, compatibility, rollback, risk and artifact checksums.
- Update `docs/WINDOWS_AUTONOMOUS_COMPLETION_TREE.md`, `docs/WINDOWS_IMPLEMENTATION_PLAN.md` and `AI_TEAM_HUB.md` as milestones change.
- Append to `docs/AI_CHANGELOG.md` after every coherent batch. Each entry must list date/time Asia/Kolkata, Claude, WN task, branch/commit/PR, each exact path, why it changed, dependencies/security effects, exact tests and actual PASS/FAIL/NOT RUN results, device test status, artifact/hash and rollback.
- Never overwrite or shorten historical entries. Documentation is not proof of tests.
- Keep an on-disk run checkpoint in the existing workspace (for example `WINDOWS_AUTONOMOUS_RUN_STATE.md` outside tracked product source) so the session can resume after context compaction. Update it after every batch. Do not add secrets to it.

## K. Overnight/local-session operation

The owner has a local laptop session and Telegram remote control configured. Work only while the local Claude Code/FCC process is actually running. Do not claim that this prompt creates a cloud job or guarantees work after the laptop sleeps, loses network, or closes the terminal.

- Keep the current Claude Code session alive; do not run `/stop`, `/clear`, or close the terminal.
- Do not launch duplicate Claude processes that might edit the same checkout.
- Keep the laptop plugged in, awake, online and with enough free disk. Do not silently change power/security policy; the owner may configure Windows sleep separately.
- Do not bypass normal permission controls. If a safe build/test command needs approval, request that specific approval once; never request broad unrestricted access.
- Continue working through the task loop, not by waiting for owner prompts. If the context is compacted, resume from the local run-state file, the current branch, the PR and the changelog.

## L. Final report (one message, no repeated prompts)

At the end of the run, provide:
1. Latest main/base SHA and task branch/head SHA.
2. Draft PR link and clear statement **NOT MERGED**.
3. Completed vs blocked task tree (WN-029…WN-038).
4. Exact changed-file list and commit list.
5. .NET/Rust build results, actual test counts, CI run links/results and package integrity results.
6. Physical ASUS/POCO checks with PASS/FAIL/NOT RUN; never invent hardware evidence.
7. Remaining blockers, security risks, unsupported features and owner-only steps.
8. Candidate artifact link/checksum if a verified artifact exists; never call an unsigned/debug artifact a production release.

**Start now. Read the whole repository governance and relevant Windows source first, inspect current local/GitHub state, then execute G0 and WN-029. Continue automatically through all Windows-ready tasks. Do not ask for another task prompt.**
