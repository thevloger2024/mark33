# MARK 33 — Project Safety Rules

**Applies to:** Coconut Android, MARK 33 Windows Companion, shared contracts, CI, packaging and release work.
**Effective:** 2026-12-13; owner unfreeze override added 2026-12-26

## 0. Mandatory AI coordination and Android owner override — 2026-12-26

- Every AI agent must read the root `AI_TEAM_HUB.md` before any repository inspection, edit, build, review or generated change. If unavailable, stop.
- **The 2026-12-14 Android freeze is superseded.** The owner explicitly authorized ChatGPT to resume and complete Android/Coconut development on 2026-12-26. Changes are limited to the active ChatGPT branch/task registered in `AI_TEAM_HUB.md`; ChatGPT is the single active writer. Other agents remain read-only unless separately assigned. The old freeze remains historical context.
- ChatGPT is Windows integration lead. Other AI agents may assist Windows only after an explicit task assignment in `AI_TEAM_HUB.md`, on a separate branch, with exact allowed paths, a single active writer per file, and PR-based review. No unassigned or overlapping writes.
- Preserve the existing Windows Rust 1.100.0 core + C#/.NET 10 WPF host. Do not replace the project, change toolchain/dependencies, loosen protocol/security checks, or disturb Windows user data/settings/workflows without a separately recorded plan and owner approval.
- Every handoff/message must be appended to the hub with a message ID. Every completed agent batch must append exact file paths and honest verification evidence to `docs/AI_CHANGELOG.md`. Never claim another AI read, accepted or completed work until it has confirmed this itself.

## 1. Absolute no-regression rule

No planned change may knowingly break or weaken an existing feature, security boundary, user journey, build, CI job, deployment, package identity, user data or rollback path. A feature is not successful if an existing workflow regresses. Zero defects cannot be guaranteed; regression prevention, evidence and rollback are mandatory.

Before every work batch:
1. Read this file, AGENTS.md, the platform ownership rules, relevant plans, architecture, protocol and quality gates.
2. Inspect latest main, current branch/status, target files, tests, workflow YAML, package/build/signing settings and latest CI evidence.
3. Write the requirement/decision into the existing plan before source changes. List exact files, tests and rollback path.
4. Make one small, additive, independently reviewable change on a dedicated branch.

## 2. Protected ownership boundaries

- Google AI Studio is the historical Android workspace owner. The owner directly reassigned the current Android completion effort to ChatGPT on 2026-12-26; ChatGPT is the single active writer on the registered branch/task. Do not create parallel Android edits.
- ChatGPT is the default Windows implementation/integration lead under `windows/**` and the current cross-platform completion coordinator under the owner-authorized task. Other AIs may contribute only to exact files explicitly assigned in `AI_TEAM_HUB.md`, using separate branches and PR review.
- shared/** is a coordinated, versioned interface. No unilateral schema or message changes; write a compatibility proposal and tests first.
- docs/** is project governance. The designated documentation maintainer owns plans/rules; every agent appends its own factual work entry to docs/AI_CHANGELOG.md.
- Do not move, rename, format or broadly refactor another agent workspace. Never mix MARK 32/Class Hub source into MARK 33.

## 3. Production, login, data and deployment locks

- Preserve the last known-good Android debug upgrade identity, Windows app state, package IDs, database contents, user settings and trust records.
- Never change authentication, Firebase/OAuth, cloud services, permissions, firewall/network exposure, download URLs, signing configuration, CI settings, deployment provider or production workflow unless the owner explicitly approves that exact change.
- No automatic production deployment, release publication, resource deletion, branch-protection change, GitHub Actions setting change or self-hosted runner addition without explicit approval.
- Keep production and experimental/debug artifacts separate. Never publish a debug-signed APK or unverified Windows installer as production.
- Destructive data/schema migration requires verified backup, migration test, validation, rollback and explicit owner approval. Prefer additive/backward-compatible changes.

## 4. Multi-device privacy and security

- Pair each endpoint using a unique identity, explicit human verification, encrypted/authenticated sessions, expiry, replay protection, capability scopes and Revoke/Forget controls.
- Reject unknown commands. Never expose arbitrary shell, hidden camera/microphone capture, covert monitoring, credential collection or permission bypass.
- A target device must locally enable sensitive capabilities such as Accessibility, screen capture, camera, microphone and folder access with clear disclosure. Pairing does not grant every permission.
- Do not bypass Android Keyguard/PIN/pattern/biometric or Windows lock screen/UAC/secure desktop. The user must authenticate on the target through its supported OS flow.
- Local USB/LAN/Wi-Fi Direct is the default. No Firebase/cloud relay, telemetry upload or media upload without a separate explicit owner-approved design.

## 5. Quality gates before merge

Android gates: clean Gradle build, all JVM tests, lint/static checks, dependency/license audit, instrumentation/UI tests and POCO target-device smoke tests.

Windows gates: Rust format/tests/Clippy/Release, .NET Release build, all fake-core/WPF scenarios and ASUS laptop smoke tests.

Cross-device gates: protocol compatibility, pairing/revoke, permissions, screen consent, lock-screen boundary, network loss, replay/unknown-command rejection, and real Android-to-Windows plus Android-to-Android tests.

- Run affected regression tests and protected end-to-end journeys, not only new-feature tests.
- On any failure, stop rollout, fix or revert. An unallocated runner is NOT RUN, not a code pass or a code failure.
- Record PASS / FAIL / NOT RUN with exact environment and evidence. No claim of zero crashes, error-free or complete without evidence.

## 6. Deployment and rollback

- Do not publish Coconut to Class Hub until stable owner-controlled signing, clean CI, POCO device QA and release acceptance pass. Class Hub production remains Firebase Hosting only; its own auth/data/APK route must remain untouched.
- Do not publish a Windows installer until all Windows gates pass and bundled tool licenses/provenance are verified.
- Maintain previous known-good APK/installer and app data. Document rollback and debug-to-production signing migration before first production install.

## 7. Mandatory documentation — every change, including tiny changes

1. Update the correct existing plan/rules file for every new idea, requirement, decision, feature or workflow change before implementation.
2. Append every completed work batch to docs/AI_CHANGELOG.md with date/time (Asia/Kolkata), AI/person, request, exact files, reason, branch/commit, commands, honest PASS/FAIL/NOT RUN results, deployment status and risks.
3. Never erase, rewrite away or replace earlier changelog entries. A chat message alone is not project documentation.
4. If a future contribution finds that no canonical change log exists, stop to create one in this repository before continuing implementation.


## 8. Universal change-control and consolidated PR batching

Follow `MARK-UNIVERSAL-CHANGE-CONTROL.md` while preserving the mandatory first-read of `AI_TEAM_HUB.md`. `docs/AI_CHANGELOG.md` remains the sole active append-only audit history for all MARK 33 planning, ownership handoffs, Windows/Android/shared-contract work, tests, CI, build, configuration, releases and deployment. Every batch records the requester/owner approval, actor, IST time, task/message ID, exact paths, reason, before/after behavior, ownership/security impacts, PASS/FAIL/NOT RUN evidence, branch/commit/PR, release/deploy state, rollback and remaining risk. Related files, plan, tests and log belong in one coherent PR; reuse a matching open PR and never open one per file or tiny change. A GitHub PR cannot span independent repositories. These rules do not override the absolute Android freeze, Windows task ownership, single-writer restrictions or release gates.

## 0A. Current owner-authorized completion sequence — 2026-12-26

- ChatGPT is authorized to edit the existing Android root workspace, Windows Companion and build/CI workflows on dedicated branches/PRs to complete the app.
- Owner-operated phone/laptop testing is deferred until implementation is substantially complete, but automated CI, unit tests, static analysis, clean builds and packaging checks are required throughout development.
- Do not change shared protocol v1 message names/fields unilaterally. A versioned multi-target contract must be proposed and coordinated before both endpoints adopt it.
- Release remains blocked until owner-controlled signing, clean automated gates, dependency/license/provenance review and later physical-device acceptance are satisfied.
- No private keys, keystores, passwords, tokens or cloud credentials may be committed.
