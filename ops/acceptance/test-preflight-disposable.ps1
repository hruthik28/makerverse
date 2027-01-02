# Network-disabled, disposable PostgreSQL fixture. Never accepts a hosted DSN.
$ErrorActionPreference = 'Stop'
$image = 'docker.io/library/postgres:17.12@sha256:e711be2c7ff64c9eb8883fc87571621be6caa2f943d825a49e5d20ac5b0221d7'
$context = 'desktop-linux'
$run = [guid]::NewGuid().ToString('N')
$name = "makerverse-preflight-$run"
$container = $null
function Invoke-ContainerSql {
    param([string[]] $Arguments, [bool] $ExpectSuccess = $true)
    $output = & docker --context $context exec $container psql -X -qAt -U postgres -d makerverse -v ON_ERROR_STOP=1 @Arguments 2>&1
    $code = $LASTEXITCODE
    if (($code -eq 0) -ne $ExpectSuccess) { throw "Unexpected disposable SQL result (exit $code): $output" }
}
try {
    $container = (& docker --context $context run --pull never --detach --rm --network none --tmpfs /var/lib/postgresql/data --label "makerverse.preflight-test=$run" --name $name -e POSTGRES_HOST_AUTH_METHOD=trust -e POSTGRES_DB=makerverse $image).Trim()
    if ($LASTEXITCODE -ne 0 -or $container -notmatch '^[0-9a-f]{64}$') { throw 'Disposable container did not start.' }
    $ready = $false
    for ($attempt = 0; $attempt -lt 60; $attempt++) {
        # The image's temporary initialization server accepts Unix sockets
        # before it shuts down. Wait for the final TCP listener instead.
        & docker --context $context exec $container pg_isready -h 127.0.0.1 -U postgres -d makerverse *> $null
        if ($LASTEXITCODE -eq 0) { $ready = $true; break }
        Start-Sleep -Seconds 1
    }
    if (!$ready) { throw 'Disposable PostgreSQL did not become ready.' }
    Invoke-ContainerSql @('-c', "CREATE ROLE makerverse_app; CREATE TABLE public.flyway_schema_history(version text, success boolean); INSERT INTO public.flyway_schema_history VALUES ('21',true);")
    $migration = Join-Path $PSScriptRoot '../../backend/src/main/resources/db/migration/V7__durable_database_clock_watermark.sql'
    $files = @($migration, (Join-Path $PSScriptRoot 'preflight-readonly.sql'), (Join-Path $PSScriptRoot 'clock-preflight-readonly.sql'), (Join-Path $PSScriptRoot 'provision-clock-guarded.sql'))
    & docker --context $context exec $container mkdir -p /tmp/makerverse-preflight
    if ($LASTEXITCODE -ne 0) { throw 'Fixture directory creation failed.' }
    foreach ($file in $files) {
        & docker --context $context cp $file "${container}:/tmp/makerverse-preflight/$([IO.Path]::GetFileName($file))"
        if ($LASTEXITCODE -ne 0) { throw 'Fixture copy failed.' }
    }
    Invoke-ContainerSql @('-f', '/tmp/makerverse-preflight/V7__durable_database_clock_watermark.sql')
    Invoke-ContainerSql @('-v', 'expected_database=makerverse', '-f', '/tmp/makerverse-preflight/clock-preflight-readonly.sql')
    Invoke-ContainerSql @('-v', 'expected_database=wrong', '-f', '/tmp/makerverse-preflight/preflight-readonly.sql') $false
    $provision = @('-v','expected_database=makerverse','-v','lineage=11111111-1111-4111-8111-111111111111','-v','epoch=22222222-2222-4222-8222-222222222222','-v','transition=33333333-3333-4333-8333-333333333333','-v','evidence=disposable-test-only','-f','/tmp/makerverse-preflight/provision-clock-guarded.sql')
    $invalid = $provision.Clone()
    $invalid[3] = 'lineage=00000000-0000-0000-0000-000000000000'
    Invoke-ContainerSql $invalid $false
    $duplicate = $provision.Clone()
    $duplicate[5] = 'epoch=11111111-1111-4111-8111-111111111111'
    Invoke-ContainerSql $duplicate $false
    $missingEvidence = $provision.Clone()
    $missingEvidence[9] = 'evidence=short'
    Invoke-ContainerSql $missingEvidence $false
    Invoke-ContainerSql $provision
    Invoke-ContainerSql $provision $false
    Invoke-ContainerSql @('-v', 'expected_database=makerverse', '-f', '/tmp/makerverse-preflight/clock-preflight-readonly.sql') $false
    Invoke-ContainerSql @('-c', "SELECT advance_database_clock_watermark('11111111-1111-4111-8111-111111111111','22222222-2222-4222-8222-222222222222');")
    Invoke-ContainerSql @('-c', "SELECT advance_database_clock_watermark('11111111-1111-4111-8111-111111111111','44444444-4444-4444-8444-444444444444');") $false
    # Exercise the exact postflight query as the restricted runtime role.
    # This socket fixture does not establish TLS.
    $postflight = & python -B -c "import sys; sys.path.insert(0, 'ops/acceptance'); from verify_clock_postflight import clock_sql; print('SET SESSION AUTHORIZATION makerverse_app;'); print(clock_sql('11111111-1111-4111-8111-111111111111','22222222-2222-4222-8222-222222222222','makerverse_app'))"
    if ($LASTEXITCODE -ne 0) { throw 'Postflight query generation failed.' }
    $observations = $postflight | & docker --context $context exec -i $container psql -X -qAt -U postgres -d makerverse -v ON_ERROR_STOP=1
    if ($LASTEXITCODE -ne 0) { throw 'Postflight SQL failed.' }
    $rows = @($observations | ForEach-Object { $_ | ConvertFrom-Json })
    if ($rows.Count -ne 3 -or ($rows | Where-Object {
        !$_.roleMatches -or !$_.primary -or !$_.clock.lineageMatches -or
        !$_.clock.epochMatches -or !$_.clock.initialized -or $_.directUpdate -or !$_.canAdvance
    }).Count) { throw 'Unexpected postflight clock observations.' }
    Write-Output 'PASS: disposable preflight, database mismatch, invalid identity, single-use provisioning, clock advancement and epoch fencing.'
} finally {
    if ($container -match '^[0-9a-f]{64}$') {
        $label = (& docker --context $context inspect --format '{{ index .Config.Labels "makerverse.preflight-test" }}' $container 2>$null)
        if ($LASTEXITCODE -eq 0 -and $label -eq $run) {
            & docker --context $context stop --time 5 $container *> $null
        } else { throw 'Container ownership could not be verified; inspect manually.' }
    }
}
