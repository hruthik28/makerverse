function Test-LocalDockerEndpoint([string] $contextName, [string] $endpoint) {
    $supported = @{
        'default' = 'npipe:////./pipe/docker_engine'
        'desktop-linux' = 'npipe:////./pipe/dockerDesktopLinuxEngine'
    }
    return $supported.ContainsKey($contextName) -and $endpoint.Trim() -ceq $supported[$contextName]
}

function Get-DockerReadinessFailureKind([int] $exitCode, [string] $output) {
    if ($exitCode -eq 0) { return 'Ready' }
    if ($output -match '(?i)access is denied|permission denied|requested access to the resource is denied') { return 'EndpointAccessDenied' }
    if ($output -match '(?i)cannot connect to the docker daemon|is the docker daemon running|the system cannot find the file specified|pipe has been ended|no such file or directory') { return 'EngineUnavailable' }
    if ($output -match '(?i)internal server error|\bHTTP\s*5\d\d\b|\b5\d\d\s+server error|connection reset|unexpected EOF|EOF while|response status code.*5\d\d|context deadline exceeded|request timed out|readiness probe timed out') { return 'TransientApiError' }
    return 'DockerCommandFailure'
}

function Wait-ForLocalDockerEngine(
    [string] $contextName,
    [string] $endpoint,
    [scriptblock] $dockerInfoInvoker,
    [scriptblock] $sleepInvoker = { param($seconds) Start-Sleep -Seconds $seconds },
    [int] $maxAttempts = 6,
    [int] $delaySeconds = 2
) {
    if (-not (Test-LocalDockerEndpoint $contextName $endpoint)) {
        throw "Docker endpoint rejected: context '$contextName' is not mapped to an allowlisted local Docker Desktop endpoint. No readiness probe or resource creation was attempted."
    }
    if ($maxAttempts -lt 1 -or $maxAttempts -gt 6 -or $delaySeconds -lt 0 -or $delaySeconds -gt 2) {
        throw 'Docker readiness retry settings exceed the fixed safety bound of six attempts and two seconds between attempts.'
    }

    $lastKind = 'EngineUnavailable'
    for ($attempt = 1; $attempt -le $maxAttempts; $attempt++) {
        $result = & $dockerInfoInvoker $contextName
        $output = [string] $result.Output
        $lastKind = Get-DockerReadinessFailureKind ([int] $result.ExitCode) $output
        if ($lastKind -eq 'Ready') {
            return @{ ContextName = $contextName; Attempts = $attempt }
        }
        if ($lastKind -eq 'DockerCommandFailure') {
            throw "Docker readiness failed with an unclassified CLI error on allowlisted context '$contextName' (attempt $attempt/$maxAttempts). Check the local Docker CLI/context configuration. Raw daemon output is withheld."
        }
        if ($attempt -lt $maxAttempts) { & $sleepInvoker $delaySeconds }
    }

    switch ($lastKind) {
        'EndpointAccessDenied' { $action = 'Docker Desktop pipe access was denied. Restart Docker Desktop and confirm the current Windows user can access its named pipe.' }
        'EngineUnavailable' { $action = 'The local Docker Desktop engine is unavailable. Start or restart Docker Desktop and wait for its engine to become ready.' }
        'TransientApiError' { $action = 'The local Docker Engine returned transient API errors. Restart Docker Desktop and retry after it is healthy.' }
        default { $action = 'Check Docker Desktop and retry.' }
    }
    $maximumSeconds = ($maxAttempts * 6) + (($maxAttempts - 1) * $delaySeconds)
    throw "Docker readiness failed: $lastKind after $maxAttempts attempts over at most $maximumSeconds seconds (five-second probe timeout, one-second process-stop bound; $delaySeconds-second delay). $action No Compose resources were created."
}

function Test-DisposableVolumeOwnership([int] $inspectExitCode, [string] $reportedProject, [string] $expectedProject) {
    return $inspectExitCode -eq 0 -and $reportedProject.Trim() -ceq $expectedProject
}

function Get-VolumeCleanupExitCode([int] $inspectExitCode, [string] $reportedProject, [string] $expectedProject, [int] $currentExitCode) {
    if (Test-DisposableVolumeOwnership $inspectExitCode $reportedProject $expectedProject) { return $currentExitCode }
    return 1
}

function Get-DisposableVolumeProjectFromInspectJson([int] $inspectExitCode, [string] $inspectJson) {
    if ($inspectExitCode -ne 0) { return '' }
    try {
        $volumeDetails = @($inspectJson | ConvertFrom-Json)
        if ($volumeDetails.Count -ne 1 -or $null -eq $volumeDetails[0].Labels) { return '' }
        return [string] $volumeDetails[0].Labels.'com.docker.compose.project'
    } catch {
        return ''
    }
}

function Protect-E2EDiagnosticText([string] $text, [string[]] $secretValues) {
    if ($null -eq $text) { return '' }
    foreach ($secretValue in $secretValues) {
        if (-not [string]::IsNullOrEmpty($secretValue)) {
            $text = $text.Replace($secretValue, '[REDACTED]')
        }
    }
    return $text
}
