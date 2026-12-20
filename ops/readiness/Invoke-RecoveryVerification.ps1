param([string]$ManifestPath)
$ErrorActionPreference = 'Stop'
$root = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../..'))
Push-Location $root
try {
    & pwsh -NoProfile -File ops/recovery/Test-RecoveryEvidence.Tests.ps1
    if ($LASTEXITCODE -ne 0) { throw 'Recovery validator tests failed' }
    if ($ManifestPath) {
        & pwsh -NoProfile -File ops/recovery/Test-RecoveryEvidence.ps1 -ManifestPath $ManifestPath
        if ($LASTEXITCODE -ne 0) { throw 'Recovery submission rejected' }
    }
    Write-Output 'Recovery validator checks passed. Live restore evidence requires the full disposable campaign or authorized target exercise.'
} finally { Pop-Location }
