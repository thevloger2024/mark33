# WN-026 — user-cancellable USB phone file transfers

**Coordinator:** ChatGPT (GPT-6)  
**Repository:** thevloger2024/mark33  
**Base branch:** agent/chatgpt/wn-025-duplicate-battery-storage-fields-2026-12-15  
**Feature branch:** agent/chatgpt/wn-026-cancellable-usb-file-transfer-2026-12-15  
**Platform:** Windows Companion only. Android/Coconut remains FROZEN.

## Goal

Let the owner cancel an active file send or receive from the Windows Companion UI while preserving existing bounded transfer, SHA-256 verification, no-overwrite and cleanup paths.

## Required behavior

- Add a **Cancel transfer** button beside existing refresh/send/receive controls. It is disabled unless a transfer is active.
- At transfer start, create one cancellation token source linked to the existing app-shutdown token. Disable refresh/send/receive and enable Cancel.
- The Cancel button signals only the active transfer token and immediately disables itself while the operation unwinds.
- Do not allow a second send/receive to replace the active cancellation token.
- On normal completion or cancellation, clear active state and restore device-dependent actions.
- Upload cancellation must retain the existing `finally` path that removes only MARK 33's generated remote `.part` staging file using the cleanup token.
- Download cancellation must retain the existing `finally` path that removes the local `.part` file.
- App shutdown continues cancelling the owner token and waiting for the transfer service idle gate before disposing the tool service.
- No new ADB command, transfer method, cloud relay, retry or background polling is permitted.
- The send flow has a final rename/list-refresh boundary. If cancellation occurs after the atomic remote rename has completed, the final phone file may remain. UI wording tells the owner to check Downloads before retrying.

## Five deterministic tests

1. No active transfer means Cancel is unavailable.
2. Cancelling an active transfer signals the token once and disables repeated cancellation.
3. Completing normally clears active state without marking the token cancelled.
4. App-owner shutdown cancellation propagates to the linked transfer token.
5. Overlapping transfer sessions are rejected; a new session can begin after completion.

Tests must not start ADB, scrcpy, a file transfer, a child process or a phone.

## Exact ten-file allowlist

1. `windows/src/Mark33.Windows.App/MainWindow.xaml`
2. `windows/src/Mark33.Windows.App/MainWindow.xaml.cs`
3. `windows/tests/Mark33.Windows.Tests/PhoneFileTransferCancellationTests.cs` (new)
4. `windows/tests/Mark33.Windows.Tests/Program.cs`
5. `windows/README.md`
6. `docs/WINDOWS_IMPLEMENTATION_PLAN.md`
7. `docs/AI_PROMPTS/CHATGPT_WN-026_PROMPT.md` (this prompt)
8. `docs/AI_PROMPTS/README.md`
9. `AI_TEAM_HUB.md`
10. `docs/AI_CHANGELOG.md` (append-only)

## Acceptance and CI

- Preserve 92 existing Windows scenarios and add five: **97 total**.
- Keep Rust/.NET gates, Windows x64 build/test, pinned official tool bundle manifest and portable ZIP checks unchanged.
- Require all 97 scenarios to pass on the exact latest PR head.
- Local Rust/.NET execution: report truthfully; do not claim a runtime pass without CI.
- Owner-local ASUS ExpertBook P1 + POCO M6 5G cancellation test remains NOT RUN until physically tested.

## Explicit exclusions

No Android/Kotlin/Gradle/APK, shared protocol, ADB argument expansion, new permissions, Firebase/Auth/OAuth, signing, cloud relay, installer, production deployment or release change.

**Rollback:** revert WN-026 only; leave existing upload/download integrity checks and cleanup behavior intact.