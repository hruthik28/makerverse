# Test migration preflight against a network-disabled disposable database.
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot '../../frontend/scripts/E2ESafety.ps1')
$endpoint = (& docker --context desktop-linux context inspect desktop-linux | ConvertFrom-Json)[0].Endpoints.docker.Host
if ($LASTEXITCODE -ne 0 -or !(Test-LocalDockerEndpoint 'desktop-linux' $endpoint)) {
    throw 'Local Docker endpoint required.'
}
$run = [guid]::NewGuid().ToString('N')
$id = $null
try {
    $id = (& docker --context desktop-linux run --pull never --detach --rm --network none --tmpfs /var/lib/postgresql/data --label "makerverse.migration-test=$run" --name "makerverse-migration-$run" -e POSTGRES_HOST_AUTH_METHOD=trust -e POSTGRES_DB=makerverse docker.io/library/postgres:17.12@sha256:e711be2c7ff64c9eb8883fc87571621be6caa2f943d825a49e5d20ac5b0221d7).Trim()
    if ($LASTEXITCODE -ne 0 -or $id -notmatch '^[0-9a-f]{64}$') { throw 'Container unavailable.' }
    $ready = $false
    for ($i = 0; $i -lt 60; $i++) {
        & docker --context desktop-linux exec $id pg_isready -U postgres -d makerverse *> $null
        if ($LASTEXITCODE -eq 0) { $ready = $true; break }
        Start-Sleep -Seconds 1
    }
    if (!$ready) { throw 'Database not ready.' }
    $root = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../..'))
    & docker --context desktop-linux cp (Join-Path $root 'ops/postgres/verify-migrations.sql') "${id}:/tmp/verify.sql"
    if ($LASTEXITCODE -ne 0) { throw 'Fixture copy failed.' }
    function Invoke-FixtureSql([string]$sql) {
        & docker --context desktop-linux exec $id psql -X -U postgres -d makerverse -v ON_ERROR_STOP=1 -c $sql *> $null
        if ($LASTEXITCODE -ne 0) { throw 'Fixture SQL failed.' }
    }
    function Test-Preflight([bool]$expected) {
        $previous = $ErrorActionPreference
        try {
            $ErrorActionPreference = 'Continue'
            & docker --context desktop-linux exec $id psql -X -U postgres -d makerverse -v ON_ERROR_STOP=1 -f /tmp/verify.sql *> $null
            if (($LASTEXITCODE -eq 0) -ne $expected) { throw 'Unexpected preflight result.' }
        } finally { $ErrorActionPreference = $previous }
    }
    Invoke-FixtureSql "CREATE TABLE public.flyway_schema_history(version text, success boolean); INSERT INTO public.flyway_schema_history SELECT n::text, true FROM generate_series(1,21) n;"
    Test-Preflight $true
    foreach ($version in @(20,21)) {
        Invoke-FixtureSql "UPDATE public.flyway_schema_history SET success=false WHERE version='$version';"
        Test-Preflight $false
        Invoke-FixtureSql "UPDATE public.flyway_schema_history SET success=true WHERE version='$version';"
        Invoke-FixtureSql "DELETE FROM public.flyway_schema_history WHERE version='$version';"
        Test-Preflight $false
        Invoke-FixtureSql "INSERT INTO public.flyway_schema_history VALUES ('$version',true);"
    }
    Test-Preflight $true
    Write-Output 'PASS: disposable migration preflight rejects missing and failed V20/V21.'
} finally {
    if ($id -match '^[0-9a-f]{64}$') {
        $label = & docker --context desktop-linux inspect --format '{{ index .Config.Labels "makerverse.migration-test" }}' $id 2>$null
        if ($LASTEXITCODE -ne 0 -or $label -ne $run) { throw 'Container ownership unverified.' }
        & docker --context desktop-linux stop --time 5 $id *> $null
        if ($LASTEXITCODE -ne 0) { throw 'Container cleanup failed.' }
    }
}
