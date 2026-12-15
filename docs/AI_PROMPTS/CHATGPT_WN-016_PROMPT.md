# WN-016 — one-shot USB phone screenshot to local PNG

**Coordinator:** ChatGPT (GPT-6)  
**Repository:** thevloger2024/mark33  
**Base branch:** agent/chatgpt/wn-015-phone-device-info-2026-12-15  
**Feature branch:** agent/chatgpt/wn-016-usb-phone-screenshot-2026-12-15  
**Platform:** Windows Companion only. Android/Coconut remains FROZEN.

## Owner direction

Continue stacked PR batches without waiting for earlier PR merges. This PR must target WN-015 to keep the diff limited to screenshot capture.

## Goal and user flow

Add **Save phone screenshot**:
1. User selects an ADB-authorized USB phone.
2. User presses the screenshot action.
3. Windows Save File dialog appears first; capture begins only after a .png destination is selected.
4. Capture one current frame and save it locally without overwriting an existing file.

## Exact ADB command

Only exec-out screencap -p is added to the exact ADB command allowlist. Revalidate USB authorization first. Do not create a screenshot file on the phone. No video recording, clipboard, background capture, cloud relay or network upload.

## Safety and validation

- 25-second ADB process deadline; terminate process tree on timeout/cancel.
- Binary stdout is drained; store no more than 32 MiB.
- Require PNG signature, IHDR, valid dimensions, bounded chunk sizes, valid CRC for every chunk, at least one IDAT and valid terminal IEND with no trailing data.
- Width/height max 8192; total pixels max 64 million.
- Save to a unique temporary file in the selected folder, then atomic no-overwrite move.
- Accept only .png; never replace existing PC files.
- Cancel in-flight capture during app shutdown and remove temporary output on failure when possible.

## Files

- windows/src/Mark33.Windows.App/Services/PhoneScreenshotModels.cs (new)
- windows/src/Mark33.Windows.App/Services/PhoneScreenshotPolicy.cs (new)
- windows/src/Mark33.Windows.App/Services/PhoneScreenCaptureService.cs (new)
- windows/src/Mark33.Windows.App/Services/PhoneToolService.cs
- windows/src/Mark33.Windows.App/MainWindow.xaml
- windows/src/Mark33.Windows.App/MainWindow.xaml.cs
- windows/tests/Mark33.Windows.Tests/PhoneScreenshotPolicyTests.cs (new)
- windows/tests/Mark33.Windows.Tests/Program.cs
- windows/README.md
- docs/WINDOWS_IMPLEMENTATION_PLAN.md, AI_TEAM_HUB.md, docs/AI_PROMPTS/README.md, append-only docs/AI_CHANGELOG.md
- This prompt.

## Acceptance

Keep all existing 39 scenarios and add four screenshot PNG/save/allowlist tests for **43 total**. Run all Rust/.NET and Windows x64 gates, package the pinned official scrcpy bundle, verify its 16-file manifest and upload the portable candidate. Physical ASUS ExpertBook P1 + POCO M6 5G screenshot smoke remains owner-local NOT RUN until performed.

## Exclusions

No Android source/Gradle/APK/signing, shared protocol, Firebase/Auth/OAuth, permissions, cloud/production release, remote camera streaming, video recording, clipboard, network telemetry or background capture.
