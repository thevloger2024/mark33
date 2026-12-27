# WN-030 — Authenticated Android ↔ Windows session V2 proposal

**Status:** DRAFT FOR PROJECT-OWNER REVIEW — NOT APPROVED, NOT ACTIVE, NOT IMPLEMENTED.
**Branch:** `agent/chatgpt/wn-030-session-v2-proposal-2026-12-27`.
**Base:** current main `6ac5efa86a831f9599e5e8d4d6c148c420bc7a42`.
**Scope:** protocol and transport design only. This document does not activate a listener, change a wire schema, or claim a connected device.

## 1. Why a proposal is required

`docs/SHARED_PROTOCOL.md` explicitly labels V1 as a conceptual design contract with implementation not started. Its V2 multi-target section is explicitly NOT ACTIVE / NOT IMPLEMENTED. WN-030 is registered as the authenticated Android ↔ Windows connection milestone, but QR offer validation, signed identity proof and a Windows trust-store entry do not constitute a live authenticated session.

Before either endpoint opens a network listener or emits session messages, both endpoint owners need one approved, versioned contract and fixed compatibility vectors. Existing V1 names and fields must remain unchanged. This proposal recommends a V2 path for owner decision; it is not permission to implement V2 yet.

## 2. Recommended security architecture

### 2.1 Local-only discovery
- Start discovery only after the user explicitly opens device discovery or chooses Connect.
- Recommend DNS-SD/mDNS on the local LAN using `_mark33-session._tcp.local`. Advertisements contain only an ephemeral discovery nonce, protocol major version and candidate port. Do not expose stable device ID, public key, capabilities or personal device name.
- Discovery is an unauthenticated rendezvous hint only. It must never accept commands, pair a device, grant capabilities or change UI state to Connected.
- The user selects a candidate, then the client opens a bounded TCP connection to the advertised local address. No public WAN listener, port forwarding, cloud relay or automatic firewall rule.
- Wi-Fi Direct, Wi-Fi Aware, BLE bootstrap and USB/ADB are later optional transports with separate support, permission and threat reviews; they are not part of the first vertical slice.

### 2.2 Mutual transport authentication
- Recommend TLS 1.3 with mutual certificate authentication. Do not invent cryptography or build a custom TLS-like protocol.
- Each endpoint TLS leaf certificate must contain the same P-256 public key as its OS-protected MARK 33 identity. Android private keys remain in Android Keystore; Windows private keys remain in CNG/DPAPI-protected storage.
- A peer certificate is accepted only when its SPKI exactly matches the public key/fingerprint of a non-revoked peer in the local trust store and the certificate identity maps to the expected device ID. Unknown, mismatched or revoked peers fail closed.
- The target also validates the connecting controller client certificate. Both directions must authenticate; server-only TLS is insufficient.
- Disable protocol downgrade. Do not fall back to plaintext, TLS 1.2, V1 session messages or an unauthenticated socket when TLS 1.3 mutual authentication fails.
- Certificate creation, renewal/key rotation and trust-record persistence on both endpoints are explicit prerequisites. If a platform cannot use its existing OS-protected identity in the TLS certificate, stop and propose a reviewed identity binding rather than exporting private key bytes.
- Revoke/Forget terminates active sessions, invalidates cached endpoints and rejects later handshakes for that device.

### 2.3 Application handshake after TLS
Inside the mutually authenticated TLS channel, both sides exchange a short application handshake binding intended roles, device IDs and protocol version to this connection:
1. `SessionOpenV2`: controller ID, target ID, source/target platform, role, protocol version, random session ID, fresh 256-bit client nonce, requested capability IDs and issued-at/expiry timestamps.
2. `SessionChallengeV2`: target ID, echoed client nonce, fresh 256-bit target nonce, accepted protocol version and challenge expiry.
3. `SessionProofV2`: controller proof of the current challenge and intended target/role, signed with the existing reviewed identity signature primitive over a canonical, versioned transcript.
4. `SessionReadyV2`: target confirms identity, negotiated version, session ID, capability revision and zero-or-explicitly-approved initial capability scope.
5. Only after both sides validate the transcript and the target user approves the requested scope may the UI show Authenticated / Connected.

Discovery data is never the trust decision. The session binds to the stored key identity, not the discovered IP address, Wi-Fi SSID or display name.

## 3. Proposed V2 envelope and message family

Use UTF-8 JSON control envelopes inside TLS 1.3 with a length-prefixed frame, not unbounded JSONL reads. Proposed maximum control-frame size: 64 KiB. File/media payload chunks are out of the first WN-030 vertical slice and require a separate typed transfer contract.

Illustrative envelope only — not a production schema:

```json
{
  "protocolVersion": 2,
  "messageType": "SessionOpenV2",
  "requestId": "random-unique-id",
  "sessionId": "random-short-lived-id",
  "sourceDeviceId": "paired-source-id",
  "targetDeviceId": "paired-target-id",
  "sourcePlatform": "android",
  "targetPlatform": "windows",
  "capabilityId": "session.open",
  "issuedAtUtc": "ISO-8601",
  "expiresAtUtc": "ISO-8601",
  "sequence": 1,
  "nonce": "base64url-256-bit-random",
  "payload": {}
}
```

| Message | Purpose |
|---|---|
| `SessionOpenV2` | Open a session request with source/target binding. |
| `SessionChallengeV2` | Issue a fresh target nonce and challenge expiry. |
| `SessionProofV2` | Bind the identity proof to target, role, nonces and negotiated protocol. |
| `SessionReadyV2` | Return authenticated session result and initial capability scope. |
| `SessionHeartbeatV2` | Liveness only after authenticated Connected state. |
| `SessionCapabilitySnapshotV2` | Report target capability state/revision and timestamp. |
| `SessionDegradedV2` | Report timeout, transport loss or stale capability state. |
| `SessionCloseV2` | Graceful close or revoke-triggered termination. |
| `SessionErrorV2` | Bounded, redacted error with correlation ID and retryability. |

TLS provides transport confidentiality and integrity. Do not add an unreviewed custom per-frame MAC. Application signatures are limited to the handshake transcript where identity/role/target binding needs an additional proof.

## 4. Session lifecycle and liveness

`DISCOVERED_HINT` → `USER_SELECTED` → `TCP_CONNECTING` → `TLS_MUTUAL_AUTH` → `APPLICATION_PROOF` → `TARGET_CONSENT` → `CAPABILITY_NEGOTIATION` → `CONNECTED` → `DEGRADED` / `RECONNECTING` → `DISCONNECTED` or `REVOKED`.

- A discovery hint is never trusted and never connected.
- `CONNECTED` requires mutual TLS, pinned peer identities, valid application transcript, protocol match, target consent, a live channel and a fresh capability snapshot.
- Keep local device probes separate from peer liveness. SESSION-001 local probes must not display an authenticated peer heartbeat or Connected state.
- Proposed authenticated-session heartbeat: every 15 seconds; mark degraded after 30 seconds without a valid peer heartbeat; close after 45 seconds. These are session proposals for load/latency testing, not the existing local-probe interval.
- Reconnect uses bounded exponential backoff with jitter and creates a new TLS handshake, fresh nonces and a new session ID. Never replay an old command or capability grant into a new session.
- Every request has a unique request ID, monotonic per-direction sequence, short deadline and target/session binding. Reject replayed, expired, out-of-order, oversized or wrong-target frames.

## 5. Capability and consent

- Pairing and TLS authentication grant zero remote capabilities by default.
- The target reports its actual capability snapshot and revision. The controller must not infer support from app version or model.
- Each target stores/enforces its own capability scopes. Requests outside the allowlist are rejected by the target even if the controller UI exposes them.
- Camera, microphone, MediaProjection, Accessibility, clipboard and folder access require separate target-side permission and fresh consent under OS rules. Session authentication is not permission.
- Destructive file actions and power actions require separate typed confirmation. No arbitrary shell, path execution, lock-screen bypass, hidden capture or credential entry.
- Revocation immediately terminates active session, clears capability grants and rejects pending requests.

## 6. Versioning and compatibility

- V1 remains unchanged. V2 requires a new separately reviewed schema directory and fixed JSON test vectors for Kotlin and C#.
- Negotiation must be explicit. Unsupported peers fail with a clear compatibility error; do not silently downgrade to the conceptual V1 contract.
- Unknown protocol majors, message types, capability IDs and critical fields fail closed. Extension rules must be explicit in the approved schema.
- The current JSON envelope in `docs/SHARED_PROTOCOL.md` is illustrative only. Implementation must use the approved schema and compatibility tests, not ad hoc parsing.

## 7. First implementation slice after approval

Only after the owner approves this proposal and the V2 schema is separately coordinated:
1. **Contract slice:** V2 schema, Kotlin/C# serialization vectors, size/deadline validation and fail-closed negotiation. No listener yet.
2. **Windows endpoint slice:** TLS 1.3 local listener/client, mutual certificate pinning against Windows trust store, application handshake and session-close/revoke tests.
3. **Android endpoint slice:** local-only NSD discovery, TLS 1.3 host/client adapters using Android Keystore identity, mutual pin validation and same handshake vectors.
4. **Consent slice:** target-side capability grants and accurate Authenticated / Consent Required / Degraded states.
5. **Integration slice:** POCO M6 5G ↔ ASUS ExpertBook P1 physical handshake, replay rejection, key mismatch, revoke, network loss and reconnect acceptance.

Do not combine remote input, screen, file, camera or audio features into the first session PR. First prove a minimal authenticated session plus health/capability snapshot.

## 8. Required automated and physical tests

Automated tests on both platforms:
- valid mutual TLS with matching pinned device identity;
- wrong public key, changed fingerprint, wrong device ID, revoked peer and unknown certificate rejected;
- wrong target ID, wrong role, expired challenge, replayed nonce, duplicate/out-of-order sequence and protocol downgrade rejected;
- unsupported protocol version, unknown message/capability, malformed JSON, oversized frame, missing fields and invalid timestamp rejected;
- target consent denial/revocation, zero default capabilities, unknown command and arbitrary path rejected;
- disconnect, TLS failure, timeout, cancellation, backoff and cleanup do not leak sockets/services or show Connected incorrectly;
- identical fixed V2 serialization vectors pass in Kotlin and C#.

Physical acceptance (owner-operated): POCO M6 5G Android 15 ↔ ASUS ExpertBook P1 Windows 11. Record OS/builds and network type; verify discovery, both identity pins, target approval, reconnect, revoke, Wi-Fi loss, app background/foreground, battery saver and lock-screen boundaries. Emulator/CI-only passes do not replace this gate.

## 9. Owner decisions required before implementation

Approve or change each decision before any `shared/protocol/**`, Android connection or Windows connection source change:
1. Protocol strategy: new V2 schema with V1 unchanged and no silent downgrade.
2. Transport: LAN mDNS discovery hints plus TCP/TLS 1.3 only for first vertical slice; no internet relay or automatic firewall modification.
3. Authentication: mutual TLS 1.3 with certificates bound to existing OS-protected device identities and SPKI pinning to non-revoked trust records.
4. Application handshake: fresh nonces, source/target/role binding, expiry, request IDs and sequence checks.
5. Consent: zero capabilities by default; target-side approval per capability and fresh OS consent for sensitive tools.
6. Liveness: proposed 15-second authenticated peer heartbeat, 30-second degraded threshold and 45-second close threshold.

## 10. Current status

**Proposal only.** No V2 schema, listener, socket, mDNS advertisement, TLS endpoint, heartbeat, connection UI or remote capability code is implemented by this document. `docs/SHARED_PROTOCOL.md` remains untouched. Owner approval is a hard gate before implementation.