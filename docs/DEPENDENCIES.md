# MARK 33 — Dependency and License Register

This file records candidate tools. Nothing here means a binary has been downloaded or bundled yet.

| Component | Purpose | Candidate license/source | Package owner | Status |
|---|---|---|---|---|
| Android SDK / Kotlin / Jetpack Compose | Native Android application | Official Google/Android tooling and component licenses | Google AI Studio | Candidate |
| .NET 10 LTS / WPF | Windows companion | Microsoft .NET platform | ChatGPT | Candidate |
| Android Platform Tools (ADB) | ADB USB/Wireless transport | Official Android SDK Platform Tools; verify current terms | Windows installer | License/provenance review required |
| scrcpy | Screen mirror/control host | Official Genymobile project, Apache-2.0 | Windows installer | Bundle after release/license audit |
| TLS / crypto library | Secure transport | Prefer platform APIs and maintained permissive open source | Both by platform | Select at implementation |
| Firebase SDK (optional) | Only owner-approved cloud feature | Google Firebase SDK terms/pricing | Android only if approved | Not enabled |
| Shizuku (optional) | Advanced Android API access | Official project/API license; service app may be separately required | Android | Not core; may violate self-contained UX |

## Required record for every dependency
Name, exact version, official source URL, platform/architecture, license SPDX identifier, redistribution permission, required notices/source offers, hash/signature, package location, update policy and removal plan.

## Packaging rule
Bundle only verified official release assets. Do not check in binaries until a provenance + license record exists. Include third-party notices in Android and Windows deliverables. If a dependency cannot legally be bundled, explain it and choose a compliant alternative before asking the owner to install anything manually.
