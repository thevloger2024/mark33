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
│   ├── Device keys and trusted pairing
│   ├── ADB authorization
│   └── Setup wizard / diagnostics
├── P2 Phone screen on Windows
│   ├── USB + Wireless Debugging
│   ├── scrcpy primary engine
│   ├── Input / clipboard
│   └── One-click access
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
│   ├── battery / network / speed / brightness
│   └── supported hardware metrics
├── P6 Camera and audio
│   ├── camera / flash / photo / video
│   └── microphone / recording / media handoff
├── P7 Resilience
│   ├── MediaProjection fallback
│   ├── ADB degraded recovery
│   ├── automatic failover
│   └── diagnostics / repair hints
└── P8 Private release
    ├── security + permission audit
    ├── crash / soak / device tests
    ├── dependency and redistribution licenses
    └── signed/private package and release record
~~~

Dependencies: P0 precedes all phases; P1 precedes remote control; P2 precedes P7; P3 precedes hands-free reconnect; P4/P5/P6 can proceed in separately tested increments once pairing exists; P8 gates private release.
