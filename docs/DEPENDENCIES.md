# MARK 33 — Dependency and License Register

This file records selected and candidate components. A referenced dependency is not yet approved for redistribution until its exact resolved version/license and notices are recorded.

| Component | Purpose | License/source | Owner | Status |
|---|---|---|---|---|
| Android SDK / Kotlin / Jetpack Compose | Native Coconut app | Official Google/Android component licenses | Google AI Studio | In use; see root THIRD_PARTY_NOTICES.md |
| .NET 10 LTS / WPF | Windows UI, tray and Windows session integration | Microsoft .NET platform | ChatGPT | Selected; latest supported patch at build time |
| xunit.v3.extensibility.core 4.0.4 + xunit.v3.assert 4.0.4 | Compile-time attributes/assertions for the existing Windows executable test harness | NuGet xUnit v3 packages | ChatGPT | Test project only; not shipped in the Companion. Exact package/license audit is a release check |
| Rust stable 1.100.0 | Windows core sidecar | Official Rust toolchain (MIT OR Apache-2.0) | ChatGPT | Pinned for W0 |
| serde | Rust typed IPC serialization | MIT OR Apache-2.0 | ChatGPT | Referenced; exact Cargo resolution pending |
| serde_json | Rust JSON Lines IPC | MIT OR Apache-2.0 | ChatGPT | Referenced; exact Cargo resolution pending |
| Android Platform Tools (ADB) | ADB USB/Wireless transport | Official Android SDK Platform Tools; verify current terms | Windows installer | License/provenance review required |
| scrcpy | Screen mirror/control host | Official Genymobile project, Apache-2.0 | Windows installer | Bundle after release/license audit |
| TLS / crypto library | Secure transport | Prefer platform APIs and maintained permissive open source | Both by platform | Select during secure pairing phase |
| Firebase SDK (optional) | Only owner-approved cloud feature | Google Firebase SDK terms/pricing | Android only if approved | Not enabled |
| Shizuku (optional) | Advanced Android API access | Official project/API license; service app may be separately required | Android | Not core; may violate self-contained UX |

## Windows architecture selection
- C#/.NET is responsible for WPF, Windows tray, user-session APIs and UI.
- Rust core runs out-of-process to isolate protocol logic and future ADB/scrcpy orchestration from the WPF UI.
- Initial internal IPC uses bounded JSON Lines over child stdin/stdout; it does not expose a TCP listener.
- No Python runtime is required by the Windows companion. Python may be used for one-off development scripts only.

## Cargo lock policy
The current execution environment could not run Cargo, so Cargo.lock has not been generated yet. The first successful Cargo resolution/test run on Windows must generate and commit Cargo.lock. Release/packaging must use --locked.

## Dependency record requirements
Name, exact version, official source URL, platform/architecture, SPDX license, redistribution permission, required notices/source offers, hash/signature, package location, update policy and removal plan.

## Packaging rule
Bundle only verified official release assets. Do not check in binaries until provenance and license records exist. Include third-party notices in Android and Windows deliverables. "Free" does not automatically permit redistribution.

## WN-040 Windows display brightness

| Component | Purpose | Source and license | Platform | Status |
|---|---|---|---|---|
| System.Management 10.0.16 | Read and set supported Windows monitor brightness through WMI | [NuGet](https://www.nuget.org/packages/System.Management/10.0.16), [dotnet source](https://github.com/dotnet/runtime), MIT | Windows x64, .NET 10 | Direct app package, resolved by restore and included in publish output |

The package declares System.CodeDom 10.0.16 as a dependency for .NET 10. The current .NET 10 Windows Desktop restore prunes that package in favor of the framework-provided assembly, so it is not a separately resolved app package in this build. See the [System.CodeDom package](https://www.nuget.org/packages/System.CodeDom/10.0.16) for its MIT metadata. The package repository metadata identifies the .NET source at commit `70751fcf866e05a69b085a8d9e233b5da81aef80`.

The Windows WMI monitor interface depends on the display driver and can be unavailable. Review servicing updates within .NET 10 when updating the pin. Remove the package reference and display service if this feature is retired. Include the .NET MIT notice with redistributed components.

## WN-042 Windows installer build tool

| Component | Purpose | Source and license | Platform | Status |
|---|---|---|---|---|
| Inno Setup 6.7.1 | Compile the per-user Coconut installer | [Official project](https://jrsoftware.org/inno-setup/), [Inno Setup License](https://github.com/jrsoftware/issrc/blob/main/license.txt) | Windows build host | Build-time tool, not bundled with the application |

The project uses the version supplied by the Windows 2022 CI image and checks the compiler version before building. The license includes redistribution terms and requests commercial users purchase a license. This personal-use project does not redistribute the compiler. Review the upstream terms if the use or distribution model changes. The compiler pin and script must be updated together when upgrading the tool.
