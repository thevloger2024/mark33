param(
    [Parameter(Mandatory)] [string] $PublishDirectory,
    [Parameter(Mandatory)] [string] $OutputDirectory,
    [string] $Version,
    [string] $CertificateThumbprint,
    [ValidateNotNullOrEmpty()] [string] $TimestampServer = "http://timestamp.digicert.com",
    [switch] $RequireSignature
)
$ErrorActionPreference = "Stop"
$windowsRoot = Split-Path -Parent $PSScriptRoot
if (-not $Version) {
    [xml] $project = Get-Content -LiteralPath (Join-Path $windowsRoot "src/Mark33.Windows.App/Mark33.Windows.App.csproj") -Raw
    $Version = $project.Project.PropertyGroup.Version | Where-Object { $_ } | Select-Object -First 1
}
if ($Version -notmatch '^\d+\.\d+\.\d+$') { throw "A three-part application version is required." }
if ($RequireSignature -and [string]::IsNullOrWhiteSpace($CertificateThumbprint)) {
    throw "A trusted code-signing certificate thumbprint is required when -RequireSignature is set."
}
if (-not [string]::IsNullOrWhiteSpace($CertificateThumbprint) -and $CertificateThumbprint -notmatch '^[A-Fa-f0-9]{40}$') {
    throw "CertificateThumbprint must be the 40-character SHA-1 certificate thumbprint from CurrentUser\My."
}
# PowerShell Authenticode requires HTTP here; DigiCert returns a signed RFC 3161 timestamp response.
if ($TimestampServer -notmatch '^http://') { throw "Set-AuthenticodeSignature requires an HTTP timestamp URL." }
$publish = (Resolve-Path -LiteralPath $PublishDirectory).Path
$productFiles = @("Mark33.Windows.Companion.exe", "core/mark33-core.exe")
foreach ($file in $productFiles) {
    if (-not (Test-Path -LiteralPath (Join-Path $publish $file) -PathType Leaf)) {
        throw "The self-contained publish is missing $file."
    }
}
$certificate = $null
if (-not [string]::IsNullOrWhiteSpace($CertificateThumbprint)) {
    $thumbprint = $CertificateThumbprint.ToUpperInvariant()
    $certificateMatches = @(Get-ChildItem -Path "Cert:\CurrentUser\My" | Where-Object {
        $_.Thumbprint -and $_.Thumbprint.ToUpperInvariant() -eq $thumbprint
    })
    if ($certificateMatches.Count -ne 1) {
        throw "Expected exactly one matching certificate in Cert:\CurrentUser\My. No certificate was exported or copied."
    }
    $certificate = $certificateMatches[0]
    if (-not $certificate.HasPrivateKey) { throw "The selected code-signing certificate has no accessible private key." }
    if ($certificate.Subject -eq $certificate.Issuer) { throw "A self-signed leaf certificate is not accepted. Use a certificate issued by a trusted Code Signing CA." }
    $now = [DateTime]::UtcNow
    if ($certificate.NotBefore.ToUniversalTime() -gt $now -or $certificate.NotAfter.ToUniversalTime() -le $now) {
        throw "The selected code-signing certificate is not currently valid."
    }
    $ekuExtension = @($certificate.Extensions | Where-Object { $_.Oid.Value -eq "2.5.29.37" } | Select-Object -First 1)
    if ($ekuExtension.Count -ne 1) { throw "The selected certificate does not declare an Enhanced Key Usage extension." }
    $eku = [System.Security.Cryptography.X509Certificates.X509EnhancedKeyUsageExtension]::new($ekuExtension[0], $false)
    $hasCodeSigningEku = @($eku.EnhancedKeyUsages | Where-Object { $_.Value -eq "1.3.6.1.5.5.7.3.3" }).Count -gt 0
    if (-not $hasCodeSigningEku) { throw "The selected certificate is not valid for Code Signing (1.3.6.1.5.5.7.3.3)." }
}
function Set-And-VerifyAuthenticodeSignature {
    param(
        [Parameter(Mandatory)] [string] $FilePath,
        [Parameter(Mandatory)] [System.Security.Cryptography.X509Certificates.X509Certificate2] $SigningCertificate,
        [Parameter(Mandatory)] [string] $ExpectedThumbprint,
        [Parameter(Mandatory)] [string] $TimestampUrl
    )
    $before = Get-AuthenticodeSignature -LiteralPath $FilePath
    if ($before.Status -eq [System.Management.Automation.SignatureStatus]::Valid) {
        if (-not $before.SignerCertificate -or $before.SignerCertificate.Thumbprint.ToUpperInvariant() -ne $ExpectedThumbprint) {
            throw "Refusing to replace a valid signature from a different publisher: $FilePath"
        }
        if (-not $before.TimeStamperCertificate) {
            throw "Refusing to reuse a valid publisher signature without a trusted timestamp: $FilePath"
        }
        Write-Output "Already signed by the requested publisher with a verified timestamp: $FilePath"
        return
    }
    if ($before.Status -ne [System.Management.Automation.SignatureStatus]::NotSigned) {
        throw "Refusing to sign a file with an existing invalid/unknown signature ($($before.Status)): $FilePath"
    }
    $signed = Set-AuthenticodeSignature -LiteralPath $FilePath -Certificate $SigningCertificate -HashAlgorithm SHA256 -TimestampServer $TimestampUrl
    if ($signed.Status -ne [System.Management.Automation.SignatureStatus]::Valid) {
        throw "Authenticode signing did not produce a trusted valid signature for $FilePath. Status: $($signed.Status); $($signed.StatusMessage)"
    }
    $verified = Get-AuthenticodeSignature -LiteralPath $FilePath
    if ($verified.Status -ne [System.Management.Automation.SignatureStatus]::Valid -or -not $verified.SignerCertificate -or $verified.SignerCertificate.Thumbprint.ToUpperInvariant() -ne $ExpectedThumbprint) {
        throw "Post-signature verification failed for $FilePath."
    }
    if (-not $verified.TimeStamperCertificate) {
        throw "Authenticode signature is valid but has no trusted RFC 3161 timestamp: $FilePath"
    }
    Write-Output "PASS: SHA-256 Authenticode signature, publisher and timestamp verification: $FilePath"
}
$programFilesX86 = [Environment]::GetFolderPath("ProgramFilesX86")
$compiler = Join-Path $programFilesX86 "Inno Setup 6/ISCC.exe"
if (-not (Test-Path -LiteralPath $compiler -PathType Leaf)) {
    $compilerCommand = Get-Command ISCC.exe -ErrorAction SilentlyContinue
    $compiler = if ($compilerCommand) { $compilerCommand.Source } else { $null }
}
if (-not $compiler) { throw "Inno Setup 6.7.1 is required." }
if (-not (Test-Path -LiteralPath $compiler -PathType Leaf)) { throw "Inno Setup 6.7.1 is required." }
New-Item -ItemType Directory -Path $OutputDirectory -Force | Out-Null
$output = (Resolve-Path -LiteralPath $OutputDirectory).Path
$installer = Join-Path $output "Coconut-Setup-$Version-x64.exe"
if (Test-Path -LiteralPath $installer) { throw "The output installer already exists. Choose a new output directory." }
if ($certificate) {
    foreach ($relativePath in $productFiles) {
        Set-And-VerifyAuthenticodeSignature -FilePath (Join-Path $publish $relativePath) -SigningCertificate $certificate -ExpectedThumbprint $thumbprint -TimestampUrl $TimestampServer
    }
} else {
    Write-Warning "Building an UNSIGNED TEST CANDIDATE. This output is not a trusted release and may be blocked by Windows policy."
}
$previousPublish = $env:COCONUT_PUBLISH_DIR
$previousOutput = $env:COCONUT_INSTALLER_DIR
$previousVersion = $env:COCONUT_APP_VERSION
try {
    $env:COCONUT_PUBLISH_DIR = $publish
    $env:COCONUT_INSTALLER_DIR = $output
    $env:COCONUT_APP_VERSION = $Version
    Write-Output "Building Coconut $Version with $compiler."
    & $compiler (Join-Path $windowsRoot "installer/Coconut.iss")
    if ($LASTEXITCODE -ne 0 -or -not (Test-Path -LiteralPath $installer -PathType Leaf)) {
        throw "Installer compilation failed."
    }
    if ($certificate) {
        Set-And-VerifyAuthenticodeSignature -FilePath $installer -SigningCertificate $certificate -ExpectedThumbprint $thumbprint -TimestampUrl $TimestampServer
    } elseif ($RequireSignature) {
        throw "The required release signature was not produced."
    }
    Get-Item -LiteralPath $installer | Select-Object Name, Length
    Get-FileHash -LiteralPath $installer -Algorithm SHA256
    if ($certificate) {
        $finalSignature = Get-AuthenticodeSignature -LiteralPath $installer
        if ($finalSignature.Status -ne [System.Management.Automation.SignatureStatus]::Valid -or
            -not $finalSignature.SignerCertificate -or
            $finalSignature.SignerCertificate.Thumbprint.ToUpperInvariant() -ne $thumbprint -or
            -not $finalSignature.TimeStamperCertificate) {
            throw "Final installer signature, publisher or RFC 3161 timestamp verification failed: $($finalSignature.StatusMessage)"
        }
        Write-Output ("Signer: {0} | Thumbprint: {1}" -f $finalSignature.SignerCertificate.Subject, $finalSignature.SignerCertificate.Thumbprint)
        Write-Output ("Timestamp signer: {0}" -f $finalSignature.TimeStamperCertificate.Subject)
    } else {
        Write-Warning "UNSIGNED CANDIDATE ONLY — do not distribute as a release."
    }
}
finally {
    $env:COCONUT_PUBLISH_DIR = $previousPublish
    $env:COCONUT_INSTALLER_DIR = $previousOutput
    $env:COCONUT_APP_VERSION = $previousVersion
}
