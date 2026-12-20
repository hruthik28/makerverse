param(
    [Parameter(Mandatory)][string] $Directory,
    [Parameter(Mandatory)][string] $ExpectedManifestSha256
)

$ErrorActionPreference = 'Stop'
$root = (Resolve-Path -LiteralPath $Directory).Path
$manifestPath = Join-Path $root 'manifest.json'
$actualManifestHash = (Get-FileHash -LiteralPath $manifestPath -Algorithm SHA256).Hash.ToLowerInvariant()
if ($actualManifestHash -cne $ExpectedManifestSha256.ToLowerInvariant()) {
    throw 'Manifest SHA-256 mismatch.'
}
$manifest = Get-Content -Raw -LiteralPath $manifestPath | ConvertFrom-Json
if ($manifest.schema -ne 1) { throw 'Unsupported manifest schema.' }
$expected = [Collections.Generic.Dictionary[string,object]]::new([StringComparer]::Ordinal)
foreach ($entry in $manifest.files) {
    if ($entry.path -match '(^/|\\|:|(^|/)\.\.(/|$))' -or $expected.ContainsKey($entry.path)) {
        throw "Invalid or duplicate manifest path $($entry.path)"
    }
    $expected.Add($entry.path, $entry)
}
$count = 0
foreach ($file in Get-ChildItem -LiteralPath $root -Recurse -Force -File) {
    if ($file.Attributes -band [IO.FileAttributes]::ReparsePoint) { throw 'Linked files are forbidden.' }
    $relative = [IO.Path]::GetRelativePath($root, $file.FullName).Replace([char]92, [char]47)
    if ($relative -ceq 'manifest.json') { continue }
    if (-not $expected.ContainsKey($relative)) { throw "Unexpected file $relative" }
    $entry = $expected[$relative]
    $hash = (Get-FileHash -LiteralPath $file.FullName -Algorithm SHA256).Hash.ToLowerInvariant()
    if ($file.Length -ne $entry.bytes -or $hash -cne $entry.sha256) {
        throw "File mismatch $relative"
    }
    $count++
}
if ($count -ne $expected.Count) { throw 'One or more manifest files are missing.' }
Write-Output "VERIFIED $count files $actualManifestHash"
