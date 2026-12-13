# MARK 33 — Firebase Guidance (Optional)

## What Firebase may do
Firebase is a Google backend platform. Depending on the exact service selected, it can provide authentication, cloud database/storage, notifications, analytics/crash reporting, app integrity checks and AI-related services. It is not required for direct USB or same-LAN phone ↔ laptop control.

## Current decision
- Firebase support may be designed as an optional adapter, but no Firebase service is active by default.
- Do not create a Firebase project, add an SDK, connect an app, turn on billing, or add authentication/database rules unless the owner explicitly approves the exact purpose and service.
- Do not interpret the owner's statement "I will add Firebase" as approval to create cloud resources or upload phone data.
- Local pairing, screen sharing, files, camera/audio and hardware telemetry must work without Firebase.
- Do not use Firestore/Realtime Database as a high-frequency telemetry bus or screen/audio/video/media relay.
- Never store device private keys, ADB private keys, raw pairing secrets, remote shell commands, camera/audio content or personal files in Firebase.

## Possible future uses (owner decision required)
- Firestore: low-volume preferences or non-sensitive configuration backup.
- Firebase Cloud Messaging: optional wake/notification signalling where the device and platform can receive it; it does not replace Wake-on-LAN hardware/network requirements.
- Firebase Authentication: only if multiple identities or cloud sync is genuinely required; a personal one-phone/one-PC pairing may not need sign-in.
- App Check / security rules: only alongside an explicitly approved Firebase feature and a tested threat model.
- Cloud Storage: not for private media by default; local direct transfer is preferred.

## Cost and billing
Firebase offers no-cost quotas on some services, but quotas and pricing vary by service and can change. Usage over no-cost limits may require a paid plan/billing. "Firebase added" does not mean every feature is unlimited and permanently free. Check the official pricing page before enabling a service: https://firebase.google.com/pricing/

## Configuration safety
- Never invent google-services.json, project IDs, app IDs, API keys or service-account files.
- Do not commit service account JSON, private keys, access tokens or signing materials.
- Treat Firebase client configuration as public project metadata, not as authorization: security must be enforced by Security Rules, App Check where applicable, and server-side checks.
- Default Firestore/Storage rules to deny access until the precise use-case rules are reviewed and tested. Never deploy open test rules.
- Use local development config placeholders only when they are clearly non-secret and non-functional.
- Document every Firebase SDK, enabled service, rule change, data field, retention policy, billing plan and test in docs/AI_CHANGELOG.md.
