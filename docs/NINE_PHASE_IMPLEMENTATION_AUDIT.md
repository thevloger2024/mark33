# MARK 33 — Nine-Phase Implementation Audit

**Audit date:** 2026-12-26
**Scope:** Latest audited GitHub main branch, not unpushed external AI Studio workspace history.
**Purpose:** Distinguish completed source work from UI/contracts, local-only adapters, unverified builds and end-to-end functionality.

## Audit conclusion

The repository has nine numbered product phases (P1–P9), but the available repository evidence does **not** establish that all nine phases are complete. The Google AI Studio change log contains one substantive Android foundation batch describing a debug build and 12 JVM tests at that time. Later owner-supplied build evidence reports 46/46 JVM tests, lint 0 errors and a verified experimental debug APK, but this does not by itself establish real two-device connectivity, complete feature parity or release readiness.

This is a source/document audit. It cannot rule out work done in an external AI Studio workspace that was never pushed or logged. Any such work should be exported/pushed and recorded before it is treated as the repository baseline.

## Phase-by-phase status

| Existing phase | What the repository shows | Audit status | What is still needed |
|---|---|---|---|
| P1 — Secure identity and setup | Android Keystore EC identity, CameraX/ZXing inbound QR scanner, strict peer SPKI/P-256/fingerprint/expiry validation for Android and Windows IDs; Windows CNG identity and in-memory challenge/signature/trust-store service already exist; UI now exposes scan and keeps result untrusted | **Partial — QR scan foundation added 2026-12-26** | Wire a real cross-platform challenge/response, target consent, authenticated encrypted transport, verified trust import/revoke/forget UI and two-device tests |
| P2 — Screen access | Android MediaProjection local view-only thumbnail/fallback path and ADB recovery guidance; capability says primary Windows scrcpy offline | Partial | Windows ADB/scrcpy host implementation, real stream/input validation and fresh consent/session lifecycle tests |
| P3 — Persistent session/reconnect | Android foreground session service, Wi-Fi observer, heartbeat/backoff state and visible service controls | Local foundation only | Authenticated peer session, target host service, cross-device heartbeat/reconnect and force-stop/reboot tests |
| P4 — Phone-to-PC control | Remote-control and app-launcher contracts/capabilities exist; Windows core is still local diagnostics/disconnected and has no device listener | Contract/scaffold only | Secure Windows transport, allowlisted actions and real pointer/keyboard/clipboard/wake tests |
| P5 — Files and telemetry | Local Android hardware telemetry and SAF folder grants/checksum helpers exist; file-transfer contract says it awaits Windows companion | Local foundation/contract only | Authenticated chunk transfer, resume/hash verification, folder browse, destructive confirmation and remote metrics |
| P6 — Camera/audio/media | Android local CameraX/Camera2/MediaRecorder components and contracts exist | Local adapter/contract only | Remote session requests, target consent, authenticated media handoff, stop/revoke/lifecycle and device tests |
| P7 — Fallback engines | MediaProjection in-memory local thumbnail/FPS fallback and degraded ADB diagnostics; capability explicitly says view-only/no remote input | Partial local fallback | Real Windows screen engine integration, failure state machine and measured failover/device tests |
| P8 — Release hardening | Owner-reported debug build, lint 0 errors, 46/46 JVM tests and apksigner pass; APK is experimental and debug-signed | Partial; release blocked | Owner-controlled production signing, complete certificate fingerprint, clean Android CI, instrumentation/UI tests, POCO QA, security/license review and soak tests |
| P9 — Class Hub distribution | Dedicated Firebase Hosting-only plan exists; no Coconut APK copied/deployed and no public download URL verified | Plan only | P8 accepted, explicit publish review, existing Class Hub APK route preserved, Firebase deploy and URL/header/install verification |

## Evidence gaps

- The existing Google AI Studio changelog documents one major Android foundation batch; it does not provide independent completion evidence for nine distinct phases.
- PAIR-001 adds an Android QR scanner and strict validation, plus a shared 120-second offer lifetime across Windows and Android. It validates a decoded peer identity locally only. It does not send/receive challenges, persist trust, or connect devices.
- Many visible tool rows are capability contracts or UI readiness labels. They must not be counted as operational until the target adapter, authenticated transport and physical end-to-end test exist.
- The Android screen fallback is explicitly view-only and local; it is not Android-to-Android remote input.
- The Windows W0 dashboard still does not discover or contact a phone through Coconut LAN pairing. USB ADB and scrcpy orchestration is a separate existing local workflow. The Windows pairing service's QR and cryptographic challenge primitives are not wired to a network peer listener or Android scanner response.
- Windows W0 has a much larger local fake-core regression suite than the 23 scenarios recorded in this older audit; actual current CI is tracked on PR #117 and must be checked against its latest head. Do not infer all scenarios or release signing are complete from source presence.

## New requirement: two controller/target workflows

Add Android-to-Android as a first-class connection flow beside Android-to-Windows. Keep one shared tool catalogue but use separate target adapters and capability negotiation. The implementation plan is in docs/MULTI_DEVICE_ARCHITECTURE_PLAN.md. The Google AI Studio task prompt is in docs/GOOGLE_AI_STUDIO_MULTI_DEVICE_UPGRADE_PROMPT.md.



## 2026-12-26 follow-up audit — PAIR-001

- Android inbound QR scanning source now exists and is connected to the Pairing screen through an explicit user action and runtime CAMERA permission request.
- Strict validation checks both Android and Windows identity IDs against the public-key fingerprint and exact P-256 domain parameters.
- Windows offer creation, Windows policy and Android validator have a common maximum lifetime of 120 seconds.
- The UI deliberately distinguishes **QR identity validated** from **paired / trusted / connected**.
- Current latest PR CI runs are pending or rerunning while commits are being added. Android camera lifecycle, device decoding and physical peer acceptance are NOT RUN.
- P1 remains partial. P2–P9 remain partial/local-only/plan-only as marked in the table; no end-to-end network transport or product-wide operational completeness is claimed.


### PAIR-002 — Cross-platform identity/nonce parity — 2026-12-26

The follow-up hardens QR offer handling on both sides: 120-second maximum lifetime, 16-byte canonical unpadded Base64URL nonce, <=128-character model, <=16KiB UTF-8 QR payload, exact P-256 parameters, SPKI fingerprint and device-ID hash-prefix binding. The Windows trust-store validator also rechecks embedded public-key records. This reduces identity/format ambiguity but does not create a connected peer session or authenticated transport. CI and device verification remain pending/not run, respectively.


### PAIR-003 — Windows pairing service and policy cleanup — 2026-12-26

The final stale 5-minute pairing lifetime reference was removed from service validation and WPF QR/countdown copy was corrected to two minutes. Windows policy now parses offer/challenge timestamps invariantly as UTC, bounds challenge request IDs and trusted-device model strings, and reports the exact nonce encoding rule. Regression tests added; latest-head CI pending.
