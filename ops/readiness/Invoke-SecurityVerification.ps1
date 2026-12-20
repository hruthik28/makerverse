param([string]$RedactedDirectory, [string]$ExpectedEnvironmentId)
$ErrorActionPreference = 'Stop'
$root = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../..'))
$checks = @(
    'ops/security/Test-RedactedSecurityConfiguration.Tests.ps1',
    'ops/security/Test-TargetSecurityEvidence.Tests.ps1',
    'ops/closure/Test-SecurityHandoff.Tests.ps1',
    'ops/recovery/Test-RecoveryEvidence.Tests.ps1'
)
Push-Location $root
try {
    foreach ($check in $checks) {
        & pwsh -NoProfile -File $check
        if ($LASTEXITCODE -ne 0) { throw "Security verification failed: $check" }
    }
    if ($RedactedDirectory) {
        if (-not $ExpectedEnvironmentId) { throw 'Expected environment identity required' }
        & pwsh -NoProfile -File ops/closure/Test-SecurityHandoff.ps1 -Directory $RedactedDirectory -ExpectedEnvironmentId $ExpectedEnvironmentId
        if ($LASTEXITCODE -ne 0) { throw 'Redacted submission rejected' }
    }
    Write-Output 'Offline security validators passed. Target assurance remains separately gated.'
} finally { Pop-Location }
