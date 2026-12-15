# WN-023 — centralized ADB ProcessStartInfo and UTF-8 process settings

Owner: MARK 33 project owner  
Coordinator / implementer: ChatGPT (GPT-6)  
Repository: thevloger2024/mark33  
Branch: agent/chatgpt/wn-023-adb-process-start-policy-2026-12-15  
Base: agent/chatgpt/wn-022-usb-device-list-parser-hardening-2026-12-15  
Platform: Windows Companion only. Android/Coconut remains FROZEN.

## Goal

Centralize start-time settings for existing textual ADB discovery and selected-device operations. Keep the final ADB argument policy, no-shell behavior, redirected UTF-8 streams and exact argv construction consistent.

## Exact policy

- Add PhoneAdbProcessStartPolicy.CreateStartInfo.
- Require the ADB executable and working directory to be fully qualified paths from the verified tool bundle.
- Validate the argument vector with PhoneAdbCommandPolicy.IsAllowed before constructing ProcessStartInfo.
- Allow a null serial only for the exact devices -l discovery operation.
- For device-specific operations, require a safe 1–128 character device serial and prepend exactly -s and the selected serial.
- Append operation arguments in their original ordered list; never concatenate a shell command.
- UseShellExecute=false; CreateNoWindow=true; redirect stdout and stderr; set both encodings to UTF-8 without BOM.
- Use the helper in RunAdbDeviceScanAsync and RunAuthorizedUsbAdbAsync.
- Do not change the binary screenshot process path or scrcpy process path. They retain their dedicated policies/readers.

## Five deterministic tests

1. Fixed discovery arguments without serial.
2. Selected serial appears before the exact allowlisted operation vector.
3. Shell is disabled, no console window, stdout/stderr redirected and UTF-8 no-BOM configuration.
4. Non-allowlisted command, unsafe serial and null serial for non-discovery operation are rejected.
5. Relative or blank executable/working-directory paths are rejected.

Tests inspect ProcessStartInfo only and never start ADB, scrcpy or connect a phone.

## Exact ten-file allowlist

1. windows/src/Mark33.Windows.App/Services/PhoneAdbProcessStartPolicy.cs (new)
2. windows/src/Mark33.Windows.App/Services/PhoneToolService.cs
3. windows/tests/Mark33.Windows.Tests/PhoneAdbProcessStartPolicyTests.cs (new)
4. windows/tests/Mark33.Windows.Tests/Program.cs
5. windows/README.md
6. docs/WINDOWS_IMPLEMENTATION_PLAN.md
7. docs/AI_PROMPTS/CHATGPT_WN-023_PROMPT.md (this file)
8. docs/AI_PROMPTS/README.md
9. AI_TEAM_HUB.md
10. docs/AI_CHANGELOG.md (append-only)

## Acceptance

- Preserve 77 existing Windows scenarios; add five for 82 total.
- Run Rust fmt/tests/Clippy/locked Release, Windows-targeted .NET compile, Windows x64 build and all 82 tests, pinned tool integrity and portable ZIP upload.
- Report actual CI only. No local Rust/.NET build has been run by this agent yet.
- ASUS ExpertBook P1 + POCO M6 5G ADB smoke remains owner-local and NOT RUN.

## Exclusions

No Android/Kotlin/Gradle/APK, shared protocol, arbitrary shell, new ADB operation, permission, Firebase/Auth/OAuth, signing, network listener, production deployment, installer or release change.

Rollback: revert WN-023 only; preserve all existing fixed ADB command, screenshot and scrcpy policies plus Android/Coconut freeze.
