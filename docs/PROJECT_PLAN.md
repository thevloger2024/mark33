# MARK 33 — Project Plan

Status (2026-12-14): **Coconut remains experimental Android 0.8.0-rc1 (versionCode 2); production signing and POCO QA remain open. Android-to-Android phone/tablet and Android-to-Windows workflows are planned, not implemented. Windows W0 source has 23 scenarios but remains unverified. Main run #81 (`49225889733`) was blocked before either job could start; the owner-provided annotation explicitly identifies a GitHub account billing restriction (recent payment failure or spending-limit condition). Both jobs report runner ID 0 and no executed steps, so this is an account/billing gate, not a demonstrated source-code failure. No production APK or Windows installer is released.**

## Current repository baseline — 2026-12-14 (latest status audit)

- **Android source/config:** Native Kotlin + Jetpack Compose remains in the existing repository-root `app/**` workspace. Current committed values: application ID `com.aistudio.coconut.m33kvt`, `versionName = 0.8.0-rc1`, `versionCode = 2`, `minSdk = 26`, `targetSdk = 36`, `compileSdk = 36`.
- **Experimental APK:** `app/coconut.apk` is a 23 MB debug-signed test artifact. Recorded APK SHA-256: `610f582980df299b8383892b37cf203229978d40c6156394fe909c5ae13d59a0`. Recorded signer subject: `CN=Android Debug`. The historical changelog fingerprint text is only 33 hexadecimal characters and is incomplete; recapture the full 64-character certificate SHA-256 from `apksigner` before release.
- **Android verification evidence:** The owner-reported latest local check is `:app:assembleDebug` **PASS**, Android Lint **0 errors**, **46/46 JVM unit tests PASS**, and `apksigner verify` **PASS**. These owner-reported checks were not rerun by this documentation-only update.
- **Android release blockers:** `app/build.gradle.kts` assigns `debugConfig` to both `debug` and `release`. No owner-controlled production release signing identity is established. Instrumentation/UI tests and physical POCO M6 5G / Android 15 checks remain **NOT RUN**. The current APK is for owner testing only.
- **Windows source:** PR #24, #25 and #28 are merged to `main`. The current Windows fake-core/WPF regression harness contains **23 scenarios**, including process-exit notification/subscriber containment and safe diagnostics-summary redaction/bounds. Source presence does not establish test success.
- **Latest Windows CI evidence:** Run #81 (`49225889733`) has two owner-visible annotations: `Rust tests + Windows-targeted .NET compile` job `151438085381` and `Windows x64 · Rust + .NET + W0.1 fake-core tests` job `151438084999` were not started because recent account payments may have failed or the spending limit needs to be increased. Both jobs have `runner_id=0`, empty steps and no logs. Runs #79 and #80 show the same pre-runner pattern. This confirms a GitHub account billing restriction; it does not demonstrate a Rust/.NET source compilation or test failure. The annotation does not distinguish whether the underlying condition is a declined/past-due payment or a spending budget/limit, which must be checked by the account owner under Billing & Licensing. W0 remains verification-pending; Rust format/tests/Clippy/Release, .NET Release build, all 23 scenarios and ASUS smoke remain **NOT RUN**.
- **Owner-reported Windows tooling:** `cargo fmt --all -- --check` previously **PASS**ed. `cargo test --all-targets` previously stopped before Rust tests because MSVC `link.exe` was unavailable. Clippy, Rust Release, .NET restore/Release build, all 23 Windows regression scenarios and ASUS UI smoke tests remain **NOT RUN**.
- **Distribution:** No owner-signed production Coconut APK, Windows installer/EXE or Class Hub Coconut download is verified or released. Public distribution remains gated by stable signing, clean CI and physical-device QA.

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

1. First pass the Windows W0 build/test gate; PRs #24, #25 and #28 being merged is source progress, not proof that the 23 regression scenarios pass.
2. Coordinate against `docs/SHARED_PROTOCOL.md` before changing cross-platform message names, fields, protocol versions or security rules.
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
- Current Windows W0 source on `main`: WPF dashboard/tray shell with global exception hooks and bounded diagnostics; Rust health/capabilities/diagnostics/shutdown core; C# bounded UTF-8 JSONL supervisor with request correlation, bounded shutdown and deadline-aware outbound writes; a fake-core regression runner with 20 scenarios, including blocked-write termination and WPF tray lifecycle coverage. Draft PR #24 adds scenarios 21–22 for unexpected process-exit notification and notification-handler exception containment; PowerShell verification and Windows/Linux CI workflows are present.
- Exit: Windows shell and Rust core compile independently; Rust unit tests/Clippy pass; WPF lifecycle smoke test passes; no Android/shared ownership violation. Current result: source and workflow are present, but main run #30 and its retry ended without usable step records/logs; no successful complete build/test or Windows installer is verified.
- Current Windows W0 source on `main`: WPF dashboard/tray shell with global exception hooks, bounded diagnostics and safe summary copy; Rust health/capabilities/diagnostics/shutdown core; C# bounded UTF-8 JSONL supervisor with request correlation, bounded shutdown and deadline-aware outbound writes; a fake-core/WPF regression runner with 23 scenarios, including blocked-write termination, process-exit notification/subscriber containment, diagnostics-summary redaction and tray lifecycle coverage. PRs #24, #25 and #28 are merged; PowerShell verification and Windows/Linux CI workflows are present.
- Exit: Windows shell and Rust core compile independently; Rust unit tests/Clippy pass; WPF lifecycle smoke test passes; no Android/shared ownership violation. Current result: source and workflow are present, but the latest main run #57 (`49140639935`) ended without usable step records/logs; no successful complete build/test or Windows installer is verified.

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

## Multi-device product expansion — owner request 2026-12-13

New product direction: in addition to Android Controller → Windows Target, Coconut must support Android Controller → Android Target (phones and tablets). The same Coconut install may act as Controller, Target/Host, or both where the OS/device supports it. Share semantic tool IDs, not assumed implementation parity. Windows host stays in MARK 33 Companion; Android host tools execute on the target Android device.

### New implementation track
- MD0: read-only audit of existing nine phases and exact code/test evidence. See docs/NINE_PHASE_IMPLEMENTATION_AUDIT.md.
- MD1: role model, target device identity, semantic capability catalogue and truthful readiness states.
- MD2: Android Target/Host lifecycle, visible notification and per-target permission/consent registry.
- MD3: LAN NSD/mDNS discovery, QR/fingerprint verification, authenticated Android-to-Android session and revoke/forget.
- MD4: optional Wi-Fi Direct; Wi-Fi Aware only when hardware/API supports; BLE only as discovery/low-bandwidth adapter.
- MD5: consented Android screen sharing and separately enabled gesture/HID input.
- MD6: implement the shared tool catalogue through per-platform adapters: telemetry, torch, camera/audio, files/SAF, app allowlisting, clipboard and diagnostics.
- MD7: Android-to-Windows Companion pairing and target transport, ADB/scrcpy, input, file and hardware adapters; this requires ChatGPT-owned Windows implementation.
- MD8: physical phone/tablet/laptop E2E matrix, permissions/revoke, network loss, security/soak, licence, package and release hardening.

Detailed workflow, role/state model, target adapter matrix, OS restrictions and acceptance criteria are in docs/MULTI_DEVICE_ARCHITECTURE_PLAN.md. Android implementation task prompt is docs/GOOGLE_AI_STUDIO_MULTI_DEVICE_UPGRADE_PROMPT.md.

### Lock-screen and hardware boundary
- Phone-to-tablet wake/display-on is best-effort and OS/OEM dependent. A screen being awake does not imply it is unlocked.
- Never bypass Android PIN, pattern, password, biometric or Windows sign-in/UAC. The target owner authenticates through OS-provided UI.
- Accessibility gestures require the target user to explicitly enable the service. MediaProjection needs fresh consent each new session on Android 14+. Camera/mic/SAF are individually granted on the target.
- Show Unsupported/Permission Required/Consent Required rather than pretending a device has a missing sensor, flash, radio or control interface.

### Implementation boundary
- The next Android batch is MD0 audit first, then MD1 model/tests. Do not ask Google AI Studio to generate all modes/tools at once.
- The next Windows work remains W0 verification and then W1 target host transport/ADB/scrcpy; current Windows W0 dashboard does not yet pair to a phone.
- Do not change shared protocol v1 unilaterally. The V2 multi-target additions in docs/SHARED_PROTOCOL.md are a proposal only until coordinated review and compatibility tests.
- This is an additive roadmap update. Existing U0–U3 Coconut release milestones and P0–P9 release gates remain in force.
## Latest Windows CI checkpoint — PR #30 / run #61 — 2026-12-13

- PR #30 is merged; it adds the runner-allocation audit and corrects active W0 status to the 23-scenario source baseline.
- PR #30 Actions run #61 (`49141383288`) failed in both Windows and Ubuntu jobs. Both job records have `steps: null` and `logs_url: null`; no source build or test command is evidenced.
- W0 remains **source implemented; verification pending**. Do not start release-bound device-control work or claim a verified Windows build until a runner executes real steps and the complete quality gate passes.
- The user-requested Android-to-Android target workflow is architecture/planning only. No Android source, shared protocol implementation, Windows transport or physical device connection was delivered in this documentation batch.
## Latest Windows CI checkpoint — main run #65 — 2026-12-13

- Main push run #65 (`49143968248`) failed in both Windows x64 and Rust/.NET jobs. Both job records returned `steps: null` and `logs_url: null`; no source build/test command is evidenced.
- W0 remains **source implemented; verification pending**. The 23 Windows regression scenarios are present in source but have not run successfully in an available Windows x64 job.
- Android-to-Android remains a planned workflow; do not describe it or the Windows connection flow as implemented until physical end-to-end tests pass.

## Latest Windows W0 checkpoint — PR #43 merged / main run #78 — 2026-12-14
- PR #43 merged at `a5e4debb714d867cebbbb3aea9e7aed114173fa4`; it isolates each `ProcessExited` subscriber and extends the existing test to ensure a throwing subscriber does not suppress a later observer. Total remains 23 scenarios.
- Main run #78 (`49150638741`) failed before runner allocation. Both jobs `151196485267` and `151196485562` report runner ID 0, empty steps and no logs; build/tests are **NOT RUN**, not source failures.
- Runs #75–#77 show the same pattern. The failure annotation text is not accessible through the current GitHub connector; root cause remains unconfirmed.
- W0 still requires Rust format/tests/Clippy/Release, .NET Release build, all 23 WPF/fake-core scenarios and ASUS laptop smoke. W1 ADB/device control, installer and release remain gated.
- PR #44 run #79 (`49151062413`) was retried on 2026-12-14 (attempt 2). Both jobs `151436821595` and `151436821867` again failed with `runner_id=0`, empty steps and no logs; the retry still did not start a build or test command. The runner/dispatch cause remains unconfirmed.
- No Android/Coconut APK or source, auth/Firebase, signing, shared protocol, workflow settings, paid budgets or deployments changed in this checkpoint.

## Current cross-platform release-readiness checkpoint — 2026-12-26

The project owner explicitly unfreezes Android and assigns ChatGPT to complete and re-check the existing Coconut application, including source, environment, build and CI workflows. This supersedes the Android freeze recorded on 2026-12-14. The active single-writer branch for this foundational batch is `agent/chatgpt/release-readiness-2026-12-26`.

### Repository evidence at the start of this batch
- Main SHA: `322a0e0e45789a2f88549fd82e89a6d41565e5eb` (2026-12-21).
- Android workspace: 95 committed Kotlin/resource production files, 13 JVM unit-test source files, and no `app/src/androidTest/**` instrumentation test tree.
- Android CI: no Android-specific GitHub Actions workflow existed; only `.github/workflows/windows-w0.yml` was present.
- Android release signing: `app/build.gradle.kts` explicitly assigned the custom debug signing configuration to both Debug and Release. The root `debug.keystore` is not tracked in this repository.
- Android source: Android Keystore identity and QR offer are present; local Target Host foreground-service standby and local adapters are present. The repository did not contain an Android NSD/mDNS listener or authenticated peer-session transport.
- Windows PR #116 WN-045 Actions run #51913226106 completed SUCCESS for both Rust/.NET and Windows x64 verification/installer-candidate jobs. This proves only that Windows PR CI run, not Android or peer readiness.

### REL-001 — environment, signing and CI fixes
- Separate Debug and Release signing. Preserve the prior local `debug.keystore` signer only when that ignored local file exists; clean checkouts use Gradle's standard debug signing. Release stays unsigned unless all four `COCONUT_RELEASE_*` environment values are supplied together and the referenced keystore exists.
- Pin Gradle 9.3.1 wrapper SHA-256.
- Add `.github/workflows/android-ci.yml` to run JVM tests, Debug/Release lint, Debug/Release APK builds and assert that CI Release output is unsigned.
- Update ownership and safety rules to match the 2026-12-26 direct authorization. Keep one active writer and security/release safeguards.

### Exact files
Modified: `app/build.gradle.kts`, `gradle/wrapper/gradle-wrapper.properties`, `AI_TEAM_HUB.md`, `AGENTS.md`, `PROJECT_SAFETY_RULES.md`, `docs/AI_OWNERSHIP.md`, `docs/PROJECT_PLAN.md`, `docs/AI_CHANGELOG.md`.
Added: `.github/workflows/android-ci.yml`.

### Acceptance and boundaries
Preserve application ID `com.aistudio.coconut.m33kvt`, version `0.8.0-rc1`/versionCode 2, local Debug identity when present, user data, existing Android/Windows workflows and Class Hub auth/data. No protocol-v1 changes, Firebase activation, permission additions, secrets, APK deployment or production release. Automated CI is required; owner-operated POCO/ASUS/two-Android testing is deferred until implementation is substantially complete. Rollback by reverting this PR, preserving any ignored local debug keystore and user data.

## REL-002 — Android QR pairing envelope compile failure — 2026-12-26

### Failure evidence
Android CI run `51916327365` reached the Gradle compile/test task and failed with the Kotlin compiler error:

`No parameter with name 'publicKeySpkiB64' found.`

The source mismatch is precise: `KeystoreIdentityManager.createPairingOffer()` already obtains the Android Keystore certificate's public-key SubjectPublicKeyInfo and passes it to the constructor, but the app-owned `PairingOfferEnvelope` serializer model had no matching property. The coordinated `shared/protocol/pairing/PairingModels.kt` model already declares this optional property.

### Fix
- Add `publicKeySpkiB64: String? = null` to the Android app's QR offer envelope, matching the existing shared field name, type and default.
- Add JVM contract tests for public-key serialization/round-trip and decoding of a legacy QR offer without the optional key.
- Do not change shared protocol-v1 message names, the QR expiry, cryptographic algorithms, pairing trust state, or private-key handling.

### Acceptance
Rerun Android CI: JVM tests, Debug/Release lint, Debug/Release assemble and unsigned Release verification. This source fix is not complete until the new CI run passes.

### REL-001 local signing/environment protection follow-up

The current root repository snapshot has no `.gitignore`. Add minimal ignore rules for machine-local Android/Gradle configuration, generated local build state and signing containers only. The existing tracked `app/coconut.apk` and source assets must remain tracked and unchanged. The Debug build may use a local root `debug.keystore` only if it already exists; that file must never be committed. Release signing values remain owner-managed environment inputs.

## REL-003 — Inbound QR pairing offer validation — 2026-12-26

### Objective
Add a strict pure-Kotlin policy boundary for untrusted QR payloads before any UI can present a target as ready to pair. A valid offer is not a trusted device and is not a connected session.

### Checks
- Bound QR input to 16 KiB and reject malformed/unsupported JSON.
- Require protocol v1, exact MARK 33/Coconut identity, bounded device model, valid device ID and a six-digit verification code.
- Require a 16-byte URL-safe Base64 nonce.
- Require a decodable EC P-256 SubjectPublicKeyInfo; bind its SHA-256 fingerprint and derived Coconut device ID to the envelope.
- Require valid issue/expiry timestamps, reject future-issued offers outside the clock-skew tolerance, expired offers and lifetimes beyond the configured 120 seconds.
- Treat legacy offers without a public key as decodable for compatibility but not eligible for trusted import.

### Files
- Added `app/src/main/java/com/mark33/coconut/pairing/PairingOfferValidator.kt`.
- Added `app/src/test/java/com/mark33/coconut/PairingOfferValidatorTest.kt`.
- Updated this plan, `AI_TEAM_HUB.md` and append-only `docs/AI_CHANGELOG.md`.

### Acceptance and limits
Run Android JVM tests, lint and Debug/Release assembly in the PR CI. No network listener, peer trust record or connection state is created in REL-003. Existing QR generation and old model decode behavior remain unchanged. Physical Android/Windows pairing remains NOT RUN.


## REL-003 source-review correction — 2026-12-26

The first validator draft referenced a shared `PairingConstants` object that is not part of the app-local package. Replace those references with the already existing `ProtocolContractInfo` identity constants and local validator constants, avoiding a shared-contract dependency. Correct the oversized-payload test fixture to use non-blank data so the size guard, rather than the empty-input guard, is exercised. These are static review corrections before the CI gate.


## PAIR-001 — Inbound QR scanning and v1 peer identity validation — 2026-12-26

### Delivered source foundation
- Add a user-invoked CameraX scanner using the existing ZXing core dependency.
- Request CAMERA permission only when scanning is selected; stop/unbind the camera when the dialog closes.
- Bound the frame analyzer and QR payload; validate strict JSON, version/project/app, identity ID, SPKI, exact P-256 curve, fingerprint binding, nonce and expiry.
- Accept both `coconut-` and `windows-` peer identity prefixes while verifying the identity ID against the key fingerprint.
- Show decoded identity as **validated / not paired** only. Invalid payloads are rejected; no trust record is stored.
- Align Android and Windows v1 QR offer lifetime to 120 seconds; Windows creation and policy guard must reject longer lifetime.

### Acceptance boundary
- Android JVM + Windows pairing unit tests and both platform CI gates must pass on the latest PR head.
- Scanner UI/device camera, on-device decoding, true peer challenge/response, TLS/authenticated session, trust persistence, LAN discovery and all remote capability operations remain NOT RUN / NOT IMPLEMENTED until separately delivered.
- This batch does not authorize or imply a connected state, app release, Firebase/Class Hub publication or physical device acceptance.


## PAIR-002 — Cross-platform identity and nonce hardening — 2026-12-26

### Security rules implemented
- Device IDs are platform-prefixed (`coconut-` or `windows-`) plus the first 12 lowercase hex characters of SHA-256(SPKI). Windows inbound QR validation and persisted key-bearing trust records verify this binding.
- Both platforms require the exact NIST P-256 curve parameters, not merely any EC key with a 256-bit field.
- Pairing nonces are exactly 16 bytes represented as canonical unpadded Base64URL (22 characters); padded/noncanonical encodings are rejected.
- Both sides enforce an offer lifetime of no more than 120 seconds.
- Both sides enforce QR payload length and UTF-8 bytes <=16 KiB and device model length <=128 characters.
- Android UI shows the six-digit code from a scanned Windows offer so that the user can compare both screens. It still labels the result as identity-validated, not paired.

### Verification
Added Android and Windows unit tests for each new policy boundary. Android and Windows CI on the latest head must pass before this batch is considered verified. No scanner/transport hardware tests or end-to-end connectivity are claimed.


## PAIR-003 — Windows pairing policy and expiry display parity — 2026-12-26

- Removed the final stale five-minute service-level offer check; all Windows creation, policy and service-level validation now use the same 120-second constant.
- Windows UI says QR expiry is two minutes and both pairing countdown placeholders show 02:00.
- Windows offer/challenge timestamps are parsed using invariant ISO-8601 UTC DateTimeOffset handling.
- Challenge request IDs are bounded to 12–64 URL-safe characters; trusted-device model names are bounded to 128 characters; nonce validation messages explain exact canonical 16-byte encoding.
- Added regression coverage for oversized challenge IDs and trusted-device models.
- Latest CI must verify this revision; no test/device completion is inferred from source edits.

 
## REL-004 — Android test compile repair — 2026-12-26

The latest Android CI run identified a Kotlin syntax error in the backtick-named challenge-signing test in `CoconutViewModelPairingTest.kt`: the declaration omitted `()` before the expression body. The empty parameter list is restored. Acceptance is a successful new-head Android run covering unit tests, lint, Debug/Release assemble and unsigned Release verification, with Windows regression CI also green.


## SESSION-001 — Truthful persistent-session probe state — 2026-12-27

### Finding
The Android persistent-session coordinator does not yet perform LAN discovery or send an authenticated peer heartbeat. It runs a local availability/retry loop and intentionally keeps `isCompanionConnected = false`, but its state model and capability summary still exposed a heartbeat counter and a fixed 15-second heartbeat interval. That interval was not used by the retry loop. This wording could make local monitoring appear to be a live peer heartbeat.

### Change
- Rename the state counter and timestamp to `probeCount` and `lastProbeUtc`.
- Remove the unused `heartbeatIntervalMs` / `heartbeatIntervalSeconds` setting rather than implying a cadence that is not implemented.
- Label the dashboard, capability summary and readiness audit as local probes only; explicitly state that peer heartbeat/connection is not active.
- Preserve the existing bounded exponential-backoff policy and the fail-closed disconnected state.

### Additional wording correction
- Rename the UI phase from `PROBING` / “Probing Companion” to `LOCAL_PROBING` / “Checking Local Availability”.
- Replace “Awaiting Windows Companion” and “no Windows companion response” copy with local availability-check/retry wording; the coordinator never attempts a peer connection in this task.
- Keep all network/peer status disconnected until a reviewed authenticated transport is implemented.

### Acceptance
Android unit tests, Debug/Release lint and Debug/Release assembly must pass on the PR head. This is a correctness/observability repair only; it does not implement discovery, transport, mTLS, trust import, remote actions or device acceptance.


## PAIR-005 — Reciprocal Windows identity proof and explicit Android local trust — 2026-12-27

### Objective
Complete the missing proof direction after Windows has verified an Android Keystore signature. Android creates a fresh one-time challenge addressed to the Windows identity from a previously validated QR offer. Windows signs the canonical protocol-v1 challenge payload with its existing OS-protected identity key and returns a bounded JSON/QR response. Android verifies that response against the SPKI carried by the same validated QR offer.

### Android verification rules
- Bind the pending challenge to the same unexpired, previously validated Windows offer (device ID, model, fingerprint and SPKI).
- Check request ID, challenge nonce, issue/verify timestamps, 30-second challenge TTL and canonical bounded ECDSA signature; verify SHA-256withECDSA against the offer's public key.
- Recheck challenge freshness at the later user approval tap; reject stale challenges and reused proof request IDs.
- Persist only the Windows public SPKI, fingerprint, model, device ID and timestamps in bounded DataStore preferences, and only after the user presses “Trust Windows on this device”. Capabilities remain empty.
- Provide a local Forget control. Forgetting removes only this Android trust record; it does not notify or revoke the Windows-side record.

### Windows UI
After Windows verifies and stores the Android identity proof, show a reciprocal proof panel. The operator pastes the fresh Android-created challenge JSON; Windows verifies its target is the local Windows identity, signs it once using the PAIR-004 hardened helper, and displays a signed response QR/copy action. The response display/copy expires with the 30-second challenge. The panel explicitly states it grants no live connection or remote capabilities.

### Security and compatibility boundaries
- No protocol-v1 wire field/schema change; existing canonical payload remains requestId|deviceId|nonce|issuedAtUtc.
- Private keys remain in AndroidKeyStore / Windows OS-protected key storage. Only the Windows SPKI is stored on Android.
- No LAN discovery, listener, sockets, TLS/mTLS session, connection heartbeat, remote command, permission, Firebase/Auth, release signing, deployment or production release is implemented by this task.
- This is reciprocal proof-of-key-possession plus a user-approved local public identity record. It is not an authenticated peer session and must not be represented as connected or fully paired for remote control.

### Verification
Android unit tests cover valid/invalid signature, request/nonce/target mismatch, expired offer/challenge, fingerprint/device-ID binding, and explicit local trust/forget/replay/expiry behavior. Windows W0 CI must verify XAML/WPF compilation and the reciprocal challenge UI against PAIR-004 signing guard. Physical camera, clipboard, two-device and real LAN acceptance remain NOT RUN until owner hardware testing.


### Reciprocal-proof limitation for later transport work
The current protocol-v1 PairingChallenge/PairingConfirm canonical signature does not include an Android requester identity, and this UI exchange is manually relayed by QR/copy. PAIR-005 therefore proves possession of the Windows key against the Windows offer and challenge and requires local user approval, but it does not create a transcript-bound authenticated channel or cryptographically prevent QR relay between Android requesters. Do not use this proof alone to authorize network sessions or remote commands. A versioned requester-bound handshake plus authenticated TLS/mTLS and target consent must be designed and verified before transport/remote-control implementation.

### PAIR-005 trust-save boundary follow-up
- `CoconutViewModel.trustWindowsPeer` accepts only `WindowsPairingProofValidationResult.Valid`, not a free-standing peer identity candidate.
- Before DataStore write it serializes the signed confirm again and re-runs `WindowsPairingProofValidator` against the currently pending challenge and validated offer, requiring exact result/peer/confirm/time equality.
- This ensures a forged `WindowsPeerIdentity` object from another caller cannot by itself authorize a trust record.


### PAIR-005 trust API hardening follow-up
- The ViewModel public trust-save entry point now accepts only `WindowsPairingProofValidationResult.Valid`; it does not accept a standalone `WindowsPeerIdentity` candidate.
- Immediately before saving, the ViewModel serializes the signed confirm and independently revalidates its ECDSA signature against the active challenge and original validated offer. It requires exact peer, confirm and verified-time equality with the revalidated result.
- The ViewModel test now creates a real P-256 ECDSA signature and exercises expiry-before-approval, fresh proof success, replay rejection, zero capabilities and local forget.


### PAIR-005 proof forgery regression
- Extended the ViewModel trust-save regression test to pass a `Valid` result with a forged ECDSA signature and matching peer metadata; the ViewModel must reject it and leave the local trust store unchanged.
- The same test then checks approval after the 30-second TTL is rejected, before a fresh valid signature can be stored.
### Review follow-up — capability detail and Hub history — 2026-12-27

**Finding:** Greptile review of PR #120 correctly noted that the expanded CapabilityRegistry detailNote still advertised a fixed “15s heartbeat”, despite removing that unused interval and describing the summary as local probes only. Review also found that six prior dated Hub status lines had been replaced with duplicate copies of one current update.

**Implemented correction:** CapabilityRegistry detailNote now describes the visible foreground service, local Wi-Fi observation and bounded local probe/backoff state, explicitly stating that no authenticated peer heartbeat or Windows connection is active. The existing Phase 3 capability test now asserts local-probe wording, the absence of a fixed “15s” claim and the no-peer-heartbeat statement. AI_TEAM_HUB.md contains one new current update while preserving all six earlier dated records from main.

**Exact paths:** app/src/main/java/com/mark33/coconut/core/CapabilityRegistry.kt; app/src/test/java/com/mark33/coconut/CoconutPhase3PersistentSessionTest.kt; docs/PROJECT_PLAN.md; AI_TEAM_HUB.md; docs/AI_CHANGELOG.md.

**Acceptance / verification:** PASS on PR head `f338f92544460c79afe9f8ec9b26cad9eb316249`, Android CI run `52060743995` SUCCESS: `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:lintRelease`, `:app:assembleDebug` and `:app:assembleRelease` completed successfully; CI Release candidate was verified intentionally unsigned. The Phase 3 regression assertions are included in the passing unit-test task. No peer heartbeat, authenticated transport or physical-device test is claimed.

**Rollback:** Revert only the review follow-up changes; retain the previously correct local-probe state model and restored historical Hub records.

