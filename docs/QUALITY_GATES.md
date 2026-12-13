# MARK 33 — Reliability, Crash Prevention and Release Gates

## Core reliability rule
The goal is **no known reproducible crashes in the released build**, graceful degradation when dependencies fail, and fast recovery. No developer or AI may promise an app can never crash; operating systems, drivers, hardware, process termination and unknown defects make an absolute guarantee impossible.

## Engineering requirements
1. Keep UI/main thread free from blocking I/O, process waits and network operations.
2. Use structured concurrency and cancellation; every network/process operation has timeout and bounded retry.
3. Isolate ADB, scrcpy and Rust core as child processes where appropriate. A helper crash must not crash the WPF UI.
4. Add process supervision, health checks, controlled restart and backoff. Prevent restart loops.
5. Handle lifecycle transitions, app background/foreground, service stop, Windows sleep/wake and network changes.
6. Validate incoming messages, command capabilities, file paths, sizes, timestamps and sequence numbers.
7. Never swallow exceptions silently. Show a useful non-sensitive error and preserve redacted diagnostic logs.
8. Do not store secrets or private keys in logs, source, plain preferences or Git.
9. Use safe defaults: disconnected until authenticated, deny unknown commands, no automatic destructive file operations, no implicit camera/mic session.
10. Keep optional features isolated so one unavailable API does not prevent basic pairing or screen view.

## Android gates
- Gradle clean build.
- Unit tests for pairing state, protocol parsing, permissions/capability state, reconnect policy and error mapping.
- Android lint/static analysis; dependency and license inventory.
- Instrumentation/UI tests for onboarding, lifecycle, permission denial and recovery.
- Test on POCO M6 5G Android 15: USB, Wireless Debugging, ADB revoke, network loss, minimize, screen lock, battery saver, reboot, force-stop, camera/mic permission, MediaProjection consent and file transfer.
- Verify no main-thread disk/network/process operation and no leaked service/camera/mic resource.

## Windows + Rust gates
- Rust formatting: cargo fmt --all -- --check.
- Rust unit tests: cargo test --locked after Cargo.lock is generated and committed.
- Rust static checks: cargo clippy --all-targets --all-features -- -D warnings.
- .NET restore/build for Release; nullable warnings and XAML errors are blockers.
- WPF UI/tray lifecycle and core-process startup/exit/timeout/malformed-message tests.
- Fake ADB/scrcpy child-process tests before testing real devices.
- Test target ASUS laptop: tray/minimize, sign-in startup, USB/Wi-Fi, sleep/wake capability, network loss, ADB authorization, scrcpy crash/restart and Windows lock/UAC boundaries.
- Verify helper processes terminate on explicit shutdown and are not orphaned.

## Cross-platform gates
- Contract compatibility tests against shared protocol schemas and fixed test vectors.
- Pairing, reconnect, revoke and untrusted-command rejection.
- No cloud dependency for local control.
- Verify logs never expose key material, media or sensitive user content.
- Test packages contain approved bundled tools and third-party notices.

## Release blockers
Do not create a release APK/installer or call a phase complete when:
- a required build/test/lint step fails;
- a required test is NOT RUN (unless the owner explicitly accepts an experimental build);
- a critical/high security or crash defect is open;
- a dependency license/provenance is unknown;
- Android permissions or camera/microphone indicators are bypassed;
- tools are downloaded/executed without verification;
- an agent changed files outside ownership;
- AI_CHANGELOG is missing the work entry.

## Reporting language
Use exact statements: "Build passed on [environment]", "Unit tests passed: N", "Windows build not run", "Device test not run", "Known issue: ...". Never state "100% crash-proof", "all bugs fixed" or "fully compatible" without evidence.

## Android-to-Android and dual-target quality gates

- Two physical Android devices: record model, Android API, OEM/firmware build and capability snapshot for each. Verify Controller, Target/Host and combined roles.
- LAN discovery and session authentication: unknown target, duplicate name, fingerprint mismatch, expired offer, replayed sequence, unknown command and revoked trust must fail closed.
- Wi-Fi Direct and Wi-Fi Aware are optional adapters: test permission denial, unsupported hardware, pairing prompt, network transition and fallback to LAN. Do not mark them universally supported.
- Accessibility: service disabled/enabled/revoked states, gesture capability, target visible disclosure, secure text-field exclusion and stop/revoke cleanup.
- MediaProjection: fresh consent on every new session, denial, stale token rejection, target lock, system stop, Android 15 foreground service restrictions, bounded frame queue and memory cleanup.
- Camera/mic: separate permissions, target-side visible start/stop, foreground service compliance, permission revoke, background/lock/network loss and resource release.
- Files: SAF grant/revoke, large file, interrupted/resumed transfer, SHA-256 integrity, duplicate name, low storage, explicit delete/overwrite confirmation and path traversal rejection.
- Wake/lock: locked versus unlocked state, doze/battery saver, force-stop, reboot and OEM background restrictions. Confirm secure PIN/pattern/biometric is never bypassed.
- Capability negotiation: different camera/flash/HID/Accessibility/radio support between devices; show Ready/Permission Required/Consent Required/Locked/Unsupported/Degraded accurately.
- End-to-end matrix: POCO M6 5G → ASUS Windows host; POCO → Android tablet; Android tablet → POCO when tablet-controller mode is enabled. No phase completion from emulator-only tests.