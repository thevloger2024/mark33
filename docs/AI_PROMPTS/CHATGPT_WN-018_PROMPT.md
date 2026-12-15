# WN-018 — fail-closed ADB/scrcpy package-manifest inventory verification

**Owner:** MARK 33 project owner  
**Coordinator / implementer:** ChatGPT (GPT-6)  
**Repository:** `thevloger2024/mark33`  
**Branch:** `agent/chatgpt/wn-018-exact-tool-manifest-verification-2026-12-15`  
**Base:** `agent/chatgpt/wn-015-017-mainline-promotion-2026-12-15` (promotion PR #86)  
**Platform:** Windows Companion only. Android/Coconut remains FROZEN.

## Goal

Harden the existing official Genymobile scrcpy v5.1 + ADB runtime integrity check. Existing code hashes every manifest-listed file but does not require the manifest inventory to equal the complete package folder. Reject unlisted additions as well as missing, duplicated or unsafe entries.

## Exact implementation

- Extract package validation into `PhoneToolManifestPolicy.cs`, called by `PhoneToolService.VerifyToolBundleAsync`.
- Keep the official pinned constants unchanged:
  - version `5.1`
  - URL `https://github.com/Genymobile/scrcpy/releases/download/v5.1/scrcpy-win64-v5.1.zip`
  - archive SHA-256 `c605b06a5875f54dcceecc499dcee0eca0e3102ecfacf738660c12dbcbdc78d4`
- Validate each listed file's content hash and require manifest `adbSha256` / `scrcpySha256` to match the verified `adb.exe` / `scrcpy.exe` entries.
- Require exact set equality between `files[]` and all actual package files, excluding only the root `tool-manifest.json` control file.
- Reject missing files, unlisted extra files, duplicate paths (case-insensitive), absolute paths, `.` / `..` / separator traversal, invalid SHA-256 values, missing executables, reparse points and inventories outside the 2–128 file bound.
- Keep ADB command allowlists, runtime arguments, permissions, package source and UI unchanged.

## Seven deterministic tests

1. Valid pinned manifest and complete package inventory passes.
2. Extra unlisted package file is rejected.
3. Missing and hash-tampered files are rejected.
4. Parent traversal and duplicate/case-colliding paths are rejected.
5. Wrong official archive hash and malformed SHA-256 are rejected.
6. Both required executable entries are mandatory.
7. Reparse points are rejected (test only skips this case if the host denies symlink creation).

Tests use temporary package fixtures and fake text files named `adb.exe` / `scrcpy.exe`; they must never launch either program or connect to a phone.

## Exact ten-file allowlist

1. `windows/src/Mark33.Windows.App/Services/PhoneToolManifestPolicy.cs` (new)
2. `windows/src/Mark33.Windows.App/Services/PhoneToolService.cs`
3. `windows/tests/Mark33.Windows.Tests/PhoneToolManifestPolicyTests.cs` (new)
4. `windows/tests/Mark33.Windows.Tests/Program.cs`
5. `windows/README.md`
6. `docs/WINDOWS_IMPLEMENTATION_PLAN.md`
7. `docs/AI_PROMPTS/CHATGPT_WN-018_PROMPT.md` (this file)
8. `docs/AI_PROMPTS/README.md`
9. `AI_TEAM_HUB.md`
10. `docs/AI_CHANGELOG.md` (append-only)

## Acceptance

- Preserve 48 existing Windows scenarios; add 7 for **55 total**.
- Run Rust fmt/tests/Clippy/locked Release; Windows-targeted .NET compile; Windows x64 Release build and all 55 scenarios; pinned upstream archive and portable package integrity checks; ZIP artifact upload.
- Report PASS/FAIL/NOT RUN only from actual CI or local execution.
- Real ASUS ExpertBook P1 + POCO M6 5G tests remain owner-local and NOT RUN until reported.

## Exclusions

No Android/Kotlin/Gradle/APK, shared protocol, arbitrary ADB command, new permission, Firebase/Auth/OAuth, signing, cloud/network listener, production deployment, installer or release change.

**Rollback:** revert WN-018 only; retain earlier tool bundle and all existing workflows.
