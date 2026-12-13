# MARK 33 — Master Blueprint

**Project:** MARK 33  
**Android app/display name:** Coconut  
**Windows companion name:** MARK 33 Companion  
**Repository:** thevloger2024/mark33  
**Intent:** Private/personal Android + Windows control system  
**Status:** Provisional blueprint; more ideas may be added later  
**Target devices:** POCO M6 5G (Android 15) + ASUS ExpertBook P1 (Windows; exact build to audit)

## 1. Vision
Create a secure, local-first, two-way Android–Windows control system. The Android app is named Coconut and is generated/maintained by Google AI Studio; the Windows companion is implemented by ChatGPT. Both are distinct deliverables in one repository and communicate through a documented authenticated protocol. MARK 33 remains the project and repository identity.

## 2. Owner's core requirements
### Secure pairing and setup
- One-time QR/short-lived-code pairing and device identity verification.
- Generate a unique cryptographic key pair for each device; protect private keys using Android Keystore and Windows DPAPI/CNG or an equivalent OS-protected store.
- Encrypted, authenticated channel; replay protection, expiry, command allowlists and revoke/disconnect controls.
- A guided first-use wizard verifies bundled tools, ADB, scrcpy, network, authorization and per-feature permissions.
- Mark the system Fully Connected only after every mandatory base check passes. Optional capabilities must show their own Ready / Permission Required / Unsupported state.

### Windows-to-phone control
- Open the phone's live screen on Windows with one click after initial setup.
- Primary engine: official scrcpy running on Windows over authorized ADB USB or paired Wireless Debugging.
- Secondary engine: native Android MediaProjection capture/stream path when eligible and consent is granted.
- ADB recovery/diagnostics as degraded mode, never misrepresented as full control.
- Mouse, keyboard, touch/scroll, clipboard, app launch and supported file/media operations.
- File browser/transfer with confirmation for destructive changes.
- Screen sharing should not require touching the phone again when an already-authorized ADB path is still available. Do not promise this for every fallback or after authorization/network loss.

### Phone hardware dashboard
- Real-time/periodic battery percentage, charging state, available temperature/thermal data, storage, memory and timestamp.
- Network type, connectivity, signal information where available, data activity and measured transfer speed.
- Internet speed test only as an optional explicit action; explain it consumes data and depends on an endpoint.
- Display brightness readout and supported brightness controls.

### Remote camera and audio
- Front/back camera selection, flash/torch, photo capture, video recording and microphone recording.
- View/transfer saved photos, videos and audio on Windows.
- Require user-authorized active capture sessions, visible recording state and Android privacy indicators. No hidden or covert capture. Respect while-in-use and foreground-service limits.

### Phone-to-Windows control
- Wake the laptop from supported sleep states using WoL/WoWLAN or other verified hardware support.
- Launch owner-selected/allowlisted Windows apps.
- Use the phone as a remote keyboard and touchpad/mouse for the active Windows session.
- Optional media keys, lock, sleep and confirmed power actions.
- Do not expose arbitrary remote shell execution or bypass Windows secure desktop/UAC.

### Persistent trusted connection
- The phone and Windows companion remember each other's trusted identity.
- Minimize must not intentionally disconnect.
- Windows companion can minimize to system tray and optionally start at user sign-in.
- Android uses an eligible user-visible foreground/companion service, heartbeat and reconnect backoff.
- Auto-reconnect after temporary network interruption when Android/Windows permit.
- Include clear Disconnect, Forget Device and Revoke Trust controls.
- Process force-stop, reboot, network loss, battery restrictions, debugging revocation and unsupported sleep states can interrupt connection; show exact cause rather than claiming permanent connectivity.

## 3. Built-in tools / free software policy
- Owner wants every redistributable tool included inside the appropriate MARK 33 installer/package even if the package is large.
- ADB Platform Tools and official scrcpy components should be bundled in the Windows companion installer, after license/provenance review. The owner should not install them separately.
- Android code and Android-specific libraries belong inside the Coconut APK; Windows executables belong in the Windows companion installer. One APK cannot execute Windows binaries.
- No mandatory paid API, subscription, paid SDK, or cloud relay. Prefer local USB/LAN operation and free/open-source libraries.
- "Free to use" does not automatically mean redistribution is unrestricted. Check every license and include notices/source offers as required.
- OS permissions, drivers, firmware support, ADB authorization and hardware capabilities cannot be packaged away or bypassed.
- Shizuku is optional and may require a separately installed/started service; do not make it a mandatory bundled dependency. Prefer direct supported APIs/ADB. Optional root is not required for core features.

## 4. Setup wizard and capability states
Required base steps: install Windows companion; verify runtime and bundled tool integrity; configure USB or Wireless Debugging; authorize ADB key; pair app-level device keys; validate network; test screen stream and input; validate reconnect; generate diagnostics.
Each item must show Not Started, Checking, Ready, Action Required, Unsupported or Failed with reason and repair instructions.
Camera, microphone, MediaProjection, brightness, accessibility and other sensitive permissions are separate optional capabilities. Never imply a single setup approval grants all permissions.

## 5. Screen engine failover
1. Start scrcpy and verify both a live frame and requested input path.
2. Detect process exit, ADB disconnect, stale frames, transport failures or input failure.
3. Record diagnostic code, engine, timestamp and repair action.
4. Retry/reconnect with bounded backoff.
5. Attempt native MediaProjection fallback only if its capture permission/session is currently valid; Android 14+ fresh session consent may be required.
6. Use ADB screenshot/recovery only as degraded capability, not as equivalent low-latency mirroring.
7. Display active engine and actual capabilities. No false success status.

## 6. Firebase position
Firebase is optional and not needed for local USB/LAN device control. It may be considered later for non-sensitive preferences, configuration backup or cloud notification/signalling only after the owner selects exact services. Never stream camera/audio/screen/media or high-frequency hardware telemetry through Firestore/Realtime Database. Never store pairing private keys or arbitrary remote commands in Firebase. Do not auto-create a project, enable billing, add Firebase Auth/Firestore/AI Logic, or commit Firebase config until the owner approves the exact service and purpose. See docs/FIREBASE_GUIDANCE.md.

## 7. Technical direction (provisional)
- Android: native Kotlin + Jetpack Compose; display name Coconut. Current AI Studio workspace uses root app/ and Gradle files by owner-approved workspace exception; do not move it without a separate migration plan. No web/PWA substitute.
- Windows: C#/.NET 10 LTS + WPF/tray UI with a Rust 1.100.0 out-of-process core sidecar in /windows. Python is not a shipped runtime. Internal IPC uses bounded JSON Lines over redirected child stdio; the Rust process is isolated from the UI. Pin supported servicing/toolchain versions at implementation.
- Local connection: mutually authenticated TLS or another reviewed encrypted channel; shared contract in /shared.
- Screen engine: official scrcpy on Windows; Android MediaProjection as consent-gated fallback.
- Storage: minimal local metadata and protected device keys; no mandatory cloud.
- Windows distribution: self-contained installer with approved bundled components and third-party notices.

## 8. Roadmap
0. Audit target Windows build, Android build/HyperOS, network adapter, BIOS/UEFI wake and dev tooling.
1. Repository skeleton, Android/Windows skeleton builds, protocol contract and test harness.
2. Secure pairing and first-use setup wizard.
3. ADB + scrcpy, USB/Wireless diagnostics, one-click screen view/control.
4. Persistent connection, tray, foreground service and reconnect.
5. Phone keyboard/touchpad, allowlisted Windows app launcher and supported PC wake.
6. File transfer and hardware dashboard.
7. Camera/audio capture and media handoff.
8. Native capture fallback, engine failover and diagnostics.
9. Hardening, packaging, dependency/license audit and real-device validation.

## 9. Known platform limits
- Android 14+ MediaProjection requires user consent for each new capture session.
- Camera/microphone and some foreground services are restricted when started from background.
- ADB wireless availability depends on Wireless Debugging, network and stored pairing authorization.
- Some POCO/MIUI/HyperOS versions require an extra USB debugging security setting for input injection.
- WoL/WoWLAN depend on BIOS/UEFI, adapter, driver, power state and network topology.
- App sandboxing/protected OS screens and Windows UAC/secure desktop remain protected.
- Background processes can be force-stopped or restricted by the OS/OEM.

## 10. Success criteria
A release candidate is acceptable only after the relevant tests in docs/QUALITY_GATES.md pass on emulator and target hardware. "No crash" is a strict engineering objective, not a mathematically guaranteed claim.

## 11. Multi-device product expansion — Android ↔ Android and Android ↔ Windows

Owner-approved product direction (2026-12-13): Coconut must support Android as both a controller and a target/host. Keep Android-to-Windows and Android-to-Android as separate, explicit connection workflows, but expose one semantic tool catalogue through platform-specific adapters.

- Android Controller → Windows Target: Coconut controls an owner-paired Windows laptop through the separate MARK 33 Companion; Windows owns ADB/scrcpy and Windows OS integrations.
- Android Controller → Android Target: Coconut on a phone controls another paired phone/tablet running Coconut Target/Host mode. The same app may expose both roles when supported.
- A target reports hardware, OS, API, permissions, consent and adapter readiness. The controller displays only the capability intersection; identical menu/catalogue does not mean every platform/device supports every tool.
- Android-to-Android discovery preference: trusted LAN NSD/mDNS, then optional Wi-Fi Direct; Wi-Fi Aware is optional hardware/API support; BLE may aid discovery or low-bandwidth signalling but is not the default screen-stream transport.
- Every endpoint has its own identity, trust relationship, target ID, encrypted session, scoped capabilities, session expiry, replay protection and revoke/forget controls.
- Accessibility gestures, screen capture, camera, microphone and SAF access require separate target-side user grants/consent. Never auto-enable permissions or use hidden capture.
- Secure Android PIN/pattern/biometric and Windows sign-in/UAC/secure desktop cannot be bypassed. A target owner must authenticate through the OS-owned flow.
- Wake/display-on is best-effort under OS/OEM background limits; no promise after power-off, force-stop, reboot restrictions or denied permission.
- Full design, staged plan, acceptance matrix and official platform references: docs/MULTI_DEVICE_ARCHITECTURE_PLAN.md. The nine-phase source audit is docs/NINE_PHASE_IMPLEMENTATION_AUDIT.md. Google AI Studio task prompt: docs/GOOGLE_AI_STUDIO_MULTI_DEVICE_UPGRADE_PROMPT.md.

Do not change shared protocol v1 or implement all Android workflows in one generation. The V2 multi-target contract in docs/SHARED_PROTOCOL.md is a proposal only until both platform owners coordinate implementation and tests.