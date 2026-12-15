# WN-025 — duplicate battery telemetry and storage mount parser hardening

**Coordinator:** ChatGPT (GPT-6)  
**Repository:** thevloger2024/mark33  
**Base branch:** agent/chatgpt/wn-024-png-chunk-structure-validation-2026-12-15  
**Feature branch:** agent/chatgpt/wn-025-duplicate-battery-storage-fields-2026-12-15  
**Platform:** Windows Companion only. Android/Coconut remains FROZEN.

## Goal

Make battery/storage parsing fail safely when the selected ADB phone returns conflicting duplicate data. Keep the current two manual read-only ADB operations; add no new device capability.

## Exact parser policy

- Battery output fields are already keyed case-insensitively. Add a small policy helper that accepts a new field, accepts an exact repeated key/value pair, and rejects the entire snapshot when the same key is repeated with a different value.
- Apply the rule to all non-empty battery fields, including optional temperature, voltage, technology, charger booleans, status and required level. Do not silently use the last value when output conflicts.
- For `df -k /sdcard` output, reject a second valid row with an identical exact mountpoint. The duplicate is ambiguous even if values match; do not pick a row by order or largest size.
- Distinct mountpoints must retain the current preferred shared-storage ranking.
- Keep the existing numeric bounds, checked KiB-to-byte conversion, overflow handling and public snapshot models unchanged.

## Five deterministic tests

1. Identical duplicate battery keys/values, including a case-variant key, are accepted and return the stable value.
2. Conflicting duplicate required `level` values (case-insensitive key match) reject the entire battery snapshot.
3. Conflicting repeated optional telemetry (e.g. temperature) also rejects the snapshot.
4. Duplicate identical `/storage/emulated` rows reject the storage snapshot as ambiguous.
5. Distinct filesystem mountpoints still parse and the existing preferred shared-storage ranking is preserved.

## Exact ten-file allowlist

1. `windows/src/Mark33.Windows.App/Services/PhoneDeviceStatusParsePolicy.cs` (new)
2. `windows/src/Mark33.Windows.App/Services/PhoneDeviceStatusParser.cs`
3. `windows/tests/Mark33.Windows.Tests/PhoneDeviceStatusParserTests.cs`
4. `windows/tests/Mark33.Windows.Tests/Program.cs`
5. `windows/README.md`
6. `docs/WINDOWS_IMPLEMENTATION_PLAN.md`
7. `docs/AI_PROMPTS/CHATGPT_WN-025_PROMPT.md` (this prompt)
8. `docs/AI_PROMPTS/README.md`
9. `AI_TEAM_HUB.md`
10. `docs/AI_CHANGELOG.md` (append-only)

## Acceptance and CI

- Preserve 87 existing Windows scenarios and add five: **92 total**.
- The new tests must use local static strings only; no ADB, scrcpy, phone, network or child process.
- No new ADB command, polling, dependency, permission or workflow change.
- Require Rust fmt/tests/Clippy/locked Release, Windows-targeted .NET compile, Windows x64 Release and all 92 scenarios, pinned tool manifest checks and portable ZIP upload.
- Report CI PASS only for the exact latest PR head after Actions succeeds.
- Owner-local ASUS ExpertBook P1 + POCO M6 5G battery/storage smoke remains NOT RUN until actually performed.

## Exclusions

No Android/Kotlin/Gradle/APK, shared protocol, Firebase/Auth/OAuth, signing, new ADB command, background polling, network listener, production deployment, installer or release change.

**Rollback:** revert WN-025 only; preserve WN-024 screenshot parser and earlier USB/scrcpy safeguards.
