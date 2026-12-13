# MARK 33 — Planned File Tree

This is a **target layout**, not a claim that these source files already exist. Add implementation files only when their phase starts. Keep Android and Windows code strictly separated.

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
│   ├── AI_OWNERSHIP.md
│   ├── AI_CHANGELOG.md
│   ├── QUALITY_GATES.md
│   ├── FIREBASE_GUIDANCE.md
│   ├── SHARED_PROTOCOL.md
│   ├── DEPENDENCIES.md
│   ├── GOOGLE_AI_STUDIO_MASTER_PROMPT.md
│   └── adr/
├── android/                         # Google AI Studio only
│   ├── settings.gradle.kts
│   ├── build.gradle.kts
│   ├── gradle/
│   ├── app/
│   │   ├── build.gradle.kts
│   │   └── src/
│   │       ├── main/
│   │       │   ├── AndroidManifest.xml
│   │       │   ├── java/.../mark33/
│   │       │   │   ├── app/
│   │       │   │   ├── core/
│   │       │   │   ├── pairing/
│   │       │   │   ├── connection/
│   │       │   │   ├── dashboard/
│   │       │   │   ├── remotecontrol/
│   │       │   │   ├── media/
│   │       │   │   ├── permissions/
│   │       │   │   └── diagnostics/
│   │       │   └── res/
│   │       ├── test/
│   │       └── androidTest/
│   └── THIRD_PARTY_NOTICES.md
├── windows/                          # ChatGPT only
│   ├── Mark33.Windows.sln
│   ├── src/
│   │   ├── Mark33.Windows.App/       # WPF UI + tray
│   │   ├── Mark33.Windows.Core/      # use cases / domain
│   │   ├── Mark33.Windows.Infrastructure/ # ADB, scrcpy, network, storage
│   │   └── Mark33.Windows.Protocol/  # protocol adapters
│   ├── tests/
│   │   ├── Mark33.Windows.UnitTests/
│   │   └── Mark33.Windows.IntegrationTests/
│   ├── installer/
│   └── THIRD_PARTY_NOTICES.md
├── shared/                           # coordinated contracts only
│   ├── contracts/
│   │   ├── protocol-v1.schema.json
│   │   └── capabilities.md
│   └── test-vectors/
├── tools/                            # provenance / packaging manifests; no unverified binaries
│   └── manifests/
│       └── bundled-tools.json
└── .github/
    └── workflows/                    # CI added after skeleton builds exist
~~~

### Ownership
- Google AI Studio: android/** only.
- ChatGPT: windows/** only.
- Shared protocol and root-level repository configuration: coordinated; do not edit without recording a proposal.
- All agents: read all docs; append only their own entry to docs/AI_CHANGELOG.md.
