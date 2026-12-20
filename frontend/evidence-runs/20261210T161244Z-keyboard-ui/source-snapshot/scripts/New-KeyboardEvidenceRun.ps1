param(
  [Parameter(Mandatory = $false)]
  [string] $RunId = ((Get-Date).ToUniversalTime().ToString('yyyyMMddTHHmmssZ') + '-keyboard-ui')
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
$include = @(
  'package.json',
  'package-lock.json',
  'playwright.config.ts',
  'src\App.tsx',
  'src\styles.css',
  'tests\prototype.spec.ts',
  'scripts\New-KeyboardEvidenceRun.ps1'
)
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
$stdout = Join-Path $run 'playwright-stdout.txt'
$stderr = Join-Path $run 'playwright-stderr.txt'
$command = 'node node_modules/@playwright/test/cli.js test tests/prototype.spec.ts --grep-invert "frontend proxy reaches the real backend" --reporter=line --workers=1'
"Run ID: $RunId`nCommand: $command`nStarted UTC: $started`nNode: $(& node --version)`nnpm: $(& npm --version)`nScope: UI-only prototype tests; the real-backend health case is excluded and remains a separate backend integration check.`n" | Set-Content -LiteralPath $output -Encoding utf8

$process = Start-Process -FilePath 'node' -ArgumentList @(
  'node_modules/@playwright/test/cli.js', 'test', 'tests/prototype.spec.ts',
  '--grep-invert', '"frontend proxy reaches the real backend"', '--reporter=line', '--workers=1'
) -WorkingDirectory $frontend -RedirectStandardOutput $stdout -RedirectStandardError $stderr -PassThru -Wait
$exitCode = $process.ExitCode
Add-Content -LiteralPath $output -Value "`n--- stdout ---`n$(Get-Content -LiteralPath $stdout -Raw -ErrorAction SilentlyContinue)`n--- stderr ---`n$(Get-Content -LiteralPath $stderr -Raw -ErrorAction SilentlyContinue)" -Encoding utf8

$finished = (Get-Date).ToUniversalTime().ToString('o')
$status = if ($exitCode -eq 0) { 'PASS' } else { 'FAIL' }
$metadata = @(
  "runId=$RunId",
  "startedUtc=$started",
  "finishedUtc=$finished",
  "status=$status",
  "exitCode=$exitCode",
  "command=$command",
  "sourceManifestSha256=$sourceHash",
  'scope=Prototype UI keyboard, focus, responsive, contrast sample, and route tests only; no real backend, production functionality, manual usability, assistive-technology certification, or WCAG conformance claim.'
)
$metadata | Set-Content -LiteralPath (Join-Path $run 'RUN-METADATA.txt') -Encoding utf8

$all = Get-ChildItem -LiteralPath $run -File -Recurse | Where-Object { $_.Name -ne 'RUN-SHA256SUMS.txt' } | Sort-Object FullName
$hashes = foreach ($file in $all) {
  $relative = $file.FullName.Substring($run.Length).TrimStart('\','/').Replace('\','/')
  "$( (Get-FileHash -LiteralPath $file.FullName -Algorithm SHA256).Hash.ToLowerInvariant() )  $relative"
}
$hashes | Set-Content -LiteralPath (Join-Path $run 'RUN-SHA256SUMS.txt') -Encoding utf8
Get-ChildItem -LiteralPath $run -File -Recurse | ForEach-Object { $_.IsReadOnly = $true }
Write-Output "Keyboard UI evidence run: $run"
Write-Output "Status: $status; source manifest SHA-256: $sourceHash"
Write-Output "Run manifest SHA-256: $((Get-FileHash -LiteralPath (Join-Path $run 'RUN-SHA256SUMS.txt') -Algorithm SHA256).Hash.ToLowerInvariant())"
if ($exitCode -ne 0) { throw "Keyboard UI test failed; immutable evidence retained at $run" }
