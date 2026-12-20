param(
  [Parameter(Mandatory = $false)]
  [string] $RunId = ((Get-Date).ToUniversalTime().ToString('yyyyMMddTHHmmssZ') + '-axe-a11y')
)

$ErrorActionPreference = 'Stop'
$repo = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
$frontend = Join-Path $repo 'frontend'
$root = Join-Path $frontend 'evidence-runs'
$run = Join-Path $root $RunId
if ($RunId -notmatch '^[A-Za-z0-9][A-Za-z0-9._-]{2,79}$') { throw 'RunId must be 3-80 safe filename characters.' }
if (Test-Path -LiteralPath $run) { throw "Evidence run already exists and will not be overwritten: $run" }
New-Item -ItemType Directory -Path $run -Force | Out-Null
$started = (Get-Date).ToUniversalTime().ToString('o')
$snapshot = Join-Path $run 'source-snapshot'
New-Item -ItemType Directory -Path $snapshot | Out-Null
$include = @('package.json','package-lock.json','playwright.config.ts','src\App.tsx','src\api\client.ts','src\styles.css','tests\accessibility.spec.ts','scripts\New-A11yEvidenceRun.ps1')
foreach ($relative in $include) {
  $source = Join-Path $frontend $relative
  if (-not (Test-Path -LiteralPath $source)) { throw "Required evidence source is missing: $relative" }
  $destination = Join-Path $snapshot $relative
  New-Item -ItemType Directory -Path (Split-Path -Parent $destination) -Force | Out-Null
  Copy-Item -LiteralPath $source -Destination $destination
}
$sourceLines = Get-ChildItem -LiteralPath $snapshot -File -Recurse | Sort-Object FullName | ForEach-Object {
  $relative = $_.FullName.Substring($snapshot.Length).TrimStart('\','/').Replace('\','/')
  "$( (Get-FileHash -LiteralPath $_.FullName -Algorithm SHA256).Hash.ToLowerInvariant() )  $relative"
}
$sourceLines | Set-Content -LiteralPath (Join-Path $run 'SOURCE-SHA256SUMS.txt') -Encoding utf8
$sourceHash = (Get-FileHash -LiteralPath (Join-Path $run 'SOURCE-SHA256SUMS.txt') -Algorithm SHA256).Hash.ToLowerInvariant()
$output = Join-Path $run 'playwright-output.txt'
$command = 'node node_modules/@playwright/test/cli.js test tests/accessibility.spec.ts --reporter=line --workers=1'
"Run ID: $RunId`nCommand: $command`nStarted UTC: $started`nNode: $(& node --version)`nnpm: $(& npm --version)`n" | Set-Content -LiteralPath $output -Encoding utf8
Push-Location $frontend
try {
  $previous = $ErrorActionPreference
  $ErrorActionPreference = 'Continue'
  & node node_modules/@playwright/test/cli.js test tests/accessibility.spec.ts --reporter=line --workers=1 2>&1 | Tee-Object -FilePath $output -Append
  $exitCode = $LASTEXITCODE
  $ErrorActionPreference = $previous
} finally { Pop-Location }
$finished = (Get-Date).ToUniversalTime().ToString('o')
$status = if ($exitCode -eq 0) { 'PASS' } else { 'FAIL' }
$metadata = @("runId=$RunId", "startedUtc=$started", "finishedUtc=$finished", "status=$status", "exitCode=$exitCode", "command=$command", "sourceManifestSha256=$sourceHash", 'scope=Prototype-only axe automated accessibility scan across responsive routes and selected states; no backend, manual usability, assistive-technology certification, or production feature claim.')
$metadata | Set-Content -LiteralPath (Join-Path $run 'RUN-METADATA.txt') -Encoding utf8
$all = Get-ChildItem -LiteralPath $run -File -Recurse | Where-Object { $_.Name -ne 'RUN-SHA256SUMS.txt' } | Sort-Object FullName
$hashes = foreach ($file in $all) {
  $relative = $file.FullName.Substring($run.Length).TrimStart('\','/').Replace('\','/')
  "$( (Get-FileHash -LiteralPath $file.FullName -Algorithm SHA256).Hash.ToLowerInvariant() )  $relative"
}
$hashes | Set-Content -LiteralPath (Join-Path $run 'RUN-SHA256SUMS.txt') -Encoding utf8
Get-ChildItem -LiteralPath $run -File -Recurse | ForEach-Object { $_.IsReadOnly = $true }
Write-Output "Accessibility evidence run: $run"
Write-Output "Status: $status; source manifest SHA-256: $sourceHash"
Write-Output "Run manifest SHA-256: $((Get-FileHash -LiteralPath (Join-Path $run 'RUN-SHA256SUMS.txt') -Algorithm SHA256).Hash.ToLowerInvariant())"
if ($exitCode -ne 0) { throw "Accessibility test failed; immutable evidence retained at $run" }
