# MARK 33 — Project Plan

Status: **Coconut Android foundation exists; release hardening remains open. Windows W0 diagnostics/capabilities, local core retry and unexpected process-exit dashboard recovery are merged through PRs #19–#21 and #23. the 21st unexpected-exit notification test and 22nd throwing-subscriber containment test are proposed separately; W0 verification remains unpassed. No Windows EXE/installer is verified or released.**

## Current verified baseline — 2026-12-13
- A native Kotlin + Jetpack Compose Android module exists at repository root under `app/**`.
- Google AI Studio's entry in `docs/AI_CHANGELOG.md` reports a debug APK build and 12 local JVM unit tests passing in its workspace.
- Android Lint, instrumentation/UI tests and physical POCO M6 5G / Android 15 device checks are still NOT RUN.
- No stable owner-controlled Android release-signing setup or signed public APK is available.
- Windows W0/W0.1 source is merged through PR #9; the deadline-aware outbound IPC write correction and blocked-writer regression case were merged through PR #12 (merge commit `6649774643bac893147d50bcdda83a85cc72d7cb`). `main` currently contains 20 regression scenarios; draft PR #24 adds scenario 21 for unexpected-exit notification and scenario 22 for notification-handler exception containment on its separate branch. On the owner's ASUS Windows environment, `cargo fmt --all -- --check` has **PASS**ed. The subsequent `cargo test --all-targets` attempt exited 101 because the MSVC linker `link.exe` is unavailable; Rust dependency compilation stopped before unit tests executed. Clippy, Rust Release build, .NET restore/build, the main-branch 20-scenario suite, the PR #24 21-scenario suite and ASUS UI smoke tests remain **NOT RUN**. The owner asked to defer any further build-tool installation while safe W0 dashboard work continues.
- PR #10 merged the CI documentation path-filter correction. It changed workflow trigger paths and Windows plan status text; it did not add Windows application source.
- Latest audited Actions run: main run #30 (`49125366153`) failed in both Ubuntu and Windows jobs. Retrying the failed jobs produced attempt 2, which also failed; latest jobs `151117305877` and `151117306197` have no step records, and log downloads returned 404. No Cargo, .NET, PowerShell or WPF test command is evidenced in these attempts. The precise hosted-runner/dispatch cause remains unconfirmed; do not attribute it to billing or source compilation without evidence.
- An earlier assigned Windows run reached `cargo fmt --all -- --check` and failed on formatting. The formatting corrections are merged, but no successful rerun has confirmed the full gate.
- The repository `main` tree still has no committed `windows/core/Cargo.lock`. The owner's latest Cargo output reported 11 packages resolved/locked; confirm the local lockfile exists and review it before committing. The first successful dependency resolution must be committed before locked verification/release.
- This execution environment has no `cargo`, `rustc`, `dotnet` or `pwsh`; local builds cannot be substituted here. The pinned verification script needs a working Windows x64 host or a GitHub-hosted runner.
- No Windows installer/EXE or verified Coconut release package exists. See [Coconut APK Release Plan](COCONUT_APK_RELEASE_PLAN.md) before any APK publication.

## Phase 0 — Audit and foundation
- Confirm repository ownership, branches, tools and Windows version.
- Inspect POCO Android build/HyperOS, ADB and debugging controls.
- Inspect ASUS laptop BIOS/UEFI, network adapters and supported wake states.
- Establish separate Android/Windows build pipelines and protocol compatibility tests.
- Windows stack: WPF/.NET 10 LTS UI/tray shell + Rust 1.100.0 sidecar for typed logic and process supervision; bounded JSON Lines over redirected child-process stdio for local IPC.
- Current Windows W0 source on `main`: WPF dashboard/tray shell with global exception hooks and bounded diagnostics; Rust health/capabilities/diagnostics/shutdown core; C# bounded UTF-8 JSONL supervisor with request correlation, bounded shutdown and deadline-aware outbound writes; a fake-core regression runner with 20 scenarios, including blocked-write termination and WPF tray lifecycle coverage. Draft PR #24 adds scenarios 21–22 for unexpected process-exit notification and notification-handler exception containment; PowerShell verification and Windows/Linux CI workflows are present.
- Exit: Windows shell and Rust core compile independently; Rust unit tests/Clippy pass; WPF lifecycle smoke test passes; no Android/shared ownership violation. Current result: source and workflow are present, but main run #30 and its retry ended without usable step records/logs; no successful complete build/test or Windows installer is verified.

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


## Three-hour Windows MVP sprint boundary — 2026-12-13

The owner requested a same-evening three-hour sprint. The achievable scope within that window is a **source-complete W0 desktop MVP proposal**, not the full Bluetooth/Wi-Fi/ADB phone-control product and not a verified installer. Work is limited to dashboard/core health, local diagnostics/capability visibility, truthful disconnected states, and the existing WPF tray lifecycle. ADB/scrcpy, secure cross-device pairing and any phone-control feature stay gated behind W0 build/test acceptance. The sprint cannot honestly be called complete until the Rust MSVC linker, Rust tests/Clippy/release, .NET Release build, 20 fake-core/WPF scenarios and ASUS smoke test all pass.


## W0 follow-up — recoverable Windows core startup — 2026-12-13
- Add a visible **Retry core startup** action when the local Rust sidecar is missing, unhealthy or returns a non-ready health state.
- Retry must stop a stale helper with the existing bounded shutdown path, start the helper again, verify its health response, then refresh local diagnostics/capabilities.
- Keep phone state truthful: this is local process recovery only; it does not enable pairing, ADB, scrcpy, network transport or remote control.
- Extend the Windows lifecycle smoke path to exercise stop → start → health → diagnostics before tray minimize/restore/exit.
- Acceptance remains subject to all W0 quality gates; no build, installer or phase-complete claim until required verification passes.


## Latest Windows W0 checkpoint — 2026-12-13
- PR #23 merged on 2026-12-13; merge commit `a976761e6471195b66f12bcc6f3d8a97435a666d` added unexpected Rust helper process-exit recovery to the dashboard. The latest `main` also contains the Google AI Studio experimental debug APK bundle (`app/coconut.apk`); Windows work must not edit or reformat it.
- A follow-up W0 source increment now observes unexpected Rust helper process exit. The dashboard will show **Core engine stopped**, clear stale core/diagnostics fields and expose **Retry core startup**; the WPF smoke flow exercises stop notification and retry recovery.
- Latest main Actions run #43 (`49133133897`) failed. Both jobs (`151140682788`, `151140683020`) report `steps: null` and `logs_url: null`; no compiler or test command is evidenced. The runner/dispatch cause remains UNCONFIRMED.
- Owner-reported local state remains: Rust formatting PASS; `cargo test --all-targets` stops before Rust tests because `link.exe` is missing. Clippy, Rust Release, .NET Release build, the 20 WPF/fake-core scenarios and ASUS target-laptop smoke test remain NOT RUN.
- W0 stays verification pending. No installer or release is allowed until every mandatory quality gate passes.


## Latest Windows W0 regression increment — 2026-12-13
- Added a 21st fake-core/.NET regression scenario: the helper answers its initial health check, exits with code 17 after a later command, and the C# supervisor must raise exactly one `ProcessExited` notification while failing the pending request with an I/O error.
- The scenario also checks that the client no longer reports the exited process as running and that cleanup remains safe after the exit.
- Test source and Windows documentation are proposed on `agent/chatgpt/w0-core-exit-event-test`; not yet merged.
- Verification is **NOT RUN** for this increment. Owner-reported Cargo tests still stop before test execution because MSVC `link.exe` is missing. Previous PR #23 Actions jobs had no runner step/log records, so they provide no compile/test result.
- The latest Android workspace commit contains the experimental APK bundle; it is outside ChatGPT ownership and is intentionally untouched.
