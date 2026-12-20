param([Parameter(Mandatory)][string]$OutputDirectory, [switch]$OperationalProbes)
$ErrorActionPreference = 'Stop'
$root = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../..'))
$output = [IO.Path]::GetFullPath($OutputDirectory)
if (-not $output.StartsWith((Join-Path $root '.local') + [IO.Path]::DirectorySeparatorChar, [StringComparison]::OrdinalIgnoreCase)) {
    throw 'Output must be inside the repository .local directory.'
}
if (Test-Path -LiteralPath $output) { throw 'Output directory already exists.' }
New-Item -ItemType Directory -Path $output | Out-Null
$identity = & (Join-Path $PSScriptRoot 'Get-SourceEvidenceIdentity.ps1') -Root $root
$start = [DateTime]::UtcNow.ToString('o')
Push-Location $root
try {
    if ($OperationalProbes) {
        & powershell -NoProfile -ExecutionPolicy Bypass -File frontend/scripts/test-e2e.ps1 -OperationalProbes *> (Join-Path $output 'regression.log')
    } else {
        & powershell -NoProfile -ExecutionPolicy Bypass -File frontend/scripts/test-e2e.ps1 *> (Join-Path $output 'regression.log')
    }
    $code = $LASTEXITCODE
} finally { Pop-Location }
$record = [ordered]@{ command = 'powershell -NoProfile -ExecutionPolicy Bypass -File frontend/scripts/test-e2e.ps1'
    startUtc = $start; endUtc = [DateTime]::UtcNow.ToString('o'); exitCode = $code
    sourceIdentityBeforeRun = $identity
    sourceIdentityAfterRun = (& (Join-Path $PSScriptRoot 'Get-SourceEvidenceIdentity.ps1') -Root $root)
    logSha256 = (Get-FileHash -LiteralPath (Join-Path $output 'regression.log') -Algorithm SHA256).Hash }
if ($OperationalProbes) { $record.command += ' -OperationalProbes' }
$record | ConvertTo-Json | Set-Content -Encoding utf8 (Join-Path $output 'run.json')
Write-Output "Regression exit=$code; evidence=$output"
exit $code
