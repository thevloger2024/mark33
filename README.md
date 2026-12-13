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
- **Windows:** W0/W0.1 plus the deadline-aware outbound IPC write fix are merged to `main` (PR #9 and PR #12). The Windows source contains the WPF dashboard/tray shell, Rust core, bounded JSONL IPC and 20 regression scenarios, including blocked-write cancellation/helper termination and a WPF tray lifecycle smoke test. The 20 scenarios are present in source but have NOT RUN successfully.
- **Latest CI evidence:** main run #30 (`49125366153`) failed in both Ubuntu and Windows jobs. A retry (attempt 2) also failed; latest jobs `151117305877` and `151117306197` expose no step records, and log downloads returned 404. No Cargo, .NET, PowerShell or WPF test result is available from these attempts. The underlying runner/dispatch cause remains unconfirmed.
- **Earlier source feedback:** an earlier assigned Windows run reached Rust formatting and failed; formatting corrections were merged, but no successful complete rerun has confirmed the full gate.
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
