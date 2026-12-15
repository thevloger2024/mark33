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

# Run Rust from the crate directory so rustup honours windows/core/rust-toolchain.toml.
Push-Location $RustRoot
try {
    $RustVersion = (& rustc --version)
    if ($LASTEXITCODE -ne 0 -or $RustVersion -notmatch "^rustc 1\.100\.0 ") {
        throw "MARK 33 requires pinned rustc 1.100.0. Detected: $RustVersion"
    }

    Invoke-Checked -Command "cargo" -Arguments @("fmt", "--all", "--", "--check")

    # Create Cargo.lock only on first resolution; keep all later runs reproducible.
    $CargoLock = Join-Path $RustRoot "Cargo.lock"
    if (Test-Path $CargoLock) {
        Invoke-Checked -Command "cargo" -Arguments @("test", "--locked", "--all-targets")
    }
    else {
        Invoke-Checked -Command "cargo" -Arguments @("test", "--all-targets")
    }

    if (-not (Test-Path $CargoLock)) {
        throw "Cargo.lock was not generated. Do not continue to package without a dependency lock file."
    }

    Invoke-Checked -Command "cargo" -Arguments @("clippy", "--locked", "--all-targets", "--all-features", "--", "-D", "warnings")
    Invoke-Checked -Command "cargo" -Arguments @("build", "--locked", "--release")
}
finally {
    Pop-Location
}

# Resolve the SDK from windows/global.json so preinstalled newer SDKs (for example
# .NET 11 on hosted runners) cannot silently replace the .NET 10 toolchain.
Push-Location $WindowsRoot
try {
    $DotnetVersion = (& dotnet --version)
    if ($LASTEXITCODE -ne 0 -or $DotnetVersion -notmatch "^10\.") {
        throw "MARK 33 requires the .NET 10 SDK. Detected: $DotnetVersion"
    }

    Invoke-Checked -Command "dotnet" -Arguments @("restore", $Solution)
    Invoke-Checked -Command "dotnet" -Arguments @("build", $Solution, "--configuration", "Release", "-p:Platform=x64", "--no-restore")
    # The solution was built with Platform=x64, so its output is under bin\\x64.
    # Resolve and launch that exact framework-dependent assembly instead of dotnet run's
    # default bin\\Release path (which does not match the solution build output).
    $TestsAssembly = Join-Path (Split-Path -Parent $TestsProject) "bin\\x64\\Release\\net10.0-windows\\Mark33.Windows.Tests.dll"
    if (-not (Test-Path $TestsAssembly)) {
        throw "The x64 WPF test assembly was not produced: $TestsAssembly"
    }

    Invoke-Checked -Command "dotnet" -Arguments @($TestsAssembly)
}
finally {
    Pop-Location
}



Write-Host ""
Write-Host "MARK 33 W0.1 source, build and process-supervision checks completed successfully." -ForegroundColor Green
Write-Host "Phone pairing, ADB/scrcpy, tray lifecycle and target-device checks remain separate W0 gates."
