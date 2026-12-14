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

## Current status — 2026-12-14
- **Android / Coconut:** Android-to-Android phone/tablet control is now in the approved roadmap, alongside Android-to-Windows. The architecture and Google AI Studio handoff are documented; neither new end-to-end connection mode is claimed implemented yet. The committed Gradle config is `com.aistudio.coconut.m33kvt`, `versionName = 0.8.0-rc1`, `versionCode = 2`, `minSdk = 26`, `targetSdk = 36`. The repository contains the 23 MB experimental debug APK at `app/coconut.apk` (SHA-256: `610f582980df299b8383892b37cf203229978d40c6156394fe909c5ae13d59a0`; signer subject: `CN=Android Debug`). The owner-reported latest local check is Gradle debug build **PASS**, Android Lint **0 errors**, **46/46 JVM tests PASS**, and `apksigner verify` **PASS**; this documentation refresh did not rerun those commands. Instrumentation/UI tests and physical POCO M6 5G / Android 15 QA remain **NOT RUN**. The current Gradle file also assigns `debugConfig` to the release build type, so this is not a production-signed APK.
- **Windows / MARK 33 Companion:** PRs #24, #25, #28, #40, #42 and #43 are merged. The Windows fake-core/WPF regression harness contains **23 scenarios**; PR #43 isolates each process-exit event subscriber so an earlier throwing handler cannot suppress later recovery/diagnostics observers, and its regression scenario verifies this ordering. PR #42 removed the stale duplicate 22-scenario README paragraph. Main push run #78 (`49150638741`) and branch/PR runs #75 (`49147180081`), #76 (`49147201653`) and #77 (`49147377126`) failed before runner allocation. PR #44 run #79 (`49151062413`) also failed before runner allocation; retry attempt 2 on 2026-12-14 failed the same way: jobs `151436821595` and `151436821867` both report `runner_id=0`, empty steps and no logs. No build/test command is evidenced as executed. W0 remains **verification-pending**; the exact dispatch cause is unconfirmed. Owner-reported `cargo fmt --all -- --check` previously **PASS**ed, while `cargo test --all-targets` previously stopped before Rust tests because MSVC `link.exe` was unavailable. Clippy, Rust Release, .NET Release build, all 23 runtime scenarios and ASUS UI smoke remain **NOT RUN**.
- **Release / distribution:** No production-signed Coconut APK, verified Windows installer/EXE, or Class Hub Coconut download has been released. The debug APK is for owner testing only. Public distribution stays blocked by stable signing, clean CI and physical-device QA gates.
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

## Mandatory project safety
Read PROJECT_SAFETY_RULES.md before any change. Every new idea/decision must be recorded in the correct plan before implementation, and every work batch must be appended to docs/AI_CHANGELOG.md.
## Multi-device roadmap
- Android Controller → Windows Target via MARK 33 Companion.
- Android Controller → Android phone/tablet Target via Coconut Target/Host mode.
- Both workflows share semantic tool IDs but use platform adapters and per-target capability/permission checks.
- Current status: design and AI Studio handoff prompt documented; Android-to-Android transport and Windows device transport are NOT IMPLEMENTED / NOT VERIFIED.
- See `docs/MULTI_DEVICE_ARCHITECTURE_PLAN.md`, `docs/NINE_PHASE_IMPLEMENTATION_AUDIT.md` and `docs/GOOGLE_AI_STUDIO_MULTI_DEVICE_UPGRADE_PROMPT.md`.

## MARK project-wide workflow-safety rule
All seven identified canonical MARK repositories now have a root PROJECT_SAFETY_RULES.md and contributor instructions. Changes must be recorded in the correct project plan before implementation and appended to that repository's canonical changelog. See the MARK registry/PR history for the individual policy merges.
