param(
    [Parameter(Mandatory)] [string] $PublishDirectory,
    [Parameter(Mandatory)] [string] $OutputDirectory,
    [string] $Version
)

$ErrorActionPreference = "Stop"
$windowsRoot = Split-Path -Parent $PSScriptRoot
if (-not $Version) {
    [xml] $project = Get-Content -LiteralPath (Join-Path $windowsRoot "src/Mark33.Windows.App/Mark33.Windows.App.csproj") -Raw
    $Version = $project.Project.PropertyGroup.Version | Where-Object { $_ } | Select-Object -First 1
}
if ($Version -notmatch '^\d+\.\d+\.\d+$') { throw "A three-part application version is required." }

$publish = (Resolve-Path -LiteralPath $PublishDirectory).Path
foreach ($file in @("Mark33.Windows.Companion.exe", "core/mark33-core.exe")) {
    if (-not (Test-Path -LiteralPath (Join-Path $publish $file) -PathType Leaf)) {
        throw "The self-contained publish is missing $file."
    }
}
$compiler = (Get-Command ISCC.exe -ErrorAction SilentlyContinue).Source
if (-not $compiler) {
    $compiler = Join-Path ${env:ProgramFiles(x86)} "Inno Setup 6/ISCC.exe"
}
if (-not (Test-Path -LiteralPath $compiler -PathType Leaf)) { throw "Inno Setup 6.7.1 is required." }
$versionInfo = (Get-Item -LiteralPath $compiler).VersionInfo
if ($versionInfo.FileMajorPart -ne 6 -or $versionInfo.FileMinorPart -ne 7 -or $versionInfo.FileBuildPart -ne 1) {
    throw "Inno Setup 6.7.1 is required. Found $($versionInfo.FileVersion)."
}
New-Item -ItemType Directory -Path $OutputDirectory -Force | Out-Null
$output = (Resolve-Path -LiteralPath $OutputDirectory).Path
$installer = Join-Path $output "Coconut-Setup-$Version-x64.exe"
if (Test-Path -LiteralPath $installer) { throw "The output installer already exists. Choose a new output directory." }

$previousPublish = $env:COCONUT_PUBLISH_DIR
$previousOutput = $env:COCONUT_INSTALLER_DIR
$previousVersion = $env:COCONUT_APP_VERSION
try {
    $env:COCONUT_PUBLISH_DIR = $publish
    $env:COCONUT_INSTALLER_DIR = $output
    $env:COCONUT_APP_VERSION = $Version
    Write-Output "Building Coconut $Version with Inno Setup $($versionInfo.FileVersion)."
    & $compiler (Join-Path $windowsRoot "installer/Coconut.iss")
    if ($LASTEXITCODE -ne 0 -or -not (Test-Path -LiteralPath $installer -PathType Leaf)) {
        throw "Installer compilation failed."
    }
    Get-Item -LiteralPath $installer | Select-Object Name, Length
    Get-FileHash -LiteralPath $installer -Algorithm SHA256
}
finally {
    $env:COCONUT_PUBLISH_DIR = $previousPublish
    $env:COCONUT_INSTALLER_DIR = $previousOutput
    $env:COCONUT_APP_VERSION = $previousVersion
}
