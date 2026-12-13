# MARK 33 — Project Plan

Status: **Coconut is at experimental Android 0.8.0-rc1 (versionCode 2); stabilization and production signing remain open. Windows W0 recovery, 22 regression scenarios and safe diagnostics-summary copy/redaction are merged through PRs #24–#25, but W0 verification remains pending because the latest main Actions run recorded no job steps/logs. No production APK or Windows installer is released.**
Status: **Coconut is at experimental Android `0.8.0-rc1` (versionCode 2); stabilization and production signing remain open. Windows W0 recovery plus PR #24's 22 regression scenarios are merged to `main`, but W0 verification remains pending because the latest main Actions run recorded no job steps/logs. No production APK or Windows installer is released.**

## Current verified baseline — 2026-12-13 (latest repository audit)

- **Android source/config:** Native Kotlin + Jetpack Compose app remains in the existing repository-root workspace under `app/**`. Current committed values: application ID `com.aistudio.coconut.m33kvt`, `versionName = 0.8.0-rc1`, `versionCode = 2`, `minSdk = 26`, `targetSdk = 36`, `compileSdk = 36`.
- **Experimental APK:** `app/coconut.apk` is a 23 MB debug-signed test artifact. Recorded SHA-256: `610f582980df299b8383892b37cf203229978d40c6156394fe909c5ae13d59a0`. Recorded certificate subject: `CN=Android Debug`; certificate SHA-256: `252b7d43ddce5900f819cf4a39dcdb6d4` (use the full fingerprint in the release record, never as a secret).
- **Android verification evidence:** The owner-reported latest local check is `:app:assembleDebug` **PASS**, Android Lint **0 errors**, **46/46 JVM unit tests PASS**, and `apksigner verify` **PASS**. Earlier Google AI Studio repository evidence independently records the APK copy, build and debug certificate verification. These checks were not rerun by this documentation-only update.
- **Android release blockers:** `app/build.gradle.kts` currently assigns `debugConfig` to both `debug` and `release`. No owner-controlled production release signing identity is established. Instrumentation/UI tests and physical POCO M6 5G / Android 15 checks remain **NOT RUN**. The current APK is only for owner testing.
- **Windows source:** PR #24 merged on 2026-12-13 (merge commit `2e249bff68b6e926023e2dd4e735bfd512fea349`). The merged Windows regression harness contains **22 scenarios**; the 21st checks unexpected helper exit notification and the 22nd checks containment of a throwing notification subscriber.
- **Latest Windows CI evidence:** main push run #51 (`49137428480`) failed in both jobs. Job records have `steps: null` and `logs_url: null`; there is no evidence that a compiler or test command executed. Do not infer a source compilation failure or attribute the runner/dispatch cause without logs.
- **Owner-reported Windows tooling:** `cargo fmt --all -- --check` previously **PASS**ed. `cargo test --all-targets` stopped before Rust tests because MSVC `link.exe` was unavailable. Clippy, Rust Release build, .NET restore/Release build, all 22 Windows regression scenarios and ASUS UI smoke tests remain **NOT RUN**.
- **Distribution:** No owner-signed production Coconut APK, Windows installer/EXE, or Class Hub Coconut download is verified or released. See [Coconut APK Release Plan](COCONUT_APK_RELEASE_PLAN.md).

## Coconut upgrade track — baseline 0.8.0-rc1

**Implementation owner:** Google AI Studio for Android source; ChatGPT maintains this plan and must not edit Android source. This sequence is a staged engineering plan, not a claim that later milestones already work.

### U0 — Stabilize the current candidate (next test build: proposed 0.8.0-rc2)

1. Preserve the package/application ID `com.aistudio.coconut.m33kvt`, app identity “Coconut”, minSdk 26 and current targetSdk 36 unless a compatibility review justifies a change.
2. Keep the existing debug-test signing identity stable for debug APK upgrades. Do not commit the keystore or passwords. Record the certificate fingerprint with each test artifact.
3. Separate debug and production release signing. The release build must stop using `debugConfig`; it must require an owner-controlled release key supplied outside Git (local ignored file or protected CI secrets) and fail closed when the key is unavailable. Do not generate, upload or expose signing material automatically.
4. Run a clean Gradle build, all JVM tests, Android Lint and dependency/license checks. Keep the 46 passing JVM tests as the current reported baseline and add regression coverage for every fixed defect.
5. Add/complete instrumentation or Compose UI smoke tests for first launch, navigation, permission denial/re-grant, rotation, background/foreground, service stop/restart, camera/microphone session cleanup, and diagnostics export.
6. Install/update-test on the POCO M6 5G / Android 15. Verify both fresh install and update from the current debug-signed candidate; record the exact OS/HyperOS build and observed failures.

**U0 exit:** clean build + all JVM tests + lint pass; no open critical/high crash or security issue; device smoke suite passes; debug and release signing are separated. Until then, keep artifacts labelled experimental.

### U1 — Production release candidate (0.8.0 stable)

1. Establish one owner-controlled production signing certificate and keep it unchanged for all production updates. Store key material only in the owner's secure location / CI secrets.
2. Explicitly plan the first debug-to-release transition: because the current APK is debug-signed, a differently signed production APK cannot be installed as an in-place update over it. Back up/export any app data that must be retained and obtain owner approval before uninstall/reinstall.
3. Run clean CI from a fresh checkout: Gradle release build, JVM tests, lint/static checks, APK signature verification, package/version inspection, dependency license inventory and artifact checksum generation.
4. Run target-device QA on POCO M6 5G / Android 15, covering install, launch, update, permissions, background restrictions, reboot/recovery and all enabled hardware/capture flows.
5. Publish release notes with versionName, monotonically increasing versionCode, application ID, signing certificate fingerprint, APK size and SHA-256.

**U1 exit:** owner-signed APK + clean CI + device QA + no release-blocking defect. Only then can the Class Hub distribution plan proceed.

### U2 — Phone/Windows integration upgrade (proposed 0.9.x)

1. First pass the Windows W0 build/test gate; PR #24 being merged is source progress, not proof that its 22 tests pass.
2. Coordinate against `docs/SHARED_PROTOCOL.md` before changing cross-platform message names, fields, protocol versions or security rules.
3. Complete and test mutually authenticated pairing, trust revoke/forget, local USB/LAN connection state, truthful capability negotiation and bounded reconnect behavior.
4. Integrate features only in small vertical slices: screen access/control through the approved ADB/scrcpy path; phone-to-PC allowlisted commands; safe local file transfer; then separately permission-gated camera/audio and fallback engines.
5. Keep local control independent of Firebase/cloud. Any cloud service, Firebase SDK, new permission, paid API or data upload requires a separate explicit owner decision.

**U2 exit:** both apps pass protocol compatibility tests and real POCO/ASUS end-to-end tests; unsupported capabilities remain clearly labelled.

### U3 — 1.0 stable milestone

- Complete the relevant P0–P8 gates in this plan, including security review, license/provenance audit, crash/restart/reconnect soak tests, signed packages and target-device acceptance.
- No arbitrary remote shell, hidden capture, permission bypass or unreviewed destructive action.
- Public APK hosting remains a separate P9 decision and uses only the already approved Class Hub Firebase Hosting boundary.

## Current verified baseline — 2026-12-13 (latest repository audit)

- **Android source/config:** Native Kotlin + Jetpack Compose app remains in the existing repository-root workspace under app/**. Current committed values: application ID com.aistudio.coconut.m33kvt, versionName 0.8.0-rc1, versionCode 2, minSdk 26, targetSdk 36 and compileSdk 36.
- **Experimental APK:** app/coconut.apk is a 23 MB debug-signed test artifact. Recorded artifact SHA-256: 610f582980df299b8383892b37cf203229978d40c6156394fe909c5ae13d59a0. Recorded signer subject: CN=Android Debug. The earlier changelog's printed certificate fingerprint text is incomplete (33 hexadecimal characters), so the full 64-character certificate SHA-256 must be recaptured from apksigner before release; do not treat the short text as a complete fingerprint.
- **Android verification evidence:** The owner-reported latest local check is :app:assembleDebug **PASS**, Android Lint **0 errors**, **46/46 JVM unit tests PASS**, and apksigner verify **PASS**. Earlier Google AI Studio repository evidence records the APK build/copy and debug signature verification. These commands were not rerun by this documentation-only update.
- **Android release blockers:** app/build.gradle.kts currently assigns debugConfig to both debug and release. No owner-controlled production release signing identity is established. Instrumentation/UI tests and physical POCO M6 5G / Android 15 checks remain **NOT RUN**. The current APK is for owner testing only.
- **Windows source:** PR #24 merged on 2026-12-13 (merge commit 2e249bff68b6e926023e2dd4e735bfd512fea349) and PR #25 merged at b4c1d083233debb898da8f67c8f122ff682118a1. The main-branch regression harness contains **22 scenarios**, including unexpected helper exit, notification-subscriber containment and safe diagnostics-summary redaction/bounds. The dashboard's copy action exposes only bounded redacted state; it does not copy raw logs or device files.
- **Latest Windows CI evidence:** main push run #54 (49140184142) failed in both jobs. Both job records have steps: null and logs_url: null; there is no evidence that a compiler, formatter or test command executed. PR #25 run #52 had the same runner-allocation/step-record blocker. Do not infer a source compilation failure or attribute the runner/dispatch cause without logs.
- **Owner-reported Windows tooling:** cargo fmt --all -- --check previously **PASS**ed. cargo test --all-targets stopped before Rust tests because MSVC link.exe was unavailable. Clippy, Rust Release build, .NET restore/Release build, all 22 Windows regression scenarios and ASUS UI smoke tests remain **NOT RUN**.
- **Distribution:** No owner-signed production Coconut APK, Windows installer/EXE, or Class Hub Coconut download is verified or released. See Coconut APK Release Plan.

## Coconut upgrade track — baseline 0.8.0-rc1

**Implementation owner:** Google AI Studio for Android source; ChatGPT maintains this plan and must not edit Android source. This is a staged engineering plan, not a claim that later milestones already work.

### U0 — Stabilize the current candidate (next test build: proposed 0.8.0-rc2)

1. Preserve application ID com.aistudio.coconut.m33kvt, app identity Coconut, minSdk 26 and current targetSdk 36 unless a compatibility review justifies a change.
2. Keep the existing debug-test signing identity stable for debug APK upgrades. Do not commit the keystore or passwords. Record the complete certificate fingerprint with each test artifact.
3. Separate debug and production release signing. The release build must stop using debugConfig; it must require an owner-controlled release key supplied outside Git (local ignored file or protected CI secrets) and fail closed when the key is unavailable. Do not generate, upload or expose signing material automatically.
4. Run a clean Gradle build, all JVM tests, Android Lint and dependency/license checks. Keep the 46 passing JVM tests as the current owner-reported baseline and add regression coverage for each fixed defect.
5. Add/complete instrumentation or Compose UI smoke tests for first launch, navigation, permission denial/re-grant, rotation, background/foreground, service stop/restart, camera/microphone session cleanup and diagnostics export.
6. Install/update-test on the POCO M6 5G / Android 15. Verify both fresh install and update from the current debug-signed candidate; record the exact OS/HyperOS build and observed failures.

**U0 exit:** clean build + all JVM tests + lint pass; no open critical/high crash or security issue; device smoke suite passes; debug and release signing are separated. Until then, keep artifacts labelled experimental.

### U1 — Production release candidate (0.8.0 stable)

1. Establish one owner-controlled production signing certificate and keep it unchanged for all production updates. Store key material only in the owner's secure location / CI secrets.
2. Explicitly plan the first debug-to-release transition: because the current APK is debug-signed, a differently signed production APK cannot be installed as an in-place update over it. Back up/export any valuable local app data and obtain owner approval before uninstall/reinstall.
3. Run clean CI from a fresh checkout: Gradle release build, JVM tests, lint/static checks, APK signature verification, package/version inspection, dependency license inventory and artifact checksum generation.
4. Run target-device QA on POCO M6 5G / Android 15, covering install, launch, update, permissions, background restrictions, reboot/recovery and all enabled hardware/capture flows.
5. Publish release notes with versionName, monotonically increasing versionCode, application ID, the full signing certificate fingerprint, APK size and SHA-256.

**U1 exit:** owner-signed APK + clean CI + device QA + no release-blocking defect. Only then can the Class Hub distribution plan proceed.

### U2 — Phone/Windows integration upgrade (proposed 0.9.x)

1. First pass the Windows W0 build/test gate; PR #24/#25 being merged is source progress, not proof that the 22 tests pass.
2. Coordinate against docs/SHARED_PROTOCOL.md before changing cross-platform message names, fields, protocol versions or security rules.
3. Complete and test mutually authenticated pairing, trust revoke/forget, local USB/LAN connection state, truthful capability negotiation and bounded reconnect behavior.
4. Integrate features only in small vertical slices: screen access/control through the approved ADB/scrcpy path; phone-to-PC allowlisted commands; safe local file transfer; then separately permission-gated camera/audio and fallback engines.
5. Keep local control independent of Firebase/cloud. Any cloud service, Firebase SDK, new permission, paid API or data upload requires a separate explicit owner decision.

**U2 exit:** both apps pass protocol compatibility tests and real POCO/ASUS end-to-end tests; unsupported capabilities remain clearly labelled.

### U3 — 1.0 stable milestone

- Complete the relevant P0–P8 gates in this plan, including security review, license/provenance audit, crash/restart/reconnect soak tests, signed packages and target-device acceptance.
- No arbitrary remote shell, hidden capture, permission bypass or unreviewed destructive action.
- Public APK hosting remains a separate P9 decision and uses only the already approved Class Hub Firebase Hosting boundary.
## Phase 0 — Audit and foundation
- Confirm repository ownership, branches, tools and Windows version.
- Inspect POCO Android build/HyperOS, ADB and debugging controls.
- Inspect ASUS laptop BIOS/UEFI, network adapters and supported wake states.
- Establish separate Android/Windows build pipelines and protocol compatibility tests.
- Windows stack: WPF/.NET 10 LTS UI/tray shell + Rust 1.100.0 sidecar for typed logic and process supervision; bounded JSON Lines over redirected child-process stdio for local IPC.
- Current Windows W0 source on `main`: WPF dashboard/tray shell with global exception hooks and bounded diagnostics; Rust health/capabilities/diagnostics/shutdown core; C# bounded UTF-8 JSONL supervisor with request correlation, bounded shutdown and deadline-aware outbound writes; a fake-core regression runner with 20 scenarios, including blocked-write termination and WPF tray lifecycle coverage. Draft PR #24 adds scenario 21 for unexpected process-exit notification; PowerShell verification and Windows/Linux CI workflows are present.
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

## Latest merged Windows W0 checkpoint — PRs #24 and #25 — 2026-12-13

- PR #24 merged as 2e249bff68b6e926023e2dd4e735bfd512fea349; PR #25 merged as b4c1d083233debb898da8f67c8f122ff682118a1.
- The main-branch Windows test harness remains at **22 scenarios**. PR #25 adds the Copy safe summary action and redaction/size-bound coverage; it does not establish a passing build.
- Main push run #54 (49140184142) ended with failure in both jobs. Both jobs returned steps: null and logs_url: null; no compiler, test or packaging command is evidenced as having executed.
- W0 remains **source implemented; verification pending**. Do not mark W0 verified or begin release-bound W1 phone/device-control work until a Windows x64 runner or the ASUS host executes the full gate successfully.

## Latest merged W0 checkpoint — PR #24 — 2026-12-13

- PR #24 was merged into `main` at merge commit `2e249bff68b6e926023e2dd4e735bfd512fea349`. The merged test harness now contains **22** scenarios: the unexpected process-exit notification case plus a case proving that a throwing `ProcessExited` subscriber is contained.
- Main push Actions run #51 (`49137428480`) completed with failure in both jobs. Both job records returned `steps: null` and `logs_url: null`; no compile, test or PowerShell command is evidenced as having executed.
- W0 remains **verification pending**. The PR merge confirms source integration only; it does not confirm that the 22 scenarios or the Windows application build pass.
- Android/Coconut, `shared/**`, Firebase, signing material and release/distribution configuration were not changed by the Windows PR #24 merge.
