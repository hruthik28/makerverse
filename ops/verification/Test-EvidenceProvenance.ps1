param([string]$Root = (Join-Path $PSScriptRoot '../..'))
$ErrorActionPreference = 'Stop'
$base = [IO.Path]::GetFullPath($Root)
$failures = [Collections.Generic.List[string]]::new()
$checked = 0
foreach ($manifest in Get-ChildItem -LiteralPath (Join-Path $base 'docs/evidence') -Recurse -Filter manifest.json) {
    $data = Get-Content -LiteralPath $manifest.FullName -Raw | ConvertFrom-Json -AsHashtable
    if ($data.Contains('captures')) {
        foreach ($capture in $data.captures) {
            $path = Join-Path $manifest.DirectoryName $capture.file
            $checked++
            if (!(Test-Path -LiteralPath $path -PathType Leaf) -or
                (Get-Item -LiteralPath $path).Length -ne $capture.bytes -or
                (Get-FileHash -LiteralPath $path -Algorithm SHA256).Hash -ine $capture.sha256) {
                $failures.Add("Capture: $($manifest.Directory.Name)/$($capture.file)")
            }
        }
    } elseif ($data.Contains('rows')) {
        foreach ($row in $data.rows) {
            $path = Join-Path $manifest.DirectoryName $row.artifact
            $checked++
            if (!(Test-Path -LiteralPath $path -PathType Leaf) -or
                (Get-FileHash -LiteralPath $path -Algorithm SHA256).Hash -ine $row.sha256) {
                $failures.Add("Artifact: $($manifest.Directory.Name)/$($row.id)")
            }
        }
    }
}
$protected = @{
    'CONFIGURATION_FINGERPRINT_VECTORS.json' = '52BE1DABAF3D168384017341C74AB2E137AC34F8286E70788623B98E0E4B7565'
    'CONFIGURATION_FINGERPRINT_INPUT_VECTORS.json' = '27BCB85FA5EE4678E92951DF44B3E74BE150DECEA47DA502CCE18EAEB1997775'
}
foreach ($name in $protected.Keys) {
    $hash = (Get-FileHash -LiteralPath (Join-Path $base "docs/$name") -Algorithm SHA256).Hash
    Write-Output "$name $hash"
    if ($hash -ne $protected[$name]) { $failures.Add("Protected hash: $name") }
}
$links = 0
foreach ($name in @('PROJECT_STATUS.md','IMPLEMENTATION_PLAN.md','PHASE_7_IMPLEMENTATION_BACKLOG.md',
    'API_SPECIFICATION.md','DATA_MODEL.md','TEST_STRATEGY.md','PAPER_LOCAL_ACCEPTANCE.md',
    'WP11_VISUAL_EVIDENCE.md','WP14_ACCEPTANCE_PROCEDURE.md','PHASE_7_ACCEPTANCE_EVIDENCE.md',
    'OD_07_LOCAL_RESOURCE_EVIDENCE.md','EVIDENCE_INTEGRITY_AUDIT_20261218.md')) {
    $file = Join-Path $base "docs/$name"
    foreach ($match in [regex]::Matches((Get-Content -LiteralPath $file -Raw), '\[[^\]]*\]\(([^)]+)\)')) {
        $target = $match.Groups[1].Value.Split('#')[0]
        if (!$target -or $target -match '^[a-zA-Z][a-zA-Z0-9+.-]*:') { continue }
        $links++
        $path = Join-Path (Split-Path -Parent $file) ([Uri]::UnescapeDataString($target))
        if (!(Test-Path -LiteralPath $path)) { $failures.Add("Link: $name -> $target") }
    }
}
foreach ($line in Get-Content -LiteralPath (Join-Path $base 'docs/WP11_VISUAL_EVIDENCE.md')) {
    foreach ($match in [regex]::Matches($line, '\[[^\]]+\]\((evidence/[^)]+)\) `([A-F0-9]{64})`')) {
        $path = Join-Path (Join-Path $base 'docs') $match.Groups[1].Value
        $checked++
        if (!(Test-Path -LiteralPath $path -PathType Leaf) -or
            (Get-FileHash -LiteralPath $path -Algorithm SHA256).Hash -ine $match.Groups[2].Value) {
            $failures.Add("Inline image hash: $($match.Groups[1].Value)")
        }
    }
}
$measurement = Join-Path $base 'docs/evidence/wp12-20261218-integrity/measurement.json'
$checked++
if (!(Test-Path -LiteralPath $measurement -PathType Leaf) -or
    (Get-FileHash -LiteralPath $measurement -Algorithm SHA256).Hash -ne '44180FBBC266D5AB032BA5CE2D9705731280D96B9FB0293BBBA9A5AE474309AF') {
    $failures.Add('Linux measurement artifact hash')
}
Write-Output "ArtifactEntries=$checked LocalLinks=$links Failures=$($failures.Count)"
foreach ($failure in $failures) { Write-Output $failure }
if ($failures.Count) { exit 1 }
