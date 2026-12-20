param(
    [Parameter(Mandatory)][string]$Directory,
    [Parameter(Mandatory)][string]$ExpectedEnvironmentId
)
$ErrorActionPreference = 'Stop'
try {
    $root = (Resolve-Path -LiteralPath $Directory).Path
    if ([string]::IsNullOrWhiteSpace($ExpectedEnvironmentId)) { throw 'Environment required' }
    $manifestPath = Join-Path $root 'manifest.json'
    if ((Get-Item -LiteralPath $manifestPath).Length -gt 65536) { throw 'Manifest too large' }
    $raw = Get-Content -Raw -LiteralPath $manifestPath
    $document = [System.Text.Json.JsonDocument]::Parse($raw)
    function Assert-UniqueFields($element) {
        if ($element.ValueKind -eq [System.Text.Json.JsonValueKind]::Object) {
            $seen = [Collections.Generic.HashSet[string]]::new([StringComparer]::Ordinal)
            foreach ($property in $element.EnumerateObject()) {
                if (-not $seen.Add($property.Name)) { throw 'Duplicate field' }
                Assert-UniqueFields $property.Value
            }
        } elseif ($element.ValueKind -eq [System.Text.Json.JsonValueKind]::Array) {
            foreach ($item in $element.EnumerateArray()) { Assert-UniqueFields $item }
        }
    }
    try { Assert-UniqueFields $document.RootElement } finally { $document.Dispose() }
    $manifest = $raw | ConvertFrom-Json -AsHashtable -DateKind String
    if ($manifest.environmentId -cne $ExpectedEnvironmentId) { throw 'Environment mismatch' }
    foreach ($key in $manifest.Keys) {
        if ($key -cnotin @('schemaVersion','environmentId','criteria')) { throw 'Unexpected manifest field' }
    }
    foreach ($entry in $manifest.criteria) {
        foreach ($key in $entry.Keys) {
            if ($key -cnotin @('id','result','source','procedure','observedAt','file','sha256')) {
                throw 'Unexpected criterion field'
            }
        }
    }
    & pwsh -NoProfile -File (Join-Path $PSScriptRoot '../security/Test-TargetSecurityEvidence.ps1') -ManifestPath $manifestPath *> $null
    if ($LASTEXITCODE -ne 0) { throw 'Evidence validation failed' }
    & pwsh -NoProfile -File (Join-Path $PSScriptRoot '../security/Test-RedactedSecurityConfiguration.ps1') -Path (Join-Path $root 'redacted-config.json') *> $null
    if ($LASTEXITCODE -ne 0) { throw 'Configuration validation failed' }
    $config = Get-Content -Raw -LiteralPath (Join-Path $root 'redacted-config.json') | ConvertFrom-Json
    if ($config.environmentId -cne $ExpectedEnvironmentId) { throw 'Configuration environment mismatch' }
    Write-Output 'Offline package structurally valid. Target behavior and reviewer disposition remain unverified.'
} catch {
    Write-Error 'Offline security handoff rejected. Check environment, schema, required criteria and artifact hashes.' -ErrorAction Continue
    exit 1
}
