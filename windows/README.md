# MARK 33 Windows Companion

This directory contains the Windows implementation. Android sources are owned by Google AI Studio and must remain under the separate android/ directory.

## Stack
- WPF / C# / .NET 10 LTS for the UI and system tray.
- Rust 1.100 stable sidecar for state, protocol validation and later device-tool supervision.
- Internal WPF-to-Rust IPC uses bounded JSON Lines over the sidecar process stdin/stdout. It does not open a TCP listener.

## Build on Windows

Install the official .NET 10 LTS SDK and Rust 1.100 MSVC toolchain with the Visual Studio C++ Build Tools (MSVC linker).

From PowerShell at the repository root:

    .\windows\scripts\verify.ps1

The first build runs Rust tests, Clippy and Release compilation, then restores/builds the WPF companion. Cargo will create Cargo.lock on its first successful dependency resolution; commit that generated lock file to keep dependency resolution reproducible.

## Current status
The foundation dashboard is intentionally disconnected. It starts the Rust core when its executable exists, checks the core health endpoint and minimizes to the Windows system tray. Phone pairing, ADB, scrcpy, network commands and device access are not implemented in this first batch.

## Ownership
ChatGPT owns windows/**. Do not place Android Kotlin/Gradle source here.
