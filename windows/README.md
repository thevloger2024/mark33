# MARK 33 Windows Companion

This directory contains the Windows implementation. Android sources in the repository-root workspace are owned by Google AI Studio and must not be edited from this directory.

## Stack
- WPF / C# / .NET 10 LTS for the UI and system tray.
- Rust 1.100.0 MSVC sidecar for protocol validation and later device-tool supervision.
- Internal WPF-to-Rust IPC uses bounded UTF-8 JSON Lines over redirected child-process stdin/stdout. It does not open a TCP listener.

## Build and verify on Windows x64

Install the pinned Rust 1.100.0 MSVC toolchain, Visual Studio C++ Build Tools (MSVC linker), and the official .NET 10 LTS SDK. The windows/global.json file scopes SDK selection to the .NET 10 feature band even when a newer .NET SDK is also installed.

From PowerShell at the repository root, run:

    .\windows\scripts\verify.ps1

The script performs Rust formatting, unit tests, Clippy with warnings denied, and a locked Release build; then restores and builds the full .NET solution and executes the W0.1 process/IPC regression harness.

The first successful Cargo dependency resolution creates `windows/core/Cargo.lock`. Review and commit that lock file; later verification runs require it.

## W0.1 IPC guarantees

- Request and response JSONL frames are limited to 64 KiB in UTF-8 bytes.
- Response framing uses a fixed 4 KiB stream-read buffer and rejects oversized frames before JSON parsing.
- Invalid UTF-8, malformed JSON, empty response lines and unexpected output closure fail pending requests rather than silently waiting for timeout.
- Requests are correlated by unique request IDs; late frames for cancelled requests cannot complete another request.
- Standard output and standard error are continuously drained; stderr is consumed in bounded byte chunks and is not logged verbatim.
- Outbound JSONL writes obey the command cancellation/deadline token. If cancellation or transport failure occurs after a frame write begins, the helper process tree is terminated so a partial frame cannot be parsed as a later request.
- Shutdown attempts the explicit core command, closes stdin, waits to a deadline and then terminates the helper process tree if necessary.

The automated test runner uses itself as a deterministic fake child process. It contains 103 scenarios: the original 23 framing/process-supervision/WPF/tray/diagnostics scenarios, two ADB device-state parsing scenarios, six phone file-transfer policy/validation scenarios, five battery/storage parser/allowlist scenarios, five phone file-transfer SHA-256 integrity-parser scenarios, three public device-identity parser/allowlist scenarios, four screenshot PNG/save/allowlist scenarios, five screenshot ADB process-policy scenarios, seven pinned ADB/scrcpy package-manifest policy scenarios, and six fixed ADB command-policy scenarios, five fixed scrcpy launch-policy scenarios, six USB ADB device-list parser hardening scenarios, five scrcpy session-exit lifecycle policy scenarios, five screenshot PNG chunk-structure validation scenarios, five battery/storage duplicate-field parsing scenarios, five phone file-transfer cancellation-policy scenarios, and six phone file-transfer free-space preflight policy scenarios. It does not require a real phone or ADB. The scenarios are implemented but remain NOT RUN until the Windows verification script succeeds on Windows x64. The `.github/workflows/windows-w0.yml` workflow runs this same gate on a Windows x64 GitHub-hosted runner for Windows-source pull requests and pushes to `main`.

Unhandled desktop/task exceptions are recorded locally under `%LOCALAPPDATA%\\MARK33\\Logs`. Fault records intentionally contain only a timestamp, internal source label and exception type; exception messages, stack traces, device data and request payloads are not written.

## Current capability status

The Windows Companion keeps its Rust core health/diagnostics and tray lifecycle, and adds a first local phone-tool path in the WN-012 candidate: the portable package carries a pinned official Genymobile scrcpy v5.1 Windows x64 bundle with ADB. CI validates the official archive SHA-256 before extraction; the package manifest records the ADB and scrcpy executable hashes, which are checked before use. Runtime validation also requires the on-disk package inventory to match every manifest entry exactly and rejects missing, extra, duplicated, path-traversal or reparse-point files. The **Scan USB devices** action runs only `adb devices -l` with a bounded timeout/output. It classifies authorized, unauthorized, offline and other ADB states. Duplicate serial rows are considered ambiguous and excluded rather than allowing the first row to win; malformed serials, control-character rows, overlong rows and oversized device-list output are rejected. The **Open phone screen** action rechecks that the selected device is still an ADB-authorized USB device, then launches scrcpy through a fixed process policy: selected serial only, audio forwarding disabled, fixed MARK 33 window title, verified tool working directory, and shell execution disabled. If the user closes the scrcpy window directly or it exits unexpectedly, the Windows UI receives a current-session exit notification and refreshes Open/Stop state; MARK 33 never auto-restarts it. The screen window uses scrcpy keyboard/mouse controls. ADB authorization is not MARK 33 secure pairing; this phase does not create a trusted Coconut session. No arbitrary ADB shell command is exposed. The file-transfer card can list simple files directly inside `/sdcard/Download`, send a user-selected PC file to that folder, or receive a selected phone file to a user-chosen PC destination. Only fixed ADB operations are used (`devices -l`, `shell ls -1F /sdcard/Download`, bounded `shell stat -c %s`, `push`, `shell mv -n`, `pull`, and cleanup of MARK 33's own generated temporary upload file with `shell rm -f`). Per-file transfer is limited to 512 MiB; file names are path-safe; existing phone or PC files are never overwritten; no delete or recursive folder access is offered. Before a PC-to-phone staged file is promoted, MARK 33 compares the phone-side SHA-256 with the local source; before a phone-to-PC temporary download is atomically moved into place, its SHA-256 is compared with the phone-reported digest. A missing, malformed or mismatched checksum fails the transfer. The file-transfer service checks the phone's reported `/sdcard` free bytes through the existing read-only `shell df -k /sdcard` query before an upload, and checks the selected Windows destination volume's `DriveInfo.AvailableFreeSpace` before a download. If free space cannot be measured or is insufficient, the transfer stops before pushing/pulling data; this is a point-in-time preflight, not a storage reservation. The **Refresh phone status** action performs two explicit read-only queries (`shell dumpsys battery` and `shell df -k /sdcard`) on the selected ADB-authorized USB phone; it displays the reported battery percentage, charging state, charger source, temperature/voltage when available, and shared-storage totals. The **Refresh device information** action reads only five allowlisted public build properties (manufacturer, model, Android release, API level and security patch); it does not query serial numbers, IMEI, accounts, SSID or BSSID. Both actions are manual refreshes and do not poll in the background. The **Save phone screenshot** action captures one PNG directly over the authorized USB ADB session, validates PNG chunk CRCs and image dimensions (maximum 8192 × 8192, 64 million pixels and 32 MiB), and saves it only to a user-selected local path using a no-overwrite atomic move. It does not record video, save a screenshot on the phone, use the clipboard or upload the image. Every device query revalidates the selected USB authorization. All internal ADB calls pass through an exact argument-vector policy that allowlists discovery, approved read-only properties/status, a single screenshot, and validated Downloads listing/transfer/checksum/staging operations; arbitrary shell commands, extra arguments, and paths outside the fixed Downloads/staging scope are rejected. Phone pairing, the authenticated MARK 33 LAN control channel, live network telemetry, clipboard, camera/microphone, flashlight and remote Windows controls remain unimplemented.

## Ownership

ChatGPT owns `windows/**`. Do not place Android Kotlin/Gradle source here.


The Phone file transfer card provides a **Cancel transfer** action while sending or receiving. Cancellation uses the active operation's linked token and preserves existing cleanup of remote upload staging files and local download partial files. App shutdown also cancels the operation and waits for the transfer service to become idle. If cancellation occurs after an upload's final phone-side rename during the later list refresh, check phone Downloads before retrying because that final move may already have completed.


## Windows appearance

Choose **Dark** or **Light** from the Appearance selector in the left sidebar. The change applies immediately and is restored at the next launch. Dark is used when no valid preference exists. The choice is stored separately in `%LOCALAPPDATA%\MARK33\appearance.txt`. If saving fails, the current window retains the selected appearance and displays a warning.

The app styles its WPF window, cards, buttons, selection controls and tooltips. Standard controls use the matching WPF Fluent resources when available. Windows-owned dialogs and the notification-area menu follow their operating-system styles.

## WN-040 desktop controls

Open **Settings** in the sidebar or tray menu to change close-to-tray, minimize-to-tray and tray notification preferences. General settings and the suggested receive folder are saved under `%LOCALAPPDATA%\MARK33\desktop-preferences.json`. The existing appearance preference remains in `appearance.txt`. Dark is the default when no valid appearance preference exists.

The **Display** settings tab checks Windows monitor brightness support when opened. Select a reported display, choose a supported level and press **Apply brightness** to request a change. Unsupported drivers and timeouts are shown explicitly. A request that times out may still be processing in Windows, so refresh before retrying.

Use **Setup guide** for a summary of the current workspace state and **Diagnostics** for a local support summary. Export saves a text file at the location you choose. The summary contains coarse status and general settings and omits file paths and device identifiers.

The file-transfer card accepts multiple PC files or multiple selected files from the phone Downloads list. Transfers run one at a time and stop at the first failure or cancellation. For multiple receives, choose a destination folder. Existing destination files are preserved. Check the destination after cancellation before retrying, as an earlier file may already have completed.

The desktop attempts bounded recovery of the local core after an unexpected exit. After three attempts within five minutes, use the existing core retry action. Resuming Windows checks the local core. This does not automatically reconnect a phone or restart screen sharing.

Sign-in startup, phone brightness, remote input, authenticated phone sessions and remote media remain unavailable in this batch. USB and screen workflows retain their existing requirements.

## Coconut Windows installer and portable package

The Windows verification workflow produces temporary x64 candidates after its checks pass. The installer is named `Coconut-Setup-<version>-x64.exe`. The portable archive is `MARK33-Windows-x64.zip`. Both contain the self-contained desktop app, local Rust core and bundled phone tools. The workflow reports each package's byte size and SHA-256 in its log.

For an installer candidate, close Coconut, run the installer, and choose whether to create a Desktop shortcut. The default installation folder is `%LOCALAPPDATA%\Programs\Coconut`. Start Coconut from the Start menu. To upgrade, close the app and run a newer installer over the existing installation. Use Windows Settings → Apps → Installed apps → Coconut to uninstall. App preferences and transferred files are retained. The installer candidate is unsigned by default; see the signing-readiness section below.
For an installer candidate, close Coconut, run the installer, and choose whether to create a Desktop shortcut. The default installation folder is `%LOCALAPPDATA%\Programs\Coconut`. Start Coconut from the Start menu. To upgrade, close the app and run a newer installer over the existing installation. Use Windows Settings → Apps → Installed apps → Coconut to uninstall. App preferences and transferred files are retained. The installer candidate is unsigned by default; see the Windows signing-readiness section below.

For a portable candidate, extract the entire ZIP to a new folder and run `Mark33.Windows.Companion.exe` from that folder. Keep the accompanying files together. The installer and portable build share the same per-user preferences under `%LOCALAPPDATA%\MARK33`.


## Windows signing readiness and App Control diagnostics

The GitHub Actions installer candidate is unsigned unless an owner-controlled Code Signing certificate is supplied to the signing-aware build. A candidate without a valid trusted signature is not a release and may still be blocked by SmartScreen or App Control.

The installer build uses [Inno Setup 6.7.1](https://jrsoftware.org/inno-setup/). To build an unsigned CI/test candidate from a complete self-contained publish, run `windows/scripts/build-installer.ps1` with `-PublishDirectory` and `-OutputDirectory`.

For an owner-controlled signed candidate, first install a publicly trusted Code Signing certificate with its private key in the current Windows user's `Cert:\CurrentUser\My` certificate store. Then pass only its 40-character thumbprint; the private key remains in the Windows certificate store and is never written to the repository:

```powershell
.\windows\scripts\build-installer.ps1 `
  -PublishDirectory .\artifacts\publish `
  -OutputDirectory .\artifacts\signed-installer `
  -CertificateThumbprint "REPLACE_WITH_CERTIFICATE_THUMBPRINT" `
  -RequireSignature
```

The signing-aware build checks certificate validity, private-key availability and the Code Signing EKU. It signs the product-owned WPF executable and Rust core before packaging, then signs and verifies the installer with SHA-256 and a trusted RFC 3161 timestamp. The PowerShell Authenticode API requires an `http://` timestamp URL; the default is DigiCert's [`http://timestamp.digicert.com`](https://knowledge.digicert.com/general-information/rfc3161-compliant-time-stamp-authority-server). Microsoft documents that the HTTPS path can leave a valid file signature without a timestamp ([`Set-AuthenticodeSignature`](https://learn.microsoft.com/powershell/module/microsoft.powershell.security/set-authenticodeSignature)). The build now fails closed if the timestamp certificate is missing. Existing valid signatures from a different publisher and any invalid pre-existing signature are rejected rather than overwritten. Bundled ADB/scrcpy vendor binaries are not re-signed.

A signed installer still does not override an App Control/WDAC/AppLocker policy. If Windows reports that an administrator blocked the app, the administrator must approve the publisher or policy rule; do not disable SmartScreen, Defender or App Control. SmartScreen reputation is separate from certificate-chain validity and is not guaranteed by signing alone.

To diagnose a block without changing security settings, run:

```powershell
.\windows\scripts\diagnose-app-block.ps1 -Path "$env:USERPROFILE\Downloads\Coconut-Setup-0.1.0-x64.exe"
```

The script reads the target file's SHA-256/AuthentiCode status and matching Code Integrity/AppLocker events from the last 24 hours. It does not change policy or upload logs. Review the output for personal paths before sharing.

The Windows CI job checks a fresh install, a same-identity upgrade using a synthetic earlier version, launch smoke, uninstall and reinstall on a disposable runner. The synthetic upgrade does not establish compatibility with every prior real release. There is no online updater or production release in this workflow.

## Windows signing readiness and App Control diagnostics

The GitHub Actions installer candidate is unsigned unless an owner-controlled Code Signing certificate is supplied to the signing-aware build. A candidate without a valid trusted signature is not a release and may still be blocked by SmartScreen or App Control.

The installer build uses [Inno Setup 6.7.1](https://jrsoftware.org/inno-setup/). To build an unsigned CI/test candidate from a complete self-contained publish, run `windows/scripts/build-installer.ps1` with `-PublishDirectory` and `-OutputDirectory`.

For an owner-controlled signed candidate, first install a publicly trusted Code Signing certificate with its private key in the current Windows user's `Cert:\CurrentUser\My` certificate store. Then pass only its 40-character thumbprint; the private key remains in the Windows certificate store and is never written to the repository:

```powershell
.\windows\scripts\build-installer.ps1 `
  -PublishDirectory .\artifacts\publish `
  -OutputDirectory .\artifacts\signed-installer `
  -CertificateThumbprint "REPLACE_WITH_CERTIFICATE_THUMBPRINT" `
  -RequireSignature
```

The signing-aware build checks certificate validity, private-key availability and the Code Signing EKU. It signs the product-owned WPF executable and Rust core before packaging, then signs and verifies the installer with SHA-256 and a trusted RFC 3161 timestamp. The PowerShell Authenticode API requires an `http://` timestamp URL; the default is DigiCert's [`http://timestamp.digicert.com`](https://knowledge.digicert.com/general-information/rfc3161-compliant-time-stamp-authority-server). Microsoft documents that the HTTPS path can leave a valid file signature without a timestamp ([`Set-AuthenticodeSignature`](https://learn.microsoft.com/powershell/module/microsoft.powershell.security/set-authenticodeSignature)). The build fails closed if the timestamp certificate is missing. Existing valid signatures from a different publisher and any invalid pre-existing signature are rejected rather than overwritten. Bundled ADB/scrcpy vendor binaries are not re-signed.

A signed installer still does not override an App Control/WDAC/AppLocker policy. If Windows reports that an administrator blocked the app, the administrator must approve the publisher or policy rule; do not disable SmartScreen, Defender or App Control. SmartScreen reputation is separate from certificate-chain validity and is not guaranteed by signing alone.

To diagnose a block without changing security settings, run:

```powershell
.\windows\scripts\diagnose-app-block.ps1 -Path "$env:USERPROFILE\Downloads\Coconut-Setup-0.1.0-x64.exe"
```

The script reads the target file's SHA-256/Authenticode status and searches up to 2,000 recent Code Integrity/AppLocker events per log. Exact full-path/hash hits are reported as confirmed; filename-only hits are labelled possible because another copy may share the same name. If a log reaches the event cap, the report warns that older events may be omitted. It does not change policy or upload logs. Review the output for personal paths before sharing.

The Windows CI job checks a fresh install, a same-identity upgrade using a synthetic earlier version, launch smoke, uninstall and reinstall on a disposable runner. The synthetic upgrade does not establish compatibility with every prior real release. There is no online updater or production release in this workflow.

## ASUS and POCO acceptance checklist

The following checks require the owner's ASUS ExpertBook P1 and POCO M6 5G. They remain **NOT RUN** until observed on those devices. Keep personal files backed up and use disposable files for transfer checks.

1. Install the candidate, launch Coconut from the Start menu, and verify the tray, close and minimize settings. Restart and confirm appearance, tray and receive-folder preferences persist.
2. Run the setup guide and diagnostics. Export a local summary and verify the displayed runtime and core state. Check unsupported display controls are reported clearly. If supported, apply a brightness level and confirm the refreshed reading.
3. Connect the phone using its normal USB consent flow. Scan and select it, refresh battery and storage, and open and close the phone screen. Check the screen action recovers after unplugging and reconnecting.
4. Send and receive disposable files, try a multi-file batch and cancellation, and check the destination before retrying a failed receive. Verify existing files remain intact.
5. Close Coconut and restart it. Install a newer candidate over the existing installation, then uninstall and confirm app preferences and separately saved files remain. Record the versions and any failures.
6. Observe startup time, idle CPU and memory, screen responsiveness and transfer duration. Record the device, Windows version, test conditions and any unexpected exits. No performance measurements have been collected for this batch.

For a local baseline, these read-only PowerShell commands show the OS and current process counters. CPU is cumulative seconds and working set is in bytes.

    Get-CimInstance Win32_OperatingSystem | Select-Object Caption, Version, OSArchitecture
    Get-Process -Name 'Mark33.Windows.Companion','mark33-core' -ErrorAction SilentlyContinue |
        Select-Object ProcessName, Id, CPU, WorkingSet64

Repeat the process snapshot after a measured interval to compare CPU time. Record observations locally without including personal file names or device identifiers.
