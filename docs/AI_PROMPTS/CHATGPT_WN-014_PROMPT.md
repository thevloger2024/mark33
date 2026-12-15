# WN-014 — on-demand USB phone battery and shared-storage status

**Coordinator:** ChatGPT (GPT-6)  
**Repository:** `thevloger2024/mark33`  
**Base branch:** `agent/chatgpt/wn-013-usb-file-transfer-2026-12-15`  
**Feature branch:** `agent/chatgpt/wn-014-phone-battery-storage-2026-12-15`  
**Platform:** Windows Companion only. Android/Coconut remains FROZEN.

## Owner direction

Continue in parallel PR batches without waiting for previous PR merges. This is a stacked PR against the WN-013 branch, so its diff must contain only WN-014 changes.

## Goal

Add an explicit manual status refresh for the selected ADB-authorized USB phone:
- Battery percentage and status (charging/discharging/full/not charging/unknown).
- Charger source flags (USB/AC/Wireless).
- Temperature, voltage and technology only when valid and reported.
- Shared user-storage total/used/free space and percentage from the `/sdcard` mount.

## Exact read-only commands

Only the following argument vectors are permitted by a dedicated exact allowlist:
- `shell dumpsys battery`
- `shell df -k /sdcard`

Every command revalidates the selected device is still ADB-authorized over USB; process time and output remain bounded. No background polling, arbitrary command input, network listener or cloud relay.

## Files

- `windows/src/Mark33.Windows.App/Services/PhoneDeviceStatusModels.cs` (new)
- `windows/src/Mark33.Windows.App/Services/PhoneDeviceStatusParser.cs` (new)
- `windows/src/Mark33.Windows.App/Services/PhoneDeviceStatusService.cs` (new)
- `windows/src/Mark33.Windows.App/Services/PhoneToolService.cs`
- `windows/src/Mark33.Windows.App/MainWindow.xaml`
- `windows/src/Mark33.Windows.App/MainWindow.xaml.cs`
- `windows/tests/Mark33.Windows.Tests/PhoneDeviceStatusParserTests.cs` (new)
- `windows/tests/Mark33.Windows.Tests/Program.cs`
- `windows/README.md`
- `docs/WINDOWS_IMPLEMENTATION_PLAN.md`, `AI_TEAM_HUB.md`, `docs/AI_PROMPTS/README.md`, append-only `docs/AI_CHANGELOG.md`
- This prompt.

## Acceptance

Keep all 31 WN-012/WN-013 tests; add five deterministic parser/allowlist scenarios for **36 total**. CI must pass Rust fmt/tests/Clippy/locked Release, Windows-targeted .NET compile, Windows x64 Release and all 36 tests. Package the same pinned scrcpy bundle and verify the 16-file manifest in the portable ZIP. Physical ASUS ExpertBook P1 + POCO M6 5G validation stays owner-local NOT RUN until performed.

## Exclusions

No Android source, Gradle/APK/signing, shared protocol, Firebase/Auth/OAuth, permissions escalation, deployment, repo settings, remote PC actions, telemetry, clipboard, camera/microphone, flashlight, wake or background collection. No user data leaves the local PC/USB session.
