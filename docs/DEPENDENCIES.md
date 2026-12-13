# MARK 33 — Dependency and License Register

This file records candidate tools. Nothing here means a binary has been downloaded or bundled yet.

| Component | Purpose | Candidate license/source | Package owner | Status |
|---|---|---|---|---|
| Android SDK / Kotlin / Jetpack Compose | Native Android application | Official Google/Android tooling and component licenses | Google AI Studio | Candidate |
| .NET 10 LTS / WPF | Windows UI, tray and Windows session integration | Microsoft .NET platform | ChatGPT | Candidate; use latest supported patch |
| Rust stable toolchain | Windows core sidecar | Official Rust toolchain (MIT/Apache-2.0) | ChatGPT | Selected; pin stable at first code commit |
| serde + serde_json | Typed JSON Lines IPC for Rust core | crates.io, MIT OR Apache-2.0; pin exact versions in Cargo.lock | ChatGPT | Candidate; validate license before shipping |
| Android Platform Tools (ADB) | ADB USB/Wireless transport | Official Android SDK Platform Tools; verify current terms | Windows installer | License/provenance review required |
| scrcpy | Screen mirror/control host | Official Genymobile project, Apache-2.0 | Windows installer | Bundle after release/license audit |
| TLS / crypto library | Secure transport | Prefer platform APIs and maintained permissive open source | Both by platform | Select at implementation |
| Firebase SDK (optional) | Only owner-approved cloud feature | Google Firebase SDK terms/pricing | Android only if approved | Not enabled |
| Shizuku (optional) | Advanced Android API access | Official project/API license; service app may be separately required | Android | Not core; may violate self-contained UX |

## Architecture selection
- C#/.NET remains responsible for WPF, Windows tray, user-session APIs and UI.
- Rust is selected for core orchestration/state machines and runs out-of-process as a sidecar to isolate faults from the UI.
- Initial IPC uses bounded JSON Lines over child stdin/stdout; serde and serde_json provide typed parsing. Do not expose an unauthenticated local TCP port for this IPC.
- Do not add Python runtime to the Windows app. Python may be used only for one-off development scripts if needed, never as a mandatory runtime dependency.

## Required record for every dependency
Name, exact version, official source URL, platform/architecture, license SPDX identifier, redistribution permission, required notices/source offers, hash/signature, package location, update policy and removal plan.

## Packaging rule
Bundle only verified official release assets. Do not check in binaries until a provenance + license record exists. Include third-party notices in Android and Windows deliverables. If a dependency cannot legally be bundled, explain it and choose a compliant alternative before asking the owner to install anything manually.
