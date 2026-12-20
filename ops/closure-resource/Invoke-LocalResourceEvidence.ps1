param([Parameter(Mandatory)][string]$OutputDirectory, [ValidateRange(2, 5)][int]$Repetitions = 2,
      [ValidateRange(1, 600)][int]$TimeoutSeconds = 180, [ValidateRange(512, 4096)][int]$MemoryMiB = 1024,
      [string]$ImageId = 'sha256:3f316fcc5d73963c2ceb774b0656220602228b07891b445d7b35a1ce1fc4132d')
$ErrorActionPreference = 'Stop'
$root = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../..'))
$output = [IO.Path]::GetFullPath($OutputDirectory)
if (-not $output.StartsWith((Join-Path $root '.local') + [IO.Path]::DirectorySeparatorChar, [StringComparison]::OrdinalIgnoreCase) -or (Test-Path -LiteralPath $output)) {
    throw 'Use a new output directory inside .local'
}
New-Item -ItemType Directory -Path $output | Out-Null
if ($ImageId -cnotmatch '^sha256:[0-9a-f]{64}$') { throw 'Use a locally approved immutable image ID.' }
$image = $ImageId
. (Join-Path $root 'frontend/scripts/E2ESafety.ps1')
$context = (& docker context show).Trim()
$endpoint = (& docker --context $context context inspect $context | ConvertFrom-Json)[0].Endpoints.docker.Host
if (-not (Test-LocalDockerEndpoint $context $endpoint)) { throw 'Local Docker endpoint required' }
$runId = [Guid]::NewGuid().ToString('N')
$argsList = @('--context',$context,'run','--rm','--pull=never','--label',"makerverse.resource-run=$runId",'--memory',"${MemoryMiB}m",
    '--env',"MAKERVERSE_MEASUREMENT_TIMEOUT_SECONDS=$TimeoutSeconds")
foreach ($pair in @(
    @('backend/src','/source/backend/src'), @('backend/pom.xml','/source/backend/pom.xml'),
    @('ops/measure-brick-export-memory.sh','/source/ops/measure-brick-export-memory.sh'),
    @('ops/measure-brick-export-memory.Tests.sh','/source/ops/measure-brick-export-memory.Tests.sh'),
    @('ops/closure-resource/run-local-linux.sh','/source/ops/closure-resource/run-local-linux.sh')
)) {
    $argsList += @('--mount', "type=bind,source=$(Join-Path $root $pair[0]),target=$($pair[1]),readonly")
}
$argsList += @('--entrypoint','/bin/sh',$image,'/source/ops/closure-resource/run-local-linux.sh',"$Repetitions")
$start = [DateTime]::UtcNow.ToString('o')
& docker @argsList *> (Join-Path $output 'resource.log')
$code = $LASTEXITCODE
$remaining = @(& docker --context $context ps -aq --filter "label=makerverse.resource-run=$runId")
$cleanupVerified = $LASTEXITCODE -eq 0 -and $remaining.Count -eq 0
if (-not $cleanupVerified) { $code = 1 }
$record = [ordered]@{ command = @('docker') + $argsList; startUtc = $start; endUtc = [DateTime]::UtcNow.ToString('o')
    exitCode = $code; imageId = $image; memoryLimitBytes = ([long]$MemoryMiB * 1048576); scope = 'local-disposable'
    runId = $runId; repetitions = $Repetitions; timeoutSeconds = $TimeoutSeconds; cleanupVerified = $cleanupVerified
    logSha256 = (Get-FileHash -LiteralPath (Join-Path $output 'resource.log') -Algorithm SHA256).Hash }
$record | ConvertTo-Json -Depth 5 | Set-Content -Encoding utf8 (Join-Path $output 'run.json')
exit $code
