param([ValidateRange(2,5)][int]$Repetitions = 2, [ValidateRange(1,600)][int]$MeasurementTimeout = 180,
      [ValidateRange(512,4096)][int]$MemoryMiB = 1024, [string]$ResumeRegression)
$ErrorActionPreference = 'Stop'
$root = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../..'))
$arguments = @('-B', (Join-Path $PSScriptRoot 'run_campaign.py'), '--repetitions', "$Repetitions",
    '--measurement-timeout', "$MeasurementTimeout", '--memory-mib', "$MemoryMiB")
if ($ResumeRegression) { $arguments += @('--resume-regression', $ResumeRegression) }
Push-Location $root
try {
    & python @arguments
    $code = $LASTEXITCODE
} finally { Pop-Location }
exit $code
