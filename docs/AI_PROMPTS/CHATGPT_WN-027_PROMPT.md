# WN-027 — preflight available storage before USB phone file transfers

**Coordinator:** ChatGPT (GPT-6)  
**Repository:** thevloger2024/mark33  
**Verified main:** `f1a20706aa8667dff479b30d400e30667315460f`  
**Base branch:** `agent/chatgpt/wn-026-cancellable-usb-file-transfer-2026-12-15`  
**Base SHA:** `74abc28a135718e3ce083ea935c3342de4f315e4`  
**Feature branch:** `agent/chatgpt/wn-027-transfer-storage-preflight-2026-12-15`  
**Platform:** Windows Companion only. Android/Coconut remains FROZEN.

## Goal

Prevent avoidable partial USB file transfers by checking destination free space before sending bytes. Preserve WN-026 cancellation and all existing bounded transfer/integrity protections.

## Required implementation

### PC → phone upload

- Use only the existing read-only command `shell df -k /sdcard` via `PhoneToolService.RunReadOnlyDeviceCommandAsync`.
- Parse using existing `PhoneDeviceStatusParser.ParseStorage`; use its `FreeBytes` value.
- Perform the check after source/file-name validation and the existing no-overwrite phone Downloads check, but before hashing or the first ADB push.
- If the command fails, output is not parseable, or available bytes are insufficient, return a clear unsuccessful result and do not start the upload.
- Do not add a new ADB command or broaden `PhoneAdbCommandPolicy`.

### Phone → PC download

- After the existing regular-file and 512 MiB size validation, resolve the validated destination path's drive root and query `DriveInfo.IsReady` / `DriveInfo.AvailableFreeSpace`.
- Require available bytes to be at least the phone-reported file size.
- If the path has no resolvable local volume, the drive is not ready, the query throws, or free space is insufficient, fail before creating the local staging `.part` file or invoking ADB pull.
- Catch expected local-volume inspection failures and return a non-sensitive, user-facing message. Do not log paths or phone file data.

### Shared policy

- Add pure `PhoneFileTransferSpacePolicy.HasEnoughSpace(long requiredBytes, long availableBytes)`.
- Reject negative inputs and requests larger than the existing `PhoneFileTransferPolicy.MaximumTransferBytes`.
- Permit exact fit and a zero-byte transfer when free space is zero.
- State clearly in source/docs that the check is a point-in-time preflight, not a reservation; storage can change after measurement.
- Do not change the existing 512 MiB limit, fixed Downloads folder, SHA-256 checks, staging cleanup, no-overwrite behavior or WN-026 cancellation/shutdown logic.

## Six deterministic tests

1. Exact available-space fit is accepted.
2. One byte less than required is rejected.
3. Zero-byte transfer with zero free bytes is accepted.
4. Negative requested bytes are rejected.
5. Negative available bytes are rejected.
6. A requested transfer above 512 MiB is rejected.

Tests call the pure policy only. They must not inspect the actual drive, invoke ADB, start a child process, create a staging file or access a phone.

## Exact ten-file allowlist

1. `windows/src/Mark33.Windows.App/Services/PhoneFileTransferSpacePolicy.cs` (new)
2. `windows/src/Mark33.Windows.App/Services/PhoneToolService.cs`
3. `windows/tests/Mark33.Windows.Tests/PhoneFileTransferSpacePolicyTests.cs` (new)
4. `windows/tests/Mark33.Windows.Tests/Program.cs`
5. `windows/README.md`
6. `docs/WINDOWS_IMPLEMENTATION_PLAN.md`
7. `docs/AI_PROMPTS/CHATGPT_WN-027_PROMPT.md` (this file)
8. `docs/AI_PROMPTS/README.md`
9. `AI_TEAM_HUB.md`
10. `docs/AI_CHANGELOG.md` (append-only)

## Acceptance and CI

- Preserve 97 existing Windows scenarios and register six new cases: **103 total**.
- Require Rust fmt, Rust tests, Clippy with warnings denied, locked Release, Linux Windows-targeted .NET compile, Windows x64 Release build, all 103 scenarios, pinned tool-manifest checks, self-contained portable publish and ZIP upload.
- Do not claim PASS until the actual WN-027 PR-head workflow completes.
- Report local builds accurately; no local Windows build is being claimed from this GitHub integration environment.
- ASUS ExpertBook P1 + POCO M6 5G physical tests for low phone storage, low Windows destination storage, adequate-space success and cancellation cleanup remain owner-local and NOT RUN.

## Explicit exclusions

No Android/Kotlin/Gradle/APK, shared protocol, new ADB command, permission, dependency, CI workflow, Firebase/Auth/OAuth, signing, production deployment, installer, release, billing or repository-setting change.

**Rollback:** revert WN-027 only. Preserve WN-026 cancellation, existing transfer integrity, path restrictions, no-overwrite and staging cleanup.
