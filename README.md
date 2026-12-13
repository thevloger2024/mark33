# MARK 33

Personal-use Android + Windows control ecosystem.

## Project identity
- **Project:** MARK 33
- **Android app/display name:** Coconut
- **GitHub repository:** [thevloger2024/mark33](https://github.com/thevloger2024/mark33)
- **Target devices:** POCO M6 5G (Android 15) and ASUS ExpertBook P1 (Windows)

## Implementation ownership
- **Google AI Studio:** current Android workspace at repository root under `app/**` and its root Gradle configuration.
- **ChatGPT:** Windows companion implementation under `windows/**`.
- **Shared contracts:** `shared/**`; changes require explicit coordination.
- Read `AGENTS.md` and `docs/AI_OWNERSHIP.md` before changing files.

## Current status — 2026-12-13
- **Android:** Google AI Studio's changelog reports a debug build and 12 local JVM unit tests passing in its workspace. Android lint, instrumentation/UI tests and physical POCO Android 15 checks remain NOT RUN. No stable signed release APK is available.
- **Windows:** W0 and W0.1 source hardening are merged to `main` through PR #9. The implementation includes the WPF dashboard/tray shell, Rust core, bounded JSONL IPC and 19 regression scenarios, including a WPF tray lifecycle smoke test. A successful complete build/test run has not yet been recorded.
- **Latest CI evidence:** main run #25 (`49122237482`) and PR-branch run #24 (`49122215806`) both failed before runner allocation. Both Ubuntu and Windows jobs reported `runner_id=0`, empty runner names and zero steps. A retry of main run #25 failed with the same pre-runner pattern. No Cargo, .NET, PowerShell or WPF test command ran in those attempts.
- **Earlier source feedback:** an earlier assigned Windows run reached Rust formatting and failed; the formatting corrections are merged but have not yet been confirmed by a successful rerun.
- **Release:** no verified Windows EXE/installer or signed Coconut APK has been released. Source presence must not be reported as a passing build or device test.

## Start here
1. Read [AGENTS.md](AGENTS.md) and [docs/AI_OWNERSHIP.md](docs/AI_OWNERSHIP.md).
2. Read [docs/MASTER_BLUEPRINT.md](docs/MASTER_BLUEPRINT.md), [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) and [docs/SHARED_PROTOCOL.md](docs/SHARED_PROTOCOL.md).
3. Follow [docs/WINDOWS_IMPLEMENTATION_PLAN.md](docs/WINDOWS_IMPLEMENTATION_PLAN.md) for Windows work.
4. Follow [docs/GOOGLE_AI_STUDIO_MASTER_PROMPT.md](docs/GOOGLE_AI_STUDIO_MASTER_PROMPT.md) for Android work.
5. Follow [docs/QUALITY_GATES.md](docs/QUALITY_GATES.md) and [docs/COCONUT_APK_RELEASE_PLAN.md](docs/COCONUT_APK_RELEASE_PLAN.md).
6. Append every completed AI work batch to [docs/AI_CHANGELOG.md](docs/AI_CHANGELOG.md).

## Core safety rules
- Keep Android and Windows implementation areas separate. Never edit another agent's owned source.
- Local USB/LAN device control must not depend on Firebase or a paid cloud service.
- Bundle only official, redistributable tools with license notices and provenance.
- Never bypass Android permissions, camera/microphone privacy indicators, Windows UAC or secure desktop.
- Do not add arbitrary remote shell execution, hidden capture, secrets or private signing keys.
- A zero-crash guarantee is impossible; use defensive engineering, process isolation, recovery and release-blocking tests.
