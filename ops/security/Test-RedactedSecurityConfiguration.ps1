param([Parameter(Mandatory)][string]$Path)

# Metadata only. Never read secret values or contact a deployment.
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'Assert-EvidenceJsonUnique.ps1')
function Require($condition) { if (-not $condition) { throw 'Invalid declaration' } }
function Require-Fields($value, [string[]]$allowed) {
    Require ($value -is [pscustomobject])
    foreach ($property in $value.PSObject.Properties) { Require ($property.Name -cin $allowed) }
}
function Test-LiteralCidr([string]$value) {
    $parts = $value.Split('/')
    if ($parts.Count -gt 2 -or $parts[0] -notmatch '^[0-9A-Fa-f:.]+$') { return $false }
    $address = $parts[0]
    if ($address -notmatch ':') {
        if ($address -notmatch '^(0|[1-9][0-9]{0,2})(\.(0|[1-9][0-9]{0,2})){3}$') { return $false }
    }
    $ip = $null
    if (-not [Net.IPAddress]::TryParse($address, [ref]$ip)) { return $false }
    if ($ip.IsIPv4MappedToIPv6) { return $false }
    if ($parts.Count -eq 2) {
        if ($parts[1] -notmatch '^[0-9]{1,3}\z') { return $false }
        $max = $ip.GetAddressBytes().Length * 8
        # A zero prefix trusts every peer in the address family.
        if ([int]$parts[1] -eq 0 -or [int]$parts[1] -gt $max) { return $false }
        $bytes = $ip.GetAddressBytes()
        $prefix = [int]$parts[1]
        for ($bit = $prefix; $bit -lt $max; $bit++) {
            if (($bytes[[int][Math]::Floor($bit / 8)] -band (1 -shl (7 - ($bit % 8)))) -ne 0) {
                return $false
            }
        }
    }
    return $true
}
try {
    $item = Get-Item -LiteralPath $Path
    Require ($item.Length -le 65536)
    $raw = Get-Content -LiteralPath $item.FullName -Raw
    Assert-EvidenceJsonUnique $raw
    $c = $raw | ConvertFrom-Json -DateKind String
    Require-Fields $c @('schemaVersion','environmentId','observedAt','proxy','keys','clock')
    Require-Fields $c.proxy @('enabled','cidrs','header','stripAndOverwrite','directAccessBlocked')
    Require-Fields $c.keys @('csrf','outbox','cursor')
    Require-Fields $c.clock @('state','lineageId','authorityEpoch')
    Require ($c.schemaVersion -eq 1 -and $c.environmentId -is [string] -and -not [string]::IsNullOrWhiteSpace($c.environmentId))
    Require ($c.proxy.enabled -is [bool] -and $c.proxy.cidrs -is [array])
    if ($c.proxy.enabled) {
        Require ($c.proxy.cidrs.Count -gt 0 -and $c.proxy.header -ceq 'X-Makerverse-Client-IP')
        foreach ($cidr in $c.proxy.cidrs) { Require ($cidr -is [string] -and (Test-LiteralCidr $cidr)) }
        Require ($c.proxy.stripAndOverwrite -is [bool] -and $c.proxy.stripAndOverwrite -and $c.proxy.directAccessBlocked -is [bool] -and $c.proxy.directAccessBlocked)
    } else { Require ($c.proxy.cidrs.Count -eq 0) }
    foreach ($domain in @('csrf','outbox','cursor')) {
        $ring = $c.keys.$domain
        if ($domain -eq 'cursor') {
            Require-Fields $ring @('activeId','decryptOnlyIds','retainedIds','activeCreatedAt','previousDecryptUntil')
        } else { Require-Fields $ring @('activeId','decryptOnlyIds','retainedIds') }
        $pattern = if ($domain -eq 'cursor') { '^[A-Za-z0-9_-]{1,64}$' } else { '^[A-Za-z0-9][A-Za-z0-9._-]{0,63}$' }
        Require ($ring.activeId -is [string] -and $ring.activeId -cmatch $pattern -and $ring.decryptOnlyIds -is [array])
        $ids = [Collections.Generic.HashSet[string]]::new([StringComparer]::Ordinal)
        Require ($ids.Add($ring.activeId))
        foreach ($id in $ring.decryptOnlyIds) { Require ($id -is [string] -and $id -cmatch $pattern -and $ids.Add($id)) }
        Require ($ring.retainedIds -is [array])
        foreach ($id in $ring.retainedIds) { Require ($id -is [string] -and $ids.Contains($id)) }
    }
    $cursor = $c.keys.cursor
    # Compare declared timestamps only. Runtime uses trusted database time.
    Require ($c.observedAt -is [string] -and $c.observedAt -match '^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(\.\d+)?(Z|[+-]\d{2}:\d{2})\z')
    $now = [DateTimeOffset]::Parse($c.observedAt)
    Require ($now -le [DateTimeOffset]::UtcNow)
    $created = [DateTimeOffset]::Parse($cursor.activeCreatedAt)
    Require ($created -le $now -and ($now - $created).TotalDays -lt 90)
    Require ($cursor.previousDecryptUntil -is [array] -and $cursor.previousDecryptUntil.Count -eq $cursor.decryptOnlyIds.Count)
    foreach ($date in $cursor.previousDecryptUntil) {
        $until = [DateTimeOffset]::Parse($date)
        Require ($until -gt $now -and $until -le $now.AddMinutes(15))
    }
    Require ($c.clock.state -in @('FENCED','PROVISIONED'))
    if ($c.clock.state -eq 'PROVISIONED') {
        $lineage = [guid]::Empty; $epoch = [guid]::Empty
        Require ([guid]::TryParse($c.clock.lineageId, [ref]$lineage) -and $lineage -ne [guid]::Empty)
        Require ([guid]::TryParse($c.clock.authorityEpoch, [ref]$epoch) -and $epoch -ne [guid]::Empty)
    }
    Write-Output 'Redacted declarations consistent; deployment controls and key material remain unverified.'
} catch {
    Write-Error 'Redacted configuration rejected; inspect required fields and documented constraints.' -ErrorAction Continue
    exit 1
}
