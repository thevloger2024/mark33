# MARK 33 Windows Companion — Third-Party Notices

This file must be kept current before distributing a build.

## Current code batch
- WN-012 adds a pinned official Genymobile scrcpy v5.1 Windows x64 release bundle, including its accompanying ADB executable, to the portable candidate package. The archive SHA-256 is checked before extraction and the original upstream files are preserved.
- Rust core depends on serde and serde_json. Their exact resolved versions and license metadata must be recorded in Cargo.lock and the license audit before private packaging.
- WPF and Windows Forms types are provided by the .NET Windows Desktop framework.
- No Firebase SDK, cloud client, paid API or telemetry SDK is included.

## Packaging gate
Do not distribute or claim a self-contained final installer until:
1. Every dependency is listed with exact version and SPDX license.
2. Official source and artifact hash/signature are recorded.
3. Redistribution permissions and notices/source obligations are checked.
4. All required notices are included in the installer.


## WN-012 — bundled Android screen tools

- **scrcpy:** Genymobile scrcpy v5.1 Windows x64 official release archive; Apache-2.0. Official archive URL: https://github.com/Genymobile/scrcpy/releases/download/v5.1/scrcpy-win64-v5.1.zip. Published SHA-256: `c605b06a5875f54dcceecc499dcee0eca0e3102ecfacf738660c12dbcbdc78d4`. The workflow rejects a different archive digest.
- **ADB:** `adb.exe` supplied in the same official scrcpy Windows release bundle (Android SDK Platform-Tools). The bundled binary hash is recorded in `tools/scrcpy/tool-manifest.json` for each candidate and checked at runtime.
- **Other files:** retain all unmodified files from the official Windows archive (including its server/runtime DLLs and any upstream notices). Do not replace individual files with downloads from mirrors or unrelated builds.
- **Scope/limitation:** this is an owner-reviewed private candidate, not a final installer or public release. The full component-by-component transitive binary license audit remains a release gate; do not claim it is complete based only on the main scrcpy license. Reconcile every bundled component's version/SPDX terms and required notices before public redistribution.
- **Runtime safety:** ADB is used only for `devices -l` discovery in this task. scrcpy is launched for a user-selected, ADB-authorized USB device with audio forwarding disabled by default. MARK 33 pairing, file access and camera/microphone sessions are not implied.

## WN-040 — Windows display support

- System.Management 10.0.16 is distributed under the MIT license. Official package source is [NuGet](https://www.nuget.org/packages/System.Management/10.0.16) and source code is maintained in the [dotnet repository](https://github.com/dotnet/runtime).
- The package declares System.CodeDom 10.0.16 under MIT. The current Windows Desktop framework restore supplies the assembly and prunes the separate package. Retain the applicable .NET license and notices with the published application.
- The Windows display feature uses the local WMI monitor interface. No additional service or bundled executable is added by this feature.
