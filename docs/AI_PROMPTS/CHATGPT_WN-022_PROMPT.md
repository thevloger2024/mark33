# WN-022 — ambiguous USB ADB device-list parser hardening

Owner: MARK 33 project owner  
Coordinator / implementer: ChatGPT (GPT-6)  
Repository: thevloger2024/mark33  
Branch: agent/chatgpt/wn-022-usb-device-list-parser-hardening-2026-12-15  
Base: agent/chatgpt/wn-021-scrcpy-launch-policy-2026-12-15  
Platform: Windows Companion only. Android/Coconut remains FROZEN.

## Goal

Harden the existing ADB devices -l parser so duplicate serial rows cannot accidentally leave an unauthorized/stale/ambiguous serial selectable simply because its first row appeared authorized.

## Exact behavior

- Extract the parser into PhoneAdbDeviceListParser and keep the existing PhoneToolService.ParseAdbDevicesList wrapper.
- Validate serials against the same 1–128 character safe set.
- Preserve the special two-token state "no permissions" as one clear state.
- Keep USB detection separate from ADB authorization; only the existing combination authorized state AND USB transport is eligible for opening scrcpy.
- If a serial occurs more than once, remove every result for that serial and mark it ambiguous. Do not prefer first or last row.
- Ignore malformed headers/daemon lines, malformed serials, control-character tokens and individual rows over 2048 characters.
- Reject whole parser input over 64 KiB using a deterministic InvalidDataException.
- No new device command, polling, permission or UI action.

## Six pure deterministic tests

1. Authorized USB and network ADB remain distinct.
2. Unauthorized, offline and no-permissions states are represented but not eligible.
3. Conflicting duplicate serial rows remove the ambiguous serial.
4. Identical duplicates and malformed rows do not produce a selectable row.
5. Overlong rows and control-character tokens are discarded.
6. Whole device-list input above 64 KiB is rejected.

No test may start adb/scrcpy or access a real phone.

## Exact ten-file allowlist

1. windows/src/Mark33.Windows.App/Services/PhoneAdbDeviceListParser.cs (new)
2. windows/src/Mark33.Windows.App/Services/PhoneToolService.cs
3. windows/tests/Mark33.Windows.Tests/PhoneAdbDeviceListParserTests.cs (new)
4. windows/tests/Mark33.Windows.Tests/Program.cs
5. windows/README.md
6. docs/WINDOWS_IMPLEMENTATION_PLAN.md
7. docs/AI_PROMPTS/CHATGPT_WN-022_PROMPT.md (this file)
8. docs/AI_PROMPTS/README.md
9. AI_TEAM_HUB.md
10. docs/AI_CHANGELOG.md (append-only)

## Acceptance

- Preserve 71 prior Windows scenarios and add six for 77 total.
- Run Rust fmt/tests/Clippy/locked Release, Windows-targeted .NET compile, Windows x64 build and all 77 tests, then portable package verification and ZIP upload.
- Report actual CI only; local build has not been run by this agent.
- Real ASUS ExpertBook P1 + POCO M6 5G USB discovery smoke remains owner-local and NOT RUN.

## Exclusions

No Android/Kotlin/Gradle/APK, shared protocol, arbitrary ADB shell, new permissions, pairing, Firebase/Auth/OAuth, signing, network listener, production deployment, installer or release changes.

Rollback: revert WN-022 only; retain the existing device tools and Android/Coconut freeze.
