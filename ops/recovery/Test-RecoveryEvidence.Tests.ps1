$ErrorActionPreference = 'Stop'
$validator = Join-Path $PSScriptRoot 'Test-RecoveryEvidence.ps1'
$dir = Join-Path ([IO.Path]::GetTempPath()) ([Guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Path $dir | Out-Null
try {
    $path = Join-Path $dir 'manifest.json'
    $base = @{
        schemaVersion = 1; environment = 'isolated-nonproduction'; authorizationReference = 'test-approval'
        sourceClusterSha256 = ('a' * 64); targetClusterSha256 = ('b' * 64); backupSha256 = ('c' * 64)
        migrationVersion = '18'; startedUtc = '2026-12-18T10:00:00Z'; finishedUtc = '2026-12-18T10:00:10Z'
        rtoLimitSeconds = 20; rpoLimitSeconds = 5; dataLossSeconds = 2; evidenceReference = 'test-report'
        checks = @{ backupIntegrity = $true; restore = $true; migrationHistory = $true; schema = $true;
                    data = $true; ownership = $true; privileges = $true; cleanup = $true }
    }
    foreach ($case in @('valid','same-cluster','production','missing-check','rto','rpo','extra-field','duplicate')) {
        $copy = $base | ConvertTo-Json -Depth 6 | ConvertFrom-Json -AsHashtable -DateKind String
        switch ($case) {
            'same-cluster' { $copy.targetClusterSha256 = $copy.sourceClusterSha256 }
            'production' { $copy.environment = 'production' }
            'missing-check' { $copy.checks.cleanup = $false }
            'rto' { $copy.rtoLimitSeconds = 1 }
            'rpo' { $copy.rpoLimitSeconds = 1 }
            'extra-field' { $copy.password = 'synthetic' }
        }
        $json = $copy | ConvertTo-Json -Depth 6
        if ($case -eq 'duplicate') { $json = '{"schemaVersion":1,' + $json.Substring($json.IndexOf('{') + 1) }
        Set-Content -LiteralPath $path -Value $json
        & pwsh -NoProfile -File $validator -ManifestPath $path *> $null
        $success = $LASTEXITCODE -eq 0
        if ($success -ne ($case -eq 'valid')) { throw "Unexpected result: $case" }
    }
    [IO.File]::WriteAllBytes($path, [byte[]]::new(16385))
    & pwsh -NoProfile -File $validator -ManifestPath $path *> $null
    if ($LASTEXITCODE -eq 0) { throw 'Oversized manifest accepted' }
    [IO.File]::WriteAllBytes($path, [byte[]]@(0xff, 0xfe, 0xff))
    & pwsh -NoProfile -File $validator -ManifestPath $path *> $null
    if ($LASTEXITCODE -eq 0) { throw 'Invalid UTF-8 accepted' }
    Write-Output 'Recovery manifest synthetic tests passed (10 scenarios).'
} finally { Remove-Item -LiteralPath $dir -Recurse -Force }
