# MARK 33 — Project Plan

Status: **Planning / repository governance only.** No application source code is implemented yet.

## Phase 0 — Audit and foundation
- Confirm repository ownership, branches, tools and Windows version.
- Inspect POCO Android build/HyperOS, ADB and debugging controls.
- Inspect laptop BIOS/UEFI, Wi-Fi/Ethernet adapters and supported wake states.
- Establish separate Android/Windows build pipelines and shared protocol versioning.
- Exit: Android and Windows skeletons compile; docs and ownership rules are in force.

## Phase 1 — Secure identity and setup
- Android Keystore + Windows protected key storage.
- QR/short-lived pairing code; mutually verify both devices.
- ADB authorization remains separate from app-level trust.
- Setup wizard with truthful readiness states and recovery guidance.
- Exit: trusted pairing, revoke, forget and diagnostics tests pass.

## Phase 2 — Screen access
- Bundle reviewed ADB and official scrcpy components into Windows installer.
- USB and Wireless Debugging transports.
- One-click Windows "Open Phone Screen" after initial authorization.
- Mouse/keyboard control and clipboard tests.
- Exit: target device test passes on both transports.

## Phase 3 — Persistent session and reconnection
- Windows tray companion and start-at-login option.
- Android connected-device/foreground service with notification where required.
- Heartbeat, network change handling, exponential backoff and manual reconnect.
- Exit: minimize/restore, screen off, Wi-Fi change, reboot, force-stop and revocation cases tested.

## Phase 4 — Phone-to-PC control
- Phone keyboard and touchpad.
- Allowlisted Windows app launcher.
- WoL/WoWLAN capability audit and supported wake flow.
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
- Crash/restart/reconnect soak tests.
- Self-contained Android and Windows packaging.
- Exit: all required gates pass, no open critical/high defects, release notes and AI changelog complete.

## Work batching
Every phase is split into small commits. Do not start a later phase if its prerequisite gate is failing. Feature scope can be expanded later only through a dated blueprint + plan update.
