$ErrorActionPreference = 'Stop'
$scratch = Join-Path ([IO.Path]::GetTempPath()) ('makerverse-evidence-test-' + [guid]::NewGuid())
New-Item -ItemType Directory -Path $scratch | Out-Null
try {
    $file = Join-Path $scratch 'evidence.txt'
    Set-Content -LiteralPath $file -Value 'Synthetic test evidence only'
    $hash = (Get-FileHash -LiteralPath $file -Algorithm SHA256).Hash
    $ids = @('proxy-peers','header-sanitization','direct-access','request-path','key-custody','key-rotation','cursor-key-custody','clock-authority')
    $manifest = @{schemaVersion=1; environmentId='synthetic-test'; criteria=@($ids | ForEach-Object {
        @{id=$_; result='PASS'; source='synthetic'; procedure='test'; observedAt='2020-01-01T00:00:00Z'; file='evidence.txt'; sha256=$hash}
    })}
    $path = Join-Path $scratch 'manifest.json'
    $script = Join-Path $PSScriptRoot 'Test-TargetSecurityEvidence.ps1'
    function Invoke-Check($expected) {
        $manifest | ConvertTo-Json -Depth 6 | Set-Content -LiteralPath $path
        & (Get-Process -Id $PID).Path -NoProfile -File $script -ManifestPath $path *> $null
        if ($LASTEXITCODE -ne $expected) { throw 'Unexpected validator exit status' }
    }
    Invoke-Check 0
    $manifest.criteria[0].sha256 = '0' * 64
    Invoke-Check 1
    $manifest.criteria[0].sha256 = $hash
    $manifest.criteria[0].file = '../evidence.txt'
    Invoke-Check 1
    $manifest.criteria[0].file = 'evidence.txt'
    $manifest.criteria[0].id = $ids[1]
    Invoke-Check 1
    $manifest.criteria = @($manifest.criteria | Select-Object -Skip 1)
    Invoke-Check 1
    $manifest.criteria = @($ids | ForEach-Object { @{id=$_; result='PASS'; source='synthetic'; procedure='test'; observedAt='2020-01-01T00:00:00Z'; file='evidence.txt'; sha256=$hash} })
    $raw = $manifest | ConvertTo-Json -Depth 6
    Set-Content -LiteralPath $path -Value ('{"schemaVersion":1,' + $raw.Substring($raw.IndexOf('{') + 1))
    & (Get-Process -Id $PID).Path -NoProfile -File $script -ManifestPath $path *> $null
    if ($LASTEXITCODE -eq 0) { throw 'Duplicate field accepted' }
    $manifest.criteria[0].observedAt = '2999-01-01T00:00:00Z'; Invoke-Check 1
    $manifest.criteria[0].observedAt = '2020-01-01T00:00:00'; Invoke-Check 1
    Write-Output 'Target security evidence validator: 8 scenarios passed (synthetic).'
} finally {
    foreach ($name in @('manifest.json','evidence.txt')) {
        $child = Join-Path $scratch $name
        if (Test-Path -LiteralPath $child) { Remove-Item -LiteralPath $child -Force }
    }
    Remove-Item -LiteralPath $scratch
}
