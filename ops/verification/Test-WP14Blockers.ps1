param([Parameter(Mandatory)][string]$ManifestPath, [Parameter(Mandatory)][string]$RegisterPath)
$ErrorActionPreference = 'Stop'
try {
    # The baseline validator checks artifact hashes and complete criterion coverage.
    & pwsh -NoProfile -File (Join-Path $PSScriptRoot 'Test-WP14Evidence.ps1') -ManifestPath $ManifestPath *> $null
    if ($LASTEXITCODE -ne 2) { throw 'Expected a valid manifest with unresolved blockers' }
    function Read-StrictJson($Path) {
        if ((Get-Item -LiteralPath $Path).Length -gt 65536) { throw 'Document too large' }
        $raw = Get-Content -LiteralPath $Path -Raw
        if ($raw.Length -gt 65536) { throw 'Document too large' }
        $doc = [System.Text.Json.JsonDocument]::Parse($raw)
        function Check-Unique($el) {
            if ($el.ValueKind -eq [System.Text.Json.JsonValueKind]::Object) {
                $seen = [Collections.Generic.HashSet[string]]::new([StringComparer]::Ordinal)
                foreach ($p in $el.EnumerateObject()) { if (-not $seen.Add($p.Name)) { throw 'Duplicate field' }; Check-Unique $p.Value }
            } elseif ($el.ValueKind -eq [System.Text.Json.JsonValueKind]::Array) {
                foreach ($item in $el.EnumerateArray()) { Check-Unique $item }
            }
        }
        try { Check-Unique $doc.RootElement } finally { $doc.Dispose() }
        return ($raw | ConvertFrom-Json -AsHashtable -DateKind String)
    }
    function Require-Fields($obj, [string[]]$names) {
        if ($obj -isnot [Collections.IDictionary] -or $obj.Count -ne $names.Count) { throw 'Invalid fields' }
        foreach ($name in $names) { if (@($obj.Keys) -cnotcontains $name) { throw 'Invalid fields' } }
    }
    $manifest = Read-StrictJson $ManifestPath
    $register = Read-StrictJson $RegisterPath
    Require-Fields $register @('schemaVersion','runReference','blockers')
    if ($register.schemaVersion -isnot [long] -and $register.schemaVersion -isnot [int]) { throw 'Invalid version' }
    if ($register.schemaVersion -ne 2 -or $register.runReference -cne $manifest.runReference) { throw 'Invalid scope' }
    $blocked = @($manifest.rows | Where-Object status -CNE 'PASS' | ForEach-Object id)
    if ($register.blockers -isnot [array] -or $register.blockers.Count -ne $blocked.Count) { throw 'Incomplete blockers' }
    $seen = [Collections.Generic.HashSet[string]]::new([StringComparer]::Ordinal)
    $docs = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../../docs'))
    foreach ($item in $register.blockers) {
        Require-Fields $item @('id','status','kind','action','evidence')
        if ($item.id -isnot [string] -or $blocked -cnotcontains $item.id -or -not $seen.Add($item.id)) { throw 'Invalid blocker' }
        $row = @($manifest.rows | Where-Object id -CEQ $item.id)[0]
        if ($item.status -cne $row.status) { throw 'Disposition mismatch' }
        $kinds = @{ NOT_AUTHORIZED=@('authorization'); NOT_SATISFIED=@('authorization'); BLOCKED=@('target-evidence','owner-disposition'); FAIL=@('local-failure') }
        if (-not $kinds.ContainsKey($item.status) -or $kinds[$item.status] -cnotcontains $item.kind) { throw 'Invalid blocker kind' }
        if ($item.action -isnot [string] -or $item.action.Trim().Length -lt 20 -or $item.action.Length -gt 500) { throw 'Missing action' }
        if ($item.evidence -isnot [string] -or $item.evidence -cnotmatch '^[A-Za-z0-9][A-Za-z0-9_-]*(\.md)?$') { throw 'Invalid evidence reference' }
        $name = if ($item.evidence.EndsWith('.md')) { $item.evidence } else { $item.evidence + '.md' }
        if (-not (Test-Path -LiteralPath (Join-Path $docs $name) -PathType Leaf)) { throw 'Missing evidence reference' }
    }
    Write-Output "WP14 blocker register covers $($seen.Count) non-PASS rows with matching dispositions. Evidence and owner decisions remain unverified."
} catch {
    Write-Error -Message 'WP14 blocker register rejected.' -ErrorAction Continue
    exit 1
}
