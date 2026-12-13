# MARK 33 — Project Plan

Status: **Windows implementation planning approved; first Windows foundation batch in progress on an isolated ChatGPT branch.** Android source is owned by Google AI Studio and must not be touched by ChatGPT.

## Phase 0 — Audit and foundation
- Confirm repository ownership, branches, tools and Windows version.
- Inspect POCO Android build/HyperOS, ADB and debugging controls.
- Inspect laptop BIOS/UEFI, network adapters and supported wake states.
- Establish separate Android/Windows build pipelines and shared protocol versioning.
- Windows implementation decision: WPF/.NET 10 LTS desktop/tray shell + Rust stable sidecar for core logic; JSON Lines over redirected child-process stdio for local IPC.
- Exit: Windows shell and Rust core skeleton compile independently; Rust tests pass; no Android/shared ownership violation.

## Phase 1 — Secure identity and setup
- Android Keystore + Windows DPAPI/CNG protected key storage.
- QR/short-lived pairing code; mutually verify both device identities.
- ADB authorization remains separate from app-level trust.
- Setup wizard with truthful readiness states and recovery guidance.
- Exit: trusted pairing, revoke, forget and diagnostics tests pass.

## Phase 2 — Screen access
- Bundle reviewed ADB and official scrcpy components into Windows installer.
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
- Full unit/integration/UI/device test suite; static analysis and dependency/license audit.
- Crash/restart/reconnect soak tests.
- Self-contained Windows installer and Android package.
- Exit: all required gates pass, no open critical/high defects, release notes and AI changelog complete.

## Work batching
Every phase is split into small commits. Do not start a later phase if its prerequisite gate is failing. Feature scope can be expanded later only through a dated blueprint + plan update.
