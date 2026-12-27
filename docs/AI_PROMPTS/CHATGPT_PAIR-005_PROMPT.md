# ChatGPT Prompt — PAIR-005: Reciprocal Windows Identity Proof and Android Local Trust

**Repository:** https://github.com/thevloger2024/mark33  
**Task:** PAIR-005  
**Owner authorization:** AI_TEAM_HUB.md — MSG-20261226-02 / AND-001 (ChatGPT is the single active source writer).  
**Base:** d7373a6ec69643c817b067b1c746d3e1c0f33435 (PAIR-004 branch head)  
**Branch:** agent/chatgpt/pair-005-reciprocal-windows-proof-2026-12-27

## Objective

Complete the reverse proof-of-key-possession direction after Windows has verified the Android Keystore proof. Android must verify Windows' signature against the SPKI in the same validated QR offer and allow a separate, explicit user approval before saving the Windows public identity locally.

## Exact allowed paths

- app/src/main/java/com/mark33/coconut/pairing/WindowsPeerIdentity.kt (new)
- app/src/main/java/com/mark33/coconut/pairing/WindowsPairingProofValidator.kt (new)
- app/src/main/java/com/mark33/coconut/pairing/PairingScreen.kt
- app/src/main/java/com/mark33/coconut/core/CoconutPreferencesRepository.kt
- app/src/main/java/com/mark33/coconut/app/CoconutViewModel.kt
- app/src/main/java/com/mark33/coconut/app/CoconutApp.kt
- app/src/test/java/com/mark33/coconut/WindowsPairingProofValidatorTest.kt (new)
- app/src/test/java/com/mark33/coconut/CoconutViewModelPairingTest.kt
- windows/src/Mark33.Windows.App/MainWindow.xaml
- windows/src/Mark33.Windows.App/MainWindow.xaml.cs
- docs/PROJECT_PLAN.md
- docs/WINDOWS_IMPLEMENTATION_PLAN.md
- AI_TEAM_HUB.md
- docs/AI_CHANGELOG.md
- docs/AI_PROMPTS/README.md
- docs/AI_PROMPTS/CHATGPT_PAIR-005_PROMPT.md (this task record)

## Required implementation

1. Android scans and validates a Windows pairing offer, displays the six-digit verification code, and creates a fresh 30-second PairingChallenge addressed to that offer's Windows device ID.
2. Windows Companion accepts the bounded challenge JSON only after it has verified the Android identity in the active pairing UI. It requires the challenge target to match the local Windows identity and signs with its existing Windows-protected ECDSA key via the PAIR-004 one-time signer.
3. Windows displays a signed response QR and copy action; the copy operation must refuse an expired challenge.
4. Android validates request ID, Windows device ID, nonce, issue/verify timestamps, challenge freshness, still-valid original offer, canonical bounded Base64 signature and SHA-256 ECDSA signature against the exact SPKI from that offer.
5. Bind local trust approval to the active challenge and the same offer; recheck challenge freshness at the approval tap; consume each proof request ID once.
6. Persist only public Windows SPKI/fingerprint/device ID/model/timestamps, with zero capabilities and a bounded store (maximum 32 peers). Do not write a trust record before explicit user approval.
7. Make the ViewModel trust-save method accept only the cryptographically verified `WindowsPairingProofValidationResult.Valid` object and independently revalidate the signed confirm against the active challenge and same offer immediately before persistence. Do not trust a free-standing peer-identity DTO passed by a UI caller.
7. Provide a local Forget action. Clearly state that it does not send a remote revoke.
8. Keep connected state false and do not grant remote permissions/capabilities.

## Protocol-v1 limitation

The existing PairingChallenge/PairingConfirm signed payload does not include an Android requester identity. The PAIR-005 QR/copy exchange is manually relayed and is not transcript-bound or relay-resistant. This batch verifies the Windows key against the validated offer and records public identity after local approval only. Do not use the record to authorize a network session or remote command. A versioned requester-bound handshake and authenticated TLS/mTLS plus target consent are required in a later task.

## Forbidden changes

- No shared/protocol-v1 wire schema changes.
- No private-key export or transfer.
- No LAN discovery, NSD/mDNS, socket listener, TLS/mTLS transport, heartbeat, remote commands or capability grants.
- No Firebase/Auth, cloud service, permission, dependency, production signing, release, deployment or unrelated platform work.
- Do not call this a live session or complete remote-control pairing.

## Verification

- Android CI: JVM tests, Debug/Release lint, Debug/Release assemble and unsigned-Release verification.
- Windows W0: Rust gates, Windows-targeted .NET compile, Windows x64 W0 tests, portable candidate and installer lifecycle.
- Report local Gradle/.NET as NOT RUN unless actually run.
- Physical camera/clipboard/two-device/ASUS/POCO tests remain NOT RUN until owner testing.
- Use this dedicated branch and a stacked PR targeting PAIR-004 branch; no git pull, no force push, no direct push to main. Owner approval is required before merge.


### Additional trust-boundary requirement
The public ViewModel trust-save method must accept only `WindowsPairingProofValidationResult.Valid`, never a free-standing peer DTO. It must independently revalidate the signed confirm against the active challenge and original validated offer immediately before persisting, and compare the peer, confirm and verified timestamp to the fresh validation result. The ViewModel test must use a real P-256 ECDSA signature, not a manually fabricated peer DTO.
