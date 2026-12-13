# MARK 33 — Project Plan

Status: **Coconut Android foundation exists; release hardening remains open. MARK 33 Windows companion implementation has started under W0, but no Windows EXE/installer is verified or released yet.**

## Current verified baseline — 2026-12-13
- A native Kotlin + Jetpack Compose Android module exists at repository root under app/.
- The Google AI Studio entry in docs/AI_CHANGELOG.md reports a debug APK build and 12 local JVM unit tests passing in its workspace.
- Android Lint, instrumentation/UI tests and physical POCO M6 5G / Android 15 device checks are still NOT RUN.
- No successful MARK 33 GitHub Actions build or published GitHub Release is recorded on main. A feature-branch CI workflow exists, but hosted-runner allocation is currently blocking the newest jobs.
- The current Gradle signing configuration points at a repository-root debug.keystore, which is not tracked in the repository. A stable owner-controlled release signing setup is still required.
- See [Coconut APK Release Plan](COCONUT_APK_RELEASE_PLAN.md) before creating or publishing any APK.
Status: **Windows W0 source hardening and tray smoke-test code are proposed in PR #9. The latest GitHub Actions attempt (run 49119238666) failed before runner assignment on both Ubuntu and Windows jobs (`runner_id: 0`, zero steps), so that run executed no compiler or test command. Earlier assigned Windows run reached Rust formatting and failed; the formatter corrections are in PR #9 but have not yet had a successful rerun. No Windows release artifact exists yet.**

## Phase 0 — Audit and foundation
- Confirm repository ownership, branches, tools and Windows version.
- Inspect POCO Android build/HyperOS, ADB and debugging controls.
- Inspect ASUS laptop BIOS/UEFI, network adapters and supported wake states.
- Establish separate Android/Windows build pipelines and protocol compatibility tests.
- Windows stack: WPF/.NET 10 LTS UI/tray shell + Rust 1.100.0 sidecar for typed logic and process supervision; bounded JSON Lines over redirected child-process stdio for local IPC.
- Current Windows W0 source: WPF dashboard/tray shell with global exception hooks and bounded diagnostics; Rust health/capabilities/diagnostics/shutdown core; C# bounded UTF-8 JSONL supervisor with request correlation and bounded shutdown; a self-hosted fake-core regression runner with 19 scenarios including a WPF tray lifecycle launch test; PowerShell verification and Windows/Linux CI workflows.
- Exit: Windows shell and Rust core compile independently; Rust unit tests/Clippy pass; WPF lifecycle smoke test passes; no Android/shared ownership violation. Current result: source and workflow are present, but CI runner allocation has failed before the latest jobs could execute; no successful build/test or Windows installer yet.

## Phase 1 — Secure identity and setup
- Android Keystore + Windows DPAPI/CNG protected key storage.
- QR/short-lived pairing code; mutually verify both device identities.
- ADB authorization remains separate from app-level trust.
- Setup wizard with truthful readiness states and recovery guidance.
- Exit: trusted pairing, revoke, forget and diagnostics tests pass.

## Phase 2 — Screen access
- Bundle reviewed ADB and official scrcpy components into Windows installer after license/provenance review.
- USB and Wireless Debugging transports.
- One-click Windows Open Phone Screen after initial authorization.
- Mouse/keyboard control and clipboard tests.
- Exit: target device test passes on both transports.

## Phase 3 — Persistent session and reconnection
- Windows tray companion and start-at-user-login option.
- Android connected-device/foreground service with notification where required.
- Heartbeat, network change handling, exponential backoff and manual reconnect.
- Exit: minimize/restore, screen off, Wi-Fi change, reboot, force-stop and revocation cases tested.

## Phase 4 — Phone-to-PC control
- Phone keyboard and touchpad.
- Allowlisted Windows app launcher.
- WoL/WoWLAN capability audit and supported PC wake flow.
- Exit: only explicitly selected apps launch; wake support matrix documented.

## Phase 5 — Device files and telemetry
- Safe file browse/transfer, explicit destructive confirmation.
- Battery/network/signal/data/speed/brightness/storage dashboard.
- Timestamp each value and label unavailable readings.
- Exit: compare against Android Settings and repeat under network changes.

## Phase 6 — Camera, audio and media
- Explicit camera/microphone session flow, visible active state and privacy indicators.
- Flash, photo, video and audio recording.
- Secure local transfer and integrity check.
- Exit: permissions, background restrictions, capture lifecycle and file integrity tests pass.

## Phase 7 — Fallback engines
- MediaProjection stream path with explicit consent.
- ADB capture/recovery diagnostics.
- Failover state machine with capability parity labels.
- Exit: simulated failures, consent-required cases and degraded modes are accurate.

## Phase 8 — Release hardening
- Full unit/integration/UI/device test suite; static analysis and dependency license audit.
- Stable owner-controlled release signing; signed artifact verification.
- Full unit/integration/UI/device test suite; static analysis and dependency/license audit.
- Crash/restart/reconnect soak tests.
- Self-contained Windows installer and Android package.
- Exit: all required gates pass, no open critical/high defects, release notes and AI changelog complete.

## Phase 9 — Public APK distribution via Class Hub (owner-requested)
- Publish only the signed, verified Coconut APK from [docs/COCONUT_APK_RELEASE_PLAN.md](COCONUT_APK_RELEASE_PLAN.md).
- Use Class Hub Firebase Hosting only, at the dedicated path /downloads/coconut.apk.
- Preserve Class Hub's own APK route, login/auth, Firebase data and existing hosting configuration.
- Exit: clean CI, stable signing, POCO device QA, public URL/header verification and Firebase deployment all pass.

## Work batching
Every phase is split into small commits. Do not start a later phase if its prerequisite gate is failing. Feature scope can be expanded later only through a dated blueprint + plan update.
