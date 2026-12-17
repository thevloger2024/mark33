# MARK 33 — Plan Tree

~~~text
MARK 33
├── P0 Foundation & device audit
│   ├── Repository governance / ownership
│   ├── Windows + Android version audit
│   ├── WPF/.NET 10 host + Rust core sidecar
│   ├── ADB / scrcpy provenance and license audit
│   └── Shared protocol contract
├── P1 Secure setup
│   ├── Android Keystore + Windows protected key storage
│   ├── QR / short-lived pairing and revoke
│   └── Setup wizard / diagnostics
├── P2 Screen access
│   ├── USB + Wireless Debugging
│   ├── scrcpy primary engine
│   └── Input / clipboard
├── P3 Persistence
│   ├── Rust core connection supervisor
│   ├── WPF Windows tray companion
│   ├── Android foreground/companion service
│   └── heartbeat / reconnect / revoke
├── P4 Phone controls Windows
│   ├── remote keyboard / touchpad
│   ├── allowlisted app launcher
│   └── WoL / WoWLAN audit and wake
├── P5 Windows controls phone
│   ├── files / transfer
│   └── battery / network / speed / brightness
├── P6 Camera and audio
│   ├── camera / flash / photo / video
│   └── microphone / recording / media handoff
├── P7 Resilience
│   ├── MediaProjection fallback
│   ├── ADB degraded recovery
│   └── diagnostics / repair hints
├── P8 Release hardening
│   ├── security + permission audit
│   ├── crash / soak / device tests
│   ├── stable signing and release verification
│   └── dependency and redistribution licenses
└── P9 Public APK distribution via Class Hub
    ├── Firebase Hosting-only static asset
    ├── dedicated /downloads/coconut.apk URL
    ├── separate from the Class Hub app APK
    └── public download and POCO installation verification
~~~

Dependencies: P0 precedes all phases; P1 precedes remote control; P2 precedes P7; P3 precedes hands-free reconnect; P4/P5/P6 can proceed in separately tested increments once pairing exists; P8 gates P9. Public distribution is blocked until P8 passes.


Multi-device expansion track (MD0–MD8; staged after source audit)

MD0 Read-only nine-phase implementation audit
MD1 Shared capability IDs, device roles and target selection
MD2 Android Target/Host lifecycle and visible permission readiness
MD3 Android-to-Android LAN discovery, QR pairing and authenticated session
MD4 Optional Wi-Fi Direct / Wi-Fi Aware / BLE discovery adapters
MD5 Android screen streaming and explicit Accessibility/HID input adapters
MD6 Shared tools through Android/Windows target adapters
MD7 Complete Windows host pairing, transport, ADB/scrcpy and WPF workflows
MD8 Cross-device soak, device QA, security/licensing, packaging and release gates

Dependencies: MD0 before source work; MD1 before either target workflow; MD2 before Android-to-Android host; MD3 before Android-to-Android tools; MD7 depends on Windows W0 verification and coordinated protocol work; MD8 gates all releases.

## Windows Companion completion overlay — 2026-12-17

The detailed Windows-only execution tree, current baseline, task dependencies, allowlist and release gates are maintained in [WINDOWS_AUTONOMOUS_COMPLETION_TREE.md](WINDOWS_AUTONOMOUS_COMPLETION_TREE.md). Claude's single-session runbook is [CLAUDE_AUTONOMOUS_WINDOWS_COMPLETION_PROMPT.md](AI_PROMPTS/CLAUDE_AUTONOMOUS_WINDOWS_COMPLETION_PROMPT.md).

Execution order: G0 workspace/evidence audit → WN-029 pairing compile/security remediation → Windows-only portions of WN-030 → WN-031 → WN-032 → WN-033 → WN-034 → Windows-only WN-035 → WN-037 → WN-038. WN-036 (Android-to-Android) and CH-001 (Class Hub) are outside the current Windows-only execution authorization. Android and shared protocol source remain read-only.

Current main baseline at documentation time: `d94ce7d56ef25928bdb4f2afe4c9edb55774e234`; PR #106 is merged but main run #230 failed at .NET compile. WN-029 is therefore not verified and must be fixed first. Re-fetch live GitHub state before execution.
