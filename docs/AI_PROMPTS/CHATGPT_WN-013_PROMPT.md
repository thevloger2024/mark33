# WN-013 — bounded USB phone ↔ Windows file transfer

**Coordinator:** ChatGPT (GPT-6)  
**Repository:** `thevloger2024/mark33`  
**Base main SHA:** `fcf3da07f000ede5a7afaf185952f1666db87f93`  
**Branch:** `agent/chatgpt/wn-013-usb-file-transfer-2026-12-15`  
**Platform scope:** Windows Companion only. Android/Coconut remains FROZEN.

## Goal

Add a real, owner-initiated two-way file-transfer workflow over an ADB-authorized USB phone, without modifying Android, introducing network listeners, or exposing arbitrary shell commands.

## User workflow

- Select an ADB-authorized USB device already shown by WN-012.
- Refresh a list of safe, direct files in the phone's `/sdcard/Download` folder.
- Select a local PC file and send it to that folder.
- Select a listed phone file and save it to a new PC destination.
- Use separate, clear status messages and refuse destructive overwrite behavior.

## Security and scope limits

- Use only the selected device serial after rechecking it is still ADB-authorized over USB.
- Fixed read/list/transfer operations only: `adb devices -l`; `shell ls -1F /sdcard/Download`; `shell stat -c %F` to require a regular file, followed by bounded `shell stat -c %s`; `push`; `pull`; and fixed `shell mv -n` / `shell rm -f` only to promote or clean MARK 33's own randomly named temporary upload file.
- No user-supplied command string, arbitrary remote path, directory traversal, recursive listing, delete UI, arbitrary shell, TCP/IP pairing, cloud relay or network listener.
- Files are limited to simple ASCII names of 120 characters or fewer and a maximum of 512 MiB each.
- Uploads stage to an internal unique hidden name, then use no-clobber rename so a file created concurrently on the phone is not replaced. On failure/cancellation, clean up only that generated temporary file when the phone is still reachable.
- Downloads first query bounded remote file size, transfer to a local unique temporary file, validate exact byte count and then use a no-overwrite local move.
- Never overwrite existing phone or PC files. Never delete any user file.
- Pairing semantics remain unchanged: ADB authorization is not a MARK 33 trusted paired session.
- User confirmation is explicit through Windows file picker actions; no background transfer.

## Exact implementation paths

- `windows/src/Mark33.Windows.App/Services/PhoneFileTransferModels.cs` — new bounded result models.
- `windows/src/Mark33.Windows.App/Services/PhoneFileTransferPolicy.cs` — names, path, size, listing and destination checks.
- `windows/src/Mark33.Windows.App/Services/PhoneFileTransferService.cs` — serialized UI-facing transfer workflow.
- `windows/src/Mark33.Windows.App/Services/PhoneToolService.cs` — revalidated allowlisted ADB operations and process lifecycle.
- `windows/src/Mark33.Windows.App/MainWindow.xaml` — file-transfer panel.
- `windows/src/Mark33.Windows.App/MainWindow.xaml.cs` — explicit picker, transfer actions and cancel-on-exit.
- `windows/tests/Mark33.Windows.Tests/PhoneFileTransferPolicyTests.cs` — new path/list/size tests.
- `windows/tests/Mark33.Windows.Tests/PhoneFileTransferServiceTests.cs` — new local source/destination tests.
- `windows/tests/Mark33.Windows.Tests/Program.cs` — retain existing tests and register the new cases.
- `windows/README.md` — user capability and safety boundaries.

## Acceptance

- Preserve existing 25 tests, add 6 deterministic file transfer policy/validation tests, and require **31/31** total Windows tests.
- Run Rust fmt/tests/Clippy/locked Release, Linux Windows-targeted .NET compile, Windows x64 Release build and all test scenarios.
- Verify the existing official scrcpy v5.1 bundle and 16-file manifest remain intact in the new portable package.
- Upload a new portable x64 candidate only after all checks pass.
- Physical ASUS ExpertBook P1 + POCO M6 5G transfer test remains owner-local; do not infer USB/Android behavior from CI alone.

## Exclusions

No changes to `app/**`, Kotlin/Gradle/APK/signing, `shared/**`, protocol v1/v2, Firebase/Auth/OAuth, permissions escalation, repository settings, release channels or deployments. No remote camera/microphone, telemetry, clipboard, flashlight, wake, remote Windows actions or Android-to-Android work in this task.
