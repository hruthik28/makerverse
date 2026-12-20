param([string]$Root = (Join-Path $PSScriptRoot '../..'))
$ErrorActionPreference = 'Stop'
$rootPath = [IO.Path]::GetFullPath($Root)
$paths = [Collections.Generic.List[string]]::new()
foreach ($dir in @('backend/src','frontend/src','frontend/tests')) {
    foreach ($file in Get-ChildItem -LiteralPath (Join-Path $rootPath $dir) -Recurse -File) {
        $paths.Add([IO.Path]::GetRelativePath($rootPath, $file.FullName).Replace([char]92,[char]47))
    }
}
foreach ($name in @('backend/pom.xml','frontend/package.json','frontend/package-lock.json',
    'frontend/vite.config.ts','frontend/playwright.config.ts','frontend/tsconfig.json',
    'frontend/tsconfig.app.json','frontend/tsconfig.node.json','compose.yaml')) {
    if (Test-Path -LiteralPath (Join-Path $rootPath $name) -PathType Leaf) { $paths.Add($name) }
}
$paths.Sort([StringComparer]::Ordinal)
$lines = foreach ($path in $paths) {
    $hash = (Get-FileHash -LiteralPath (Join-Path $rootPath $path) -Algorithm SHA256).Hash
    "$path $hash"
}
$bytes = [Text.Encoding]::UTF8.GetBytes(($lines -join "`n") + "`n")
$digest = [Convert]::ToHexString([Security.Cryptography.SHA256]::HashData($bytes)).ToLowerInvariant()
Write-Output "source-set-sha256:$digest"
