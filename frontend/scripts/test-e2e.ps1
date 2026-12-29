param(
    [ValidateSet('PaperProjectPersistencePostgresIntegrationTest', 'PaperProjectHttpPostgresIntegrationTest', 'CoreSchemaPostgresIntegrationTest', 'PostgresMigrationUpgradeIntegrationTest', 'AuthSessionPostgresHttpIntegrationTest', 'EmailOutboxMailpitPostgresIntegrationTest', 'IdentityRetentionPostgresIntegrationTest', 'EncryptionKeyRotationPostgresIntegrationTest', 'BookCalculationPostgresHttpIntegrationTest', 'BookSavedWorkflowPostgresHttpIntegrationTest', 'BrickCalculationPostgresHttpIntegrationTest', 'CursorNoncePostgresIntegrationTest', 'CursorProjectListingPostgresIntegrationTest')]
    [string] $BackendTestFilter,
    [switch] $RunBrowserTests,
    [switch] $BrowserOnly,
    [ValidateSet('shared-project.spec.ts', 'paper-calculation.spec.ts')]
    [string] $BrowserTestFilter,
    [switch] $OperationalProbes,
    [string] $LoadProbeOutput
)

function Invoke-DisposableLoadProbe {
        if ($LoadProbeOutput) {
            $root = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../..'))
            $output = [IO.Path]::GetFullPath($LoadProbeOutput)
            if (-not $output.StartsWith((Join-Path $root '.local') + [IO.Path]::DirectorySeparatorChar, [StringComparison]::OrdinalIgnoreCase) -or
                (Test-Path -LiteralPath $output)) { throw 'Load output must be a new file under .local.' }
            foreach ($service in @('app', 'mailpit')) {
                $ids = @(& docker @dockerContextArgs compose --profile tests --project-name $projectName --file $composeFile ps --quiet $service)
                if ($LASTEXITCODE -ne 0 -or $ids.Count -ne 1) { throw 'Disposable load service unavailable.' }
                $label = & docker @dockerContextArgs inspect --format '{{index .Config.Labels "com.docker.compose.project"}}' $ids[0]
                if ($LASTEXITCODE -ne 0 -or $label -cne $projectName) { throw 'Disposable load service ownership mismatch.' }
            }
            & python -B (Join-Path $root 'ops/acceptance/load_workflows.py') --confirm-disposable --duration 30 --output $output
            if ($LASTEXITCODE -ne 0) { throw 'Disposable 25-user workflow probe failed.' }
        }

}

$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
. (Join-Path $PSScriptRoot 'E2ESafety.ps1')

if ($RunBrowserTests -and -not $BackendTestFilter) {
    throw 'The focused browser stage requires a named backend test filter.'
}

& powershell -NoProfile -ExecutionPolicy Bypass -File (Join-Path $PSScriptRoot 'test-e2e-safety.ps1')
if ($LASTEXITCODE -ne 0) { throw 'E2E safety regression checks failed.' }
& powershell -NoProfile -ExecutionPolicy Bypass -File (Join-Path $PSScriptRoot 'test-build-context.ps1')
if ($LASTEXITCODE -ne 0) { throw 'Frontend build context regression check failed.' }

function New-SecretHex([int] $bytes) {
    $buffer = [byte[]]::new($bytes)
    $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    try { $rng.GetBytes($buffer) } finally { $rng.Dispose() }
    return [BitConverter]::ToString($buffer).Replace('-', '').ToLowerInvariant()
}

function New-SecretBase64([int] $bytes) {
    $buffer = [byte[]]::new($bytes)
    $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    try { $rng.GetBytes($buffer) } finally { $rng.Dispose() }
    return [Convert]::ToBase64String($buffer)
}

function Resolve-LocalDockerContextArgs {
    $contextName = @(& docker context show 2>$null)
    if ($LASTEXITCODE -ne 0 -or $contextName.Count -ne 1) {
        throw 'Docker readiness failed: could not determine the configured Docker context. No Compose resources were created.'
    }
    $contextName = ([string] $contextName[0]).Trim()
    $contextJson = @(& docker context inspect $contextName 2>$null)
    if ($LASTEXITCODE -ne 0) {
        throw "Docker endpoint rejected: configured context '$contextName' could not be inspected. No Compose resources were created."
    }
    try {
        $contextInfo = ($contextJson | Out-String) | ConvertFrom-Json
        $endpoint = [string] $contextInfo[0].Endpoints.docker.Host
    } catch {
        throw "Docker endpoint rejected: configured context '$contextName' has invalid endpoint metadata. No Compose resources were created."
    }
    $readiness = Wait-ForLocalDockerEngine $contextName $endpoint {
        param($selectedContext)
        # Each CLI call is capped at five seconds and process stop waits at most
        # one additional second; six attempts plus delays keep preflight below 46 seconds.
        $dockerPath = (Get-Command docker.exe -CommandType Application -ErrorAction Stop).Source
        $startInfo = New-Object System.Diagnostics.ProcessStartInfo
        $startInfo.FileName = $dockerPath
        $startInfo.Arguments = "--context $selectedContext info"
        $startInfo.UseShellExecute = $false
        $startInfo.CreateNoWindow = $true
        $startInfo.RedirectStandardOutput = $true
        $startInfo.RedirectStandardError = $true
        $process = New-Object System.Diagnostics.Process
        $process.StartInfo = $startInfo
        try {
            [void] $process.Start()
            $stdoutTask = $process.StandardOutput.ReadToEndAsync()
            $stderrTask = $process.StandardError.ReadToEndAsync()
            if (-not $process.WaitForExit(5000)) {
                try { $process.Kill() } catch { }
                [void] $process.WaitForExit(1000)
                return @{ ExitCode = 124; Output = 'Docker readiness probe timed out after five seconds.' }
            }
            $output = $stdoutTask.Result + [Environment]::NewLine + $stderrTask.Result
            return @{ ExitCode = $process.ExitCode; Output = $output }
        } finally {
            $process.Dispose()
        }
    }
    return @('--context', $readiness.ContextName)
}

function Get-DiagnosticSecretValues {
    $values = @()
    foreach ($name in $secretNames) {
        $value = [Environment]::GetEnvironmentVariable($name, 'Process')
        if (-not [string]::IsNullOrEmpty($value)) { $values += $value }
    }
    return $values
}

function Write-StartupDiagnostics {
    $services = @('app', 'migrate', 'reconcile-roles')
    $secretValuesForDiagnostics = @(Get-DiagnosticSecretValues)
    foreach ($service in $services) {
        try {
            $containerIds = @(& docker @dockerContextArgs ps --all `
                --filter "label=com.docker.compose.project=$projectName" `
                --filter "label=com.docker.compose.service=$service" `
                --format '{{.ID}}' 2>&1)
            $listExitCode = $LASTEXITCODE
            if ($listExitCode -ne 0) {
                $detail = Protect-E2EDiagnosticText (($containerIds | Out-String).Trim()) $secretValuesForDiagnostics
                [Console]::Error.WriteLine("Startup diagnostics: could not list this run's $service container (docker exit $listExitCode). $detail")
                continue
            }
            $containerIds = @($containerIds | ForEach-Object { ([string] $_).Trim() } | Where-Object { $_ -match '^[0-9a-f]{12,64}$' })
            if ($containerIds.Count -eq 0) {
                [Console]::Error.WriteLine("Startup diagnostics: no retained $service container was found for this disposable project.")
                continue
            }

            foreach ($containerId in $containerIds) {
                $state = @(& docker @dockerContextArgs inspect --format '{{.State.Status}}|{{.State.ExitCode}}' $containerId 2>&1)
                $stateExitCode = $LASTEXITCODE
                if ($stateExitCode -eq 0 -and $state.Count -gt 0) {
                    [Console]::Error.WriteLine("Startup diagnostics: $service container state/status and exit code: $($state -join ' ')")
                } else {
                    [Console]::Error.WriteLine("Startup diagnostics: $service container status unavailable (docker exit $stateExitCode).")
                }

                $logs = @(& docker @dockerContextArgs logs --timestamps $containerId 2>&1)
                $logsExitCode = $LASTEXITCODE
                if ($logsExitCode -ne 0) {
                    $detail = Protect-E2EDiagnosticText (($logs | Out-String).Trim()) $secretValuesForDiagnostics
                    [Console]::Error.WriteLine("Startup diagnostics: $service logs unavailable (docker exit $logsExitCode). $detail")
                } elseif ($logs.Count -eq 0) {
                    [Console]::Error.WriteLine("Startup diagnostics: $service container produced no logs.")
                } else {
                    [Console]::Error.WriteLine("--- disposable $service container logs (read-only) ---")
                    $safeLogs = Protect-E2EDiagnosticText (($logs | Out-String).TrimEnd()) $secretValuesForDiagnostics
                    [Console]::Error.WriteLine($safeLogs)
                    [Console]::Error.WriteLine("--- end $service container logs ---")
                }
            }
        } catch {
            $detail = Protect-E2EDiagnosticText $_.Exception.Message $secretValuesForDiagnostics
            [Console]::Error.WriteLine("Startup diagnostics: failed to capture $service diagnostics; preserving the original runner failure. $detail")
        }
    }
}

$composeFile = [System.IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..\..\compose.yaml'))
$projectName = 'makerverse-e2e-' + [guid]::NewGuid().ToString('N')
$volumeName = "${projectName}_makerverse-db"
$dockerContextArgs = @()
$secretNames = @(
    'MAKERVERSE_DB_ADMIN_PASSWORD',
    'MAKERVERSE_DATABASE_PASSWORD',
    'MAKERVERSE_MIGRATION_DATABASE_PASSWORD',
    'MAKERVERSE_RATE_LIMIT_HMAC_KEY',
    'MAKERVERSE_TEST_CSRF_KEY',
    'MAKERVERSE_TEST_RATE_LIMIT_KEY',
    'MAKERVERSE_TEST_OUTBOX_KEY',
    'MAKERVERSE_TEST_CURSOR_KEY',
    'MAKERVERSE_CSRF_KEY_ID',
    'MAKERVERSE_CSRF_KEY',
    'MAKERVERSE_CSRF_DECRYPTION_KEYS',
    'MAKERVERSE_EMAIL_OUTBOX_KEY_ID',
    'MAKERVERSE_EMAIL_OUTBOX_KEY',
    'MAKERVERSE_EMAIL_OUTBOX_DECRYPTION_KEYS'
)
$previousSecrets = @{}
$previousApiTarget = [Environment]::GetEnvironmentVariable('MAKERVERSE_API_TARGET', 'Process')
$previousEmailDispatchEnabled = [Environment]::GetEnvironmentVariable('MAKERVERSE_EMAIL_DISPATCH_ENABLED', 'Process')
$previousRateLimitSource = [Environment]::GetEnvironmentVariable('MAKERVERSE_RATE_LIMIT_SOURCE_PER_MINUTE', 'Process')
$previousBookPersistenceEnabled = [Environment]::GetEnvironmentVariable('MAKERVERSE_BOOK_PERSISTENCE_ENABLED', 'Process')
$previousBookExportEnabled = [Environment]::GetEnvironmentVariable('MAKERVERSE_BOOK_EXPORT_ENABLED', 'Process')
$previousBookCalculationEnabled = [Environment]::GetEnvironmentVariable('MAKERVERSE_BOOK_CALCULATION_ENABLED', 'Process')
$previousBrickCalculationEnabled = [Environment]::GetEnvironmentVariable('MAKERVERSE_BRICK_CALCULATION_ENABLED', 'Process')
$previousBrickPersistenceEnabled = [Environment]::GetEnvironmentVariable('MAKERVERSE_BRICK_PERSISTENCE_ENABLED', 'Process')
$previousBrickRevisionHistoryEnabled = [Environment]::GetEnvironmentVariable('MAKERVERSE_BRICK_REVISION_HISTORY_ENABLED', 'Process')
$previousBrickSavedExportEnabled = [Environment]::GetEnvironmentVariable('MAKERVERSE_BRICK_SAVED_EXPORT_ENABLED', 'Process')
$previousBrickSavedExportUiEnabled = [Environment]::GetEnvironmentVariable('MAKERVERSE_BRICK_SAVED_EXPORT_UI_ENABLED', 'Process')
$previousCursorEnabled = [Environment]::GetEnvironmentVariable('MAKERVERSE_CURSOR_ENABLED', 'Process')
$previousCursorListingEnabled = [Environment]::GetEnvironmentVariable('MAKERVERSE_CURSOR_LISTING_ENABLED', 'Process')
$previousProjectListingUiEnabled = [Environment]::GetEnvironmentVariable('MAKERVERSE_PROJECT_LISTING_UI_ENABLED', 'Process')
$previousProjectListingTestPageSize = [Environment]::GetEnvironmentVariable('MAKERVERSE_PROJECT_LISTING_TEST_PAGE_SIZE', 'Process')
$previousProjectShellCreationEnabled = [Environment]::GetEnvironmentVariable('MAKERVERSE_PROJECT_SHELL_CREATION_ENABLED', 'Process')
$previousProjectDetailEnabled = [Environment]::GetEnvironmentVariable('MAKERVERSE_PROJECT_DETAIL_ENABLED', 'Process')
$previousProjectRenameEnabled = [Environment]::GetEnvironmentVariable('MAKERVERSE_PROJECT_RENAME_ENABLED', 'Process')
$previousPaperIntegrationEnabled = [Environment]::GetEnvironmentVariable('MAKERVERSE_PAPER_INTEGRATION_ENABLED', 'Process')
$previousCursorKeyId = [Environment]::GetEnvironmentVariable('MAKERVERSE_CURSOR_ACTIVE_KEY_ID', 'Process')
$previousCursorKey = [Environment]::GetEnvironmentVariable('MAKERVERSE_CURSOR_ACTIVE_KEY_BASE64', 'Process')
$previousCursorKeyCreatedAt = [Environment]::GetEnvironmentVariable('MAKERVERSE_CURSOR_ACTIVE_KEY_CREATED_AT', 'Process')
$previousCursorLineage = [Environment]::GetEnvironmentVariable('MAKERVERSE_CURSOR_CLOCK_LINEAGE_ID', 'Process')
$previousCursorEpoch = [Environment]::GetEnvironmentVariable('MAKERVERSE_CURSOR_CLOCK_AUTHORITY_EPOCH', 'Process')
$previousE2EProject = [Environment]::GetEnvironmentVariable('MAKERVERSE_E2E_PROJECT', 'Process')
$previousDisposableDatabaseFlag = [Environment]::GetEnvironmentVariable('MAKERVERSE_TEST_DISPOSABLE_DATABASES', 'Process')
$previousDisposableSpringProfiles = [Environment]::GetEnvironmentVariable('MAKERVERSE_SPRING_PROFILES_ACTIVE', 'Process')
$previousAppOrigin = [Environment]::GetEnvironmentVariable('MAKERVERSE_APP_ORIGIN', 'Process')
$previousPublicOrigin = [Environment]::GetEnvironmentVariable('MAKERVERSE_PUBLIC_ORIGIN', 'Process')
$previousEmailFrom = [Environment]::GetEnvironmentVariable('MAKERVERSE_EMAIL_FROM', 'Process')
# This setting applies only to this unique disposable E2E Compose project.
[Environment]::SetEnvironmentVariable('MAKERVERSE_EMAIL_DISPATCH_ENABLED', 'false', 'Process')
# The isolated browser suite shares one source address across many accounts.
[Environment]::SetEnvironmentVariable('MAKERVERSE_RATE_LIMIT_SOURCE_PER_MINUTE', '1000', 'Process')
[Environment]::SetEnvironmentVariable('MAKERVERSE_BOOK_CALCULATION_ENABLED', 'true', 'Process')
[Environment]::SetEnvironmentVariable('MAKERVERSE_BOOK_PERSISTENCE_ENABLED', 'true', 'Process')
[Environment]::SetEnvironmentVariable('MAKERVERSE_BOOK_EXPORT_ENABLED', 'true', 'Process')
[Environment]::SetEnvironmentVariable('MAKERVERSE_BRICK_CALCULATION_ENABLED', 'true', 'Process')
[Environment]::SetEnvironmentVariable('MAKERVERSE_BRICK_PERSISTENCE_ENABLED', 'true', 'Process')
[Environment]::SetEnvironmentVariable('MAKERVERSE_BRICK_REVISION_HISTORY_ENABLED', 'false', 'Process')
[Environment]::SetEnvironmentVariable('MAKERVERSE_BRICK_SAVED_EXPORT_ENABLED', 'false', 'Process')
[Environment]::SetEnvironmentVariable('MAKERVERSE_BRICK_SAVED_EXPORT_UI_ENABLED', 'false', 'Process')
[Environment]::SetEnvironmentVariable('MAKERVERSE_CURSOR_ENABLED', 'false', 'Process')
[Environment]::SetEnvironmentVariable('MAKERVERSE_CURSOR_LISTING_ENABLED', 'false', 'Process')
[Environment]::SetEnvironmentVariable('MAKERVERSE_PROJECT_LISTING_UI_ENABLED', 'false', 'Process')
[Environment]::SetEnvironmentVariable('MAKERVERSE_PROJECT_SHELL_CREATION_ENABLED', 'false', 'Process')
[Environment]::SetEnvironmentVariable('MAKERVERSE_PROJECT_DETAIL_ENABLED', 'false', 'Process')
[Environment]::SetEnvironmentVariable('MAKERVERSE_PROJECT_RENAME_ENABLED', 'false', 'Process')
[Environment]::SetEnvironmentVariable('MAKERVERSE_PAPER_INTEGRATION_ENABLED', 'false', 'Process')
[Environment]::SetEnvironmentVariable('MAKERVERSE_PROJECT_LISTING_TEST_PAGE_SIZE', $null, 'Process')
[Environment]::SetEnvironmentVariable('MAKERVERSE_CURSOR_ACTIVE_KEY_ID', 'e2e-cursor-v1', 'Process')
[Environment]::SetEnvironmentVariable('MAKERVERSE_CURSOR_ACTIVE_KEY_CREATED_AT', [DateTimeOffset]::UtcNow.AddDays(-1).ToString('yyyy-MM-ddTHH:mm:ssZ'), 'Process')
[Environment]::SetEnvironmentVariable('MAKERVERSE_CURSOR_CLOCK_LINEAGE_ID', [guid]::NewGuid().ToString(), 'Process')
[Environment]::SetEnvironmentVariable('MAKERVERSE_CURSOR_CLOCK_AUTHORITY_EPOCH', [guid]::NewGuid().ToString(), 'Process')
[Environment]::SetEnvironmentVariable('MAKERVERSE_E2E_PROJECT', $projectName, 'Process')
[Environment]::SetEnvironmentVariable('MAKERVERSE_TEST_DISPOSABLE_DATABASES', 'true', 'Process')
[Environment]::SetEnvironmentVariable('MAKERVERSE_SPRING_PROFILES_ACTIVE', 'makerverse-disposable-e2e', 'Process')
[Environment]::SetEnvironmentVariable('MAKERVERSE_APP_ORIGIN', 'http://127.0.0.1:5173', 'Process')
[Environment]::SetEnvironmentVariable('MAKERVERSE_PUBLIC_ORIGIN', 'https://mailpit-test.makerverse.invalid', 'Process')
[Environment]::SetEnvironmentVariable('MAKERVERSE_EMAIL_FROM', 'no-reply@makerverse.invalid', 'Process')
foreach ($name in $secretNames) {
    $previousSecrets[$name] = [Environment]::GetEnvironmentVariable($name, 'Process')
    $value = if ($name -like '*DECRYPTION_KEYS') { '' }
             elseif ($name -like '*_KEY') { New-SecretBase64 32 }
             else { New-SecretHex 32 }
    [Environment]::SetEnvironmentVariable($name, $value, 'Process')
}
# Backend integration contexts persist ciphertext under these fixed test IDs.
# Keep the disposable app on the matching test-only key ring so its startup
# validator can decrypt retained rows after the test suite; this does not alter
# the fail-closed validator or any production key configuration.
[Environment]::SetEnvironmentVariable('MAKERVERSE_CSRF_KEY_ID', 'integration-v1', 'Process')
[Environment]::SetEnvironmentVariable('MAKERVERSE_CSRF_KEY', [Environment]::GetEnvironmentVariable('MAKERVERSE_TEST_CSRF_KEY', 'Process'), 'Process')
[Environment]::SetEnvironmentVariable('MAKERVERSE_EMAIL_OUTBOX_KEY_ID', 'integration-outbox-v1', 'Process')
[Environment]::SetEnvironmentVariable('MAKERVERSE_EMAIL_OUTBOX_KEY', [Environment]::GetEnvironmentVariable('MAKERVERSE_TEST_OUTBOX_KEY', 'Process'), 'Process')
[Environment]::SetEnvironmentVariable('MAKERVERSE_CURSOR_ACTIVE_KEY_BASE64', [Environment]::GetEnvironmentVariable('MAKERVERSE_TEST_CURSOR_KEY', 'Process'), 'Process')

$composeStarted = $false
$exitCode = 1
try {
    # Resolve and pin a known local Docker Desktop named pipe before any build
    # context, temporary credentials, or project data can be sent to a daemon.
    $dockerContextArgs = Resolve-LocalDockerContextArgs
    # Mark the unique project as owned before `up`: Compose may create its network
    # or volume and then fail partway through startup.
    $composeStarted = $true
    & docker @dockerContextArgs compose --profile tests --project-name $projectName --file $composeFile up --detach --build app mailpit
    if ($LASTEXITCODE -ne 0) { throw "Disposable Compose app startup failed (exit $LASTEXITCODE)." }

    $deadline = [DateTimeOffset]::UtcNow.AddMinutes(3)
    $healthy = $false
    $lastHealthProbe = 'No health probe completed.'
    while ([DateTimeOffset]::UtcNow -lt $deadline) {
        try {
            # Windows PowerShell 5.1's Invoke-WebRequest can throw an opaque
            # NullReferenceException on this local Docker port; use the OS curl
            # binary and validate both HTTP status and the health contract.
            $probeLines = @(& curl.exe --silent --show-error --max-time 3 --write-out "`n%{http_code}" 'http://127.0.0.1:8080/api/v1/health' 2>&1)
            $probeExit = $LASTEXITCODE
            $probeOutput = $probeLines -join [Environment]::NewLine
            $statusMatch = [regex]::Match($probeOutput, '(?s)\r?\n(?<status>\d{3})\s*$')
            if ($probeExit -eq 0 -and $statusMatch.Success) {
                $responseBody = $probeOutput.Substring(0, $statusMatch.Index).Trim()
                $responseStatus = [int] $statusMatch.Groups['status'].Value
                if ($responseStatus -eq 200 -and
                    $responseBody -match '"status"\s*:\s*"ok"' -and
                    $responseBody -match '"database"\s*:\s*"connected"') {
                    $healthy = $true
                    break
                }
                $lastHealthProbe = "HTTP $responseStatus; response did not match healthy database contract."
            } else {
                $lastHealthProbe = $probeOutput.Trim()
            }
        } catch {
            # Startup is asynchronous; retry until the bounded readiness deadline.
            $lastHealthProbe = $_.Exception.Message
        }
        Start-Sleep -Seconds 2
    }
    if (-not $healthy) { throw "Disposable backend did not return healthy status within three minutes. Last probe: $lastHealthProbe" }

    if (-not $BrowserOnly) {
    # Failure-path tests substitute commands and never connect to PostgreSQL.
    & docker @dockerContextArgs compose --profile tests --project-name $projectName --file $composeFile exec -T database /bin/sh /ops/postgres/test-disposable-backup.sh
    if ($LASTEXITCODE -ne 0) { throw "Disposable backup harness tests failed (exit $LASTEXITCODE)." }
    & docker @dockerContextArgs compose --profile tests --project-name $projectName --file $composeFile exec -T database /bin/sh /ops/postgres/test-cross-cluster-disposable.sh
    if ($LASTEXITCODE -ne 0) { throw "Disposable cross-cluster harness tests failed (exit $LASTEXITCODE)." }

    # Execute only in this runner's uniquely named disposable database service.
    & docker @dockerContextArgs compose --profile tests --project-name $projectName --file $composeFile exec -T -e MAKERVERSE_TEST_DISPOSABLE_DATABASES=true database /bin/sh /ops/postgres/verify-disposable-backup.sh $projectName
    if ($LASTEXITCODE -ne 0) { throw "Disposable backup/restore verification failed (exit $LASTEXITCODE)." }

    # A second cluster exists only in this disposable project and uses tmpfs.
    & docker @dockerContextArgs compose --profile tests --project-name $projectName --file $composeFile up --detach --no-deps --wait recovery-db
    if ($LASTEXITCODE -ne 0) { throw "Disposable recovery cluster startup failed (exit $LASTEXITCODE)." }
    foreach ($service in @('database', 'recovery-db')) {
        $ids = @(& docker @dockerContextArgs compose --profile tests --project-name $projectName --file $composeFile ps --quiet $service)
        if ($LASTEXITCODE -ne 0 -or $ids.Count -ne 1 -or $ids[0] -notmatch '^[0-9a-f]{12,64}$') { throw 'Recovery container identity unavailable.' }
        $labelJson = @(& docker @dockerContextArgs inspect --format '{{json .Config.Labels}}' $ids[0])
        if ($LASTEXITCODE -ne 0 -or $labelJson.Count -ne 1) { throw 'Recovery container ownership could not be verified.' }
        try { $labels = $labelJson[0] | ConvertFrom-Json }
        catch { throw 'Recovery container ownership could not be verified.' }
        if ($labels.'com.docker.compose.project' -cne $projectName -or
            $labels.'com.docker.compose.service' -cne $service) { throw 'Recovery container ownership mismatch.' }
    }
    & docker @dockerContextArgs compose --profile tests --project-name $projectName --file $composeFile exec -T -e MAKERVERSE_TEST_DISPOSABLE_DATABASES=true recovery-db /bin/sh /ops/postgres/verify-cross-cluster-disposable.sh $projectName
    if ($LASTEXITCODE -ne 0) { throw "Disposable cross-cluster recovery verification failed (exit $LASTEXITCODE)." }

    }
    & docker @dockerContextArgs compose --profile tests --project-name $projectName --file $composeFile run --build --rm cursor-clock-provisioner
    if ($LASTEXITCODE -ne 0) { throw "Disposable cursor-clock provisioning failed (exit $LASTEXITCODE)." }

    if (-not $BrowserOnly) {
    # Run the complete backend suite in the isolated Compose database, including the
    # PostgreSQL integration test that is intentionally skipped by host-only Maven.
    if ($BackendTestFilter) {
        & docker @dockerContextArgs compose --project-name $projectName --file $composeFile --profile tests run --build --rm -e MAKERVERSE_TEST_DISPOSABLE_DATABASES=true backend-tests mvn -B "-Dtest=$BackendTestFilter" test
    } else {
        & docker @dockerContextArgs compose --project-name $projectName --file $composeFile --profile tests run --build --rm -e MAKERVERSE_TEST_DISPOSABLE_DATABASES=true backend-tests
    }
    if ($LASTEXITCODE -ne 0) { throw "Disposable backend test profile failed (exit $LASTEXITCODE)." }

    & docker @dockerContextArgs compose --profile tests --project-name $projectName --file $composeFile run --build --rm cursor-clock-provisioner
    if ($LASTEXITCODE -ne 0) { throw "Disposable cursor-clock reprovisioning failed (exit $LASTEXITCODE)." }
    }

    if ($BackendTestFilter -or $BrowserOnly) {
        if ($RunBrowserTests -or $BrowserOnly) {
            # Run the browser suite against the same filtered-test database, then
            # enable SMTP only for the disposable application under test.
            [Environment]::SetEnvironmentVariable('MAKERVERSE_EMAIL_DISPATCH_ENABLED', 'true', 'Process')
            [Environment]::SetEnvironmentVariable('MAKERVERSE_CURSOR_ENABLED', 'true', 'Process')
            [Environment]::SetEnvironmentVariable('MAKERVERSE_CURSOR_LISTING_ENABLED', 'true', 'Process')
            [Environment]::SetEnvironmentVariable('MAKERVERSE_PROJECT_SHELL_CREATION_ENABLED', 'true', 'Process')
            [Environment]::SetEnvironmentVariable('MAKERVERSE_PROJECT_DETAIL_ENABLED', 'true', 'Process')
            [Environment]::SetEnvironmentVariable('MAKERVERSE_PROJECT_RENAME_ENABLED', 'true', 'Process')
            [Environment]::SetEnvironmentVariable('MAKERVERSE_PAPER_INTEGRATION_ENABLED', 'true', 'Process')
            [Environment]::SetEnvironmentVariable('MAKERVERSE_BRICK_REVISION_HISTORY_ENABLED', 'true', 'Process')
            [Environment]::SetEnvironmentVariable('MAKERVERSE_BRICK_SAVED_EXPORT_ENABLED', 'true', 'Process')
            [Environment]::SetEnvironmentVariable('MAKERVERSE_BRICK_SAVED_EXPORT_UI_ENABLED', 'true', 'Process')
            & docker @dockerContextArgs compose --profile tests --project-name $projectName --file $composeFile up --detach --build --force-recreate app
            if ($LASTEXITCODE -ne 0) { throw "Disposable backend email-enabled restart failed (exit $LASTEXITCODE)." }
            $focusedEmailAppDeadline = [DateTimeOffset]::UtcNow.AddMinutes(2)
            $focusedEmailAppHealthy = $false
            while ([DateTimeOffset]::UtcNow -lt $focusedEmailAppDeadline) {
                try {
                    $probe = @(& curl.exe --silent --show-error --max-time 3 --write-out "`n%{http_code}" 'http://127.0.0.1:8080/api/v1/health' 2>&1)
                    $probeText = $probe -join [Environment]::NewLine
                    $probeStatus = [regex]::Match($probeText, '(?s)\r?\n(?<status>\d{3})\s*$')
                    if ($LASTEXITCODE -eq 0 -and $probeStatus.Success -and [int]$probeStatus.Groups['status'].Value -eq 200 -and
                        $probeText -match '"status"\s*:\s*"ok"' -and $probeText -match '"database"\s*:\s*"connected"') {
                        $focusedEmailAppHealthy = $true
                        break
                    }
                } catch { }
                Start-Sleep -Seconds 2
            }
            if (-not $focusedEmailAppHealthy) { throw 'Disposable backend did not become healthy after its test-only email dispatcher was enabled.' }
            Invoke-DisposableLoadProbe
            [Environment]::SetEnvironmentVariable('MAKERVERSE_API_TARGET', 'http://127.0.0.1:8080', 'Process')
            [Environment]::SetEnvironmentVariable('MAKERVERSE_PROJECT_LISTING_UI_ENABLED', 'true', 'Process')
            [Environment]::SetEnvironmentVariable('MAKERVERSE_PROJECT_LISTING_TEST_PAGE_SIZE', '2', 'Process')
            Push-Location (Join-Path $PSScriptRoot '..')
            try {
                if ($BrowserOnly) {
                    if ($BrowserTestFilter) {
                        & npx.cmd playwright test $BrowserTestFilter --reporter=line
                    } else {
                        & npx.cmd playwright test --reporter=line,json
                    }
                } else {
                    & npm run test:e2e:browser
                }
                $exitCode = $LASTEXITCODE
            } finally { Pop-Location }
            if ($exitCode -ne 0) { throw "Playwright browser suite failed (exit $exitCode)." }
        } else {
            $exitCode = 0
        }
    } else {
        # Start the dispatcher only after backend tests finish so the app process
        # cannot race their deterministic outbox/Mailpit assertions.
        [Environment]::SetEnvironmentVariable('MAKERVERSE_EMAIL_DISPATCH_ENABLED', 'true', 'Process')
        [Environment]::SetEnvironmentVariable('MAKERVERSE_CURSOR_ENABLED', 'true', 'Process')
        [Environment]::SetEnvironmentVariable('MAKERVERSE_CURSOR_LISTING_ENABLED', 'true', 'Process')
        [Environment]::SetEnvironmentVariable('MAKERVERSE_PROJECT_SHELL_CREATION_ENABLED', 'true', 'Process')
        [Environment]::SetEnvironmentVariable('MAKERVERSE_PROJECT_DETAIL_ENABLED', 'true', 'Process')
        [Environment]::SetEnvironmentVariable('MAKERVERSE_PROJECT_RENAME_ENABLED', 'true', 'Process')
        [Environment]::SetEnvironmentVariable('MAKERVERSE_PAPER_INTEGRATION_ENABLED', 'true', 'Process')
        [Environment]::SetEnvironmentVariable('MAKERVERSE_BRICK_REVISION_HISTORY_ENABLED', 'true', 'Process')
        [Environment]::SetEnvironmentVariable('MAKERVERSE_BRICK_SAVED_EXPORT_ENABLED', 'true', 'Process')
        [Environment]::SetEnvironmentVariable('MAKERVERSE_BRICK_SAVED_EXPORT_UI_ENABLED', 'true', 'Process')
        & docker @dockerContextArgs compose --profile tests --project-name $projectName --file $composeFile up --detach --build --force-recreate app
        if ($LASTEXITCODE -ne 0) { throw "Disposable backend email-enabled restart failed (exit $LASTEXITCODE)." }
        $emailAppDeadline = [DateTimeOffset]::UtcNow.AddMinutes(2)
        $emailAppHealthy = $false
        while ([DateTimeOffset]::UtcNow -lt $emailAppDeadline) {
            try {
                $probe = @(& curl.exe --silent --show-error --max-time 3 --write-out "`n%{http_code}" 'http://127.0.0.1:8080/api/v1/health' 2>&1)
                $probeStatus = [regex]::Match(($probe -join [Environment]::NewLine), '(?s)\r?\n(?<status>\d{3})\s*$')
                $probeBody = ($probe -join [Environment]::NewLine)
                if ($LASTEXITCODE -eq 0 -and $probeStatus.Success -and [int]$probeStatus.Groups['status'].Value -eq 200 -and
                    $probeBody -match '"status"\s*:\s*"ok"' -and $probeBody -match '"database"\s*:\s*"connected"') {
                    $emailAppHealthy = $true
                    break
                }
            } catch { }
            Start-Sleep -Seconds 2
        }
        if (-not $emailAppHealthy) { throw 'Disposable backend did not become healthy after its test-only email dispatcher was enabled.' }

        Invoke-DisposableLoadProbe

        if ($OperationalProbes) {
            & (Join-Path $PSScriptRoot '../../ops/readiness/Test-DisposableOperations.ps1') -Project $projectName -DockerContextArgs $dockerContextArgs
            if ($LASTEXITCODE -ne 0) { throw 'Disposable operational probes failed.' }
        }

        # A second one-shot migration run verifies the already-initialized disposable DB.
        & docker @dockerContextArgs compose --project-name $projectName --file $composeFile run --rm migrate
        if ($LASTEXITCODE -ne 0) { throw "Repeat migration verification failed (exit $LASTEXITCODE)." }
        & docker @dockerContextArgs compose --project-name $projectName --file $composeFile --profile tests run --rm migration-check
        if ($LASTEXITCODE -ne 0) { throw "Flyway history verification failed after repeat migration (exit $LASTEXITCODE)." }

        # Pin the host Playwright Vite server to this local disposable stack. A
        # caller-provided or .env proxy target must not redirect the test elsewhere.
        [Environment]::SetEnvironmentVariable('MAKERVERSE_API_TARGET', 'http://127.0.0.1:8080', 'Process')
        [Environment]::SetEnvironmentVariable('MAKERVERSE_PROJECT_LISTING_UI_ENABLED', 'true', 'Process')
        [Environment]::SetEnvironmentVariable('MAKERVERSE_PROJECT_LISTING_TEST_PAGE_SIZE', '2', 'Process')
        Push-Location (Join-Path $PSScriptRoot '..')
        try {
            & npm run test:e2e:browser
            $exitCode = $LASTEXITCODE
        } finally {
            Pop-Location
        }
        if ($exitCode -ne 0) { throw "Playwright browser suite failed (exit $exitCode)." }
    }
} catch {
    $originalFailure = Protect-E2EDiagnosticText $_.Exception.Message @(Get-DiagnosticSecretValues)
    [Console]::Error.WriteLine($originalFailure)
    $exitCode = 1
    if ($composeStarted -and $dockerContextArgs.Count -gt 0) {
        try { Write-StartupDiagnostics }
        catch {
            $diagnosticFailure = Protect-E2EDiagnosticText $_.Exception.Message @(Get-DiagnosticSecretValues)
            [Console]::Error.WriteLine("Startup diagnostics failed; preserving the original runner failure. $diagnosticFailure")
        }
    }
} finally {
    try {
        if ($composeStarted) {
            # Remove the volume only after positive evidence that its Compose label
            # belongs to this unique run. Unknown inspection outcomes retain it.
            $inspectOutput = @(& docker @dockerContextArgs volume inspect $volumeName --format '{{json .}}' 2>&1)
            $inspectExit = $LASTEXITCODE
            $reportedProject = Get-DisposableVolumeProjectFromInspectJson $inspectExit ($inspectOutput | Out-String).Trim()
            $ownsVolume = Test-DisposableVolumeOwnership $inspectExit $reportedProject $projectName
            $exitCode = Get-VolumeCleanupExitCode $inspectExit $reportedProject $projectName $exitCode
            if ($ownsVolume) {
                & docker @dockerContextArgs compose --project-name $projectName --file $composeFile --profile tests down --volumes --remove-orphans
            } else {
                if ($inspectExit -eq 0) {
                    [Console]::Error.WriteLine("Refusing to remove volume '$volumeName': ownership label did not match this run; removing only this project's containers and network.")
                } else {
                    [Console]::Error.WriteLine("Could not verify ownership of volume '$volumeName'; retaining it and removing only this project's containers and network.")
                }
                & docker @dockerContextArgs compose --project-name $projectName --file $composeFile --profile tests down --remove-orphans
            }
            if ($LASTEXITCODE -ne 0) { $exitCode = 1 }
        }
    } catch {
        [Console]::Error.WriteLine("Scoped E2E cleanup failed: $($_.Exception.Message)")
        $exitCode = 1
    } finally {
        foreach ($name in $secretNames) {
            [Environment]::SetEnvironmentVariable($name, $previousSecrets[$name], 'Process')
        }
        [Environment]::SetEnvironmentVariable('MAKERVERSE_API_TARGET', $previousApiTarget, 'Process')
        [Environment]::SetEnvironmentVariable('MAKERVERSE_EMAIL_DISPATCH_ENABLED', $previousEmailDispatchEnabled, 'Process')
        [Environment]::SetEnvironmentVariable('MAKERVERSE_RATE_LIMIT_SOURCE_PER_MINUTE', $previousRateLimitSource, 'Process')
        [Environment]::SetEnvironmentVariable('MAKERVERSE_BOOK_PERSISTENCE_ENABLED', $previousBookPersistenceEnabled, 'Process')
        [Environment]::SetEnvironmentVariable('MAKERVERSE_BOOK_EXPORT_ENABLED', $previousBookExportEnabled, 'Process')
        [Environment]::SetEnvironmentVariable('MAKERVERSE_BOOK_CALCULATION_ENABLED', $previousBookCalculationEnabled, 'Process')
        [Environment]::SetEnvironmentVariable('MAKERVERSE_BRICK_CALCULATION_ENABLED', $previousBrickCalculationEnabled, 'Process')
        [Environment]::SetEnvironmentVariable('MAKERVERSE_BRICK_PERSISTENCE_ENABLED', $previousBrickPersistenceEnabled, 'Process')
        [Environment]::SetEnvironmentVariable('MAKERVERSE_BRICK_REVISION_HISTORY_ENABLED', $previousBrickRevisionHistoryEnabled, 'Process')
        [Environment]::SetEnvironmentVariable('MAKERVERSE_BRICK_SAVED_EXPORT_ENABLED', $previousBrickSavedExportEnabled, 'Process')
        [Environment]::SetEnvironmentVariable('MAKERVERSE_BRICK_SAVED_EXPORT_UI_ENABLED', $previousBrickSavedExportUiEnabled, 'Process')
        [Environment]::SetEnvironmentVariable('MAKERVERSE_CURSOR_ENABLED', $previousCursorEnabled, 'Process')
        [Environment]::SetEnvironmentVariable('MAKERVERSE_CURSOR_LISTING_ENABLED', $previousCursorListingEnabled, 'Process')
        [Environment]::SetEnvironmentVariable('MAKERVERSE_PROJECT_LISTING_UI_ENABLED', $previousProjectListingUiEnabled, 'Process')
        [Environment]::SetEnvironmentVariable('MAKERVERSE_PROJECT_SHELL_CREATION_ENABLED', $previousProjectShellCreationEnabled, 'Process')
        [Environment]::SetEnvironmentVariable('MAKERVERSE_PROJECT_DETAIL_ENABLED', $previousProjectDetailEnabled, 'Process')
        [Environment]::SetEnvironmentVariable('MAKERVERSE_PROJECT_RENAME_ENABLED', $previousProjectRenameEnabled, 'Process')
        [Environment]::SetEnvironmentVariable('MAKERVERSE_PAPER_INTEGRATION_ENABLED', $previousPaperIntegrationEnabled, 'Process')
        [Environment]::SetEnvironmentVariable('MAKERVERSE_PROJECT_LISTING_TEST_PAGE_SIZE', $previousProjectListingTestPageSize, 'Process')
        [Environment]::SetEnvironmentVariable('MAKERVERSE_CURSOR_ACTIVE_KEY_ID', $previousCursorKeyId, 'Process')
        [Environment]::SetEnvironmentVariable('MAKERVERSE_CURSOR_ACTIVE_KEY_BASE64', $previousCursorKey, 'Process')
        [Environment]::SetEnvironmentVariable('MAKERVERSE_CURSOR_ACTIVE_KEY_CREATED_AT', $previousCursorKeyCreatedAt, 'Process')
        [Environment]::SetEnvironmentVariable('MAKERVERSE_CURSOR_CLOCK_LINEAGE_ID', $previousCursorLineage, 'Process')
        [Environment]::SetEnvironmentVariable('MAKERVERSE_CURSOR_CLOCK_AUTHORITY_EPOCH', $previousCursorEpoch, 'Process')
        [Environment]::SetEnvironmentVariable('MAKERVERSE_E2E_PROJECT', $previousE2EProject, 'Process')
        [Environment]::SetEnvironmentVariable('MAKERVERSE_TEST_DISPOSABLE_DATABASES', $previousDisposableDatabaseFlag, 'Process')
        [Environment]::SetEnvironmentVariable('MAKERVERSE_SPRING_PROFILES_ACTIVE', $previousDisposableSpringProfiles, 'Process')
        [Environment]::SetEnvironmentVariable('MAKERVERSE_APP_ORIGIN', $previousAppOrigin, 'Process')
        [Environment]::SetEnvironmentVariable('MAKERVERSE_PUBLIC_ORIGIN', $previousPublicOrigin, 'Process')
        [Environment]::SetEnvironmentVariable('MAKERVERSE_EMAIL_FROM', $previousEmailFrom, 'Process')
    }
}

exit $exitCode
