$ErrorActionPreference = "Stop"

$WindowsRoot = Split-Path -Parent $PSScriptRoot
$RustRoot = Join-Path $WindowsRoot "core"
$Solution = Join-Path $WindowsRoot "Mark33.Windows.sln"
$TestsProject = Join-Path $WindowsRoot "tests\Mark33.Windows.Tests\Mark33.Windows.Tests.csproj"

function Invoke-Checked {
    param(
        [Parameter(Mandatory = $true)][string]$Command,
        [Parameter(Mandatory = $true)][string[]]$Arguments
    )

    Write-Host ""
    Write-Host ">>> $Command $($Arguments -join ' ')" -ForegroundColor Cyan
    & $Command @Arguments
    if ($LASTEXITCODE -ne 0) {
        throw "Command failed with exit code $LASTEXITCODE : $Command"
    }
}

if (-not (Get-Command cargo -ErrorAction SilentlyContinue)) {
    throw "Rust/Cargo is required. Install the pinned Rust 1.100.0 MSVC toolchain before building MARK 33."
}

if (-not (Get-Command dotnet -ErrorAction SilentlyContinue)) {
    throw ".NET 10 SDK is required. Install the official .NET 10 LTS SDK before building MARK 33."
}

$RustVersion = (& rustc --version)
if ($LASTEXITCODE -ne 0 -or $RustVersion -notmatch "^rustc 1\.100\.0 ") {
    throw "MARK 33 requires pinned rustc 1.100.0. Detected: $RustVersion"
}

$DotnetVersion = (& dotnet --version)
if ($LASTEXITCODE -ne 0 -or $DotnetVersion -notmatch "^10\.") {
    throw "MARK 33 requires the .NET 10 SDK. Detected: $DotnetVersion"
}

# Run Cargo from the crate directory so rustup honours windows/core/rust-toolchain.toml.
Push-Location $RustRoot
try {
    Invoke-Checked -Command "cargo" -Arguments @("fmt", "--all", "--", "--check")

    # The first successful dependency resolution creates Cargo.lock.
    Invoke-Checked -Command "cargo" -Arguments @("test", "--all-targets")

    if (-not (Test-Path (Join-Path $RustRoot "Cargo.lock"))) {
        throw "Cargo.lock was not generated. Do not continue to package without a dependency lock file."
    }

    Invoke-Checked -Command "cargo" -Arguments @("clippy", "--locked", "--all-targets", "--all-features", "--", "-D", "warnings")
    Invoke-Checked -Command "cargo" -Arguments @("build", "--locked", "--release")
}
finally {
    Pop-Location
}

Invoke-Checked -Command "dotnet" -Arguments @("restore", $Solution)
Invoke-Checked -Command "dotnet" -Arguments @("build", $Solution, "--configuration", "Release", "--no-restore")
Invoke-Checked -Command "dotnet" -Arguments @("run", "--project", $TestsProject, "--configuration", "Release", "--no-build")

Write-Host ""
Write-Host "MARK 33 W0.1 source, build and process-supervision checks completed successfully." -ForegroundColor Green
Write-Host "Phone pairing, ADB/scrcpy, tray lifecycle and target-device checks remain separate W0 gates."
