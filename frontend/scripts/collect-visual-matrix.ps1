param(
    [Parameter(Mandatory)][string]$BuildIdentity,
    [Parameter(Mandatory)][string]$BrowserVersion,
    [Parameter(Mandatory)][string]$OutputDirectory
)

$ErrorActionPreference = 'Stop'
$frontend = Split-Path -Parent $PSScriptRoot
$source = Join-Path $frontend 'test-results/visual-matrix'
$names = @('dashboard', 'new-project', 'auth', 'book-entry', 'brick-entry')
foreach ($studio in @('paper', 'book', 'brick')) {
    foreach ($screen in @('workspace', 'materials', 'validation', 'instructions', 'export')) {
        $names += "$studio-$screen"
    }
}
$expected = foreach ($name in $names) {
    foreach ($width in @(1440, 900, 390)) { "$name-$width.png" }
}
foreach ($file in $expected) {
    if (-not (Test-Path -LiteralPath (Join-Path $source $file) -PathType Leaf)) {
        throw "Missing visual capture: $file"
    }
}
if (Test-Path -LiteralPath $OutputDirectory) { throw 'Output directory already exists' }
New-Item -ItemType Directory -Path $OutputDirectory | Out-Null
$captures = foreach ($file in $expected) {
    $target = Join-Path $OutputDirectory $file
    Copy-Item -LiteralPath (Join-Path $source $file) -Destination $target
    [ordered]@{ file = $file; bytes = (Get-Item -LiteralPath $target).Length
        sha256 = (Get-FileHash -LiteralPath $target -Algorithm SHA256).Hash }
}
$manifest = [ordered]@{ collectedUtc = [DateTime]::UtcNow.ToString('o')
    buildIdentity = $BuildIdentity; browserVersion = $BrowserVersion
    environment = 'Disposable local test'; captures = @($captures)
    limitation = 'Initial screen states only. Identity is supplied by the operator.' }
$bytes = [Text.Encoding]::UTF8.GetBytes(($manifest | ConvertTo-Json -Depth 5))
$stream = [IO.File]::Open((Join-Path $OutputDirectory 'manifest.json'), [IO.FileMode]::CreateNew)
try { $stream.Write($bytes, 0, $bytes.Length) } finally { $stream.Dispose() }
