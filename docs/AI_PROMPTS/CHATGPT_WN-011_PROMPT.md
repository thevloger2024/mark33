# WN-011 — Fix x64 test-host paths and verify the Windows candidate

**Agent:** ChatGPT (GPT-6), Windows integration lead
**Repository:** thevloger2024/mark33
**Base main:** c74e2c28fe592eb35b8480fb4d251dc5aef8988b
**Android/Coconut:** FROZEN — no Android writes/builds.

## Mandatory reads

Read AI_TEAM_HUB.md, AGENTS.md, PROJECT_SAFETY_RULES.md, docs/AI_OWNERSHIP.md, docs/QUALITY_GATES.md, docs/WINDOWS_IMPLEMENTATION_PLAN.md, windows/README.md, windows/scripts/verify.ps1, and the current test project/source before editing.

## Task

Fix only the Windows x64 verification launch paths that blocked the latest candidate build.

### Evidence

Main push Actions run #130 (49492573167) passed Rust fmt, Rust tests (14/14), Clippy with warnings denied, locked Rust Release build, Linux Windows-targeted .NET Release build, and Windows x64 .NET solution build.

The Windows solution build places outputs under bin/x64/Release/net10.0-windows because the solution uses Platform=x64. The script then ran dotnet run --no-build, which searched the non-x64 bin/Release directory and could not start the test apphost. No WPF/fake-core test scenario ran and candidate packaging was skipped. The WPF smoke test's app path also omitted the x64 directory.

### Allowed files

- windows/scripts/verify.ps1
- windows/tests/Mark33.Windows.Tests/Program.cs
- docs/WINDOWS_IMPLEMENTATION_PLAN.md
- AI_TEAM_HUB.md
- docs/AI_CHANGELOG.md
- docs/AI_PROMPTS/README.md
- this task prompt

No other source, project, workflow, dependency or configuration file is authorized by WN-011.

### Required correction

1. In verify.ps1, verify that the test apphost exists at tests/Mark33.Windows.Tests/bin/x64/Release/net10.0-windows/Mark33.Windows.Tests.exe, then launch that actual apphost.
2. Do not switch to launching the test DLL through dotnet: fake-core scenarios use Environment.ProcessPath and require the test apphost path.
3. In Program.cs, point the WPF lifecycle smoke test to src/Mark33.Windows.App/bin/x64/Release/net10.0-windows/Mark33.Windows.Companion.exe.
4. Preserve all 23 scenario registrations/assertions and the existing fail-fast verification gate.
5. Preserve the current self-contained win-x64 publish and artifact upload workflow; do not add an installer or public release.

## Acceptance gates

- Fresh PR Actions run must pass Rust fmt, all 14 Rust tests, Clippy, locked Rust Release, Linux .NET compile and Windows .NET Release build.
- The real test apphost must launch and all 23/23 WPF/fake-core scenarios must pass.
- WPF lifecycle launch/minimize/restore/tray/exit smoke must execute successfully.
- Self-contained win-x64 publish must contain both Mark33.Windows.Companion.exe and core/mark33-core.exe.
- The portable ZIP mark33-windows-x64-candidate must be uploaded successfully as a seven-day Actions artifact.
- ASUS ExpertBook P1 owner-local smoke remains separate; W0 must not be marked complete until it passes.

## Safety and delivery

- No Android/Coconut, Firebase/Auth/login, signing key, permission, UAC, deployment, billing, runner, branch-protection or repository-setting changes.
- Do not reduce, skip or reclassify a failing test.
- Do not claim the app artifact exists until Actions confirms the uploaded candidate artifact and its contents.
- Use a dedicated branch and reviewable PR. Do not merge; the project owner retains merge authority.
- Append all actual changes and results to docs/AI_CHANGELOG.md.
