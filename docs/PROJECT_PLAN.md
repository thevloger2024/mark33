# MARK 33 — Project Plan

Status: **Coconut Android foundation exists; release hardening remains open. Windows W0/W0.1 source is merged to main, but full verification is blocked before runner allocation. No Windows EXE/installer is verified or released.**

## Current verified baseline — 2026-12-13
- A native Kotlin + Jetpack Compose Android module exists at repository root under `app/**`.
- Google AI Studio's entry in `docs/AI_CHANGELOG.md` reports a debug APK build and 12 local JVM unit tests passing in its workspace.
- Android Lint, instrumentation/UI tests and physical POCO M6 5G / Android 15 device checks are still NOT RUN.
- No stable owner-controlled Android release-signing setup or signed public APK is available.
- Windows W0/W0.1 source implementation is merged to `main` through PR #9. It includes bounded Rust/C# IPC, WPF tray lifecycle code and 19 regression scenarios. A separate Windows-owned branch now proposes a bounded-write cancellation fix and a 20th regression scenario; this addition is not yet merged or tested.
- PR #10 merged the CI documentation path-filter correction. It changed workflow trigger paths and Windows plan status text; it did not add Windows application source.
- Latest audited Actions runs: PR-branch run #24 (`49122215806`) and main run #25 (`49122237482`). Both Ubuntu and Windows jobs failed before runner allocation with `runner_id=0`, an empty runner name and zero steps. Re-running the failed jobs from run #25 produced the same result. No test/build command executed in these attempts.
- An earlier assigned Windows run reached `cargo fmt --all -- --check` and failed on formatting. The formatting corrections are merged, but no successful rerun has confirmed the full gate.
- `windows/core/Cargo.lock` is not yet present. The first successful Cargo dependency resolution must generate and commit it before locked verification/release.
- This execution environment has no `cargo`, `rustc`, `dotnet` or `pwsh`; local builds cannot be substituted here. The pinned verification script needs a working Windows x64 host or a GitHub-hosted runner.
- No Windows installer/EXE or verified Coconut release package exists. See [Coconut APK Release Plan](COCONUT_APK_RELEASE_PLAN.md) before any APK publication.

## Phase 0 — Audit and foundation
- Confirm repository ownership, branches, tools and Windows version.
- Inspect POCO Android build/HyperOS, ADB and debugging controls.
- Inspect ASUS laptop BIOS/UEFI, network adapters and supported wake states.
- Establish separate Android/Windows build pipelines and protocol compatibility tests.
- Windows stack: WPF/.NET 10 LTS UI/tray shell + Rust 1.100.0 sidecar for typed logic and process supervision; bounded JSON Lines over redirected child-process stdio for local IPC.
- Current Windows W0 source: WPF dashboard/tray shell with global exception hooks and bounded diagnostics; Rust health/capabilities/diagnostics/shutdown core; C# bounded UTF-8 JSONL supervisor with request correlation and bounded shutdown; a fake-core regression runner with 20 scenarios including a WPF tray lifecycle launch test; PowerShell verification and Windows/Linux CI workflows.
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
