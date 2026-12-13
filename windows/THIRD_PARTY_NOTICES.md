# MARK 33 Windows Companion — Third-Party Notices

This file must be kept current before distributing a build.

## Current code batch
- No external ADB or scrcpy executable is bundled in this initial foundation.
- Rust core depends on serde and serde_json. Their exact resolved versions and license metadata must be recorded in Cargo.lock and the license audit before private packaging.
- WPF and Windows Forms types are provided by the .NET Windows Desktop framework.
- No Firebase SDK, cloud client, paid API, telemetry SDK or external runtime is included.

## Packaging gate
Do not distribute or claim a self-contained final installer until:
1. Every dependency is listed with exact version and SPDX license.
2. Official source and artifact hash/signature are recorded.
3. Redistribution permissions and notices/source obligations are checked.
4. All required notices are included in the installer.
