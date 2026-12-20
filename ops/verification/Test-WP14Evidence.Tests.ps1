$ErrorActionPreference = 'Stop'
$root = Join-Path ([IO.Path]::GetTempPath()) ([Guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Path $root | Out-Null
try {
    $source = Join-Path $PSScriptRoot '../../docs/evidence/wp14-20261218-campaign'
    Copy-Item -LiteralPath (Join-Path $source 'local-evidence.md') -Destination $root
    $path = Join-Path $root 'manifest.json'
    foreach ($case in @('valid-incomplete','counts','duplicate','missing','unknown-state','transition','reference','hash','scope','version','duplicate-field','oversized')) {
        $m = Get-Content -LiteralPath (Join-Path $source 'manifest.json') -Raw | ConvertFrom-Json -AsHashtable
        switch ($case) {
            'counts' { $m.counts.BLOCKED++ }
            'duplicate' { $m.rows[0].id = $m.rows[1].id }
            'missing' { $m.rows = @($m.rows | Select-Object -Skip 1) }
            'unknown-state' { $m.rows[0].status = 'APPROVED' }
            'transition' { $m.rows[0].status = 'PASS'; $m.counts.NOT_SATISFIED--; $m.counts.PASS++ }
            'reference' { $m.rows[0].artifact = '../outside.md' }
            'hash' { $m.rows[0].sha256 = '0' * 64 }
            'scope' { $m.environment = 'production' }
            'version' { $m.schemaVersion = '2' }
        }
        $json = $m | ConvertTo-Json -Depth 8
        if ($case -eq 'duplicate-field') { $json = $json -replace '"schemaVersion": 2', '"schemaVersion": 2, "schemaVersion": 2' }
        if ($case -eq 'oversized') { $json += ' ' * 65537 }
        Set-Content -LiteralPath $path -Value $json
        & pwsh -NoProfile -File (Join-Path $PSScriptRoot 'Test-WP14Evidence.ps1') -ManifestPath $path *> $null
        $expected = if ($case -eq 'valid-incomplete') { 2 } else { 1 }
        if ($LASTEXITCODE -ne $expected) { throw "Unexpected manifest result for $case" }
    }
    Write-Output 'WP14 manifest validator: 12 scenarios passed.'
} finally { Remove-Item -LiteralPath $root -Recurse -Force }
