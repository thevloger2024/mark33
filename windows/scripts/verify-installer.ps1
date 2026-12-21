param(
    [Parameter(Mandatory)] [string] $InstallerPath,
    [Parameter(Mandatory)] [string] $PreviousInstallerPath,
    [Parameter(Mandatory)] [string] $PublishDirectory
)

$ErrorActionPreference = "Stop"
if ($env:GITHUB_ACTIONS -ne "true" -or $env:RUNNER_OS -ne "Windows" -or -not $env:RUNNER_TEMP) {
    throw "This automated installation test is intended for a disposable Windows GitHub runner."
}

$testRoot = Join-Path $env:RUNNER_TEMP ("Coconut-install-test-" + [Guid]::NewGuid().ToString("N"))
$appDir = Join-Path $testRoot "app"
$groupDirectory = Join-Path ([Environment]::GetFolderPath("Programs")) "Coconut"
$groupLink = Join-Path $groupDirectory "Coconut.lnk"
$desktopLink = Join-Path ([Environment]::GetFolderPath("DesktopDirectory")) "Coconut.lnk"
$registration = "HKCU:\Software\Microsoft\Windows\CurrentVersion\Uninstall\Coconut.Mark33.Desktop_is1"
if ((Test-Path -LiteralPath $registration) -or (Test-Path -LiteralPath $desktopLink) -or
    (Test-Path -LiteralPath $groupDirectory)) {
    throw "An existing Coconut registration or shortcut is present. The test will not modify it."
}
New-Item -ItemType Directory -Path $testRoot | Out-Null
$sentinel = Join-Path $testRoot "user-settings.txt"
[IO.File]::WriteAllText($sentinel, "preserve test settings")

function Invoke-TestProcess {
    param([string] $File, [string[]] $Arguments)
    $info = [Diagnostics.ProcessStartInfo]::new()
    $info.FileName = $File
    $info.UseShellExecute = $false
    foreach ($argument in $Arguments) { $info.ArgumentList.Add($argument) }
    $process = [Diagnostics.Process]::Start($info)
    if (-not $process.WaitForExit(90000)) {
        $process.Kill($true)
        $process.WaitForExit()
        throw "A test process exceeded its time limit."
    }
    $exit = $process.ExitCode
    $process.Dispose()
    if ($exit -ne 0) { throw "A test process exited with code $exit." }
}

function Install-TestPackage {
    param([string] $Package)
    Invoke-TestProcess $Package @("/VERYSILENT", "/SUPPRESSMSGBOXES", "/NORESTART",
        "/DIR=$appDir", "/TASKS=desktopicon")
    if (-not (Test-Path -LiteralPath (Join-Path $appDir "Mark33.Windows.Companion.exe")) -or
        -not (Test-Path -LiteralPath (Join-Path $appDir "core/mark33-core.exe")) -or
        -not (Test-Path -LiteralPath $groupLink) -or -not (Test-Path -LiteralPath $desktopLink)) {
        throw "The installed application or requested shortcuts are missing."
    }
}

function Uninstall-TestPackage {
    $uninstaller = Join-Path $appDir "unins000.exe"
    Invoke-TestProcess $uninstaller @("/VERYSILENT", "/SUPPRESSMSGBOXES", "/NORESTART")
    for ($attempt = 0; $attempt -lt 40 -and (Test-Path -LiteralPath $registration); $attempt++) {
        Start-Sleep -Milliseconds 500
    }
    if ((Test-Path -LiteralPath $registration) -or (Test-Path -LiteralPath $groupLink) -or
        (Test-Path -LiteralPath $desktopLink) -or
        (Test-Path -LiteralPath (Join-Path $appDir "Mark33.Windows.Companion.exe"))) {
        throw "Uninstall did not remove the test installation."
    }
}

try {
    Invoke-TestProcess (Join-Path $PublishDirectory "Mark33.Windows.Companion.exe") @("--w0-smoke-test")
    Write-Output "PASS: portable WPF lifecycle smoke."
    Install-TestPackage $PreviousInstallerPath
    $previousVersion = (Get-ItemProperty -LiteralPath $registration).DisplayVersion
    Write-Output "PASS: fresh installation of synthetic previous version."
    Install-TestPackage $InstallerPath
    $currentVersion = (Get-ItemProperty -LiteralPath $registration).DisplayVersion
    if (-not $previousVersion -or -not $currentVersion -or $previousVersion -eq $currentVersion) {
        throw "The upgrade did not update the registered application version."
    }
    if ([IO.File]::ReadAllText($sentinel) -ne "preserve test settings") { throw "Test settings changed." }
    Write-Output "PASS: same-identity upgrade and independent test data preservation."
    Invoke-TestProcess (Join-Path $appDir "Mark33.Windows.Companion.exe") @("--w0-smoke-test")
    Write-Output "PASS: installed WPF lifecycle smoke."
    Uninstall-TestPackage
    if ([IO.File]::ReadAllText($sentinel) -ne "preserve test settings") { throw "Test settings changed." }
    Write-Output "PASS: uninstall and test data preservation."
    Install-TestPackage $InstallerPath
    Uninstall-TestPackage
    Write-Output "PASS: reinstall and uninstall."
}
finally {
    # Only clean up the installation created under this test's unique directory.
    $uninstaller = Join-Path $appDir "unins000.exe"
    if ((Test-Path -LiteralPath $registration) -and (Test-Path -LiteralPath $uninstaller)) {
        $registeredDir = (Get-ItemProperty -LiteralPath $registration).InstallLocation
        if ($registeredDir -and [IO.Path]::GetFullPath($registeredDir).TrimEnd("\") -eq [IO.Path]::GetFullPath($appDir).TrimEnd("\")) {
            Invoke-TestProcess $uninstaller @("/VERYSILENT", "/SUPPRESSMSGBOXES", "/NORESTART")
        }
    }
}
