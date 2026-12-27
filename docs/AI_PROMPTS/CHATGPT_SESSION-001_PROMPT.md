# ChatGPT Prompt — SESSION-001: Truthful Persistent-Session Probe State

**Repository:** https://github.com/thevloger2024/mark33  
**Task:** SESSION-001  
**Owner authorization:** AI_TEAM_HUB.md — MSG-20261226-02 / AND-001 (ChatGPT is the single active source writer).  
**Base main:** `6ac5efa86a831f9599e5e8d4d6c148c420bc7a42`  
**Branch:** `agent/chatgpt/session-001-honest-probe-state-2026-12-27`

## Objective

Correct Android persistent-session state/reporting so local retry/probe bookkeeping cannot be mistaken for a real network heartbeat or connected peer.

## Exact allowed paths

- `app/src/main/java/com/mark33/coconut/connection/PersistentSessionCoordinator.kt`
- `app/src/main/java/com/mark33/coconut/connection/PersistentSessionCard.kt`
- `app/src/main/java/com/mark33/coconut/diagnostics/DiagnosticsRecorder.kt`
- `app/src/main/java/com/mark33/coconut/core/CapabilityRegistry.kt`
- `app/src/test/java/com/mark33/coconut/CoconutPhase3PersistentSessionTest.kt`
- `app/src/test/java/com/mark33/coconut/CoconutPhase8ReleaseHardeningTest.kt`
- `docs/PROJECT_PLAN.md`
- `AI_TEAM_HUB.md`
- `docs/AI_CHANGELOG.md`
- `docs/AI_PROMPTS/README.md`
- `docs/AI_PROMPTS/UNIVERSAL_AGENT_PROMPT.md`
- `docs/AI_PROMPTS/PHASED_AGENT_WORKFLOW.md`
- `docs/AI_PROMPTS/CHATGPT_SESSION-001_PROMPT.md` (this task record)

## Required implementation

1. Replace `heartbeatCount` / `lastHeartbeatUtc` with accurate local-probe state names.
2. Remove the unused `heartbeatIntervalMs` / `heartbeatIntervalSeconds` state/configuration; do not invent a fixed cadence.
3. Change dashboard, readiness and capability summaries to state that local probes/retry backoff run only and that peer heartbeat/connection is not implemented.
4. Keep `isCompanionConnected` false until authenticated transport really exists.
5. Preserve bounded retry/backoff, offline pause, manual reconnect, identity-revocation and OS-timeout behavior.
6. Update affected tests and append exact plan/changelog/Hub records.
7. Correct stale Android-freeze wording in required AI prompts to reflect current AND-001 single-writer authorization.

## Forbidden changes

Do not implement LAN discovery, sockets, mTLS, shared protocol fields, trusted-peer import, remote commands, permissions, dependencies, signing, Firebase/Auth, workflows or deployment in this task. Do not edit Android APKs, secrets, key material or unrelated files. Do not claim a peer heartbeat, pairing completion or live session.

## Verification and delivery

- Android JVM unit tests.
- Debug and Release lint.
- Debug and Release assembly / unsigned-Release check.
- Inspect current PR-head Actions results; report each gate as PASS / FAIL / NOT RUN.
- No local Android toolchain is assumed. Do not claim local execution without evidence.
- Use dedicated branch and PR; never push to main, force-push or run routine `git pull`.
- Project owner approval is required before merge.
