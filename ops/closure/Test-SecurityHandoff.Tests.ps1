# Synthetic offline smoke tests. No deployment access or real evidence.
$ErrorActionPreference = 'Stop'
$fixture = Join-Path ([IO.Path]::GetTempPath()) ('makerverse-handoff-' + [guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Path $fixture | Out-Null
$files = @('manifest.json','redacted-config.json','sample.txt')
try {
    Set-Content -LiteralPath (Join-Path $fixture 'sample.txt') -Value 'Synthetic test fixture only'
    $hash = (Get-FileHash -LiteralPath (Join-Path $fixture 'sample.txt') -Algorithm SHA256).Hash
    $now = [DateTimeOffset]::UtcNow.ToString('o')
    $ids = @('proxy-peers','header-sanitization','direct-access','request-path','key-custody','key-rotation','cursor-key-custody','clock-authority')
    $criteria = @($ids | ForEach-Object { @{ id = $_; result = 'PASS'; source = 'synthetic'; procedure = 'synthetic'; observedAt = $now; file = 'sample.txt'; sha256 = $hash } })
    $manifest = @{ schemaVersion = 1; environmentId = 'synthetic'; criteria = $criteria }
    $ring = @{ activeId = 'test'; decryptOnlyIds = @(); retainedIds = @() }
    $cursor = @{ activeId = 'test'; decryptOnlyIds = @(); retainedIds = @(); activeCreatedAt = $now; previousDecryptUntil = @() }
    $config = @{ schemaVersion = 1; environmentId = 'synthetic'; observedAt = $now; proxy = @{ enabled = $false; cidrs = @() }; keys = @{ csrf = $ring; outbox = $ring; cursor = $cursor }; clock = @{ state = 'FENCED' } }
    $manifest | ConvertTo-Json -Depth 10 | Set-Content -LiteralPath (Join-Path $fixture 'manifest.json')
    $config | ConvertTo-Json -Depth 10 | Set-Content -LiteralPath (Join-Path $fixture 'redacted-config.json')
    $validator = Join-Path $PSScriptRoot 'Test-SecurityHandoff.ps1'
    & pwsh -NoProfile -File $validator -Directory $fixture -ExpectedEnvironmentId synthetic
    if ($LASTEXITCODE -ne 0) { throw 'Valid synthetic fixture rejected' }
    $collected = $fixture + '-collected'
    try {
        & pwsh -NoProfile -File (Join-Path $PSScriptRoot 'Collect-RedactedSecurityEvidence.ps1') -InputDirectory $fixture -OutputDirectory $collected -ExpectedEnvironmentId synthetic
        if ($LASTEXITCODE -ne 0 -or !(Test-Path -LiteralPath (Join-Path $collected 'collection-index.json'))) { throw 'Collection failed' }
    } finally {
        if (Test-Path -LiteralPath $collected) {
            foreach ($file in ($files + 'collection-index.json')) {
                $path = Join-Path $collected $file
                if (Test-Path -LiteralPath $path) { Remove-Item -LiteralPath $path }
            }
            [IO.Directory]::Delete($collected)
        }
    }
    & pwsh -NoProfile -File $validator -Directory $fixture -ExpectedEnvironmentId other *> $null
    if ($LASTEXITCODE -eq 0) { throw 'Environment mismatch accepted' }
    Set-Content -LiteralPath (Join-Path $fixture 'sample.txt') -Value 'Tampered fixture'
    & pwsh -NoProfile -File $validator -Directory $fixture -ExpectedEnvironmentId synthetic *> $null
    if ($LASTEXITCODE -eq 0) { throw 'Tampered evidence accepted' }
    Write-Output 'Synthetic handoff smoke tests passed.'
} finally {
    foreach ($file in $files) {
        $path = Join-Path $fixture $file
        if (Test-Path -LiteralPath $path) { Remove-Item -LiteralPath $path }
    }
    [IO.Directory]::Delete($fixture)
}
