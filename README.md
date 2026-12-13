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
- **Android / Coconut:** The committed Gradle config is com.aistudio.coconut.m33kvt, versionName 0.8.0-rc1, versionCode 2, minSdk 26 and targetSdk 36. The repository contains the 23 MB experimental debug APK at app/coconut.apk (SHA-256: 610f582980df299b8383892b37cf203229978d40c6156394fe909c5ae13d59a0; signer subject: CN=Android Debug). The owner-reported latest local check is Gradle debug build **PASS**, Android Lint **0 errors**, **46/46 JVM tests PASS**, and apksigner verify **PASS**; this documentation update did not rerun those commands. Instrumentation/UI tests and physical POCO M6 5G / Android 15 QA remain **NOT RUN**. The current Gradle file also assigns debugConfig to the release build type, so this APK is not a production-signed release.
- **Windows / MARK 33 Companion:** PR #24 (22 regression scenarios) and PR #25 (safe diagnostics summary/redaction) are merged to main. Latest main push run #54 (49140184142) failed in both jobs with steps: null and logs_url: null; no build/test command is evidenced. W0 remains verification-pending. Owner-reported cargo fmt --all -- --check previously **PASS**ed, while cargo test --all-targets stopped before tests because MSVC link.exe was unavailable. Clippy, Rust Release, .NET Release build, all 22 scenarios and ASUS UI smoke tests remain **NOT RUN**.
- **Android / Coconut:** The committed Gradle config is `com.aistudio.coconut.m33kvt`, `versionName = 0.8.0-rc1`, `versionCode = 2`, `minSdk = 26`, `targetSdk = 36`. The repository contains the 23 MB experimental debug APK at `app/coconut.apk` (SHA-256: `610f582980df299b8383892b37cf203229978d40c6156394fe909c5ae13d59a0`; certificate: `CN=Android Debug`). The owner-reported latest local check is Gradle debug build **PASS**, Android Lint **0 errors**, **46/46 JVM tests PASS**, and `apksigner verify` **PASS**; this README refresh did not rerun those commands. Instrumentation/UI tests and physical POCO M6 5G / Android 15 QA remain **NOT RUN**. The current Gradle file also assigns the debug signing config to the release build type, so this APK is not a production-signed release.
- **Windows / MARK 33 Companion:** PR #24 is now merged to `main`; the Windows regression harness contains **22 scenarios**. Main push run #51 (`49137428480`) failed in both jobs with `steps: null` and `logs_url: null`; no build or test command is evidenced. W0 remains verification-pending. Owner-reported `cargo fmt --all -- --check` previously **PASS**ed, while `cargo test --all-targets` stopped before tests because MSVC `link.exe` was unavailable. Clippy, Rust Release, .NET Release build, all 22 scenarios and ASUS UI smoke tests remain **NOT RUN**.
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
