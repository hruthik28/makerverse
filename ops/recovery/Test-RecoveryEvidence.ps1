param([Parameter(Mandatory)][string]$ManifestPath)
$ErrorActionPreference = 'Stop'
# Offline only. This validator never connects to a database or approves recovery.
function Assert-Keys($Object, [string[]]$Names) {
    if ($Object -isnot [System.Collections.IDictionary]) { throw 'Expected object' }
    $actual = @($Object.Keys)
    if ($actual.Count -ne $Names.Count) { throw 'Unexpected or missing fields' }
    foreach ($name in $Names) { if ($actual -cnotcontains $name) { throw 'Unexpected or missing fields' } }
}
function Assert-Reference($Value) {
    if ($Value -isnot [string] -or $Value -cnotmatch '^[A-Za-z0-9][A-Za-z0-9._/-]{0,127}$') { throw 'Invalid evidence reference' }
}
try {
    # Bound the input before decoding or parsing, including files that grow
    # while being read. Do not allocate memory based on an untrusted file size.
    $buffer = [byte[]]::new(16385)
    $stream = [IO.File]::OpenRead($ManifestPath)
    try {
        $count = 0
        while ($count -lt $buffer.Length) {
            $read = $stream.Read($buffer, $count, $buffer.Length - $count)
            if ($read -eq 0) { break }
            $count += $read
        }
    } finally { $stream.Dispose() }
    if ($count -gt 16384) { throw 'Manifest too large' }
    $utf8 = [Text.UTF8Encoding]::new($false, $true)
    $json = $utf8.GetString($buffer, 0, $count).TrimStart([char]0xFEFF)
    function Assert-UniqueProperties($Element) {
        if ($Element.ValueKind -eq [System.Text.Json.JsonValueKind]::Object) {
            $seen = [System.Collections.Generic.HashSet[string]]::new([StringComparer]::Ordinal)
            foreach ($property in $Element.EnumerateObject()) {
                if (-not $seen.Add($property.Name)) { throw 'Duplicate field' }
                Assert-UniqueProperties $property.Value
            }
        }
    }
    $document = [System.Text.Json.JsonDocument]::Parse($json)
    try { Assert-UniqueProperties $document.RootElement } finally { $document.Dispose() }
    $m = $json | ConvertFrom-Json -AsHashtable -DateKind String
    Assert-Keys $m @('schemaVersion','environment','authorizationReference','sourceClusterSha256','targetClusterSha256','backupSha256','migrationVersion','startedUtc','finishedUtc','rtoLimitSeconds','rpoLimitSeconds','dataLossSeconds','checks','evidenceReference')
    if (($m.schemaVersion -isnot [long] -and $m.schemaVersion -isnot [int]) -or $m.schemaVersion -ne 1 -or
        $m.environment -isnot [string] -or $m.environment -cne 'isolated-nonproduction') { throw 'Unsupported evidence scope or version' }
    Assert-Reference $m.authorizationReference
    Assert-Reference $m.evidenceReference
    foreach ($key in @('sourceClusterSha256','targetClusterSha256','backupSha256')) {
        if ($m[$key] -isnot [string] -or $m[$key] -cnotmatch '^[A-Fa-f0-9]{64}$') { throw 'Invalid SHA256' }
    }
    if ($m.sourceClusterSha256 -ieq $m.targetClusterSha256) { throw 'Cross-cluster evidence requires distinct cluster identities' }
    if ($m.migrationVersion -isnot [string] -or $m.migrationVersion -cnotmatch '^[1-9][0-9]{0,5}$') { throw 'Invalid migration version' }
    foreach ($key in @('startedUtc','finishedUtc')) {
        if ($m[$key] -isnot [string] -or $m[$key] -cnotmatch '^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}Z$') { throw 'UTC timestamps required' }
    }
    $start = [DateTimeOffset]::ParseExact($m.startedUtc,'yyyy-MM-ddTHH:mm:ssZ',[Globalization.CultureInfo]::InvariantCulture,[Globalization.DateTimeStyles]::AssumeUniversal)
    $end = [DateTimeOffset]::ParseExact($m.finishedUtc,'yyyy-MM-ddTHH:mm:ssZ',[Globalization.CultureInfo]::InvariantCulture,[Globalization.DateTimeStyles]::AssumeUniversal)
    foreach ($key in @('rtoLimitSeconds','rpoLimitSeconds','dataLossSeconds')) {
        if ($m[$key] -isnot [long] -and $m[$key] -isnot [int]) { throw 'Integer durations required' }
        if ($m[$key] -lt 0) { throw 'Negative duration' }
    }
    if ($end -lt $start -or ($end - $start).TotalSeconds -gt $m.rtoLimitSeconds -or $m.dataLossSeconds -gt $m.rpoLimitSeconds) { throw 'Recovery objective exceeded or invalid timing' }
    $required = @('backupIntegrity','restore','migrationHistory','schema','data','ownership','privileges','cleanup')
    Assert-Keys $m.checks $required
    foreach ($key in $required) { if ($m.checks[$key] -isnot [bool] -or -not $m.checks[$key]) { throw "Unverified check: $key" } }
    Write-Output 'Evidence manifest structurally valid; independent evidence review and authorization still required.'
} catch {
    # Do not echo manifest contents or parser errors containing input.
    Write-Error -Message 'Recovery evidence manifest rejected. Check scope, identity, timings and required checks.' -ErrorAction Continue
    exit 1
}
