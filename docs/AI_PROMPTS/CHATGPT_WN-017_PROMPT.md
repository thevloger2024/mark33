# WN-017 — deterministic screenshot ADB process-policy coverage

**Coordinator:** ChatGPT (GPT-6)  
**Repository:** thevloger2024/mark33  
**Base branch:** agent/chatgpt/wn-016-usb-phone-screenshot-2026-12-15  
**Feature branch:** agent/chatgpt/wn-017-screenshot-process-tests-2026-12-15  
**Platform:** Windows Companion only. Android/Coconut remains FROZEN.

## Owner request and goal

This is the second approximately ten-file implementation batch after WN-016 PR #83. Improve the testability and deterministic coverage of the already-implemented one-shot screenshot process boundary. Do not add a user-visible feature, new ADB command, permission or data category.

## Exact allowed implementation

1. Add `PhoneScreenshotAdbProcessPolicy.cs` as a small internal helper used by both `PhoneToolService` and deterministic tests.
2. Move the screenshot `ProcessStartInfo` construction into the helper. It must create only this exact argument vector:
   `-s <validated serial> exec-out screencap -p`
3. Validate the serial with the existing safe device-serial character/length policy. Use `ArgumentList`, never concatenate a shell command. Preserve `UseShellExecute = false`, redirected stdout/stderr, no window, and the verified ADB tools working directory.
4. Move the bounded binary stdout reader into the same helper. Retain no more than the supplied byte limit (32 MiB in production), drain the pipe through EOF after overflow to avoid child-process deadlock, then reject the result with `InvalidDataException`.
5. Preserve cancellation propagation. Do not launch a real process or access a phone from the new tests.

## Five deterministic test cases

- Exact process executable settings, argument order and stdout/stderr redirection.
- Unsafe or malformed serial is rejected before process creation.
- Multi-chunk binary stream at the exact byte limit is returned unchanged.
- Oversized stream is fully drained and rejected; no oversized buffer is retained.
- Pre-cancelled stream read propagates cancellation.

Keep the test runner's existing 43 scenarios and add these five for **48 total**. Tests must use in-memory/fake streams and must never start ADB, scrcpy, a real process or a real phone session.

## Exact ten-file allowlist

1. `windows/src/Mark33.Windows.App/Services/PhoneScreenshotAdbProcessPolicy.cs` (new)
2. `windows/src/Mark33.Windows.App/Services/PhoneToolService.cs`
3. `windows/tests/Mark33.Windows.Tests/PhoneScreenshotAdbProcessPolicyTests.cs` (new)
4. `windows/tests/Mark33.Windows.Tests/Program.cs`
5. `windows/README.md`
6. `docs/WINDOWS_IMPLEMENTATION_PLAN.md`
7. `docs/AI_PROMPTS/CHATGPT_WN-017_PROMPT.md` (this prompt)
8. `docs/AI_PROMPTS/README.md`
9. `AI_TEAM_HUB.md`
10. `docs/AI_CHANGELOG.md` (append-only)

## Acceptance and CI

- Keep the ADB command allowlist exactly unchanged.
- Keep the screenshot timeout, 32 MiB maximum, bounded stderr, PNG validation, atomic no-overwrite save and app-shutdown cancellation unchanged.
- Preserve all 43 existing registrations; print **48/48** after adding five cases.
- Require Rust fmt/tests/Clippy/locked Release, Windows-targeted .NET compile, Windows x64 Release and all 48 tests, official pinned scrcpy archive verification, the 16-file manifest check and portable ZIP upload.
- Report only actual CI results. Real ASUS ExpertBook P1 + POCO M6 5G physical screenshot smoke remains owner-local and NOT RUN until tested.

## Exclusions

No `app/**`, Kotlin, Gradle/APK, signing, shared protocol, Firebase/Auth/OAuth, permissions, pairing, new shell/ADB operation, screen recording, clipboard, camera/microphone, cloud relay, production deployment, installer or release changes.

**Rollback:** revert WN-017 only; WN-016 screenshot feature and earlier USB tools remain separately reviewable.
