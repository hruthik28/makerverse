$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
. (Join-Path $PSScriptRoot 'E2ESafety.ps1')

function Assert-Case([bool] $condition, [string] $description) {
    if (-not $condition) { throw "E2E safety assertion failed: $description" }
}

Assert-Case (Test-LocalDockerEndpoint 'default' 'npipe:////./pipe/docker_engine') 'accept the local default Docker Desktop pipe'
Assert-Case (Test-LocalDockerEndpoint 'desktop-linux' 'npipe:////./pipe/dockerDesktopLinuxEngine') 'accept the local Linux Docker Desktop pipe'
Assert-Case (-not (Test-LocalDockerEndpoint 'default' 'tcp://remote.example:2376')) 'reject a remote default Docker endpoint'
Assert-Case (-not (Test-LocalDockerEndpoint 'custom' 'npipe:////./pipe/docker_engine')) 'reject an unapproved context name'
Assert-Case (-not (Test-LocalDockerEndpoint 'default' 'npipe:////./pipe/other-engine')) 'reject an unrecognized local pipe'
Assert-Case ((Get-DockerReadinessFailureKind 1 'Access is denied.') -ceq 'EndpointAccessDenied') 'classify named-pipe access denial'
Assert-Case ((Get-DockerReadinessFailureKind 1 'Cannot connect to the Docker daemon') -ceq 'EngineUnavailable') 'classify an unavailable engine'
Assert-Case ((Get-DockerReadinessFailureKind 1 'Internal Server Error for API route') -ceq 'TransientApiError') 'classify a transient Docker API failure'
Assert-Case ((Get-DockerReadinessFailureKind 1 'context deadline exceeded') -ceq 'TransientApiError') 'classify a bounded Docker API timeout'

$probeState = @{ Attempts = 0 }
$readinessInvoker = {
    param($contextName)
    $probeState.Attempts++
    if ($probeState.Attempts -lt 3) { return @{ ExitCode = 1; Output = 'Internal Server Error' } }
    return @{ ExitCode = 0; Output = 'Docker Engine ready' }
}.GetNewClosure()
$noSleep = { param($seconds) }
$readinessResult = Wait-ForLocalDockerEngine 'default' 'npipe:////./pipe/docker_engine' $readinessInvoker $noSleep
Assert-Case ($readinessResult.Attempts -eq 3 -and $probeState.Attempts -eq 3) 'retry transient API failures and stop when the allowlisted engine is ready'

$engineState = @{ Attempts = 0 }
$engineInvoker = {
    param($contextName)
    $engineState.Attempts++
    if ($engineState.Attempts -lt 2) { return @{ ExitCode = 1; Output = 'Cannot connect to the Docker daemon' } }
    return @{ ExitCode = 0; Output = 'Docker Engine ready' }
}.GetNewClosure()
$engineReadiness = Wait-ForLocalDockerEngine 'default' 'npipe:////./pipe/docker_engine' $engineInvoker $noSleep
Assert-Case ($engineReadiness.Attempts -eq 2 -and $engineState.Attempts -eq 2) 'retry an unavailable engine before readiness succeeds'

$rejectedState = @{ Attempts = 0 }
$rejectedInvoker = { param($contextName) $rejectedState.Attempts++; return @{ ExitCode = 0; Output = '' } }.GetNewClosure()
$endpointRejected = $false
try { Wait-ForLocalDockerEngine 'default' 'tcp://remote.example:2376' $rejectedInvoker $noSleep | Out-Null }
catch { $endpointRejected = $_.Exception.Message -match 'endpoint rejected' }
Assert-Case ($endpointRejected -and $rejectedState.Attempts -eq 0) 'reject an unrecognized endpoint before probing or resource creation'

$exhaustedInvoker = { param($contextName) return @{ ExitCode = 1; Output = 'Access is denied.' } }
$accessDenied = $false
try { Wait-ForLocalDockerEngine 'default' 'npipe:////./pipe/docker_engine' $exhaustedInvoker $noSleep 2 0 | Out-Null }
catch { $accessDenied = $_.Exception.Message -match 'EndpointAccessDenied' -and $_.Exception.Message -match 'Restart Docker Desktop' }
Assert-Case $accessDenied 'report actionable endpoint access denial after bounded retries'

Assert-Case (Test-DisposableVolumeOwnership 0 'makerverse-e2e-run1' 'makerverse-e2e-run1') 'allow cleanup of a positively owned test volume'
Assert-Case (-not (Test-DisposableVolumeOwnership 0 'makerverse-other' 'makerverse-e2e-run1')) 'retain a volume owned by another Compose project'
Assert-Case (-not (Test-DisposableVolumeOwnership 1 '' 'makerverse-e2e-run1')) 'retain a volume when inspect reports it missing'
Assert-Case (-not (Test-DisposableVolumeOwnership 2 'permission denied' 'makerverse-e2e-run1')) 'retain a volume when inspection is indeterminate'
Assert-Case ((Get-VolumeCleanupExitCode 0 'makerverse-e2e-run1' 'makerverse-e2e-run1' 0) -eq 0) 'preserve success when owned-volume cleanup can proceed'
Assert-Case ((Get-VolumeCleanupExitCode 0 'makerverse-other' 'makerverse-e2e-run1' 0) -ne 0) 'fail when cleanup ownership does not match'
Assert-Case ((Get-VolumeCleanupExitCode 2 'permission denied' 'makerverse-e2e-run1' 0) -ne 0) 'fail when cleanup ownership cannot be verified'

$ownedVolumeJson = '[{"Labels":{"com.docker.compose.project":"makerverse-e2e-run1"}}]'
Assert-Case ((Get-DisposableVolumeProjectFromInspectJson 0 $ownedVolumeJson) -ceq 'makerverse-e2e-run1') 'read the owner from Docker inspect JSON'
Assert-Case ((Get-DisposableVolumeProjectFromInspectJson 0 '[{"Labels":{"com.docker.compose.project":"makerverse-other"}}]') -ceq 'makerverse-other') 'preserve a different volume owner from Docker inspect JSON'
Assert-Case ((Get-DisposableVolumeProjectFromInspectJson 1 $ownedVolumeJson) -ceq '') 'ignore inspect output when Docker reports failure'
Assert-Case ((Get-DisposableVolumeProjectFromInspectJson 0 'not-json') -ceq '') 'retain safely when inspect output is malformed'

$diagnosticText = Protect-E2EDiagnosticText 'migration failed with password=hunter2 and key=abc123' @('hunter2', 'abc123')
Assert-Case ($diagnosticText -ceq 'migration failed with password=[REDACTED] and key=[REDACTED]') 'redact known runner secrets from diagnostics'
Assert-Case ((Protect-E2EDiagnosticText 'no credentials here' @()) -ceq 'no credentials here') 'preserve non-secret diagnostic detail'

$runnerPath = Join-Path $PSScriptRoot 'test-e2e.ps1'
$runnerSource = Get-Content -LiteralPath $runnerPath -Raw
$failurePath = [regex]::Match($runnerSource, '(?s)\} catch \{\s*\$originalFailure\s*=.*?Write-StartupDiagnostics.*?\}\s*\} finally \{')
Assert-Case ($failurePath.Success) 'capture startup diagnostics in the failure path before cleanup'
Assert-Case ($runnerSource.Contains("label=com.docker.compose.project=`$projectName") -and $runnerSource.Contains("label=com.docker.compose.service=`$service")) 'scope diagnostic lookup to the unique Compose project and named service'
Assert-Case ($runnerSource.Contains('logs --timestamps') -and $runnerSource.Contains("inspect --format '{{.State.Status}}|{{.State.ExitCode}}'")) 'capture read-only logs and exit status'
Assert-Case ($runnerSource.Contains('Wait-ForLocalDockerEngine') -and $runnerSource.IndexOf('Resolve-LocalDockerContextArgs') -lt $runnerSource.IndexOf('compose --project-name')) 'complete bounded Docker readiness before Compose resource creation'
Assert-Case ($runnerSource.Contains('WaitForExit(5000)') -and $runnerSource.Contains('readiness probe timed out after five seconds')) 'bound each Docker readiness probe to five seconds'

Write-Output 'E2E safety checks passed: local Docker endpoint allowlist and conservative volume ownership cleanup.'
