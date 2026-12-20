param(
  [Parameter(Mandatory = $false)]
  [string] $RunId = ((Get-Date).ToUniversalTime().ToString('yyyyMMddTHHmmssZ') + '-feasibility')
)

$ErrorActionPreference = 'Stop'
$repo = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
$javaHome = if ($env:JAVA_HOME -and (Test-Path (Join-Path $env:JAVA_HOME 'bin\java.exe'))) { $env:JAVA_HOME } else { (Split-Path -Parent (Split-Path -Parent (Get-Command java -ErrorAction Stop).Source)) }
$javaExe = Join-Path $javaHome 'bin\java.exe'
if (-not (Test-Path -LiteralPath $javaExe)) { throw "Java 21 executable not found: $javaExe" }
$env:JAVA_HOME = $javaHome
$env:Path = (Join-Path $javaHome 'bin') + ';' + $env:Path
$runRoot = Join-Path $repo 'feasibility\evidence-runs'
$run = Join-Path $runRoot $RunId
$startedUtc = (Get-Date).ToUniversalTime().ToString('o')

if ($RunId -notmatch '^[A-Za-z0-9][A-Za-z0-9._-]{2,79}$') { throw 'RunId must be 3-80 safe filename characters.' }
if (Test-Path -LiteralPath $run) { throw "Evidence run already exists and will not be overwritten: $run" }
New-Item -ItemType Directory -Path $runRoot -Force | Out-Null
New-Item -ItemType Directory -Path $run -ErrorAction Stop | Out-Null

$snapshot = Join-Path $run 'source-snapshot'
New-Item -ItemType Directory -Path $snapshot | Out-Null
$include = @(
  'feasibility\pom.xml', 'feasibility\README.md', 'feasibility\scripts\New-EvidenceRun.ps1',
  'feasibility\t08-paper\pom.xml', 'feasibility\t08-paper\src',
  'feasibility\t09-book\pom.xml', 'feasibility\t09-book\src',
  'feasibility\t10-brick\pom.xml', 'feasibility\t10-brick\src',
  'feasibility\fixtures'
)
foreach ($relative in $include) {
  $source = Join-Path $repo $relative
  if (-not (Test-Path -LiteralPath $source)) { throw "Required evidence input is missing: $relative" }
  $destination = Join-Path $snapshot $relative
  $parent = Split-Path -Parent $destination
  New-Item -ItemType Directory -Path $parent -Force | Out-Null
  Copy-Item -LiteralPath $source -Destination $destination -Recurse -Force
}

$commands = [System.Collections.Generic.List[string]]::new()
$log = Join-Path $run 'execution.log'
"Run ID: $RunId" | Set-Content -LiteralPath $log -Encoding utf8
"Started UTC: $startedUtc" | Add-Content -LiteralPath $log -Encoding utf8
"Working directory: $repo" | Add-Content -LiteralPath $log -Encoding utf8

function Invoke-Logged([string] $Description, [scriptblock] $Command) {
  $commands.Add($Description)
  "`n>>> $Description" | Add-Content -LiteralPath $log -Encoding utf8
  $previousErrorAction = $ErrorActionPreference
  $ErrorActionPreference = 'Continue'
  & $Command 2>&1 | ForEach-Object {
    $line = $_.ToString()
    Write-Output $line
    Add-Content -LiteralPath $log -Value $line -Encoding utf8
  }
  $commandExitCode = $LASTEXITCODE
  $ErrorActionPreference = $previousErrorAction
  if ($null -ne $commandExitCode -and $commandExitCode -ne 0) { throw "Command failed ($commandExitCode): $Description. Run is retained at $run" }
}

Invoke-Logged "& '$javaExe' -version" { & $javaExe -version }
Invoke-Logged 'mvn -version' { mvn -version }
Invoke-Logged 'mvn -B -f feasibility/pom.xml verify' { mvn -B -f (Join-Path $repo 'feasibility\pom.xml') verify }

$artifactRoot = Join-Path $run 'artifacts'
foreach ($studio in @('T08','T09','T10')) { New-Item -ItemType Directory -Path (Join-Path $artifactRoot $studio) -Force | Out-Null }
$cp = @(
  @('T08', 'feasibility\t08-paper\target\classes', 'com.makerverse.feasibility.paper.PaperCli', @('feasibility\fixtures\t08-paper-cases.csv')),
  @('T09', 'feasibility\t09-book\target\classes', 'com.makerverse.feasibility.book.BookCli', @('feasibility\fixtures\t09-book-cases.csv')),
  @('T10', 'feasibility\t10-brick\target\classes', 'com.makerverse.feasibility.brick.BrickCli', @('feasibility\fixtures\t10-brick-catalogue.csv','feasibility\fixtures\t10-brick-cases.csv'))
)
foreach ($entry in $cp) {
  $studio, $classes, $main, $fixturePaths = $entry
  $cliArgs = @('-cp', (Join-Path $repo $classes), $main) + @($fixturePaths | ForEach-Object { Join-Path $repo $_ }) + (Join-Path $artifactRoot $studio)
  $description = "& '$javaExe' $($cliArgs -join ' ')"
  Invoke-Logged $description { & $javaExe @cliArgs }
}

$benchmarkRoot = Join-Path $artifactRoot 'benchmarks'
New-Item -ItemType Directory -Path $benchmarkRoot -Force | Out-Null
$benchmarks = @(
  @('T08-Paper', 'feasibility\t08-paper\target\classes', 'com.makerverse.feasibility.paper.PaperBenchmarkCli'),
  @('T09-Book', 'feasibility\t09-book\target\classes', 'com.makerverse.feasibility.book.BookBenchmarkCli'),
  @('T10-Brick', 'feasibility\t10-brick\target\classes', 'com.makerverse.feasibility.brick.BrickBenchmarkCli')
)
foreach ($entry in $benchmarks) {
  $name, $classes, $main = $entry
  $output = Join-Path $benchmarkRoot "$name.csv"
  $cliArgs = @('-cp', (Join-Path $repo $classes), $main, $output)
  $description = "& '$javaExe' $($cliArgs -join ' ')"
  Invoke-Logged $description { & $javaExe @cliArgs }
}

"Finished UTC: $((Get-Date).ToUniversalTime().ToString('o'))" | Add-Content -LiteralPath $log -Encoding utf8
$gitHead = 'NO_COMMIT_RECORDED (repository inspection found no HEAD)'
$gitRemotes = 'NONE (repository inspection found no configured remote)'
$sourceFiles = Get-ChildItem -LiteralPath $snapshot -File -Recurse | Sort-Object FullName
$sourceManifest = foreach ($file in $sourceFiles) {
  $relative = $file.FullName.Substring($snapshot.Length).TrimStart('\','/').Replace('\','/')
  "$( (Get-FileHash -LiteralPath $file.FullName -Algorithm SHA256).Hash.ToLowerInvariant() )  $relative"
}
$sourceManifest | Set-Content -LiteralPath (Join-Path $run 'SOURCE-SHA256SUMS.txt') -Encoding utf8
$sourceDigest = (Get-FileHash -LiteralPath (Join-Path $run 'SOURCE-SHA256SUMS.txt') -Algorithm SHA256).Hash.ToLowerInvariant()
$meta = @(
  "runId=$RunId", "startedUtc=$startedUtc", "finishedUtc=$((Get-Date).ToUniversalTime().ToString('o'))", "gitHead=$gitHead", "gitRemotes=$gitRemotes",
  "sourceManifestSha256=$sourceDigest", 'comparisonStatus=BLOCKED_UNTIL_INDEPENDENT_EXPECTED_OUTPUTS_ARE_FROZEN',
  'physicalValidation=NOT_PERFORMED', 'productionUse=PROHIBITED', "commands=$($commands -join ' || ')"
)
$meta | Set-Content -LiteralPath (Join-Path $run 'RUN-METADATA.txt') -Encoding utf8

$allFiles = Get-ChildItem -LiteralPath $run -File -Recurse | Where-Object { $_.Name -ne 'RUN-SHA256SUMS.txt' } | Sort-Object FullName
$hashes = foreach ($file in $allFiles) {
  $relative = $file.FullName.Substring($run.Length).TrimStart('\','/').Replace('\','/')
  "$( (Get-FileHash -LiteralPath $file.FullName -Algorithm SHA256).Hash.ToLowerInvariant() )  $relative"
}
$hashes | Set-Content -LiteralPath (Join-Path $run 'RUN-SHA256SUMS.txt') -Encoding utf8
Get-ChildItem -LiteralPath $run -File -Recurse | ForEach-Object { $_.IsReadOnly = $true }
Write-Output "Evidence run created: $run"
Write-Output "Source manifest SHA-256: $sourceDigest"
Write-Output "Run hashes: $(Join-Path $run 'RUN-SHA256SUMS.txt')"
