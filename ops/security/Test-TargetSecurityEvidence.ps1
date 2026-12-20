param([Parameter(Mandatory)][string]$ManifestPath)

# Offline only. A valid manifest is a complete submission, not proof of a control.
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'Assert-EvidenceJsonUnique.ps1')
try {
    $manifestFile = Get-Item -LiteralPath $ManifestPath
    if ($manifestFile.Length -gt 65536) { throw 'Manifest too large' }
    $raw = Get-Content -LiteralPath $manifestFile.FullName -Raw
    Assert-EvidenceJsonUnique $raw
    $manifest = $raw | ConvertFrom-Json -DateKind String
    if ($manifest.schemaVersion -isnot [long] -or $manifest.schemaVersion -ne 1 -or $manifest.environmentId -isnot [string] -or [string]::IsNullOrWhiteSpace($manifest.environmentId) -or $manifest.criteria -isnot [array]) { throw 'Invalid manifest identity' }
    foreach ($property in $manifest.PSObject.Properties) {
        if ($property.Name -cnotin @('schemaVersion','environmentId','criteria')) { throw 'Unexpected manifest field' }
    }
    $required = @('proxy-peers','header-sanitization','direct-access','request-path','key-custody','key-rotation','cursor-key-custody','clock-authority')
    $seen = @{}
    foreach ($entry in $manifest.criteria) {
        foreach ($property in $entry.PSObject.Properties) {
            if ($property.Name -cnotin @('id','result','source','procedure','observedAt','file','sha256')) { throw 'Unexpected criterion field' }
        }
        if ($entry.id -notin $required -or $seen.ContainsKey([string]$entry.id)) { throw 'Unknown or duplicate criterion' }
        $seen[[string]$entry.id] = $true
        if ($entry.result -ne 'PASS' -or [string]::IsNullOrWhiteSpace($entry.source) -or [string]::IsNullOrWhiteSpace($entry.procedure)) { throw 'Incomplete criterion' }
        if ($entry.observedAt -isnot [string] -or $entry.observedAt -notmatch '^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(\.\d+)?(Z|[+-]\d{2}:\d{2})\z') { throw 'Timestamp offset required' }
        $timestamp = [DateTimeOffset]::Parse($entry.observedAt)
        if ($timestamp -gt [DateTimeOffset]::UtcNow) { throw 'Future observation' }
        # Accept only a sibling file name, never an arbitrary path or URL.
        if ($entry.file -notmatch '^[A-Za-z0-9_-]+\.(txt|json|pdf)$' -or $entry.sha256 -notmatch '^[A-Fa-f0-9]{64}$') { throw 'Invalid evidence reference' }
        $path = Join-Path $manifestFile.DirectoryName $entry.file
        $item = Get-Item -LiteralPath $path
        if ($item.PSIsContainer -or ($item.Attributes -band [IO.FileAttributes]::ReparsePoint)) { throw 'Invalid evidence file' }
        if ((Get-FileHash -LiteralPath $path -Algorithm SHA256).Hash -ne $entry.sha256) { throw 'Evidence hash mismatch' }
    }
    if ($seen.Count -ne $required.Count) { throw 'Missing criteria' }
    Write-Output 'Submission structurally complete; independent review and owner disposition remain required.'
} catch {
    # Avoid printing manifest content or paths that could carry sensitive information.
    Write-Error 'Target evidence submission rejected. Check identity, criteria, timestamps and file hashes.' -ErrorAction Continue
    exit 1
}
