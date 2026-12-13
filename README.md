# MARK 33

Personal-use Android + Windows control ecosystem.

- **Project name:** MARK 33
- **Android app/display name:** Coconut
- **GitHub repository:** thevloger2024/mark33
- **Android implementation owner:** Google AI Studio — current Gradle module is /app/**; the planned /android/** layout has not been migrated.
- **Windows implementation owner:** ChatGPT — /windows/**
- **Shared contracts:** /shared/**; changes require coordination.
- **Project status:** Initial native Kotlin + Jetpack Compose Android foundation exists under app/**. Google AI Studio's 2026-12-13 changelog reports a debug build and 12 local JVM unit tests passed in its workspace. Android Lint and physical POCO M6 5G / Android 15 device tests remain NOT RUN. No MARK 33 GitHub CI run, stable signed release APK or public release is currently recorded. Windows companion implementation remains a separate deliverable.
- **Project:** MARK 33
- **Android app:** Coconut
- **GitHub repository:** thevloger2024/mark33
- **Android implementation:** Google AI Studio. The current workspace contains the native Kotlin project at repository-root app/ with Gradle configuration; see its entry in docs/AI_CHANGELOG.md.
- **Windows implementation:** ChatGPT, exclusively under windows/.
- **Cross-platform protocol:** docs/SHARED_PROTOCOL.md; contract changes require coordination.
- **Status:** Google AI Studio records a successful Coconut debug APK build and 12 passing JVM tests; Android lint and physical-device checks remain pending. The Windows W0 source foundation is in a draft pull request; Windows compilation and device/runtime tests are not yet verified.

## Start here
1. Read AGENTS.md before changing any file.
2. Read docs/MASTER_BLUEPRINT.md, docs/AI_OWNERSHIP.md and docs/AI_CHANGELOG.md.
3. Google AI Studio follows docs/GOOGLE_AI_STUDIO_MASTER_PROMPT.md and owns the Android implementation.
4. ChatGPT follows docs/WINDOWS_IMPLEMENTATION_PLAN.md and modifies only windows/.
5. Follow docs/QUALITY_GATES.md. Never label a build verified when required checks were not run.
6. Every AI must append its own factual work entry to docs/AI_CHANGELOG.md.

1. Read [AGENTS.md](AGENTS.md) before making any change.
2. Read [docs/AI_OWNERSHIP.md](docs/AI_OWNERSHIP.md) and [docs/MASTER_BLUEPRINT.md](docs/MASTER_BLUEPRINT.md).
3. Use [docs/GOOGLE_AI_STUDIO_MASTER_PROMPT.md](docs/GOOGLE_AI_STUDIO_MASTER_PROMPT.md) for the Android work.
4. Follow [docs/QUALITY_GATES.md](docs/QUALITY_GATES.md); never mark a build ready when checks were not run.
5. Read [docs/COCONUT_APK_RELEASE_PLAN.md](docs/COCONUT_APK_RELEASE_PLAN.md) before preparing any public APK.
6. Append every AI work batch to [docs/AI_CHANGELOG.md](docs/AI_CHANGELOG.md).

## Core rule

The Android application (Coconut) and Windows companion (MARK 33) are separate platform deliverables in one repository. Their code ownership must not overlap. Build local-first, secure, free/open-source where redistribution permits, and do not introduce a mandatory paid cloud dependency.

A zero-crash guarantee is impossible; the project instead requires defensive engineering, isolation, recovery, and strict release-blocking test gates.
## Core rules
- Keep Android and Windows implementation areas separate. Never edit another AI's platform code.
- Local USB/LAN device control must not depend on Firebase or a paid cloud service.
- Bundle only official, redistributable tools with license notices and provenance.
- A zero-crash guarantee is not technically possible; use defensive engineering, process isolation, recovery and release-blocking tests.
