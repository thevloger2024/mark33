# MARK 33 — Repository File Tree

This tree documents the current workspace and future boundaries. Do not move or reformat another AI's files.

~~~text
mark33/
├── AGENTS.md
├── README.md
├── THIRD_PARTY_NOTICES.md           # Android notices currently maintained by Google AI Studio
├── settings.gradle.kts              # Android workspace config (Google AI Studio)
├── build.gradle.kts                 # Android workspace config (Google AI Studio)
├── gradle.properties                # Android workspace config
├── gradle/                           # wrapper + version catalog (Google AI Studio)
├── gradlew
├── app/                              # Coconut Kotlin application (Google AI Studio)
├── metadata.json                     # Android workspace metadata
├── docs/
│   ├── MASTER_BLUEPRINT.md
│   ├── PROJECT_PLAN.md
│   ├── PLAN_TREE.md
│   ├── FILE_TREE.md
│   ├── ARCHITECTURE.md
│   ├── WINDOWS_IMPLEMENTATION_PLAN.md
│   ├── AI_OWNERSHIP.md
│   ├── AI_CHANGELOG.md
│   ├── QUALITY_GATES.md
│   ├── FIREBASE_GUIDANCE.md
│   ├── SHARED_PROTOCOL.md
│   ├── DEPENDENCIES.md
│   └── GOOGLE_AI_STUDIO_MASTER_PROMPT.md
├── windows/                           # ChatGPT only
│   ├── Mark33.Windows.sln
│   ├── core/                          # Rust sidecar
│   │   ├── Cargo.toml
│   │   ├── rust-toolchain.toml
│   │   └── src/
│   │       ├── main.rs
│   │       ├── protocol.rs
│   │       └── service.rs
│   ├── src/Mark33.Windows.App/        # WPF UI + Rust IPC client
│   ├── scripts/verify.ps1
│   ├── installer/
│   ├── README.md
│   ├── .gitignore
│   └── THIRD_PARTY_NOTICES.md
└── tools/                              # future provenance manifests
~~~

### Important layout note
Google AI Studio's recorded W0 work currently places its Android Gradle project at repository root (app/, gradle/, and top-level Gradle files) because its workspace build workflow required it. Its changelog records this as an owner-approved workspace exception and notes that consolidation under android/ may be considered later. ChatGPT will not move, edit, format or delete those Android files. The Windows app is isolated under windows/**.

### Ownership
- Google AI Studio: current Coconut Android workspace files at root as listed above; no Windows source.
- ChatGPT: windows/** only; no Android source.
- Shared protocol/docs: coordinate changes; append AI work records without erasing existing history.
