# MARK 33 — Windows Companion Autonomous Completion Tree

**As of:** 2026-12-17 (Asia/Kolkata)  
**Repository:** `thevloger2024/mark33`  
**Current main:** `d94ce7d56ef25928bdb4f2afe4c9edb55774e234`  
**Execution agent:** Claude Code (local laptop session)  
**Coordinator / integration lead:** ChatGPT  
**Product:** Windows MARK 33 Companion — existing C#/.NET 10 WPF host + Rust 1.100.0 sidecar.

## 1. Current verified baseline

- WN-027 is present on main; its earlier CI #221 passed 103/103 Windows scenarios and Rust/.NET/portable-candidate gates. The owner-local ASUS/POCO smoke and complete third-party binary licensing audit were not completed by that CI.
- PR #106 (WN-029 security remediation) is already **MERGED**. Do not create another copy of the same feature or assume the merge is build-green.
- Main verification run #230 is **FAILED**. The Windows .NET compile reported errors in `PairingModels.cs` (optional constructor parameter ordering, polymorphic record/base-message implementation) and `PairingService.cs` (missing logging types/namespaces and a nonexistent `CoreProtocolModels` namespace). Re-check the live logs because source may have changed.
- The most recent recorded WN-029 report claims 50 pairing tests, but the historical narrative contains arithmetic/registration inconsistencies. Count actual test registrations and actual executed tests; do not copy a claimed total.
- No WN-029 end-to-end Android-to-Windows pairing or ASUS ExpertBook P1 + POCO M6 5G physical smoke is verified.
- Existing Windows USB/ADB/scrcpy, transfer, checksum, cancellation, storage-preflight, device-status and screenshot workflows are protected regression baselines.

**Meaning:** current main contains source changes, but WN-029 is not verified. No release-ready Windows artifact is proven by this baseline.

## 2. Scope and exact ownership

### Claude may write
- `windows/src/Mark33.Windows.App/**`
- `windows/core/src/**`
- `windows/core/Cargo.toml`, `windows/core/Cargo.lock` (generate/refresh only when required by the pinned lock workflow; do not upgrade dependencies), `windows/core/rust-toolchain.toml` (read-only unless a separately approved correction is essential)
- `windows/tests/Mark33.Windows.Tests/**`
- `windows/scripts/**`
- `windows/README.md`
- `windows/THIRD_PARTY_NOTICES.md`
- Documentation owned by this workstream: `docs/WINDOWS_IMPLEMENTATION_PLAN.md`, `docs/WINDOWS_AUTONOMOUS_COMPLETION_TREE.md`, `docs/PLAN_TREE.md`, `docs/QUALITY_GATES.md`, `docs/DEPENDENCIES.md`, the Claude master prompt, the prompt index, `AI_TEAM_HUB.md` and the append-only `docs/AI_CHANGELOG.md`.

### Claude may read, but must not write
- `app/**`, all Android/Gradle/wrapper/manifest/resources/build/signing files.
- `shared/**` and `docs/SHARED_PROTOCOL.md`. Treat protocol contracts as read-only.
- `.github/workflows/**`, repo Actions/billing/settings, Firebase/Auth/OAuth, Class Hub repository and distribution routes.
- Any unrelated MARK project.

### Explicitly prohibited
No Android implementation, shared contract edits, new cloud relay, paid service, secrets, code-signing keys/certificates, firewall/routing changes, registry/autostart changes outside the documented plan, arbitrary shell, hidden camera/microphone capture, secure-desktop/UAC/lock-screen bypass, production publication, PR merge, force-push or destructive workspace cleanup.

If a required feature cannot be completed without one of these protected changes, implement the safe Windows-side boundary/tests where possible, document the exact dependency and mark end-to-end integration **BLOCKED / NOT RUN**. Continue independent Windows tasks rather than repeatedly asking the owner.

## 3. Execution tree and dependency order

```text
MARK 33 — WINDOWS COMPANION COMPLETION
|
+-- G0 — Workspace and evidence audit
|   +-- Read all mandatory governance and current Windows plans
|   +-- Inspect main, PR #106, run #230, local dirty files and exact source
|   +-- Build a file-to-feature map; preserve all unrelated local changes
|   +-- Freeze the current passing WN-027 regression baseline
|
+-- WN-029 — Secure QR pairing and trusted-device management [FIRST / BLOCKING]
|   +-- Fix all current .NET compile errors introduced by the merged implementation
|   +-- Real P-256/CNG identity and protected non-exportable private-key storage
|   +-- ECDSA signature and SPKI/fingerprint binding; canonical payload
|   +-- Expiry, nonce/request binding, replay rejection and bounded pending state
|   +-- Fail-closed trust persistence, list/revoke/forget and safe UI states
|   +-- Remove every simulated-success path; test forged/tampered/replayed inputs
|   +-- Reconcile registered test names/counts with executed results
|   +-- Gate: Windows build + all pairing tests + all existing regression tests
|
+-- WN-030 — Authenticated Android <-> Windows session (WINDOWS SIDE ONLY)
|   +-- Inspect existing read-only shared contract and Android behavior
|   +-- Implement Windows connection endpoint/client only where contract exists
|   +-- Session authentication, encryption, key binding/rotation and expiry
|   +-- Bounded frames/messages, cancellation, timeouts and unknown-command denial
|   +-- No public/cloud listener; no firewall rule changes
|   +-- Gate: contract tests + negative auth/replay/expiry tests
|   +-- If Android counterpart or a protocol change is required, log the gap and stop
|       that integration claim; do not edit app/** or shared/**
|
+-- WN-031 — Persistent Windows session, tray and reconnect
|   +-- WPF tray/minimize/restore/explicit Exit; respect existing behavior
|   +-- Rust/WPF process and connection supervision, heartbeat and backoff
|   +-- Sleep/resume, network loss and clean shutdown recovery
|   +-- No restart storm, orphaned process or false Connected status
|
+-- WN-032 — Phone keyboard/touchpad/clipboard/media-control receiver
|   +-- Windows-side typed input handlers and visible enable/disable state
|   +-- Strict capability allowlist, message bounds and authenticated session gate
|   +-- Respect focused user session; never inject into UAC/secure desktop/lock screen
|   +-- Clipboard access is user-visible and opt-in; no background harvesting
|
+-- WN-033 — Windows app launcher and supported wake
|   +-- Explicit executable allowlist; reject paths/arguments outside policy
|   +-- No cmd.exe, PowerShell, shell expansion or arbitrary command execution
|   +-- Audit hardware/firmware wake support; expose Unsupported honestly
|   +-- Do not change BIOS, firewall, registry or power policy automatically
|
+-- WN-034 — Windows telemetry endpoint
|   +-- Real PC battery/AC, storage, network throughput/state where supported
|   +-- Correct units, freshness, throttling, privacy minimization and Unsupported state
|   +-- Reuse existing phone battery/storage paths; no fabricated phone metrics
|
+-- WN-035 — Windows media receiver / local media workflow (limited)
|   +-- Implement only Windows-side receiving/display/storage that fits an existing contract
|   +-- User-selected save location, bounded file sizes, safe names and integrity checks
|   +-- No local camera/microphone capture and no Android-side work
|   +-- If peer protocol is missing, document the blocker instead of inventing it
|
+-- WN-036 — Android-to-Android controller/target
|   +-- NOT A WINDOWS COMPANION FEATURE; no source implementation in this run
|   +-- Keep as a documented separate Android roadmap item, blocked by scope
|
+-- WN-037 — Windows diagnostics, fallback and recovery
|   +-- Structured redacted logs, diagnostics bundle, actionable repair hints
|   +-- ADB/scrcpy/core-process exit, stale-state and bounded-retry recovery
|   +-- Preserve working USB/transfer/screenshot flows; no silent exception swallowing
|
+-- WN-038 — Windows release hardening and package readiness
    +-- Reproducible self-contained Windows x64 build and portable candidate
    +-- Verify bundled binaries, SHA-256 manifests, notices and license provenance
    +-- Installer only if existing approved packaging path supports it
    +-- Code signing/release publication remain blocked without owner-supplied cert
    +-- Gate: complete CI/local checks + physical ASUS smoke + documented rollback
```

## 4. Work rules

1. Execute one dependency-ready Windows task at a time, in the order above. A blocked Android-dependent portion does not block independent Windows work.
2. Use the WN-039 umbrella task branch for this autonomous workstream. Keep commits logically separated by subtask and batch; do not branch-switch in a dirty worktree.
3. Work in small, reviewable batches (about 5–10 related files, not a hard cap). Before each batch, state the exact paths and expected tests in the plan/run log.
4. After each batch, compile/test affected code, inspect `git diff --check`, review the full diff for secrets, unrelated changes and ownership violations, then append the exact outcome to the changelog.
5. Keep test gates cumulative. Never replace/delete old tests or reduce gate counts to get green.
6. Open one **draft PR** from the autonomous branch after the first coherent WN-029 fix, then update that branch and PR with later Windows-only work. Do not merge it. If CI fails, correct source and rerun; do not weaken CI.
7. Do not stop to ask the owner about routine naming, layout, class boundaries, internal refactoring or test implementation. Choose the smallest conservative design consistent with the current architecture and document the decision.
8. Stop only the affected work when approval, credentials, hardware, a new permission, a protected setting, an unapproved protocol change or a licensing decision is essential. Record the exact blocker and continue other independent Windows tasks.
9. Never describe an implemented Windows adapter as a working Android-to-Windows feature until a real authenticated peer and physical end-to-end test pass.
10. Release readiness is a separate evidence gate. A build artifact is not a signed production release.

## 5. Definition of done

The Windows Companion can be labelled **Windows Release Candidate** only when:
- .NET 10 Release build passes on Windows x64.
- Rust fmt, locked unit tests, Clippy with warnings denied and Release build pass.
- All pre-existing Windows scenarios plus new tests pass; report actual executed count.
- WPF/Rust startup, shutdown, tray lifecycle, process cleanup, device disconnect, stale connection, malformed frames, cancellation and recovery tests pass.
- Existing USB/ADB/scrcpy, file transfer, checksum, cancellation, storage preflight, status and screenshot paths pass regression tests.
- Bundled executables pass hash/inventory validation and third-party license/provenance audit.
- No critical/high security issue remains.
- ASUS ExpertBook P1 smoke test is completed and recorded. POCO M6 5G pairing/peer integration is recorded separately; if Android work is frozen, it remains NOT RUN.
- Changelog, Windows plan, rollback and artifact checksums are complete.

If any gate is unavailable, report **IMPLEMENTATION COMPLETE / VERIFICATION INCOMPLETE** or **BLOCKED**, never “fully complete”.

## 6. Current owner instruction

The owner requests one self-directed Claude Code run so they do not need to paste a new task prompt after each batch. This document and the master prompt implement that request for Windows-owned files only. Existing Android freeze, protocol ownership, no-merge and no-production-release rules remain in force.

## WN-040 execution checkpoint — 2026-12-20

**Status** BLOCKED for full completion. The independent desktop batch is implemented and its .NET Release x64 build passed. Full runtime, hardware and package verification remain open. The owner authorized branch `agent/codex/wn-040-coconut-windows-completion-2026-12-20` from main `11849a882006348aa1554e609ee1b1bd554b1bde`. The implementation is currently uncommitted. The draft PR and its checks will provide the final commit and verification evidence.

| Feature | Status | Windows work and remaining limits |
|---|---|---|
| A · Desktop | IMPLEMENTED, BUILD VERIFIED | Working sidebar destinations, scrollable workspace, persistent themes, settings, setup and diagnostics windows. Interactive accessibility and layout checks remain NOT RUN. |
| B · Setup | PARTIAL | Guide reflects current workspace status and opens device controls. Full guided permission and peer setup is unavailable. |
| C · Device management | EXISTING, NOT HARDWARE VERIFIED | Existing USB discovery, selection and status remain in place. No new trust-management behavior was added. |
| D · Pairing and trust | BLOCKED | Security-specific work is outside the permitted execution scope. No new pairing or trust behavior was implemented or verified. |
| E · Authenticated connection | BLOCKED | Security-specific implementation is outside the permitted execution scope. A working corresponding phone session has not been established. |
| F · Tray | PARTIAL | Persistent close, minimize and tray-notification preferences, existing tray actions and duplicate-instance prevention. Sign-in startup is not implemented. |
| G · Recovery | PARTIAL | Bounded local-core retry and resume handling, with manual retry after the limit. Phone reconnection and recovery on physical device removal remain unverified. |
| H · Screen | EXISTING, NOT HARDWARE VERIFIED | Existing USB screen actions remain. Wireless and alternative live engines were not added. |
| I · Transfer | PARTIAL | Multiple Windows files or phone Downloads selections run sequentially through the existing transfer service, with per-file progress and cancellation. Stops on the first failure. Automatic retry and broader phone browsing are not implemented. |
| J · Dashboard | EXISTING, NOT HARDWARE VERIFIED | Existing Windows and phone status views remain. Physical metric accuracy and freshness have not been checked. |
| K · Display | PARTIAL | Windows brightness uses the local WMI monitor interface when available, with explicit Apply and unsupported/timeout states. Hardware behavior is NOT RUN. Phone brightness is unavailable. |
| L · Phone input | BLOCKED | Security-specific remote-input work is outside the permitted scope and the corresponding peer is unavailable. |
| M · Application launcher | BLOCKED | Remote triggering and trust are outside the permitted scope. No launcher was added. |
| N · Wake | NOT IMPLEMENTED | Hardware support was not established. Network and system configuration work is outside the permitted scope. |
| O · Media | BLOCKED | No supported camera, flash, video or audio peer workflow has been verified. Android remains frozen. |
| P · Diagnostics | PARTIAL | A local status window and export provide coarse runtime, selected-device, transfer and screen-action state. Export excludes file paths and device identifiers. |
| Q · Settings | PARTIAL | General, Appearance, Display and About settings are available. Startup, full connection/trust, transfer-limit and mirroring preference controls remain unavailable. |

### Verification and recovery

- .NET restore and Release x64 build PASS. The build reported eight existing warnings. Twelve new desktop scenarios are registered, bringing the full runner to 190. These counts are registrations, not local test passes.
- Local desktop test launch FAIL before execution because Windows Application Control blocked the test assembly. Use the existing Windows CI run for runtime evidence. Do not bypass the control.
- Rust formatting PASS. Locked tests, Clippy and Release build FAIL before tests because the MSVC linker `link.exe` is unavailable. The full local verification script was NOT RUN because its required Rust build cannot complete.
- Local full portable packaging and interactive launch NOT RUN. The standard Windows CI workflow can produce a temporary candidate. No installer, signed release or deployment has been produced locally.
- Physical ASUS ExpertBook P1 and POCO M6 5G checks are NOT RUN. No device or display result is inferred from a build.
- Next dependency-ready action is to inspect the standard draft PR CI results and candidate artifact, then record the outcome in the changelog. Any remaining blocked features require a separately permitted implementation path and, where applicable, a supported peer.

Rollback by reverting the WN-040 commits. The separate desktop preference file can remain unused. Android, shared contracts and workflow configuration are unchanged.

### WN-040 verification checkpoint

Windows CI [run 291](https://github.com/thevloger2024/mark33/actions/runs/50620216368) passed both jobs for commit `2d0c716dbd72ade14de3a2510d4e9e7f38520642`. The Windows runner reported 190/190 Windows scenarios and 14 Rust tests passed. The standard workflow produced the [portable candidate](https://github.com/thevloger2024/mark33/actions/runs/50620216368/artifacts/17362764710) with ZIP SHA-256 `7B89E102554081F82088A16353176A31E93B8CDDCCFE27609C02719CEE79CAD1`. The artifact expires on 27 December 2026.

A follow-up queues the same bounded local recovery after initial core startup failure and directs the telemetry brightness label to Settings. The .NET Release build passed again. CI for the follow-up is pending. Draft [PR #113](https://github.com/thevloger2024/mark33/pull/113) remains open. No installer or physical hardware validation was produced.

### WN-040 final source verification

[Windows CI run 292](https://github.com/thevloger2024/mark33/actions/runs/50620769791) passed both jobs for source commit `2e3710ed458bd77f212e6c55311cdd5aa757bbaa`. The Windows job reported 190/190 Windows scenarios and 14 Rust tests passed. The [portable candidate](https://github.com/thevloger2024/mark33/actions/runs/50620769791/artifacts/17364205761) contains `MARK33-Windows-x64.zip` with CI-reported SHA-256 `3B504257AF0101828F65D618B4913294D32F9E5FF415970EB2601AE32348B7CE`. The artifact expires on 27 December 2026.

The current source is build and automated-test verified. Interactive launch, tray, display and physical phone checks remain NOT RUN. No installer or production release was created. Full WN-040 completion remains BLOCKED for the feature boundaries listed above. A documentation-only commit records this evidence.

### WN-041–043 Windows candidate — 2026-12-21

Main `c2e777e540572be8e9bfe07206c9790a7ba63327` contains the merge of PR #113. Earlier references to that PR as open describe the historical checkpoint.

| Task | Status | Evidence and limits |
|---|---|---|
| WN-041 | PARTIAL | Desktop guide, brightness confirmation, local diagnostics and explicit failed-receive retry are implemented. Interactive tray, display and phone behavior are NOT HARDWARE VERIFIED. |
| WN-042 | PARTIAL | Per-user Inno Setup installer and portable ZIP are prepared by the Windows workflow. Disposable-runner verification covers synthetic upgrade, installation, launch smoke and uninstall once CI passes. No online updater, signed release or production deployment is included. |
| WN-043 | PARTIAL | Automated checks and packaging evidence are recorded in the PR and changelog. ASUS and POCO acceptance, physical transfers, screen sessions, recovery and performance are NOT RUN. See the checklist in [Windows README](../windows/README.md). |
| WN-044 | BLOCKED | Security-focused implementation and review are outside the permitted scope. No Android or shared-contract changes were made. |

The candidate remains unsigned. A synthetic prior version checks the installer mechanism and does not validate upgrades from every historical build. Roll back by reverting the consolidated PR. Keep existing preferences and user files.

### WN-045 — Windows signing and block diagnosis — 2026-12-26

| Item | Status | Evidence / boundary |
|---|---|---|
| Product-owned WPF/Rust code signing | IMPLEMENTED IN SCRIPT; CERTIFICATE PENDING | Optional CurrentUser certificate-store signing; validates Code Signing EKU, private key, validity and final Authenticode trust. No certificate was supplied, so signing itself is NOT RUN. |
| Installer signature | IMPLEMENTED IN SCRIPT; CERTIFICATE PENDING | Installer is compiled only after product executables are signed, then itself is signed and verified. No self-signed or embedded key is created. |
| CI test candidates | UNSIGNED BY DESIGN | Existing CI continues to produce test candidates without a certificate; these are not production releases. |
| App Control diagnosis | IMPLEMENTED | Read-only script reports target signature/hash and matching Code Integrity/AppLocker events. It does not change Windows security settings. |
| SmartScreen/App Control approval | EXTERNAL BLOCKER | Authenticode signing does not guarantee SmartScreen reputation or override administrator-enforced publisher policy. Approval by the relevant policy administrator may still be required. |
| Android app and pairing | FROZEN / NOT IMPLEMENTED IN THIS BATCH | This Windows-only change does not modify Android files or shared contracts. |

No Android, shared protocol, workflow YAML, release secret, Class Hub, Firebase/Auth or deployment was changed. CI and local PowerShell parsing are pending this branch's checks. No physical device tests were performed.
### WN-045 — Windows signing readiness and App Control diagnosis — current-main replacement — 2026-12-27

| Item | Status | Evidence / boundary |
|---|---|---|
| Product-owned WPF/Rust signing | IMPLEMENTED IN SCRIPT; CERTIFICATE PENDING | Optional CurrentUser certificate-store signing; validates Code Signing EKU, private key, validity and final Authenticode trust. No certificate was supplied, so signing itself is NOT RUN. |
| Installer signature | IMPLEMENTED IN SCRIPT; CERTIFICATE PENDING | Installer is compiled only after product executables are signed, then itself is signed and verified. No self-signed or embedded key is created. |
| CI test candidates | UNSIGNED BY DESIGN | Existing CI continues to produce test candidates without a certificate; these are not production releases. |
| PowerShell timestamp | CORRECTED | DigiCert HTTP RFC 3161 endpoint; each signed file must have a trusted timestamp certificate. |
| App Control diagnosis | IMPLEMENTED; CI PARSE GATE PASS | Read-only script reports signature/hash and local Code Integrity/AppLocker events; 2,000-event cap is surfaced and exact path/hash hits are separated from possible filename-only matches. |
| Owner certificate / real policy validation | NOT RUN | No trusted owner-controlled signing certificate or administrator App Control approval provided. |
| ASUS/POCO physical checks | NOT RUN | Requires owner-operated hardware acceptance. |

No Android, shared protocol, workflow YAML, release secret, Class Hub, Firebase/Auth or deployment was changed. Windows W0 run 52062665835 SUCCESS on PR #122 head ea933f16331362bb263ddb2374f08d098d90b3b8. Old PR #116 is superseded by current-main replacement PR #122 and remains unmerged.
