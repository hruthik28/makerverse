param(
    [Parameter(Mandatory)][string]$BrowserVersion,
    [Parameter(Mandatory)][string]$OutputDirectory
)
$ErrorActionPreference = 'Stop'
$root = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../..'))
$output = [IO.Path]::GetFullPath($OutputDirectory)
if (Test-Path -LiteralPath $output) { throw 'Evidence output directory already exists' }
$identity = & (Join-Path $PSScriptRoot 'Get-SourceEvidenceIdentity.ps1') -Root $root
$visual = Join-Path $root 'frontend/test-results/visual'
$matrix = Join-Path $root 'frontend/test-results/visual-matrix'
$states = @{
    'dashboard-desktop' = @('Prototype dashboard','/','1440x960','prototype')
    'dashboard-small' = @('Prototype dashboard','/','390x844','prototype')
    'create-project-small' = @('Prototype project form','/#/new','390x844','prototype')
    'paper-workspace-desktop' = @('Prototype Paper workspace','/#/workspace/p1/paper','1440x960','prototype')
    'book-workspace-desktop' = @('Prototype Book workspace','Created from /#/new','1440x960','prototype')
    'brick-workspace-tablet' = @('Prototype Brick workspace','/#/workspace/p3/brick','900x900','prototype')
    'brick-workspace-small' = @('Prototype Brick workspace','/#/workspace/p3/brick','390x844','prototype')
    'book-calculation-390' = @('Book form','/#/book-calculation','390x844','authenticated')
    'book-calculation-900' = @('Book form','/#/book-calculation','900x900','authenticated')
    'book-calculation-results' = @('Book result','/#/book-calculation','1440x960','authenticated')
    'book-invalid-dimension' = @('Book invalid dimension','/#/book-calculation','1440x960','authenticated')
    'book-sheet-fit-failure' = @('Book nonfit result','/#/book-calculation','1440x960','authenticated')
    'brick-revision-history' = @('Brick history','Brick project history','1280x720','authenticated')
    'brick-current-readonly-mobile' = @('Brick current revision','Brick revision read','390x844','authenticated')
    'project-list-page-2' = @('Listing continuation','/#/projects?mode=live','1280x720','authenticated')
    'project-detail' = @('Project detail','Project detail','1280x720','authenticated')
    'projects-authenticated-empty' = @('Empty project listing','/#/projects?mode=live','1280x720','authenticated')
    'project-rename-mobile' = @('Rename form','Project detail','390x844','authenticated')
    'project-rename-conflict' = @('Rename conflict','Project detail','1440x960','simulated response')
}
$files = @(Get-ChildItem -LiteralPath $visual -Filter '*.png' -File)
$matrixFiles = @(Get-ChildItem -LiteralPath $matrix -Filter '*.png' -File)
if ($files.Count -ne $states.Count -or $matrixFiles.Count -ne 60) { throw 'Incomplete browser capture set' }
foreach ($file in $files) { if (!$states.ContainsKey($file.BaseName)) { throw 'Unknown visual capture' } }
New-Item -ItemType Directory -Path $output | Out-Null
$captures = @()
foreach ($file in @($files) + @($matrixFiles)) {
    if ($file.DirectoryName -eq $matrix) {
        if ($file.BaseName -notmatch '^(.+)-(1440|900|390)$') { throw 'Unknown matrix capture' }
        $screen = $Matches[1]; $width = $Matches[2]
        $state = @($screen, ('Route matrix: ' + $screen), ($width + 'px width'), 'prototype or entry screen')
        $name = 'matrix-' + $file.Name
    } else {
        $state = $states[$file.BaseName]; $name = $file.Name
    }
    $destination = Join-Path $output $name
    Copy-Item -LiteralPath $file.FullName -Destination $destination
    $captures += [ordered]@{ file = $name; state = $state[0]; route = $state[1]
        viewport = $state[2]; evidenceType = $state[3]; bytes = $file.Length
        sha256 = (Get-FileHash -LiteralPath $destination -Algorithm SHA256).Hash }
}
$manifest = [ordered]@{ collectedUtc = [DateTime]::UtcNow.ToString('o')
    environment = 'Local disposable E2E'; sourceIdentity = $identity; browserVersion = $BrowserVersion
    command = '.\frontend\scripts\test-e2e.ps1'; captures = $captures
    limitation = 'Source-set identity covers backend/src, frontend/src and tests, and selected build configuration. Screenshots do not establish owner approval.' }
$manifest | ConvertTo-Json -Depth 6 | Set-Content -LiteralPath (Join-Path $output 'manifest.json') -Encoding utf8
Write-Output "Collected $($captures.Count) captures for $identity"
