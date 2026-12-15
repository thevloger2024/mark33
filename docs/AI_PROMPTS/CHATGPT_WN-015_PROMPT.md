# WN-015 — public Android device identity and OS build information

**Coordinator:** ChatGPT (GPT-6)  
**Repository:** `thevloger2024/mark33`  
**Base branch:** `agent/chatgpt/wn-014-phone-battery-storage-2026-12-15`  
**Feature branch:** `agent/chatgpt/wn-015-phone-device-info-2026-12-15`  
**Platform:** Windows Companion only. Android/Coconut remains FROZEN.

## Owner direction

Keep moving in parallel stacked PRs without waiting for earlier PRs to merge. This PR must target the WN-014 branch so the diff contains only WN-015 changes.

## Goal

Add a manual **Refresh device information** tool for the selected ADB-authorized USB device. Show only:
- Manufacturer
- Model
- Android release
- API level
- Android security patch date

## Exact ADB allowlist

Only these property reads are permitted, each through fixed ProcessStartInfo.ArgumentList and the bounded process runner:
- `shell getprop ro.product.manufacturer`
- `shell getprop ro.product.model`
- `shell getprop ro.build.version.release`
- `shell getprop ro.build.version.sdk`
- `shell getprop ro.build.version.security_patch`

Revalidate the selected authorized USB device for every query. Deny all other properties, `getprop` with no property, arbitrary shell, and full system-property dumps.

## Privacy requirements

Do not query or display serial numbers, IMEI, IMSI, SIM/phone number, accounts, SSID/BSSID, cell identifiers, private app data or full getprop output. No background polling, cloud relay or network listener.

## Files

- `windows/src/Mark33.Windows.App/Services/PhoneDeviceIdentityModels.cs` (new)
- `windows/src/Mark33.Windows.App/Services/PhoneDeviceIdentityParser.cs` (new)
- `windows/src/Mark33.Windows.App/Services/PhoneDeviceIdentityService.cs` (new)
- `windows/src/Mark33.Windows.App/Services/PhoneToolService.cs`
- `windows/src/Mark33.Windows.App/MainWindow.xaml`
- `windows/src/Mark33.Windows.App/MainWindow.xaml.cs`
- `windows/tests/Mark33.Windows.Tests/PhoneDeviceIdentityParserTests.cs` (new)
- `windows/tests/Mark33.Windows.Tests/Program.cs`
- `windows/README.md`
- `docs/WINDOWS_IMPLEMENTATION_PLAN.md`, `AI_TEAM_HUB.md`, `docs/AI_PROMPTS/README.md`, append-only `docs/AI_CHANGELOG.md`
- This prompt.

## Acceptance

Preserve all previous 36 scenarios and add two parser cases plus one allowlist case for **39 total**. Run Rust fmt/tests/Clippy/locked Release, Windows-targeted .NET compile, Windows x64 Release and all 42 scenarios. Repackage the existing official scrcpy bundle and verify its 16-file manifest and portable ZIP. ASUS ExpertBook P1 + POCO M6 5G physical validation remains owner-local NOT RUN until the owner tests it.

## Exclusions

No Android source, Gradle/APK/signing, shared protocol, Firebase/Auth/OAuth, permission changes, deployment/repo settings, camera/mic, clipboard, flashlight, network telemetry, remote PC actions or background collection.
