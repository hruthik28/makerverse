param(
    [Parameter(Mandatory)][string]$BuildIdentity,
    [Parameter(Mandatory)][string]$BrowserVersion,
    [Parameter(Mandatory)][string]$OutputManifest
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$captures = @(
    @{ file = 'dashboard-desktop.png'; state = 'Prototype dashboard desktop'; route = '/' },
    @{ file = 'dashboard-small.png'; state = 'Prototype dashboard small'; route = '/' },
    @{ file = 'create-project-small.png'; state = 'Prototype create form small'; route = '/#/new' },
    @{ file = 'paper-workspace-desktop.png'; state = 'Prototype Paper workspace'; route = '/#/workspace/p1/paper' },
    @{ file = 'book-workspace-desktop.png'; state = 'Prototype Book workspace'; route = 'Created from /#/new' },
    @{ file = 'brick-workspace-tablet.png'; state = 'Prototype Brick workspace tablet'; route = '/#/workspace/p3/brick' },
    @{ file = 'brick-workspace-small.png'; state = 'Prototype Brick workspace small'; route = '/#/workspace/p3/brick' },
    @{ file = 'book-calculation-390.png'; state = 'Authenticated Book form, 390px'; route = '/#/book-calculation' },
    @{ file = 'book-calculation-900.png'; state = 'Authenticated Book form, 900px'; route = '/#/book-calculation' },
    @{ file = 'book-calculation-results.png'; state = 'Authenticated Book result'; route = '/#/book-calculation' },
    @{ file = 'brick-revision-history.png'; state = 'Authenticated Brick history'; route = 'Project revision history; dynamic project ID' },
    @{ file = 'project-list-page-2.png'; state = 'Authenticated listing continuation'; route = '/#/projects?mode=live' },
    @{ file = 'project-detail.png'; state = 'Authenticated shell detail'; route = 'Project detail; dynamic project ID' },
    @{ file = 'project-rename-mobile.png'; state = 'Authenticated rename form, 390px'; route = 'Project detail; dynamic project ID' },
    @{ file = 'project-rename-conflict.png'; state = 'Rename conflict, simulated 409'; route = 'Project detail; dynamic project ID' }
)
$entries = foreach ($capture in $captures) {
    $path = Join-Path $root ("test-results/visual/" + $capture.file)
    if (-not (Test-Path -LiteralPath $path -PathType Leaf)) { throw "Missing capture: $($capture.file)" }
    $item = Get-Item -LiteralPath $path
    [ordered]@{ file = $capture.file; state = $capture.state; route = $capture.route
        bytes = $item.Length; sha256 = (Get-FileHash -LiteralPath $path -Algorithm SHA256).Hash
        fileModifiedUtc = $item.LastWriteTimeUtc.ToString('o') }
}
$manifest = [ordered]@{ collectedUtc = [DateTime]::UtcNow.ToString('o'); environment = 'Disposable local test'
    buildIdentity = $BuildIdentity; browserVersion = $BrowserVersion; captures = @($entries)
    limitation = 'Build and browser identities supplied by operator; hashes establish file integrity only.' }
$bytes = [Text.Encoding]::UTF8.GetBytes(($manifest | ConvertTo-Json -Depth 6))
$stream = [IO.File]::Open($OutputManifest, [IO.FileMode]::CreateNew, [IO.FileAccess]::Write)
try { $stream.Write($bytes, 0, $bytes.Length) } finally { $stream.Dispose() }
