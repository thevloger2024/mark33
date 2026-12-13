# MARK 33 — Planned File Tree

This is a **target layout**, not a claim that every listed source file exists. Add implementation files only when their phase starts. Keep Android and Windows code strictly separated.

~~~text
mark33/
├── README.md
├── AGENTS.md
├── .gitignore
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
│   ├── GOOGLE_AI_STUDIO_MASTER_PROMPT.md
│   └── adr/
├── android/                         # Google AI Studio only
│   └── ... native Coconut Kotlin project ...
├── windows/                          # ChatGPT only
│   ├── Mark33.Windows.sln
│   ├── core/                         # Rust sidecar (logic and supervision)
│   │   ├── Cargo.toml
│   │   ├── Cargo.lock
│   │   └── src/
│   │       ├── main.rs
│   │       ├── protocol.rs
│   │       └── service.rs
│   ├── src/
│   │   └── Mark33.Windows.App/        # WPF UI, tray and Rust IPC client
│   │       ├── App.xaml
│   │       ├── App.xaml.cs
│   │       ├── MainWindow.xaml
│   │       ├── MainWindow.xaml.cs
│   │       ├── Services/
│   │       └── Mark33.Windows.App.csproj
│   ├── tests/
│   │   └── Mark33.Windows.UnitTests/  # add when first C# domain services exist
│   ├── scripts/
│   │   └── verify.ps1
│   ├── installer/
│   └── THIRD_PARTY_NOTICES.md
├── shared/                           # coordinated contracts only
│   ├── contracts/
│   └── test-vectors/
├── tools/
│   └── manifests/
└── .github/
    └── workflows/                    # coordinated root CI config; not edited in this batch
~~~

### Ownership
- Google AI Studio: android/** only.
- ChatGPT: windows/** only.
- Shared protocol and root-level repository configuration: coordinated; do not edit without a documented proposal.
- All agents: read all docs; append only their own entry to docs/AI_CHANGELOG.md.
