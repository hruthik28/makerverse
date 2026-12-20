param([Parameter(Mandatory)][string]$Project)
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot '../../frontend/scripts/E2ESafety.ps1')
if ($Project -cnotmatch '^makerverse-e2e-[0-9a-f]{32}$') { throw 'Invalid disposable project' }
$context = (& docker context show).Trim()
$endpoint = (& docker --context $context context inspect $context | ConvertFrom-Json)[0].Endpoints.docker.Host
if (-not (Test-LocalDockerEndpoint $context $endpoint)) { throw 'Local Docker endpoint required' }
foreach ($kind in @('container','volume','network')) {
    if ($kind -eq 'container') {
        $items = @(& docker --context $context ps -aq --filter "label=com.docker.compose.project=$Project")
    } else {
        $items = @(& docker --context $context $kind ls -q --filter "label=com.docker.compose.project=$Project")
    }
    if ($LASTEXITCODE -ne 0 -or $items.Count -ne 0) { throw "Remaining or unverified project $kind resources" }
}
$tags = @(& docker --context $context image ls --format '{{.Repository}}:{{.Tag}}')
if ($LASTEXITCODE -ne 0) { throw 'Image inventory failed' }
$removed = @()
foreach ($tag in $tags | Where-Object { $_ -match ('^' + [regex]::Escape($Project) + '-[a-z0-9-]+:latest$') }) {
    $inspection = @(& docker --context $context image inspect $tag | ConvertFrom-Json)
    if ($LASTEXITCODE -ne 0 -or $inspection.Count -ne 1 -or
        $inspection[0].Config.Labels.'com.docker.compose.project' -cne $Project) {
        throw 'Project image ownership could not be established'
    }
    & docker --context $context image rm $tag | Out-Null
    if ($LASTEXITCODE -ne 0) { throw 'Owned project image removal failed' }
    $removed += $tag
}
Write-Output ('CleanupVerified ' + (@{ project = $Project; containers = 0; volumes = 0; networks = 0; removedImages = $removed } | ConvertTo-Json -Compress))
