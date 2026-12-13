$ErrorActionPreference = "Stop"

$WindowsRoot = Split-Path -Parent $PSScriptRoot
$RepositoryRoot = Split-Path -Parent $WindowsRoot
$RustManifest = Join-Path $WindowsRoot "core\Cargo.toml"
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

Invoke-Checked -Command "cargo" -Arguments @("fmt", "--manifest-path", $RustManifest, "--all", "--", "--check")
Invoke-Checked -Command "cargo" -Arguments @("test", "--manifest-path", $RustManifest, "--all-targets")
Invoke-Checked -Command "cargo" -Arguments @("clippy", "--manifest-path", $RustManifest, "--all-targets", "--all-features", "--", "-D", "warnings")
Invoke-Checked -Command "cargo" -Arguments @("build", "--manifest-path", $RustManifest, "--release")

Invoke-Checked -Command "dotnet" -Arguments @("restore", $WpfProject)
Invoke-Checked -Command "dotnet" -Arguments @("build", $WpfProject, "--configuration", "Release", "--no-restore")

Write-Host ""
Write-Host "MARK 33 Windows foundation checks completed successfully." -ForegroundColor Green
Write-Host "Note: target-device, tray lifecycle, screen sharing and wake tests still require a Windows laptop."
