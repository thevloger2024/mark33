# WN-012 — Windows ADB discovery and scrcpy first-tool implementation

**Coordinator:** ChatGPT (GPT-6)  
**Repository:** `thevloger2024/mark33`  
**Base main SHA:** `5281b67bbdd8baf8705a9b2f52fd80a5d77508da`  
**Branch:** `agent/chatgpt/wn-012-adb-scrcpy-first-tools-2026-12-15`  
**Owner authorization:** direct instruction received 2026-12-15 to add real Windows Companion tools urgently.

## Mandatory reads
Read `AI_TEAM_HUB.md`, `AGENTS.md`, `PROJECT_SAFETY_RULES.md`, `docs/AI_OWNERSHIP.md`, `docs/QUALITY_GATES.md`, `docs/WINDOWS_IMPLEMENTATION_PLAN.md`, `docs/AI_PROMPTS/PHASED_AGENT_WORKFLOW.md`, `docs/AI_PROMPTS/UNIVERSAL_AGENT_PROMPT.md` and this task prompt. Recheck current main, CI, PRs and exact target file contents before editing.

## Goal
Replace the dashboard-only Android action placeholders with one real, safe Windows device-tool path:
1. Bundle official Genymobile scrcpy v5.1 Windows x64 and accompanying ADB from its official release archive.
2. Verify the archive SHA-256 before unpacking; write a local package manifest with archive/ADB/scrcpy hashes; verify executable hashes at runtime before use.
3. Run only bounded `adb devices -l`, parse serial/state safely, and show authorized/unauthorized/offline status.
4. Permit the user to select a row in state `device` and launch/stop scrcpy for only that serial. Audio forwarding must be disabled by default.
5. Preserve a visible and accurate distinction between ADB authorization and MARK 33 secure pairing.

## Exact allowed paths
- New `windows/src/Mark33.Windows.App/Services/PhoneToolService.cs`
- `windows/src/Mark33.Windows.App/MainWindow.xaml`
- `windows/src/Mark33.Windows.App/MainWindow.xaml.cs`
- `windows/tests/Mark33.Windows.Tests/Program.cs`
- `.github/workflows/windows-w0.yml`
- `windows/README.md`
- `windows/THIRD_PARTY_NOTICES.md`
- `docs/WINDOWS_IMPLEMENTATION_PLAN.md`
- `docs/AI_PROMPTS/README.md`
- New `docs/AI_PROMPTS/CHATGPT_WN-012_PROMPT.md`
- `AI_TEAM_HUB.md`
- Append-only `docs/AI_CHANGELOG.md`

Do not modify any file outside this list. Do not change Rust core, Android app, Gradle/APK/signing, `shared/**`, protocol schemas, Firebase/Auth/OAuth, deployment or repository settings.

## Tool provenance
Official archive URL:
`https://github.com/Genymobile/scrcpy/releases/download/v5.1/scrcpy-win64-v5.1.zip`

Published SHA-256:
`c605b06a5875f54dcceecc499dcee0eca0e3102ecfacf738660c12dbcbdc78d4`

Fail closed if the digest differs. Keep the source archive URL/hash and executable hashes in a generated manifest in the portable package. Preserve upstream license/notices from the official archive and explain bundled component licensing in the repo notices. Do not download from mirrors or use latest/unpinned release URLs.

## Runtime and privacy constraints
- Use ProcessStartInfo with UseShellExecute=false and ArgumentList.
- The only ADB discovery command allowed in this task is the fixed `devices -l`; no arbitrary shell/forward/reboot/file/permission command.
- Bound process wait time and stdout/stderr sizes; terminate the process tree after timeout/cancellation.
- Accept only validated serials; launch scrcpy with `-s <serial>`, `--no-audio` and a fixed window title; do not accept free-form command text or paths from UI.
- No listener, cloud relay, silent TCP/IP pairing, arbitrary remote shell, hidden capture, camera/microphone recording, or broad storage permissions.
- An ADB state of `device` only means the user approved USB debugging for this PC. It is **not** a MARK 33 trusted pairing/session.
- Stop scrcpy when the user explicitly stops it and terminate owned child processes on app exit.

## Tests and acceptance
- Add deterministic parser tests covering header/daemon noise, authorized, unauthorized, offline, malformed serials, no-device output and duplicate rows.
- Preserve all existing 23 process/IPC/WPF/tray tests. Update scenario counts/documentation only if the new tests are registered.
- Run CI: Rust fmt/tests/Clippy/locked Release, Linux Windows-targeted .NET compile, Windows x64 Release build, all test scenarios, archive hash check, executable/manifest checks, portable ZIP creation and upload.
- Do not claim physical-device success from CI. ASUS ExpertBook P1 + POCO M6 5G USB, RSA authorization and scrcpy smoke remains owner-local NOT RUN until actually reported.

## Delivery
Create a reviewable PR from the dedicated branch. Do not merge. Append a truthful section to `docs/AI_CHANGELOG.md` after implementation and verification, include exact paths, CI run/result, package artifact and remaining owner-local tests. Android/Coconut remains FROZEN.
