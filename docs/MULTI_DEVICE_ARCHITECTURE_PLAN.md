# MARK 33 — Multi-Device Architecture and Implementation Plan

**Product:** Coconut (Android) + MARK 33 Companion (Windows)
**Repository:** thevloger2024/mark33
**Status:** Proposed architecture; Android-to-Android and Android-to-Windows end-to-end connections are not yet implemented or verified.
**Owner split:** Google AI Studio owns Android source; ChatGPT owns Windows source; shared protocol is coordinated and versioned.

## 1. Product decision

MARK 33 must support two primary connection workflows using one shared semantic tool catalogue:

1. **Android controller → Windows target:** Coconut on a phone/tablet controls an owner-paired Windows computer through the MARK 33 Companion host.
2. **Android controller → Android target:** Coconut on one phone/tablet controls another owner-paired Android phone/tablet running Coconut in Target/Host mode.

The same Coconut APK can present Controller mode, Target/Host mode, or both roles on supported hardware. The user chooses the role during onboarding or from the trusted-device screen. A device may control another device while also acting as a target, subject to OS foreground and background limits.

Do not build two independent feature products. Build one capability catalogue and protocol model, with separate platform adapters and workflow screens for Windows and Android targets. A tool only appears as usable when the selected target reports that it actually supports it.

## 2. Shared tool catalogue; platform-specific execution

Every paired device reports a capability snapshot. The controller shows the intersection of: (a) tools requested by the user, (b) the target OS adapter, (c) hardware availability, (d) target-side grants/consent, and (e) current session state.

Canonical semantic tool groups:

| Tool group | Windows target adapter | Android target adapter |
|---|---|---|
| Screen view / stream | Official scrcpy through authorized ADB as primary path; future reviewed stream adapter where appropriate | MediaProjection with fresh OS consent per new session; visible foreground service; screen-lock/OS stop handling |
| Pointer, tap, swipe, scroll | Windows input adapter within the logged-in desktop session; protected desktop/UAC remains blocked | Target-side AccessibilityService for explicit gesture support, or optional Bluetooth HID profile where genuinely supported; never imply every tablet exposes a hardware mouse cursor |
| Keyboard / text | Authenticated typed input to the active user session; allowlist supported shortcuts | Optional target-side custom IME or accessibility text actions where supported; do not read or inject into secure password fields |
| Wake / display | Best-effort supported sleep/wake path after BIOS, adapter and network audit | Best-effort wake/display-on through an eligible OS activity/service path; not a promise to defeat force-stop, Doze, OEM limits or lock-screen policy |
| Lock | Lock the Windows session when enabled | Use supported Android device-lock APIs only if the OS/device policy grants them; no remote unlock or credential bypass |
| Flashlight | Not generally applicable; report Unsupported unless an approved external capability exists | CameraManager torch control if target hardware has a flash and the OS grants it |
| Camera / photo / video | Optional future Windows webcam adapter; disclose camera LED/privacy state | Target-side CameraX/Camera2 with target camera permission, visible session and foreground restrictions |
| Microphone / audio | Optional future Windows audio capture adapter after a separate privacy review | Target-side MediaRecorder/AudioRecord with independent microphone permission and visible foreground recording session |
| Files / media | Scoped Windows folders, explicit folder grants and destructive-operation confirmation | Android Storage Access Framework (SAF) grants; no broad storage permission by default; confirm delete/overwrite |
| Hardware telemetry | Windows APIs for battery/power/network/storage/process metrics where available | Target-side BatteryManager, StatFs, ActivityManager, thermal/network/signal/brightness readings where available; timestamp every reading |
| Apps / power actions | Allowlisted app launch; confirmed sleep/shutdown; no arbitrary shell | Open allowlisted/launchable apps through public Android intents; lock action only where supported; no arbitrary command execution |
| Clipboard | Explicit per-session clipboard capability and user-visible state | Explicit per-session clipboard capability; avoid silently synchronizing sensitive clipboard content |
| Diagnostics | Version, adapter readiness, helper health, redacted support bundle | OS/API/hardware capabilities, permission state, service health, redacted diagnostics |

Shared names define user intent, not a guarantee of identical OS implementation. If a target cannot provide a tool, report Unsupported or Permission Required and do not emulate a success state.

## 3. Device roles and connection state machine

### 3.1 Roles
- **Controller:** sends signed, typed and capability-scoped requests.
- **Target/Host:** owns the resource being controlled, receives requests, enforces local permissions/consent and executes only target-platform adapter actions.
- **Windows host:** MARK 33 Companion + Rust core + WPF dashboard; owns the approved ADB/scrcpy host tooling and Windows OS integrations.
- **Android host:** Coconut Target/Host service; owns its local Android adapters, user-visible notifications and OS-granted permissions.

### 3.2 State machine
Use the same high-level states on both connection types:

1. Discovered (not trusted)
2. Pairing Offered
3. Identity Verification Required
4. Paired / Trusted (not connected)
5. Connecting
6. Authenticated Session
7. Capability Negotiation
8. Connected — Partial Capabilities or Connected — Full Required Capabilities
9. Degraded / Reconnecting
10. Permission Required / Fresh Consent Required / Locked / Unsupported
11. Disconnected
12. Trust Revoked / Device Forgotten

Never label a device Fully Connected before identity authentication, transport security, protocol compatibility, liveness and required base capabilities are verified. Optional capabilities keep their own states.

### 3.3 Pairing and trust
- Generate a unique platform-protected key identity per installation/device. Android uses Android Keystore; Windows uses DPAPI/CNG or another OS-protected store.
- Exchange short-lived QR/code offers, verify a matching fingerprint on both screens, and complete an authenticated key handshake. QR/code is only a bootstrap, not the long-term secret.
- Bind the trust record to a stable device ID, platform, app version, public-key fingerprint and granted capability scopes.
- Each target must approve the pairing locally. A controller never silently enrolls a target.
- Provide Disconnect, Revoke Trust and Forget Device on both sides. Revoke invalidates active sessions, cached endpoints and delegated capability scopes.

## 4. Android → Android workflow

### 4.1 First-time setup
1. Install Coconut on both Android devices. Select one as Controller and the other as Target/Host; both can enable both roles if the OS/device supports it.
2. On the target, run the readiness audit: API level, manufacturer/OS, Wi-Fi Direct/Wi-Fi Aware support, cameras/flash, display, storage, accessibility availability, foreground-service support and current grants.
3. The target user creates a short-lived pairing QR/code. The controller scans it; both users verify the target name/platform and fingerprint.
4. Establish the encrypted authenticated session and persist the target public identity in OS-protected storage.
5. The target grants optional tools individually: Accessibility gesture control, camera, microphone, MediaProjection, SAF folders, clipboard, or any other platform capability. Pairing alone never grants these.
6. The two devices exchange capability snapshots and display the available shared tool catalogue.

### 4.2 Network discovery / transport preference
1. **Same trusted Wi-Fi LAN:** service discovery (Android NSD/mDNS) for discovery, then connect to the target's authenticated TLS endpoint. Discovery packets never authorize commands.
2. **Wi-Fi Direct:** optional peer-to-peer transport when both device chipsets/OS builds support it and the user accepts system prompts. Add the correct nearby-device permissions and target API guards.
3. **Wi-Fi Aware:** optional transport only when both devices report hardware/API support; never assume it exists on every POCO/tablet.
4. **Bluetooth LE:** optional discovery/proximity/bootstrap or low-bandwidth control channel; do not use as the primary high-frame-rate screen/media stream.
5. Prefer LAN/Wi-Fi Direct for high-throughput screen and file transfer. Show the selected transport and measured/estimated quality. Provide manual reconnect and bounded exponential backoff with jitter.

### 4.3 Control workflow
1. Controller selects a trusted target and opens its capability dashboard.
2. Target reports fresh capability/permission state and a timestamp.
3. User taps Screen, Pointer, Keyboard, Flashlight, Camera, Audio, Files or Telemetry.
4. If target-side consent/grant is required, the target displays its own OS/user consent flow; controller cannot auto-grant it.
5. The target adapter executes the command only after checking device identity, session expiry, sequence, capability scope, target lock/foreground rules and any per-action confirmation.
6. High-risk or destructive operations (delete, overwrite, capture start, power action) require target-side confirmation or an explicit pre-approved policy with a visible active-session indicator.
7. Stop/Disconnect closes sockets, capture sessions, foreground services, camera/mic resources, wakelocks and coroutines. Revoke Trust invalidates future commands.

### 4.4 Input semantics
- Touch/gesture control uses an explicitly enabled AccessibilityService on the target when gesture dispatch is supported; declare the required capability and explain the user benefit. The user must enable the service through Android Settings.
- Accessibility gestures are not the same as a physical mouse cursor. Show the correct mode: Gesture Control, HID Pointer or Unsupported.
- An optional Bluetooth HID device profile may be evaluated for a phone acting as a mouse/keyboard peripheral, but only where public APIs, Android version, chipset and target pairing support it. Treat it as an adapter, not a universal fallback.
- A target-side custom IME may provide typed text for ordinary fields if separately installed/enabled by the user. Never read or inject credentials into secure password/PIN fields.

## 5. Android → Windows workflow

1. Install the separate MARK 33 Companion on the Windows target. Complete integrity check for its bundled approved Rust core, ADB Platform Tools and official scrcpy assets.
2. User selects USB debugging or Wireless Debugging. ADB authorization is a separate OS-level approval from MARK 33 app pairing.
3. Open Coconut Controller on Android. Scan the Windows companion QR/short-lived pairing offer and verify fingerprint on both sides.
4. Establish the authenticated encrypted session and negotiate protocol version plus Windows adapter capability snapshot.
5. Screen access uses Windows-hosted official scrcpy over the authorized ADB transport. Verify live frames and input separately; do not assume video implies input works.
6. Phone-to-PC input/keyboard, allowlisted app launch, clipboard, PC wake and power operations each use a distinct capability and confirmation policy.
7. Windows reports unavailable hardware (e.g. unsupported Wake-on-LAN) as Unsupported rather than Ready. UAC, secure desktop and Windows sign-in remain protected.
8. Rust core is isolated from the WPF UI; helper crashes, timeouts, malformed messages or missing binaries produce a redacted diagnostic and Retry state, never a false Connected state.

## 6. Screen, camera and microphone session rules

- Android 14+ MediaProjection requires fresh user consent for each new capture session; do not reuse the prior session token. The target shows the system consent UI and a visible capture indicator/notification.
- Declare and start the correct mediaProjection foreground-service type and handle Android version/OEM restrictions. Android 15 QPR1+ can stop projection when the device locks; surface that as a real stop event.
- Camera and microphone are separate capabilities and separate permissions. Start only after a visible target-side action/consent and while the correct foreground service/activity conditions hold. Stop on user action, permission revocation, background/lifecycle restriction, transport loss or target lock as required by the platform.
- No hidden or silent capture, no persistent background mic/camera stream, no camera privacy-indicator bypass.
- Stream frames in bounded buffers, apply backpressure, never keep unlimited bitmaps/frames in memory, and release encoder/camera/virtual-display/socket resources on every exit path.

## 7. Wake, lock and unlock boundaries

- **Wake is best-effort, not guaranteed.** Android may restrict background activity launches; target-side foreground/companion flows and an explicit target configuration may be needed. Do not promise to wake a force-stopped, powered-off or OEM-restricted device.
- The controller may request an eligible display-on/wake action, then show the target's actual power/keyguard state. Screen-on is not equivalent to unlock.
- **Secure unlock is not remotely bypassable.** If the target uses PIN, pattern, password or biometric lock, the target owner must authenticate using Android's own secure UI or an OS-supported trusted-device feature they explicitly enabled. MARK 33 must not store, transmit, guess or inject the PIN/pattern/biometric.
- Android KeyguardManager can request dismissal, but when a secure lock is active and the target is not trusted, the OS displays its credential UI. Treat the request as a handoff to the owner, not as remote unlock.
- The same rule applies to Windows sign-in, UAC and secure desktop. MARK 33 never bypasses them.

## 8. Unified capability registry and truthful UI

Each target returns: stable target ID, platform/API level, app/core version, adapter versions, transport, timestamp, supported capability IDs, readiness state, permission/consent state and safe repair hint.

Minimum readiness states: Not Configured, Checking, Ready, Action Required, Permission Required, Fresh Consent Required, Locked, Unsupported, Degraded, Failed, Stale and Revoked.

Use one registry of semantic capability IDs, with adapters such as:
- Android Target Adapter: Android service APIs, AccessibilityService, MediaProjection, CameraX/Camera2, MediaRecorder, SAF, Android app intents, hardware telemetry.
- Windows Target Adapter: Rust core, ADB/scrcpy, Windows input/clipboard APIs, allowlisted app launcher, Windows power/wake and protected key storage.
- Controller Adapter: discovery UI, QR pairing, secure session client, capability dashboard, typed input controls, diagnostics and device selector.

Tools are shared at the catalogue level, not magically identical in every target environment. A missing flash, unsupported HID profile, unavailable radio, denied permission or OEM restriction must render as a precise unavailable state.

## 9. Security, privacy and local-first rules

- Mutually authenticated encrypted channels; use reviewed standard TLS libraries/cryptographic primitives. Do not invent crypto.
- Per-message protocol version, request ID, source device ID, target device ID, session ID, capability, timestamp, nonce/sequence, bounded payload and message authentication.
- Expire sessions, reject replays, enforce allowlists, rate limits, request deadlines, size limits and per-target capability scope.
- Target validates every command locally. Controller pairing never grants arbitrary OS shell access.
- No unauthenticated UDP command listener; mDNS/Wi-Fi Direct discovery is only a rendezvous mechanism.
- Local USB/LAN/Wi-Fi Direct by default. Firebase/cloud signalling/relay/telemetry/media upload is not part of this plan and requires a separate explicit owner decision.
- Diagnostics redact keys, tokens, SSIDs where sensitive, paths, clipboard content, media, student/personal files and raw exception payloads.

## 10. Proposed staged expansion track

| Track | Scope | Exit criteria |
|---|---|---|
| MD0 — Inventory and contract design | Audit all existing Android phases/features; classify real implementation vs contract/UI scaffold vs local-only vs end-to-end; approve device-role and capability model | Read-only audit, no source edits; gaps and protocol compatibility matrix reviewed |
| MD1 — Shared capability model | Device roles, target IDs, capability IDs/states, per-target registry, UI selection model | JVM tests for role, states, negotiation, stale snapshot, revoke and unsupported capability |
| MD2 — Android target foundation | Target/Host mode, visible ongoing notification, target lifecycle/service coordinator, local permission audit | Target start/stop/reboot/force-stop/permission-revoke tests; no hidden background operations |
| MD3 — Android-to-Android pairing and LAN | QR identity confirmation, mTLS, NSD discovery, pairing/revoke and authenticated session | Two physical Android devices pair, reconnect, reject replay/unknown commands and revoke trust |
| MD4 — Direct transport options | Wi-Fi Direct adapter, optional Wi-Fi Aware and optional BLE discovery adapter | Capability detected accurately on two devices; OS prompts and fallback tested |
| MD5 — Android-to-Android screen and input | Consent-gated MediaProjection stream, Accessibility gestures, optional HID/IME adapters | Target-side consent, visible indicator, screen-lock stop, pointer/gesture mode honesty, no lock bypass |
| MD6 — Shared tools on both target platforms | Files, telemetry, torch, camera/audio, apps and clipboard through Android/Windows adapters | Capability intersection and per-tool E2E tests on POCO, tablet and Windows laptop |
| MD7 — Windows host integration | Complete Windows discovery/pairing/server/session, ADB/scrcpy orchestration and WPF dashboard workflows | Windows x64 quality gate plus real Android↔Windows test matrix passes |
| MD8 — Reliability, UX and packaging | Process death, reconnect, network change, thermal/memory soak, license/security and release signing | All mandatory gates pass; previous release and target data recoverable |

Do not jump from the existing Android-only scaffold to all features at once. Complete MD0 first, then implement one independently testable vertical slice at a time.

## 11. Acceptance matrix

Every supported target combination must be tested independently:

| Controller | Target | Required physical test devices |
|---|---|---|
| Android phone | Windows laptop | POCO M6 5G → ASUS ExpertBook P1 |
| Android phone | Android tablet | POCO M6 5G → owner tablet (model/API recorded at test time) |
| Android tablet | Android phone | tablet → POCO M6 5G, if tablet is enabled as controller |
| Android phone | Android phone | two physical Android devices, if a second phone is available |
| Windows laptop | Android target | only if Windows-as-controller is explicitly added later; not part of current primary scope |

Acceptance covers install/upgrade, pairing, transport loss, screen lock, battery saver, permission revoke, capture consent, camera/mic stop, folder revoke, file hash integrity, target reboot, controller restart, target force-stop, revoke/forget and clean uninstall.

## 12. Official Android platform references

- Accessibility services and gesture dispatch: https://developer.android.com/reference/android/accessibilityservice/AccessibilityService
- MediaProjection: https://developer.android.com/media/grow/media-projection
- Foreground service types and restrictions: https://developer.android.com/develop/background-work/services/fgs/service-types
- Wi-Fi Direct: https://developer.android.com/develop/connectivity/wifi/wifip2p
- Wi-Fi Aware: https://developer.android.com/develop/connectivity/wifi/wifi-aware
- Bluetooth HID device profile: https://developer.android.com/reference/android/bluetooth/BluetoothHidDevice
- KeyguardManager: https://developer.android.com/reference/android/app/KeyguardManager
- Background activity launch restrictions: https://developer.android.com/guide/components/activities/background-starts

These references must be rechecked against the actual target SDK and each target OS release when implementation begins.

## WN-030 proposal pointer — authenticated session V2 — 2026-12-27

The standalone owner-review proposal is `docs/proposals/WN-030-authenticated-session-v2-proposal.md`. It recommends TLS 1.3 mutual authentication with pinned OS-protected device identities, local-only mDNS discovery hints, a bounded V2 control envelope and target-side capability consent. This is a design proposal only: protocol V1 remains unchanged, V2 is NOT ACTIVE, and no session listener or wire message is implemented until the project owner approves the versioned contract.
