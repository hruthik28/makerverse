# Run only against an owned, network-disabled, disposable local PostgreSQL container.
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot '../../frontend/scripts/E2ESafety.ps1')
$endpoint = (& docker --context desktop-linux context inspect desktop-linux | ConvertFrom-Json)[0].Endpoints.docker.Host
if ($LASTEXITCODE -ne 0 -or !(Test-LocalDockerEndpoint 'desktop-linux' $endpoint)) {
    throw 'Local Docker endpoint required.'
}
$root = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../..'))
$run = [guid]::NewGuid().ToString('N')
$name = "makerverse-recovery-$run"
$id = $null
try {
  $id = (& docker --context desktop-linux run --pull never --detach --rm --network none --tmpfs /var/lib/postgresql/data --label "makerverse.recovery-test=$run" --name $name -e POSTGRES_HOST_AUTH_METHOD=trust -e POSTGRES_DB=makerverse docker.io/library/postgres:17.12@sha256:e711be2c7ff64c9eb8883fc87571621be6caa2f943d825a49e5d20ac5b0221d7).Trim()
  if ($LASTEXITCODE -ne 0 -or $id -notmatch '^[0-9a-f]{64}$') { throw 'Container unavailable' }
  $ready = $false
  for ($i=0;$i -lt 60;$i++) {
    & docker --context desktop-linux exec $id pg_isready -U postgres -d makerverse *> $null
    if ($LASTEXITCODE -eq 0) { $ready=$true; break }
    Start-Sleep -Seconds 1
  }
  if (!$ready) { throw 'Database not ready' }
  & docker --context desktop-linux exec $id psql -X -U postgres -d makerverse -v ON_ERROR_STOP=1 -c "CREATE ROLE makerverse_app; CREATE TABLE public.flyway_schema_history(installed_rank integer, version text, checksum integer, success boolean); INSERT INTO public.flyway_schema_history VALUES (21,'21',123,true); CREATE TABLE public.fixture(id integer PRIMARY KEY, value text); INSERT INTO public.fixture VALUES (1,'synthetic'),(2,'synthetic'); GRANT SELECT ON public.fixture TO makerverse_app;" *> $null
  if ($LASTEXITCODE -ne 0) { throw 'Fixture failed' }
  & docker --context desktop-linux exec $id mkdir -p /ops/postgres
  if ($LASTEXITCODE -ne 0) { throw 'Fixture directory failed' }
  foreach ($file in @('backup-schema-signature.sql','verify-disposable-backup.sh')) {
    & docker --context desktop-linux cp (Join-Path $root "ops/postgres/$file") "${id}:/ops/postgres/$file"
    if ($LASTEXITCODE -ne 0) { throw 'Fixture copy failed' }
  }
  & docker --context desktop-linux exec -e MAKERVERSE_TEST_DISPOSABLE_DATABASES=true $id sh /ops/postgres/verify-disposable-backup.sh "makerverse-e2e-$run"
  if ($LASTEXITCODE -ne 0) { throw 'Disposable recovery failed' }
} finally {
  if ($id -match '^[0-9a-f]{64}$') {
    $label = & docker --context desktop-linux inspect --format '{{ index .Config.Labels "makerverse.recovery-test" }}' $id 2>$null
    if ($LASTEXITCODE -ne 0 -or $label -ne $run) { throw 'Container ownership unverified' }
    & docker --context desktop-linux stop --time 5 $id *> $null
    if ($LASTEXITCODE -ne 0) { throw 'Container cleanup failed' }
  }
}
