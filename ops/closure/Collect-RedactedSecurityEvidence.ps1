param(
    [Parameter(Mandatory)][string]$InputDirectory,
    [Parameter(Mandatory)][string]$OutputDirectory,
    [Parameter(Mandatory)][string]$ExpectedEnvironmentId
)
$ErrorActionPreference = 'Stop'
# Offline only. Input must already be redacted and authorized for this destination.
$source = (Resolve-Path -LiteralPath $InputDirectory).Path
$destination = [IO.Path]::GetFullPath($OutputDirectory)
if (Test-Path -LiteralPath $destination) { throw 'Destination must not exist' }
$manifest = Get-Content -Raw -LiteralPath (Join-Path $source 'manifest.json') | ConvertFrom-Json -DateKind String
$names = @('manifest.json','redacted-config.json') + @($manifest.criteria | ForEach-Object { $_.file })
foreach ($name in $names) {
    if ($name -notmatch '^[A-Za-z0-9_-]+\.(txt|json|pdf)$') { throw 'Invalid evidence name' }
    $item = Get-Item -LiteralPath (Join-Path $source $name)
    if ($item.PSIsContainer -or ($item.Attributes -band [IO.FileAttributes]::ReparsePoint) -or $item.Length -gt 1MB) {
        throw 'Invalid evidence file'
    }
    # PDF content cannot be reliably inspected by this offline text collector.
    if ($item.Extension -eq '.pdf') { throw 'Provide redacted text or JSON evidence' }
    $content = Get-Content -Raw -LiteralPath $item.FullName
    if ($content -match '-----BEGIN .*PRIVATE KEY-----|\b(?:AKIA|ASIA)[A-Z0-9]{16}\b|\beyJ[A-Za-z0-9_-]{12,}\.[A-Za-z0-9_-]{12,}\.[A-Za-z0-9_-]{12,}\b|(?i)\b(?:password|secret|api[_-]?key|access[_-]?token)\b\s*[:=]\s*["''][A-Za-z0-9+/=_-]{12,}["'']|(?i)\b(?:postgres(?:ql)?|smtp|https?)://[^\s/:@]+:[^\s/@]+@') {
        throw 'Potential secret in evidence; review redaction before collection'
    }
}
& pwsh -NoProfile -File (Join-Path $PSScriptRoot 'Test-SecurityHandoff.ps1') -Directory $source -ExpectedEnvironmentId $ExpectedEnvironmentId
if ($LASTEXITCODE -ne 0) { throw 'Input validation failed' }
New-Item -ItemType Directory -Path $destination | Out-Null
foreach ($name in ($names | Select-Object -Unique)) {
    Copy-Item -LiteralPath (Join-Path $source $name) -Destination (Join-Path $destination $name)
}
& pwsh -NoProfile -File (Join-Path $PSScriptRoot 'Test-SecurityHandoff.ps1') -Directory $destination -ExpectedEnvironmentId $ExpectedEnvironmentId
if ($LASTEXITCODE -ne 0) { throw 'Copied package validation failed; inspect destination before use' }
$hashes = foreach ($name in ($names | Select-Object -Unique | Sort-Object)) {
    [ordered]@{ file = $name; sha256 = (Get-FileHash -LiteralPath (Join-Path $destination $name) -Algorithm SHA256).Hash.ToLowerInvariant() }
}
[ordered]@{ schemaVersion = 1; collectedUtc = [DateTime]::UtcNow.ToString('o'); artifacts = @($hashes) } |
    ConvertTo-Json -Depth 5 | Set-Content -Encoding utf8 (Join-Path $destination 'collection-index.json')
Write-Output 'Redacted package collected and structurally verified. Review observations before disposition.'
