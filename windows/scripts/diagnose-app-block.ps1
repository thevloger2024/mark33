[CmdletBinding()]
param(
    [Parameter(Mandatory = $true)]
    [ValidateNotNullOrEmpty()]
    [string] $Path,
    [ValidateRange(1, 168)]
    [int] $Hours = 24
)
$ErrorActionPreference = 'Stop'
try {
    $resolvedPath = (Resolve-Path -LiteralPath $Path).Path
    $file = Get-Item -LiteralPath $resolvedPath
    $hash = (Get-FileHash -LiteralPath $resolvedPath -Algorithm SHA256).Hash
    $signature = Get-AuthenticodeSignature -LiteralPath $resolvedPath
} catch {
    Write-Error "Could not inspect the file. Check the path and try again. Details: $($_.Exception.Message)"
    exit 2
}
$profilePath = [Environment]::GetFolderPath('UserProfile')
$displayPath = $resolvedPath
if ($profilePath) { $displayPath = $displayPath.Replace($profilePath, '%USERPROFILE%') }
$report = [System.Collections.Generic.List[string]]::new()
$report.Add('COCONUT WINDOWS APP-BLOCK DIAGNOSTIC')
$report.Add(('Created: {0:yyyy-MM-dd HH:mm:ss zzz}' -f (Get-Date)))
$report.Add(('File: {0}' -f $file.Name))
$report.Add(('Path: {0}' -f $displayPath))
$report.Add(('SizeBytes: {0}' -f $file.Length))
$report.Add(('SHA256: {0}' -f $hash))
$report.Add(('AuthenticodeStatus: {0}' -f $signature.Status))
$report.Add(('AuthenticodeStatusMessage: {0}' -f (($signature.StatusMessage -replace '[\r\n]+', ' ').Trim())))
if ($signature.SignerCertificate) {
    $report.Add(('SignerSubject: {0}' -f $signature.SignerCertificate.Subject))
    $report.Add(('SignerIssuer: {0}' -f $signature.SignerCertificate.Issuer))
    $report.Add(('SignerThumbprint: {0}' -f $signature.SignerCertificate.Thumbprint))
} else { $report.Add('SignerSubject: NONE') }
$since = (Get-Date).AddHours(-$Hours)
$logTargets = @(
    @{ Label = 'CODE INTEGRITY'; Name = 'Microsoft-Windows-CodeIntegrity/Operational'; Ids = @(3076, 3077, 3089, 3033) },
    @{ Label = 'APPLOCKER EXE/DLL'; Name = 'Microsoft-Windows-AppLocker/EXE and DLL'; Ids = @(8003, 8004) }
)
foreach ($target in $logTargets) {
    $report.Add('')
    $report.Add(('--- {0} ---' -f $target.Label))
    try {
        $eventLimit = 2000
        $events = @(Get-WinEvent -FilterHashtable @{
            LogName = $target.Name
            Id = $target.Ids
            StartTime = $since
        } -MaxEvents $eventLimit -ErrorAction Stop)

        # Exact matches are tied to this file's hash or resolved full path.
        $identityMatches = @($events | Where-Object {
            $_.Message -and (
                $_.Message.IndexOf($hash, [StringComparison]::OrdinalIgnoreCase) -ge 0 -or
                $_.Message.IndexOf($resolvedPath, [StringComparison]::OrdinalIgnoreCase) -ge 0
            )
        })

        # Same-name events are useful clues, but cannot identify this specific file.
        $filenameOnlyMatches = @($events | Where-Object {
            $_.Message -and
            $_.Message.IndexOf($file.Name, [StringComparison]::OrdinalIgnoreCase) -ge 0 -and
            $_.Message.IndexOf($hash, [StringComparison]::OrdinalIgnoreCase) -lt 0 -and
            $_.Message.IndexOf($resolvedPath, [StringComparison]::OrdinalIgnoreCase) -lt 0
        })

        $searchTruncated = $events.Count -ge $eventLimit
        if ($identityMatches.Count -eq 0 -and $filenameOnlyMatches.Count -eq 0) {
            if ($searchTruncated) {
                $report.Add(('No filename/path/hash match among the newest {0} events in the last {1} hour(s). Search was capped and is incomplete; older events may still contain a match.' -f $eventLimit, $Hours))
            } else {
                $report.Add(('No filename/path/hash matches in the last {0} hour(s).' -f $Hours))
            }
            continue
        }

        if ($identityMatches.Count -gt 0) {
            $report.Add(('Confirmed path/hash matches: {0}' -f $identityMatches.Count))
            foreach ($event in ($identityMatches | Select-Object -First 12)) {
                $message = ($event.Message -replace '[\r\n]+', ' ').Trim()
                if ($profilePath) { $message = $message.Replace($profilePath, '%USERPROFILE%') }
                if ($message.Length -gt 1800) { $message = $message.Substring(0, 1800) + '...' }
                $report.Add(('Time: {0:yyyy-MM-dd HH:mm:ss zzz} | EventId: {1} | Provider: {2}' -f $event.TimeCreated, $event.Id, $event.ProviderName))
                $report.Add(('Message: {0}' -f $message))
            }
            if ($identityMatches.Count -gt 12) {
                $report.Add(('Only the newest 12 of {0} confirmed matches are shown.' -f $identityMatches.Count))
            }
        }

        if ($filenameOnlyMatches.Count -gt 0) {
            $report.Add(('POSSIBLE filename-only matches (not confirmed for this path/hash): {0}' -f $filenameOnlyMatches.Count))
            foreach ($event in ($filenameOnlyMatches | Select-Object -First 12)) {
                $message = ($event.Message -replace '[\r\n]+', ' ').Trim()
                if ($profilePath) { $message = $message.Replace($profilePath, '%USERPROFILE%') }
                if ($message.Length -gt 1800) { $message = $message.Substring(0, 1800) + '...' }
                $report.Add(('Possible match only | Time: {0:yyyy-MM-dd HH:mm:ss zzz} | EventId: {1} | Provider: {2}' -f $event.TimeCreated, $event.Id, $event.ProviderName))
                $report.Add(('Message: {0}' -f $message))
            }
            if ($filenameOnlyMatches.Count -gt 12) {
                $report.Add(('Only the newest 12 of {0} possible filename matches are shown.' -f $filenameOnlyMatches.Count))
            }
        }

        if ($searchTruncated) {
            $report.Add(('WARNING: Event search reached the {0}-event cap; older events in the requested time range may be omitted.' -f $eventLimit))
        }
    } catch {
        $report.Add(('Log unavailable or access denied: {0}' -f $_.Exception.Message))
    }
}
$report.Add('')
$report.Add('No security settings were changed. No event logs or files were uploaded.')
$report.Add('Share this text report only after reviewing it for personal information.')
$report -join [Environment]::NewLine
