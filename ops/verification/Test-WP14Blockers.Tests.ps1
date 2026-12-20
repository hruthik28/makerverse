$ErrorActionPreference = 'Stop'
$root = Join-Path ([IO.Path]::GetTempPath()) ([Guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Path $root | Out-Null
try {
    $source = Join-Path $PSScriptRoot '../../docs/evidence/wp14-20261218-campaign'
    Copy-Item -LiteralPath (Join-Path $source 'local-evidence.md') -Destination $root
    $manifest = Join-Path $root 'manifest.json'
    Copy-Item -LiteralPath (Join-Path $source 'manifest.json') -Destination $manifest
    $register = Join-Path $root 'blocker-register.json'
    foreach ($case in @('valid','missing','duplicate','scope','action','reference','promoted','status','kind','oversized')) {
        $r = Get-Content -LiteralPath (Join-Path $source 'blocker-register.json') -Raw | ConvertFrom-Json -AsHashtable
        switch ($case) {
            'missing' { $r.blockers = @($r.blockers | Select-Object -Skip 1) }
            'duplicate' { $r.blockers[0].id = $r.blockers[1].id }
            'scope' { $r.runReference = 'other-run' }
            'action' { $r.blockers[0].action = '' }
            'reference' { $r.blockers[0].evidence = '../missing.md' }
            'promoted' { $r.blockers[0].id = 'book' }
            'status' { $r.blockers[0].status = 'PASS' }
            'kind' { $r.blockers[0].kind = 'target-evidence' }
        }
        $r | ConvertTo-Json -Depth 8 | Set-Content -LiteralPath $register
        if ($case -eq 'oversized') { Add-Content -LiteralPath $register -Value (' ' * 65537) }
        & pwsh -NoProfile -File (Join-Path $PSScriptRoot 'Test-WP14Blockers.ps1') -ManifestPath $manifest -RegisterPath $register *> $null
        $expected = if ($case -eq 'valid') { 0 } else { 1 }
        if ($LASTEXITCODE -ne $expected) { throw "Unexpected register result for $case" }
    }
    Write-Output 'WP14 blocker validator: 10 scenarios passed.'
} finally { Remove-Item -LiteralPath $root -Recurse -Force }
