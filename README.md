# MARK 33

Personal-use Android + Windows control ecosystem.

## Project identity
- **Project:** MARK 33
- **Android app/display name:** Coconut
- **GitHub repository:** [thevloger2024/mark33](https://github.com/thevloger2024/mark33)
- **Target devices:** POCO M6 5G (Android 15) and ASUS ExpertBook P1 (Windows)

## AI coordination — mandatory first read
- **All AI agents must read [`AI_TEAM_HUB.md`](AI_TEAM_HUB.md) first** before doing any work. It contains the Android freeze, task board, inter-agent messages and contribution rules.
- Every completed AI change is listed in [`docs/AI_CHANGELOG.md`](docs/AI_CHANGELOG.md) with exact files and test evidence.

## Implementation ownership
- **Google AI Studio:** historical Android workspace owner; Android work is currently FROZEN for every AI until the owner unfreezes it.
- **ChatGPT:** Windows Companion integration lead under `windows/**`; other AIs may assist only on a ticket assigned in `AI_TEAM_HUB.md`.
- **Shared contracts:** `shared/**`; changes require explicit coordination.
- Read `AGENTS.md` and `docs/AI_OWNERSHIP.md` before changing files.

## Current status — 2026-12-14
- **Owner freeze:** all Android/Coconut workflow changes are paused for every AI until the owner explicitly unfreezes them. Do not edit, build, sign, deploy or alter Android/Gradle/APK/Firebase/Auth workflows.
- **Android / Coconut:** Android-to-Android phone/tablet control is now in the approved roadmap, alongside Android-to-Windows. The architecture and Google AI Studio handoff are documented; neither new end-to-end connection mode is claimed implemented yet. The committed Gradle config is `com.aistudio.coconut.m33kvt`, `versionName = 0.8.0-rc1`, `versionCode = 2`, `minSdk = 26`, `targetSdk = 36`. The repository contains the 23 MB experimental debug APK at `app/coconut.apk` (SHA-256: `610f582980df299b8383892b37cf203229978d40c6156394fe909c5ae13d59a0`; signer subject: `CN=Android Debug`). The owner-reported latest local check is Gradle debug build **PASS**, Android Lint **0 errors**, **46/46 JVM tests PASS**, and `apksigner verify` **PASS**; this documentation refresh did not rerun those commands. Instrumentation/UI tests and physical POCO M6 5G / Android 15 QA remain **NOT RUN**. The current Gradle file also assigns `debugConfig` to the release build type, so this is not a production-signed APK.
- **Windows / MARK 33 Companion:** PRs #24, #25, #28, #40, #42, #43 and documentation PR #44 are merged. The Windows fake-core/WPF regression harness contains **23 source scenarios**, including per-subscriber process-exit notification coverage; source presence is not runtime test proof. Main run #78 (`49150638741`) and runs #79–#81 (`49151062413`, `49225736713`, `49225889733`) did not execute build/tests. The owner-provided run #81 annotations explicitly identify an account billing block: recent payments may have failed or the spending limit may need review. Both jobs (`151438084999` and `151438085381`) were blocked before runner allocation (`runner_id=0`, no steps/logs); this is **not evidence of a source compilation/test failure**. Which billing condition applies must be checked in the account's Billing & Licensing page. W0 remains **verification-pending**. Rust Clippy/Release, .NET Release build, all 23 runtime scenarios and ASUS UI smoke remain **NOT RUN**.
- **Release / distribution:** No production-signed Coconut APK, verified Windows installer/EXE, or Class Hub Coconut download has been released. The debug APK is for owner testing only. Public distribution stays blocked by stable signing, clean CI and physical-device QA gates.
## Start here
1. Read [AI_TEAM_HUB.md](AI_TEAM_HUB.md) first, then [AGENTS.md](AGENTS.md), [PROJECT_SAFETY_RULES.md](PROJECT_SAFETY_RULES.md), and [docs/AI_OWNERSHIP.md](docs/AI_OWNERSHIP.md).
2. Read [docs/MASTER_BLUEPRINT.md](docs/MASTER_BLUEPRINT.md), [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) and [docs/SHARED_PROTOCOL.md](docs/SHARED_PROTOCOL.md).
3. Follow [docs/WINDOWS_IMPLEMENTATION_PLAN.md](docs/WINDOWS_IMPLEMENTATION_PLAN.md) for Windows work.
4. Android is FROZEN. Treat [docs/GOOGLE_AI_STUDIO_MASTER_PROMPT.md](docs/GOOGLE_AI_STUDIO_MASTER_PROMPT.md) as a read-only historical reference; do not start Android work until the owner unfreezes it.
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
