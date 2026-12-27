# ChatGPT Prompt — PAIR-004: Windows Challenge-Signing Guard

**Repository:** https://github.com/thevloger2024/mark33  
**Task:** PAIR-004  
**Owner authorization:** AI_TEAM_HUB.md — MSG-20261226-02 / AND-001 (ChatGPT is the single active source writer).  
**Base:** `14360eaeb0ab03946372f1c9d8683c4382e2a1e8` (SESSION-001 branch head)  
**Branch:** `agent/chatgpt/pair-004-windows-challenge-signing-guard-2026-12-27`

## Objective

Harden the existing Windows `SignChallengePayloadAsync` helper before reciprocal proof handoff is wired into the Android/Windows UI.

## Exact allowed paths

- `windows/src/Mark33.Windows.App/Services/Pairing/PairingPolicy.cs`
- `windows/src/Mark33.Windows.App/Services/Pairing/PairingService.cs`
- `windows/tests/Mark33.Windows.Tests/PairingTests.cs`
- `docs/WINDOWS_IMPLEMENTATION_PLAN.md`
- `AI_TEAM_HUB.md`
- `docs/AI_CHANGELOG.md`
- `docs/AI_PROMPTS/README.md`
- `docs/AI_PROMPTS/CHATGPT_PAIR-004_PROMPT.md` (this task record)

## Required implementation

1. Validate non-null challenge fields and canonical request ID / nonce.
2. Reject challenges more than five seconds in the future and older than the 30-second challenge TTL.
3. Require the challenge target `deviceId` to match the locally loaded Windows identity.
4. Permit only one signature per request ID for the current service lifetime; use a bounded in-memory replay ledger and expire old entries.
5. Preserve the existing canonical UTF-8 payload and protocol-v1 wire schema.
6. Respect cancellation and keep private-key material inside the existing Windows OS-protected key provider.
7. Add regression tests for expiry, wrong target, successful public-key signature verification and replay.

## Forbidden changes

No protocol field/schema change, LAN listener, mDNS, mTLS, remote command, Android source, trust import/forget, permissions, dependencies, Firebase/Auth, release signing certificate, deployment or release. Do not expose or export private key material. This task is a signing-helper hardening step only.

## Verification

- Run full Windows W0 CI on the PR head: Rust tests/Clippy, Windows-targeted .NET compile, Windows x64 W0/fake-core tests, portable candidate and installer lifecycle.
- Report local .NET execution as NOT RUN unless actually run.
- No physical device or authenticated peer connection is claimed.
- Use a dedicated branch and stacked PR targeting SESSION-001 branch; never run `git pull`, never force-push, never push to main.
- Owner review/merge remains required.
