# MARK 33 — Instructions for Every AI Agent

**Read this file before touching any repository file.** Also read the root PROJECT_SAFETY_RULES.md; it is mandatory for every MARK 33 work batch. Then read docs/AI_OWNERSHIP.md, docs/MASTER_BLUEPRINT.md, docs/ARCHITECTURE.md, docs/SHARED_PROTOCOL.md, and docs/QUALITY_GATES.md. Android agents must additionally read docs/GOOGLE_AI_STUDIO_MASTER_PROMPT.md and docs/FIREBASE_GUIDANCE.md.

## Project identity
- Project name: MARK 33.
- Android app/display name: Coconut.
- Repository: thevloger2024/mark33.
- Personal-use project for the owner's POCO M6 5G (Android 15) and ASUS ExpertBook P1 Windows laptop.
- Not a public production/SaaS project unless the owner later changes this decision.

## Non-negotiable rules
1. **No ownership overlap.** Google AI Studio owns the current Android workspace files: root app/**, settings.gradle.kts, build.gradle.kts, gradle.properties, gradle/**, gradlew, metadata.json and the root Android THIRD_PARTY_NOTICES.md. ChatGPT owns only windows/**. Google AI Studio must not edit windows/**; ChatGPT must not edit any Android-owned root file or Android source. A future move into android/** requires a separately documented, owner-approved migration.
2. shared/** is a versioned interface contract. Read it freely; change it only through an explicit coordinated proposal and record the reason in the AI change log.
3. docs/** is project governance. Do not rewrite or delete decisions. Only the designated documentation maintainer may change plans/rules; all agents may append a work entry to docs/AI_CHANGELOG.md after their own completed work batch. Never overwrite earlier entries.
4. Never perform broad formatting, package upgrades, folder moves, renames, or cleanup outside your ownership. In particular, ChatGPT must not move or reformat the existing root Android Gradle workspace; Google AI Studio must not touch windows/**.
5. Before editing, inspect the current branch, status, latest commits, target file and existing tests. Do not assume the repository still matches an earlier session.
6. Use a separate agent branch: agent/google-ai-studio/<short-task> for Android and agent/chatgpt/<short-task> for Windows. Never work concurrently on the same branch. Do not force-push or rewrite history.
7. Keep each change small and independently buildable. Do not implement every future feature in one unreviewed generation.
8. Do not add Firebase services, cloud resources, paid APIs, secrets, or credentials without the owner's explicit approval. Follow docs/FIREBASE_GUIDANCE.md.
9. Bundle redistributable tools in the correct MARK 33 installer/package where licensing permits. Do not silently download unverified binaries or require manual installation of ADB/scrcpy. Record license and provenance.
10. Never bypass Android/Windows security consent, protected screens, authentication, privacy indicators, or UAC. Use explicit owner-authorized capabilities.
11. No hidden camera/microphone capture, covert monitoring, or arbitrary remote shell. Windows app launch must be allowlisted and commands authenticated.
12. Never claim a feature works unless it has been tested on the relevant target or clearly label it unverified/unsupported.
13. Never claim "zero crashes" is guaranteed. Apply docs/QUALITY_GATES.md: isolate risky components, handle failures, test recovery, and block release on failing required checks.
14. Do not commit generated credentials, private keys, signing keys, keystores, Firebase admin keys, personal media, or machine-specific secrets.

## Required work cycle
A. Inspect docs, current files, branch, git status and existing tests.
B. State a short plan and list the exact files you will touch.
C. Implement only within your ownership.
D. Run all relevant formatting, static analysis, unit tests, build and packaging checks available.
E. Inspect the diff for ownership violations, unrelated changes, secrets and generated junk.
F. Append an entry to docs/AI_CHANGELOG.md with AI name, date/time (Asia/Kolkata), task, files changed, reason, commands/tests and honest PASS/FAIL/NOT RUN results, commit/branch if known, and remaining risks.
G. Commit only the files in your ownership plus the required changelog entry. Do not merge another agent's branch.

## Changelog rule
The single canonical AI activity history is docs/AI_CHANGELOG.md. Append new dated sections; never replace or summarize away history. A changelog-only maintenance commit is visible in GitHub history and need not recursively log itself.

## Crash and quality rule
A successful code-generation response is not proof of a working app. Do not mark the app stable until the mandatory checks and real-device tests in docs/QUALITY_GATES.md pass. If a test cannot be run, say NOT RUN and do not hide it.
