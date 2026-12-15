# WN-021 — fixed scrcpy launch process policy

Owner: MARK 33 project owner  
Coordinator / implementer: ChatGPT (GPT-6)  
Repository: thevloger2024/mark33  
Branch: agent/chatgpt/wn-021-scrcpy-launch-policy-2026-12-15  
Base: agent/chatgpt/wn-020-exact-adb-command-policy-2026-12-15  
Platform: Windows Companion only. Android/Coconut remains FROZEN.

## Goal

Centralize the existing Open phone screen process-start options so only the selected ADB-authorized USB device is opened, audio forwarding remains disabled, and no caller can add arbitrary scrcpy arguments.

## Exact implementation

- Add PhoneScrcpyProcessPolicy.CreateStartInfo.
- Require non-empty verified executable path and working directory.
- Validate the device serial against the existing bounded safe serial character/length policy.
- Set FileName to the verified bundled scrcpy executable and WorkingDirectory to the verified tool folder.
- Keep UseShellExecute=false and CreateNoWindow=true.
- Add only the exact argument vector: -s <selected serial> --no-audio --window-title "MARK 33 · Android screen".
- Replace the inline ProcessStartInfo construction in StartScreenMirrorAsync with this helper.
- Preserve the existing ADB USB authorization re-scan before process creation, screen-process lock, startup check, stop and shutdown behavior.

## Five deterministic tests

1. Exact executable, working directory, redirection/shell flags and argv.
2. Invalid serial values (empty, spaces, command separators, newline, overlength) are rejected.
3. Empty executable path is rejected.
4. Empty working directory is rejected.
5. Audio remains disabled, window title is fixed, and argument count remains exact.

Tests must call only the policy. They must not launch ADB, scrcpy or a real phone session.

## Exact ten-file allowlist

1. windows/src/Mark33.Windows.App/Services/PhoneScrcpyProcessPolicy.cs (new)
2. windows/src/Mark33.Windows.App/Services/PhoneToolService.cs
3. windows/tests/Mark33.Windows.Tests/PhoneScrcpyProcessPolicyTests.cs (new)
4. windows/tests/Mark33.Windows.Tests/Program.cs
5. windows/README.md
6. docs/WINDOWS_IMPLEMENTATION_PLAN.md
7. docs/AI_PROMPTS/CHATGPT_WN-021_PROMPT.md (this file)
8. docs/AI_PROMPTS/README.md
9. AI_TEAM_HUB.md
10. docs/AI_CHANGELOG.md (append-only)

## Acceptance

- Preserve 66 previous Windows scenarios; add five for 71 total.
- Run Rust fmt/tests/Clippy/locked Release, Windows-targeted .NET compile, Windows x64 build and all 71 tests, then pinned tools and portable ZIP verification.
- Report only actual CI/test evidence; local Rust/.NET build has not been run by this agent.
- Physical ASUS ExpertBook P1 + POCO M6 5G scrcpy screen mirror test remains owner-local and NOT RUN.

## Exclusions

No Android/Kotlin/Gradle/APK, shared protocol, screen recording, audio forwarding, camera/microphone, new ADB command, new permission, Firebase/Auth/OAuth, signing, network listener, production deployment, installer or release change.

Rollback: revert WN-021 only; keep existing screen-process lifecycle and Android/Coconut freeze.
