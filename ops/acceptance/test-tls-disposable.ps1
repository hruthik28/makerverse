# Local Docker only. TLS keys exist only inside the disposable container.
$ErrorActionPreference='Stop'
. (Join-Path $PSScriptRoot '../../frontend/scripts/E2ESafety.ps1')
$endpoint = (& docker --context desktop-linux context inspect desktop-linux | ConvertFrom-Json)[0].Endpoints.docker.Host
if ($LASTEXITCODE -ne 0 -or !(Test-LocalDockerEndpoint 'desktop-linux' $endpoint)) {
  throw 'Local Docker endpoint required.'
}
$run=[guid]::NewGuid().ToString('N')
$id=$null
try {
  $id=(& docker --context desktop-linux run --pull never --detach --rm --network none --tmpfs /var/lib/postgresql/data --label "makerverse.tls-test=$run" --name "makerverse-tls-$run" -e POSTGRES_HOST_AUTH_METHOD=trust -e POSTGRES_DB=makerverse docker.io/library/postgres:17.12@sha256:e711be2c7ff64c9eb8883fc87571621be6caa2f943d825a49e5d20ac5b0221d7).Trim()
  if ($LASTEXITCODE -ne 0 -or $id -notmatch '^[0-9a-f]{64}$') { throw 'Container unavailable' }
  $ready=$false
  for ($i=0;$i -lt 60;$i++) {
    & docker --context desktop-linux exec $id pg_isready -U postgres -d makerverse *> $null
    if ($LASTEXITCODE -eq 0) { $ready=$true; break }
    Start-Sleep -Seconds 1
  }
  if (!$ready) { throw 'Database not ready' }
  & docker --context desktop-linux cp (Join-Path $PSScriptRoot 'test-tls-disposable.sh') "${id}:/tmp/tls.sh"
  if ($LASTEXITCODE -ne 0) { throw 'Fixture copy failed' }
  & docker --context desktop-linux exec -e MAKERVERSE_DISPOSABLE_TLS_FIXTURE=network-disabled $id sh /tmp/tls.sh
  if ($LASTEXITCODE -ne 0) { throw 'TLS test failed' }
} finally {
  if ($id -match '^[0-9a-f]{64}$') {
    $label=& docker --context desktop-linux inspect --format '{{ index .Config.Labels "makerverse.tls-test" }}' $id 2>$null
    if ($LASTEXITCODE -ne 0 -or $label -ne $run) { throw 'Container ownership unverified' }
    & docker --context desktop-linux stop --time 5 $id *> $null
  }
}
