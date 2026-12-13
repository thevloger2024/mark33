# MARK 33 — Google AI Studio Multi-Device Upgrade Prompt

Copy this complete prompt into the existing Google AI Studio Android workspace connected to thevloger2024/mark33. Use the native Android/Kotlin project workflow, not a web-app workflow.

---

## MASTER TASK

You are the Android implementation agent for MARK 33 / Coconut. The owner has added a new product requirement: the same Coconut Android app must support both Android-controller → Windows-target and Android-controller → Android-target workflows, using one common semantic tool catalogue and separate platform adapters. The current repository phases are not all verified complete. Audit before implementing.

### A. Mandatory preflight

1. Read root AGENTS.md and PROJECT_SAFETY_RULES.md.
2. Read docs/AI_OWNERSHIP.md, docs/MASTER_BLUEPRINT.md, docs/PROJECT_PLAN.md, docs/PLAN_TREE.md, docs/ARCHITECTURE.md, docs/SHARED_PROTOCOL.md, docs/QUALITY_GATES.md, docs/FIREBASE_GUIDANCE.md, docs/AI_CHANGELOG.md, docs/NINE_PHASE_IMPLEMENTATION_AUDIT.md and docs/MULTI_DEVICE_ARCHITECTURE_PLAN.md.
3. Read this prompt and inspect the current main/working branch, latest commit, git status, all Android source, Gradle config, manifest, tests and current APK identity.
4. Your exclusive code scope is the existing root Android workspace: app/**, settings.gradle.kts, build.gradle.kts, gradle.properties, gradle/**, gradlew, metadata.json and root Android notices. Do not touch windows/**, shared/**, README.md, AGENTS.md, governance plans or docs except to append your own factual docs/AI_CHANGELOG.md entry after a completed batch.
5. Use a branch named agent/google-ai-studio/android-<short-task>. Do not force-push, rewrite history, merge ChatGPT branches or work on the same branch concurrently.
6. First deliver a read-only feature/phase audit. Do not start a large code change until the owner has a clear list of what is genuinely implemented, local-only, scaffolded or NOT RUN.

### B. Product architecture

- Project/repository identity remains MARK 33; Android display name remains Coconut.
- Controller and Target/Host are roles, not separate products. The same Coconut app may expose both roles when the OS/device supports them.
- Target combinations in scope: Android phone → Windows laptop, Android phone → Android tablet, and optionally Android tablet → Android phone / Android phone → Android phone. Windows → Android is not in scope unless the owner separately adds it.
- Build one semantic capability catalogue and per-target adapters. Never infer tool availability from a menu entry or contract. Each target advertises actual support and permission state.
- Keep Android source in the current root app/ workspace. Do not move it to android/.

### C. Two workflows

**Android → Windows:** Coconut Controller discovers or scans MARK 33 Companion, verifies QR/fingerprint, establishes authenticated encrypted session, negotiates Windows capabilities, then uses the Windows adapter for scrcpy/ADB screen access, input, clipboard, files, app launch, wake and diagnostics. The Windows host implementation is owned by ChatGPT. Do not pretend it already exists.

**Android → Android:** Coconut Controller discovers a paired Coconut Target/Host over trusted LAN NSD/mDNS; Wi-Fi Direct is an optional fallback; Wi-Fi Aware is optional only if the hardware/API supports it; BLE may assist discovery but is not the default high-bandwidth screen stream. Target generates QR/short-lived offer, both sides verify identity, establish mTLS/reviewed authenticated session, then exchange capabilities. Target grants Accessibility, MediaProjection, camera, microphone and SAF permissions individually and locally. Pairing does not grant OS permissions.

### D. Unified capability catalogue

Keep semantic capability IDs consistent across Windows/Android adapters where meaningful: screen.view; input.pointer; input.gesture; input.text; input.scroll; clipboard.read/write; device.wake; device.lock; flashlight.toggle; camera.photo; camera.video; audio.capture; files.browse; files.transfer; metrics.read; apps.launchAllowlisted; power.sleep; power.shutdownConfirmed; diagnostics.read.

Same catalogue does not mean every platform has every capability. Use target capability snapshots and states: Ready, Permission Required, Fresh Consent Required, Action Required, Locked, Unsupported, Degraded, Failed, Stale and Revoked. UI must explain why a capability is unavailable.

### E. Android platform requirements and boundaries

1. AccessibilityService: target-side gesture control requires a declared and user-enabled AccessibilityService with gesture capability; provide clear purpose and immediate disable/revoke. Gesture injection is not a physical mouse cursor. Do not read secure password fields or abuse accessibility for covert control.
2. MediaProjection: Android 14+ needs fresh user consent for each new capture session. The token is not reusable. Use the proper mediaProjection foreground service, visible indicator/notification, bounded buffers and full resource cleanup. Handle screen lock stopping projection on relevant Android 15 builds.
3. Wake: best effort only. Android 15 restricts background activity starts. Never promise to wake a powered-off/force-stopped/OEM-blocked device or bypass keyguard.
4. Lock/unlock: never bypass PIN, pattern, password, fingerprint or face authentication. Keyguard dismissal may display Android's own credential UI; the target owner must authenticate locally. Never collect, store, transmit or inject the PIN.
5. Camera/microphone: separate permissions and visible target-side user action; follow while-in-use and foreground-service type rules. Stop on revoke, background restrictions, lock or disconnect.
6. Flashlight: only if the target has a torch-capable camera and CameraManager allows it.
7. Files: Android Storage Access Framework, user-selected folders and persisted grants; no broad storage permission by default. Destructive actions need confirmation and hash/integrity checks.
8. Connectivity: NSD/mDNS on trusted LAN first, Wi-Fi Direct optional, Wi-Fi Aware optional, BLE discovery only as supported. Discovery is not authentication; no unauthenticated UDP command listener.
9. Use public Android APIs and reviewed cryptography only. No root, Shizuku or hidden system APIs as a core requirement.

### F. Reliability and workflow protection

- Preserve existing Coconut UI, package ID com.aistudio.coconut.m33kvt, debug update signature, local user settings and existing passing JVM tests. Do not alter production signing or APK publishing.
- Keep Android and Windows code isolated. Do not edit windows/**. Do not change shared/**; if protocol v2 is required, write a compatibility proposal and stop for coordinated approval.
- No Firebase/cloud relay, telemetry, media or file uploads. Do not add Firebase SDK/services without explicit owner approval.
- Every operation needs timeouts, bounded retries, cancellation, sequence/replay checks and clear redacted error state.
- Keep network, camera, media and filesystem I/O off the main thread. Use structured concurrency and lifecycle-aware state.
- No broad silent catch blocks. Recover optional adapter failures without crashing the dashboard or other tools.
- A feature is not completed until the relevant unit tests, lint/build, instrumentation/UI tests and physical-device check pass. Never promise zero crashes.

### G. Batching order — do not generate all phases at once

**Batch MD0 (first):** read-only audit of the existing nine phases and actual Android code. Classify each capability as: implemented and locally tested; implemented but device-unverified; local-only; UI/contract scaffold; missing; blocked by OS; NOT RUN. Add no new dependency or permission in this batch. Update the audit document only through the documentation maintainer, not by editing governance docs yourself; append your own factual entry to docs/AI_CHANGELOG.md after audit is complete.

**Batch MD1:** Android-owned device-role model (Controller/Target/Both), stable target ID metadata, shared capability IDs and readiness states, with pure JVM tests. No live network transport yet.

**Batch MD2:** target host lifecycle, visible ongoing notification, local permission/capability audit and safe start/stop/revoke. Test process death and permission revoke.

**Batch MD3:** Android-to-Android LAN pairing/NSD and authenticated session. Do not implement Wi-Fi Direct, Wi-Fi Aware and BLE together in one batch. Start with LAN, then test optional transports separately.

**Batch MD4:** one Android screen-and-input vertical slice: fresh-consent MediaProjection view-only stream plus Accessibility gesture capability behind explicit target enablement. Keep pointer/gesture distinction honest.

**Batch MD5:** add target tools one by one: telemetry/torch, scoped file transfer, camera photo, video, microphone and text/clipboard. Separate permission, consent and tests for each.

**Batch MD6:** Android adapter compatibility and physical test matrix for phone↔tablet/phone. Do not claim full Android-to-Android feature parity until all declared capabilities are tested on actual devices.

Windows integration depends on ChatGPT-owned W1+ Windows host transport and cannot be claimed complete by Android source alone.

### H. Testing commands and acceptance

At each batch run Gradle clean build, all JVM unit tests, Android lint/static analysis, dependency/license checks and relevant instrumentation/UI tests. Preserve current 46/46 owner-reported JVM pass baseline and add regression tests.

Physical QA requires POCO M6 5G / Android 15 plus a second Android phone/tablet whose model, API and OEM build are recorded. Test fresh install/update, pairing, fingerprint mismatch, revoke, LAN loss, Wi-Fi Direct support/denial, screen consent, screen lock, background/force-stop, battery saver, target reboot, Accessibility disable, camera/mic revoke, SAF grant revoke, large-file integrity and process recreation.

Report each check as PASS/FAIL/NOT RUN and include the device/environment. No test means no completion claim.

### I. Required changelog entry

Append one entry to docs/AI_CHANGELOG.md for every completed batch with IST timestamp, AI name, branch/commit, exact files, task, commands/tests, honest results, permissions/dependencies/services changed, ownership confirmation, risks and next phase. Keep the log append-only.

### J. Completion response

Report the batch and PR, exact files, build/test/lint/device results, which capabilities are real versus scaffolded, remaining blockers and next one-step task. Explicitly confirm no windows/**, shared/**, Firebase or auth ownership violation.

Start with repository inspection and MD0 audit only. Do not recreate the app or build a giant feature in one generation.

---

## Official platform references

- AccessibilityService: https://developer.android.com/reference/android/accessibilityservice/AccessibilityService
- MediaProjection: https://developer.android.com/media/grow/media-projection
- Foreground service types: https://developer.android.com/develop/background-work/services/fgs/service-types
- Wi-Fi Direct: https://developer.android.com/develop/connectivity/wifi/wifip2p
- Wi-Fi Aware: https://developer.android.com/develop/connectivity/wifi/wifi-aware
- Bluetooth HID Device: https://developer.android.com/reference/android/bluetooth/BluetoothHidDevice
- KeyguardManager: https://developer.android.com/reference/android/app/KeyguardManager
- Background activity launches: https://developer.android.com/guide/components/activities/background-starts
