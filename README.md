# MARK 33

Personal-use Android + Windows control ecosystem.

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

## Core rules
- Keep Android and Windows implementation areas separate. Never edit another AI's platform code.
- Local USB/LAN device control must not depend on Firebase or a paid cloud service.
- Bundle only official, redistributable tools with license notices and provenance.
- A zero-crash guarantee is not technically possible; use defensive engineering, process isolation, recovery and release-blocking tests.
