$ErrorActionPreference = 'Stop'
$frontendRoot = Split-Path -Parent $PSScriptRoot
$allowed = @(Get-Content -LiteralPath (Join-Path $frontendRoot '.dockerignore'))
$required = @('package.json', 'package-lock.json', 'index.html', 'vite.config.ts', 'tsconfig.json')
foreach ($directory in @('src', 'public')) {
    $required += @(Get-ChildItem -LiteralPath (Join-Path $frontendRoot $directory) -Recurse -File |
        Where-Object { $_.Name -notmatch '\.test\.' } |
        ForEach-Object { $_.FullName.Substring($frontendRoot.Length + 1).Replace('\', '/') })
}
$missing = @($required | Where-Object { $allowed -notcontains "!$_" })
if ($missing.Count -gt 0) {
    throw "Frontend build context omits required files: $($missing -join ', ')"
}
Write-Output "Frontend build context includes all $($required.Count) required files."
