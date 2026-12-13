$ErrorActionPreference = "Stop"

$WindowsRoot = Split-Path -Parent $PSScriptRoot
$RustRoot = Join-Path $WindowsRoot "core"
$WpfProject = Join-Path $WindowsRoot "src\Mark33.Windows.App\Mark33.Windows.App.csproj"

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
    throw "Rust/Cargo is required. Install the official stable Rust toolchain before building MARK 33."
}

if (-not (Get-Command dotnet -ErrorAction SilentlyContinue)) {
    throw ".NET 10 SDK is required. Install the official .NET 10 LTS SDK before building MARK 33."
}

# Run Cargo from the crate directory so rustup honours windows/core/rust-toolchain.toml.
Push-Location $RustRoot
try {
    Invoke-Checked -Command "cargo" -Arguments @("fmt", "--all", "--", "--check")

    # First test run resolves dependencies and creates Cargo.lock if it is not present.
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

Invoke-Checked -Command "dotnet" -Arguments @("restore", $WpfProject)
Invoke-Checked -Command "dotnet" -Arguments @("build", $WpfProject, "--configuration", "Release", "--no-restore")

Write-Host ""
Write-Host "MARK 33 Windows foundation checks completed successfully." -ForegroundColor Green
Write-Host "Note: target-device, tray lifecycle, screen sharing and wake tests still require a Windows laptop."
