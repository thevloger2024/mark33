# MARK 33

Personal-use Android + Windows control ecosystem.

- **Project name:** MARK 33
- **Android app/display name:** Coconut
- **GitHub repository:** `thevloger2024/mark33`
- **Android implementation owner:** Google AI Studio — `/android/**`
- **Windows implementation owner:** ChatGPT — `/windows/**`
- **Shared contracts:** `/shared/**`; changes require coordination.
- **Project status:** Windows W0 foundation is on draft PR #2; compilation and runtime verification are still pending. Android Coconut source is not yet implemented.

## Start here

1. Read [AGENTS.md](AGENTS.md) before making any change.
2. Read [docs/AI_OWNERSHIP.md](docs/AI_OWNERSHIP.md) and [docs/MASTER_BLUEPRINT.md](docs/MASTER_BLUEPRINT.md).
3. Use [docs/GOOGLE_AI_STUDIO_MASTER_PROMPT.md](docs/GOOGLE_AI_STUDIO_MASTER_PROMPT.md) for the Android work.
4. Follow [docs/QUALITY_GATES.md](docs/QUALITY_GATES.md); never mark a build ready when checks were not run.
5. Append every AI work batch to [docs/AI_CHANGELOG.md](docs/AI_CHANGELOG.md).

## Core rule

The Android application (Coconut) and Windows companion (MARK 33) are separate platform deliverables in one repository. Their code ownership must not overlap. Build local-first, secure, free/open-source where redistribution permits, and do not introduce a mandatory paid cloud dependency.

A zero-crash guarantee is impossible; the project instead requires defensive engineering, isolation, recovery, and strict release-blocking test gates.
