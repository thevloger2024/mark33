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

The automated test runner uses itself as a deterministic fake child process. It contains 22 scenarios covering framing, UTF-8, inbound/outbound size limits, concurrent start and request correlation, child exit before startup, unexpected exit notification while running, containment of a throwing notification subscriber, malformed helper output, stderr pressure, timeout recovery, cancelled stop, forced shutdown, cancellation of a blocked IPC write and termination of its unresponsive helper, and a real WPF launch/core-exit/retry/minimize/tray/restore/exit smoke test. It does not require a real phone or ADB. The scenarios are implemented but remain NOT RUN until the Windows verification script succeeds on Windows x64. The `.github/workflows/windows-w0.yml` workflow runs this same gate on a Windows x64 GitHub-hosted runner for Windows-source pull requests and pushes to `main`.
The automated test runner uses itself as a deterministic fake child process. It contains 23 scenarios covering framing, UTF-8, inbound/outbound size limits, concurrent start and request correlation, child exit before startup, unexpected exit notification while running, containment of a throwing notification subscriber, malformed helper output, stderr pressure, timeout recovery, cancelled stop, forced shutdown, cancellation of a blocked IPC write and termination of its unresponsive helper, a real WPF launch/core-exit/retry/minimize/tray/restore/exit smoke test, and safe diagnostics-summary redaction/bounds. It does not require a real phone or ADB. The scenarios are implemented but remain NOT RUN until the Windows verification script succeeds on Windows x64. The `.github/workflows/windows-w0.yml` workflow runs this same gate on a Windows x64 GitHub-hosted runner for Windows-source pull requests and pushes to `main`.

Unhandled desktop/task exceptions are recorded locally under `%LOCALAPPDATA%\\MARK33\\Logs`. Fault records intentionally contain only a timestamp, internal source label and exception type; exception messages, stack traces, device data and request payloads are not written.

## Current capability status

The foundation dashboard is intentionally disconnected. It starts the Rust core when its executable exists, checks core health, and provides a refreshable local diagnostics/capability snapshot (connection, pairing, screen-engine configuration, active child-process count, core-supported commands and device-control configuration). When core startup or health validation fails, the dashboard exposes **Retry core startup**. The dashboard also observes the Rust helper's process-exit event; if the helper stops while the desktop app is open, the core card changes to **Core engine stopped** and exposes Retry automatically. Retry performs a bounded shutdown of a stale local helper (when present), starts the local Rust sidecar again, rechecks health, and refreshes diagnostics. It does not discover or contact a phone. The snapshot reports only what the Rust core currently knows; it does not discover a phone or read phone telemetry. Phone pairing, ADB, scrcpy, network commands and device access are not implemented in this phase.

## Ownership

ChatGPT owns `windows/**`. Do not place Android Kotlin/Gradle source here.
