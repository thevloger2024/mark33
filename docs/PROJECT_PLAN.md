# MARK 33 — Project Plan

Status: **Android foundation implemented; release hardening remains open. Windows companion implementation is not yet recorded as started.**

## Current verified baseline — 2026-12-13
- A native Kotlin + Jetpack Compose Android module exists at repository root under app/.
- The Google AI Studio entry in docs/AI_CHANGELOG.md reports a debug APK build and 12 local JVM unit tests passing in its workspace.
- Android Lint, instrumentation/UI tests and physical POCO M6 5G / Android 15 device checks are still NOT RUN.
- No MARK 33 GitHub Actions build run or published GitHub Release is recorded on main.
- The current Gradle signing configuration points at a repository-root debug.keystore, which is not tracked in the repository. A stable owner-controlled release signing setup is still required.
- See [Coconut APK Release Plan](COCONUT_APK_RELEASE_PLAN.md) before creating or publishing any APK.

## Phase 0 — Audit and foundation
- Confirm repository ownership, branches, tools and Windows version.
- Inspect POCO Android build/HyperOS, ADB and debugging controls.
- Inspect laptop BIOS/UEFI, Wi-Fi/Ethernet adapters and supported wake states.
- Establish separate Android/Windows build pipelines and shared protocol versioning.
- Exit: Android and Windows skeletons compile; docs and ownership rules are in force.

## Phase 1 — Secure identity and setup
- Android Keystore + Windows protected key storage.
- QR/short-lived pairing code; mutually verify both devices.
- ADB authorization remains separate from app-level trust.
- Setup wizard with truthful readiness states and recovery guidance.
- Exit: trusted pairing, revoke, forget and diagnostics tests pass.

## Phase 2 — Screen access
- Bundle reviewed ADB and official scrcpy components into Windows installer.
- USB and Wireless Debugging transports.
- One-click Windows "Open Phone Screen" after initial authorization.
- Mouse/keyboard control and clipboard tests.
- Exit: target device test passes on both transports.

## Phase 3 — Persistent session and reconnection
- Windows tray companion and start-at-login option.
- Android connected-device/foreground service with notification where required.
- Heartbeat, network change handling, exponential backoff and manual reconnect.
- Exit: minimize/restore, screen off, Wi-Fi change, reboot, force-stop and revocation cases tested.

## Phase 4 — Phone-to-PC control
- Phone keyboard and touchpad.
- Allowlisted Windows app launcher.
- WoL/WoWLAN capability audit and supported wake flow.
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
- Crash/restart/reconnect soak tests.
- Self-contained Android and Windows packaging.
- Exit: all required gates pass, no open critical/high defects, release notes and AI changelog complete.

## Phase 9 — Public APK distribution via Class Hub (owner-requested)
- Publish only the signed, verified Coconut APK from [docs/COCONUT_APK_RELEASE_PLAN.md](COCONUT_APK_RELEASE_PLAN.md).
- Use Class Hub Firebase Hosting only, at the dedicated path /downloads/coconut.apk.
- Preserve Class Hub's own APK route, login/auth, Firebase data and existing hosting configuration.
- Exit: clean CI, stable signing, POCO device QA, public URL/header verification and Firebase deployment all pass.

## Work batching
Every phase is split into small commits. Do not start a later phase if its prerequisite gate is failing. Feature scope can be expanded later only through a dated blueprint + plan update.
