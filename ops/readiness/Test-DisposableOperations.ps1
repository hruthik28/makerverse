param([Parameter(Mandatory)][string]$Project, [Parameter(Mandatory)][string[]]$DockerContextArgs)
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot '../../frontend/scripts/E2ESafety.ps1')
if ($Project -cnotmatch '^makerverse-e2e-[0-9a-f]{32}$' -or $env:MAKERVERSE_E2E_PROJECT -cne $Project -or
    $env:MAKERVERSE_TEST_DISPOSABLE_DATABASES -cne 'true' -or $DockerContextArgs.Count -ne 2 -or $DockerContextArgs[0] -ne '--context') {
    throw 'Disposable runner identity required'
}
$context = $DockerContextArgs[1]
$endpoint = (& docker --context $context context inspect $context | ConvertFrom-Json)[0].Endpoints.docker.Host
if (-not (Test-LocalDockerEndpoint $context $endpoint)) { throw 'Local Docker endpoint required' }
function Get-OwnedContainer([string]$service) {
    $ids = @(& docker @DockerContextArgs ps -q --filter "label=com.docker.compose.project=$Project" --filter "label=com.docker.compose.service=$service")
    if ($LASTEXITCODE -ne 0 -or $ids.Count -ne 1 -or $ids[0] -notmatch '^[0-9a-f]{12,64}$') { throw 'Owned container unavailable' }
    return $ids[0]
}
function Probe([string]$path) {
    $status = & curl.exe --silent --output NUL --max-time 45 --write-out '%{http_code}' "http://127.0.0.1:8080$path"
    if ($LASTEXITCODE -ne 0) { throw 'Health probe transport failed' }
    return [int]$status
}
$database = Get-OwnedContainer 'database'
$app = Get-OwnedContainer 'app'
$ports = & docker @DockerContextArgs port $app 8080/tcp
if ($LASTEXITCODE -ne 0 -or $ports -notcontains '127.0.0.1:8080') { throw 'Unexpected application binding' }
$results = [ordered]@{ liveness = (Probe '/api/v1/health/live'); readiness = (Probe '/api/v1/health/ready'); database = (Probe '/api/v1/health') }
if (@($results.Values | Where-Object { $_ -ne 200 }).Count) { throw 'Initial health failed' }
$stopped = $false
try {
    & docker @DockerContextArgs stop $database | Out-Null
    if ($LASTEXITCODE -ne 0) { throw 'Disposable database stop failed' }
    $stopped = $true
    $results.liveWithoutDatabase = Probe '/api/v1/health/live'
    $results.readyWithoutDatabase = Probe '/api/v1/health/ready'
    if ($results.liveWithoutDatabase -ne 200 -or $results.readyWithoutDatabase -lt 500) { throw 'Database failure was not reflected in readiness' }
} finally {
    if ($stopped) {
        & docker @DockerContextArgs start $database | Out-Null
        if ($LASTEXITCODE -ne 0) { throw 'Disposable database restart failed' }
    }
}
$deadline = [DateTime]::UtcNow.AddSeconds(90)
$restored = $false
while ([DateTime]::UtcNow -lt $deadline) {
    try { if ((Probe '/api/v1/health/ready') -eq 200) { $restored = $true; break } } catch { }
    Start-Sleep -Seconds 2
}
if (-not $restored) { throw 'Readiness did not recover' }
$results.readyAfterRestart = 200
$role = 'mv_probe_' + [Guid]::NewGuid().ToString('N')
$probePassword = [Guid]::NewGuid().ToString('N')
function Invoke-DisposableSql([string]$sql) {
    $output = @(& docker @DockerContextArgs exec $database psql -X -U postgres -d makerverse -v ON_ERROR_STOP=1 -At -c $sql 2>&1)
    if ($LASTEXITCODE -ne 0) { throw 'Disposable SQL probe failed' }
    return ($output -join "`n").Trim()
}
function Test-ExpectedSqlFailure([string[]]$arguments, [string]$pattern) {
    $previousPreference = $ErrorActionPreference
    try {
        $ErrorActionPreference = 'Continue'
        $output = @(& docker @DockerContextArgs exec -e "PGPASSWORD=$probePassword" $database psql -X -d makerverse -v ON_ERROR_STOP=1 @arguments 2>&1)
        $code = $LASTEXITCODE
        return ($code -ne 0 -and ($output -join "`n") -match $pattern)
    } finally { $ErrorActionPreference = $previousPreference }
}
$created = $false
try {
    Invoke-DisposableSql "CREATE ROLE $role LOGIN CONNECTION LIMIT 1 PASSWORD '$probePassword'" | Out-Null
    $created = $true
    Invoke-DisposableSql "GRANT CONNECT ON DATABASE makerverse TO $role" | Out-Null
    & docker @DockerContextArgs exec -d -e "PGPASSWORD=$probePassword" $database psql -h 127.0.0.1 -X -U $role -d makerverse -v ON_ERROR_STOP=1 -c 'SELECT pg_sleep(30)'
    if ($LASTEXITCODE -ne 0) { throw 'Disposable connection holder failed' }
    $deadline = [DateTime]::UtcNow.AddSeconds(10)
    $connected = $false
    while ([DateTime]::UtcNow -lt $deadline) {
        if ((Invoke-DisposableSql "SELECT count(*) FROM pg_stat_activity WHERE usename = '$role'") -eq '1') {
            $connected = $true
            break
        }
        Start-Sleep -Milliseconds 200
    }
    if (-not $connected) { throw 'Disposable connection holder unavailable' }
    $results.connectionLimitRejected = Test-ExpectedSqlFailure @('-h', '127.0.0.1', '-U', $role, '-c', 'SELECT 1') 'too many connections for role'
    $results.slowQueryTimedOut = Test-ExpectedSqlFailure @('-U', 'postgres', '-c', "SET statement_timeout='100ms'; SELECT pg_sleep(2)") 'statement timeout'
    if (-not $results.connectionLimitRejected -or -not $results.slowQueryTimedOut) { throw 'Failure injection did not behave as expected' }
} finally {
    if ($created) {
        Invoke-DisposableSql "SELECT pg_terminate_backend(pid) FROM pg_stat_activity WHERE usename = '$role' AND pid <> pg_backend_pid()" | Out-Null
        Invoke-DisposableSql "REVOKE CONNECT ON DATABASE makerverse FROM $role" | Out-Null
        Invoke-DisposableSql "DROP ROLE $role" | Out-Null
    }
}
# Hold the real application's rate-limit writes behind a disposable table lock.
# CSRF bootstrap uses the application's normal datasource without creating accounts.
$lockName = 'mv_pool_' + [Guid]::NewGuid().ToString('N')
$requests = @()
$lockStarted = $false
try {
    $lockSql = "BEGIN; SET LOCAL lock_timeout='3s'; SET LOCAL statement_timeout='85s'; LOCK TABLE rate_limit_bucket IN ACCESS EXCLUSIVE MODE; SELECT pg_sleep(80); ROLLBACK;"
    & docker @DockerContextArgs exec -d -e "PGAPPNAME=$lockName" $database psql -X -U postgres -d makerverse -v ON_ERROR_STOP=1 -c $lockSql
    if ($LASTEXITCODE -ne 0) { throw 'Disposable pool lock failed' }
    $lockStarted = $true
    $deadline = [DateTime]::UtcNow.AddSeconds(8)
    $locked = $false
    while ([DateTime]::UtcNow -lt $deadline) {
        if ((Invoke-DisposableSql "SELECT count(*) FROM pg_stat_activity WHERE application_name='$lockName' AND wait_event='PgSleep'") -eq '1') { $locked = $true; break }
        Start-Sleep -Milliseconds 200
    }
    if (-not $locked) { throw 'Disposable pool lock unavailable' }
    # Hikari's application datasource uses its default maximum of ten connections.
    # One extra request waits for a connection. All requests have a hard timeout.
    for ($i = 0; $i -lt 11; $i++) {
        $requests += Start-Process -FilePath 'curl.exe' -ArgumentList @('--silent','--output','NUL','--max-time','55','http://127.0.0.1:8080/api/v1/auth/csrf') -PassThru -WindowStyle Hidden
    }
    $deadline = [DateTime]::UtcNow.AddSeconds(15)
    $blocked = 0
    while ([DateTime]::UtcNow -lt $deadline) {
        $blocked = [int](Invoke-DisposableSql "SELECT count(*) FROM pg_stat_activity WHERE usename='makerverse_app' AND wait_event_type='Lock' AND query LIKE '%rate_limit_bucket%'")
        if ($blocked -ge 10) { break }
        Start-Sleep -Milliseconds 200
    }
    if ($blocked -lt 10) { throw 'Application pool was not saturated' }
    $results.applicationPoolBlockedConnections = $blocked
    $results.readyUnderPoolExhaustion = Probe '/api/v1/health/ready'
    if ($results.readyUnderPoolExhaustion -lt 500 -or $results.readyUnderPoolExhaustion -gt 599) { throw 'Application pool exhaustion did not fail readiness' }
} finally {
    if ($lockStarted) {
        Invoke-DisposableSql "SELECT pg_terminate_backend(pid) FROM pg_stat_activity WHERE application_name='$lockName' AND pid <> pg_backend_pid()" | Out-Null
    }
    foreach ($request in $requests) {
        if (-not $request.WaitForExit(5000)) { $request.Kill(); $request.WaitForExit() }
        $request.Dispose()
    }
}
$results.readyAfterPoolRecovery = Probe '/api/v1/health/ready'
if ($results.readyAfterPoolRecovery -ne 200) { throw 'Application pool did not recover' }
# Charge a small, bounded tmpfs allocation to the actual application container.
# Never approach the container or host limit, and always remove only our own file.
$pressureFile = '/dev/shm/mv-probe-' + [Guid]::NewGuid().ToString('N')
function Read-AppCgroup([string]$name) {
    $value = (& docker @DockerContextArgs exec $app cat "/sys/fs/cgroup/$name")
    if ($LASTEXITCODE -ne 0) { throw 'Application cgroup measurement unavailable' }
    return ([string]$value).Trim()
}
$before = [long](Read-AppCgroup 'memory.current')
$limit = Read-AppCgroup 'memory.max'
if ($limit -eq 'max') {
    $meminfo = (& docker @DockerContextArgs exec $app cat /proc/meminfo) -join "`n"
    if ($LASTEXITCODE -ne 0 -or $meminfo -notmatch '(?m)^MemAvailable:\s+(\d+)\s+kB') { throw 'Host memory availability unavailable' }
    if ([long]$Matches[1] * 1024 -lt 134217728) { throw 'Insufficient host memory headroom' }
} elseif ([long]$limit - $before -lt 134217728) { throw 'Insufficient application memory headroom' }
$fs = (& docker @DockerContextArgs exec $app stat -f -c '%T' /dev/shm)
if ($LASTEXITCODE -ne 0 -or $fs -ne 'tmpfs') { throw 'Application shared memory is not tmpfs' }
try {
    & docker @DockerContextArgs exec $app dd 'if=/dev/zero' "of=$pressureFile" 'bs=1048576' 'count=16' 'status=none'
    if ($LASTEXITCODE -ne 0) { throw 'Bounded application memory allocation failed' }
    $size = (& docker @DockerContextArgs exec $app stat -c '%s' $pressureFile)
    if ($LASTEXITCODE -ne 0 -or [long]$size -ne 16777216) { throw 'Application memory allocation size mismatch' }
    $results.memoryPressureAllocatedBytes = [long]$size
    $results.memoryCurrentBeforeBytes = $before
    $results.memoryCurrentDuringBytes = [long](Read-AppCgroup 'memory.current')
    $results.readyUnderMemoryPressure = Probe '/api/v1/health/ready'
    if ($results.readyUnderMemoryPressure -ne 200) { throw 'Application failed readiness under bounded memory pressure' }
} finally {
    & docker @DockerContextArgs exec $app rm -f -- $pressureFile
    if ($LASTEXITCODE -ne 0) { throw 'Application memory probe cleanup failed' }
}
$results.readyAfterMemoryPressure = Probe '/api/v1/health/ready'
if ($results.readyAfterMemoryPressure -ne 200) { throw 'Application did not recover after memory pressure' }
$results.probeVersion = 3
Write-Output ('OperationalProbe ' + ($results | ConvertTo-Json -Compress))
exit 0
