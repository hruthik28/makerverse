param([Parameter(Mandatory)][string]$ManifestPath)
$ErrorActionPreference = 'Stop'
# Current local acceptance scope. A change to this policy requires a reviewed
# scope/disposition update. FAIL is always permitted and always incomplete.
$scope = [ordered]@{
    'paper'='NOT_SATISFIED'; 'book'='PASS'; 'brick'='PASS'
    'shared-assistance'='NOT_AUTHORIZED'; 'project-workflow'='NOT_AUTHORIZED'
    'conflict-recovery'='NOT_AUTHORIZED'; 'retention'='PASS'; 'stack'='PASS'
    'authentication'='PASS'; 'access-control'='BLOCKED'; 'export-resources'='BLOCKED'
    'accessibility-visual'='BLOCKED'; 'migration-recovery'='BLOCKED'; 'security-release'='BLOCKED'
}
$states = @('PASS','BLOCKED','NOT_AUTHORIZED','DEFERRED','NOT_SATISFIED','FAIL','NOT_APPLICABLE')
try {
    $path = (Resolve-Path -LiteralPath $ManifestPath).Path
    if ((Get-Item -LiteralPath $path).Length -gt 65536) { throw 'Manifest too large' }
    $root = Split-Path -Parent $path
    $raw = Get-Content -LiteralPath $path -Raw
    $doc = [System.Text.Json.JsonDocument]::Parse($raw)
    function Check-Duplicates($el) {
        if ($el.ValueKind -eq [System.Text.Json.JsonValueKind]::Object) {
            $seen = [Collections.Generic.HashSet[string]]::new([StringComparer]::Ordinal)
            foreach ($p in $el.EnumerateObject()) {
                if (-not $seen.Add($p.Name)) { throw 'Duplicate field' }
                Check-Duplicates $p.Value
            }
        } elseif ($el.ValueKind -eq [System.Text.Json.JsonValueKind]::Array) {
            foreach ($item in $el.EnumerateArray()) { Check-Duplicates $item }
        }
    }
    try {
        Check-Duplicates $doc.RootElement
        $version = $doc.RootElement.GetProperty('schemaVersion')
        if ($version.ValueKind -ne [System.Text.Json.JsonValueKind]::Number -or $version.GetRawText() -cne '2') {
            throw 'Unsupported schema version'
        }
    } finally { $doc.Dispose() }
    function Keys($o, $names) {
        if ($o -isnot [Collections.IDictionary] -or $o.Count -ne $names.Count) { throw 'Invalid fields' }
        foreach ($name in $names) { if (@($o.Keys) -cnotcontains $name) { throw 'Invalid fields' } }
    }
    $m = $raw | ConvertFrom-Json -AsHashtable -DateKind String
    Keys $m @('schemaVersion','environment','runReference','rows','counts')
    if ($m.environment -cne 'local-disposable' -or $m.runReference -isnot [string] -or
        $m.runReference -cnotmatch '^[A-Za-z0-9][A-Za-z0-9._-]{0,127}\z') { throw 'Invalid scope' }
    if ($m.rows -isnot [array] -or $m.rows.Count -ne $scope.Count) { throw 'Incomplete matrix' }
    Keys $m.counts $states
    $actual = @{}; foreach ($state in $states) { $actual[$state] = 0 }
    $seen = [Collections.Generic.HashSet[string]]::new([StringComparer]::Ordinal)
    foreach ($row in $m.rows) {
        Keys $row @('id','status','artifact','sha256','dispositionReference')
        if ($row.id -isnot [string] -or @($scope.Keys) -cnotcontains $row.id -or -not $seen.Add($row.id)) { throw 'Invalid criterion' }
        if ($row.status -isnot [string] -or $states -cnotcontains $row.status -or
            ($row.status -cne $scope[$row.id] -and $row.status -cne 'FAIL')) { throw 'Invalid disposition transition' }
        $actual[$row.status]++
        if ($row.artifact -isnot [string] -or $row.artifact -cnotmatch '^[A-Za-z0-9][A-Za-z0-9._-]{0,127}\z') { throw 'Invalid artifact' }
        if ($row.sha256 -isnot [string] -or $row.sha256 -cnotmatch '^[A-Fa-f0-9]{64}\z') { throw 'Invalid hash' }
        if ($row.dispositionReference -isnot [string] -or $row.dispositionReference -cnotmatch '^[A-Za-z0-9][A-Za-z0-9._-]{0,127}\z') { throw 'Invalid reference' }
        $file = Get-Item -LiteralPath (Join-Path $root $row.artifact)
        if ($file.PSIsContainer -or ($file.Attributes -band [IO.FileAttributes]::ReparsePoint)) { throw 'Invalid artifact file' }
        if ((Get-FileHash -LiteralPath $file.FullName -Algorithm SHA256).Hash -ine $row.sha256) { throw 'Artifact hash mismatch' }
    }
    foreach ($state in $states) {
        $n = $m.counts[$state]
        if (($n -isnot [int] -and $n -isnot [long]) -or $n -ne $actual[$state]) { throw 'Inconsistent counts' }
    }
    $outstanding = $scope.Count - $actual['PASS']
    Write-Output ("WP14 local dispositions: " + (($states | ForEach-Object { "$_=$($actual[$_])" }) -join ', ') + '. Owner disposition remains separate.')
    if ($outstanding -gt 0) { exit 2 }
} catch {
    Write-Error -Message 'WP14 evidence manifest rejected; inspect the controlled manifest and artifact hashes.' -ErrorAction Continue
    exit 1
}
