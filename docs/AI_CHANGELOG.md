# MARK 33 — AI Change Log

**Canonical single history for all AI-assisted repository changes.** Append only. Never delete, rewrite, reorder or summarize away earlier entries. Record every code, configuration, dependency, build, test, documentation or Firebase change.

## Required entry format
Each completed work batch must append:
- Date/time (Asia/Kolkata):
- AI / agent:
- Human requester / approval:
- Task and reason:
- Branch and commit / PR:
- Files created/modified/deleted:
- Dependencies / Firebase / permissions changed:
- Commands and tests run:
- Results: PASS / FAIL / NOT RUN:
- Risks, limitations and follow-up:
- Ownership check: PASS / FAIL:

Never claim tests passed unless they were executed. Add a correction entry rather than editing earlier history. Never include passwords, private keys, tokens, signing keys or personal media.

---

## 2026-12-13 — ChatGPT — Repository governance bootstrap
- Task: initialize the empty private MARK 33 repository with project identity, blueprint, roadmap, file/plan trees, architecture, agent boundaries, Firebase guidance, shared protocol, quality gates, dependency register and Google AI Studio Android handoff prompt.
- Branch: main.
- Files created: README.md; AGENTS.md; docs/MASTER_BLUEPRINT.md; docs/PROJECT_PLAN.md; docs/PLAN_TREE.md; docs/FILE_TREE.md; docs/ARCHITECTURE.md; docs/AI_OWNERSHIP.md; docs/AI_CHANGELOG.md; docs/QUALITY_GATES.md; docs/FIREBASE_GUIDANCE.md; docs/SHARED_PROTOCOL.md; docs/DEPENDENCIES.md; docs/GOOGLE_AI_STUDIO_MASTER_PROMPT.md.
- Code changes: none. Android source: none. Windows source: none. Firebase resources/configuration: none.
- Tests/checks: repository metadata and initial empty state inspected; root and docs listings re-read; governance and prompt documents fetched back from GitHub. Application build/tests: NOT RUN (no application source then).
- Results: documentation bootstrap committed and verified; no application build claimed.
- Commit references: README initialization 3c5d1374c142c3085fd3497b86f7ebde02927b78; documentation batch 2a73b90d3410a0b8b7d69f2857542f17aad9d5df.
- Ownership: ChatGPT authored governance and Android handoff instructions. Android implementation remains Google AI Studio; Windows implementation remains ChatGPT.
- Changelog maintenance commits are auditable in Git history and are not recursively logged.

## 2026-12-13 — ChatGPT — Android app renamed to Coconut
- Human request: owner selected Coconut as the Android app name.
- Decision: project identity remains MARK 33; Android app/display name is Coconut; repository remains thevloger2024/mark33 (mark33). Windows companion branding remains MARK 33.
- Files changed: README.md; AGENTS.md; docs/MASTER_BLUEPRINT.md; docs/GOOGLE_AI_STUDIO_MASTER_PROMPT.md; docs/AI_CHANGELOG.md.
- Reason: keep project, Android app and repository identities distinct.
- Dependencies / Firebase / permissions: none changed.
- Tests/checks: naming documents verified; application build/tests NOT RUN (documentation-only; Android source did not exist).
- Ownership: PASS — Android source not edited; Google AI Studio remains Android owner; ChatGPT remains Windows owner.
- Commit: 84a965ccd2c9b45f87aaf16340fbfec1bbad8a99.

## 2026-12-13 — ChatGPT — Windows stack and W0 implementation plan
- Date/time (Asia/Kolkata): 2026-12-13; 18:22 IST.
- Human request: start the Windows companion; use Python or Rust for logic; plan first; prioritize quality and crash resistance.
- Decision: C#/.NET 10 LTS + WPF for native Windows UI/tray; Rust stable sidecar for core logic, state machines and process supervision. Python is not a shipped runtime. Internal IPC uses bounded JSON Lines over child stdin/stdout; no local TCP listener for WPF-to-core communication.
- Files changed: docs/ARCHITECTURE.md; docs/PROJECT_PLAN.md; docs/PLAN_TREE.md; docs/FILE_TREE.md; docs/DEPENDENCIES.md; docs/QUALITY_GATES.md; docs/WINDOWS_IMPLEMENTATION_PLAN.md.
- Code changes: none in this planning commit. Android files untouched. Shared protocol unchanged. Firebase unchanged.
- Tests: repo docs and branch inspected. Current execution container is Linux and has no rustc, cargo, dotnet or PowerShell installed. Windows build cannot run in this environment until Windows/.NET tooling is available.
- Results: plan and architecture recorded before implementation; implementation tests NOT RUN at this stage.
- Branch: agent/chatgpt/windows-foundation.
- Ownership: PASS — docs planning only; Google AI Studio keeps Android ownership; ChatGPT keeps Windows ownership.
- Follow-up: implement W0 under windows/** only, then run every available check and record exact NOT RUN results where toolchain is absent.


## 2026-12-13 — ChatGPT — Windows W0 foundation source
- Date/time (Asia/Kolkata): 2026-12-13; approximately 18:30 IST.
- Human request: begin implementing the Windows companion at a high quality level; use Python or Rust for logic; keep app crash prevention as the highest priority.
- Stack implemented: WPF/.NET 10 Windows desktop shell + Rust 1.100 sidecar; bounded JSON Lines over redirected child-process stdin/stdout; no internal local TCP listener.
- Windows files created: windows/Mark33.Windows.sln; windows/core/Cargo.toml; windows/core/rust-toolchain.toml; windows/core/src/main.rs; windows/core/src/protocol.rs; windows/core/src/service.rs; windows/src/Mark33.Windows.App/Mark33.Windows.App.csproj; App.xaml; App.xaml.cs; app.manifest; MainWindow.xaml; MainWindow.xaml.cs; Services/CoreProtocolModels.cs; Services/CoreEngineClient.cs; windows/scripts/verify.ps1; windows/.gitignore; windows/THIRD_PARTY_NOTICES.md; windows/README.md.
- Code delivered: native dashboard with truthful Disconnected state; minimize-to-tray/Open/Exit behavior; Rust sidecar health/capabilities/diagnostics/shutdown commands; typed command allowlist; bounded IPC line parsing and request IDs; C# child-process supervisor with request correlation, timeouts and bounded shutdown; 11 Rust unit tests.
- Tests and checks: Windows toolchain availability check — rustc NOT FOUND, cargo NOT FOUND, dotnet NOT FOUND, pwsh NOT FOUND in the current Linux execution container. cargo fmt/test/clippy and dotnet restore/build therefore NOT RUN. GitHub source/tree validation PASSED for the expected Windows files, docs preservation, Rust command allowlist, bounded input checks, tray behavior and no Android source modifications. Manual real-Windows runtime/device tests NOT RUN.
- Cargo.lock: NOT GENERATED because Cargo is unavailable; first successful Cargo run must generate and commit it before a reproducible release.
- Firebase: no Firebase SDK, resource, config or secret added.
- Feature scope: ADB, scrcpy execution, device pairing, networking, remote commands and phone control are NOT implemented in W0; all related dashboard actions remain disabled.
- Branch: agent/chatgpt/windows-foundation.
- Commits: 192ee2ec5d8f1f560a8a71009889f71691e14172 (W0 source); 43b27673e2d0f4fa2f20abdc4b251d0818ca1dea (IPC validation/shutdown hardening); 2f86381e6fd6c3dd59811829bfdd66d501ab153c (restore complete project tree after tree composition correction).
- Risks / follow-up: compile on Windows using windows/scripts/verify.ps1, fix every build/test issue, generate Cargo.lock, and only then proceed to ADB discovery. The Rust core and WPF app are a source foundation, not yet a verified runnable installer.
- Ownership: PASS — only windows/** and planning/changelog documents were modified; android/** and shared/** were not changed. Google AI Studio retains exclusive Android ownership.


## 2026-12-13 — ChatGPT — W0 build-script and Rust safety hardening
- Date/time (Asia/Kolkata): 2026-12-13; 18:35 IST.
- Reason: ensure the pinned Rust toolchain is selected when the verification script runs from the repository root, require Cargo.lock before continuing, and forbid unsafe Rust in the core crate.
- Files changed: windows/scripts/verify.ps1; windows/core/src/main.rs; README.md; docs/AI_CHANGELOG.md.
- Changes: verify.ps1 now runs Cargo from windows/core so rustup reads rust-toolchain.toml, generates Cargo.lock on the initial test run, checks that the lock exists, and uses --locked for Clippy and Release build. Rust crate root now has forbid(unsafe_code). README accurately reports W0 as a draft/unverified foundation.
- Tests: file-level static checks PASS; PowerShell execution NOT RUN (pwsh unavailable); Rust compile/tests NOT RUN (rustc/cargo unavailable); .NET build NOT RUN (dotnet unavailable).
- Branch: agent/chatgpt/windows-foundation.
- Ownership: PASS — Windows files plus root README and changelog only; android/** and shared/** untouched.
