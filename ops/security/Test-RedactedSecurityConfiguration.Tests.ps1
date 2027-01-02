$ErrorActionPreference = 'Stop'
$path = Join-Path ([IO.Path]::GetTempPath()) ('makerverse-config-test-' + [guid]::NewGuid() + '.json')
$script = Join-Path $PSScriptRoot 'Test-RedactedSecurityConfiguration.ps1'
$config = @{
    schemaVersion=1; environmentId='synthetic'; observedAt='2026-12-12T12:00:00Z'
    proxy=@{enabled=$true; cidrs=@('192.0.2.1/32','2001:db8::1/128'); header='X-Makerverse-Client-IP'; stripAndOverwrite=$true; directAccessBlocked=$true}
    keys=@{
        csrf=@{activeId='new'; decryptOnlyIds=@('old'); retainedIds=@('old')}
        outbox=@{activeId='new'; decryptOnlyIds=@(); retainedIds=@('new')}
        cursor=@{activeId='new'; decryptOnlyIds=@('old'); retainedIds=@('old'); activeCreatedAt='2026-12-11T12:00:00Z'; previousDecryptUntil=@('2026-12-12T12:15:00Z')}
    }
    clock=@{state='FENCED'}
}
function Invoke-Check($expected) {
    $config | ConvertTo-Json -Depth 8 | Set-Content -LiteralPath $path
    & (Get-Process -Id $PID).Path -NoProfile -File $script -Path $path *> $null
    if ($LASTEXITCODE -ne $expected) { throw 'Unexpected validator exit status' }
}
try {
    Invoke-Check 0
    $config.proxy.cidrs = @('example.test'); Invoke-Check 1
    $config.proxy.cidrs = @('192.0.2.1/33'); Invoke-Check 1
    $config.proxy.cidrs = @('192.0.2.1/32')
    $config.proxy.stripAndOverwrite = $false; Invoke-Check 1
    $config.proxy.stripAndOverwrite = $true
    $config.keys.csrf.retainedIds = @('missing'); Invoke-Check 1
    $config.keys.csrf.retainedIds = @('old')
    $config.keys.cursor.activeId = 'old'; Invoke-Check 1
    $config.keys.cursor.activeId = 'new'
    $config.keys.cursor.previousDecryptUntil = @('2026-12-12T12:16:00Z'); Invoke-Check 1
    $config.keys.cursor.previousDecryptUntil = @('2026-12-12T12:15:00Z')
    $config.clock.state = 'PROVISIONED'; Invoke-Check 1
    $config.clock.state = 'FENCED'
    $config.proxy.cidrs = @('0.0.0.0/0'); Invoke-Check 1
    $config.proxy.cidrs = @('192.0.2.129/25'); Invoke-Check 1
    $config.proxy.cidrs = @('2001:db8::1/64'); Invoke-Check 1
    $config.proxy.cidrs = @('::ffff:192.0.2.1'); Invoke-Check 1
    $config.proxy.cidrs = @('192.0.2.128/25','2001:db8::/64'); Invoke-Check 0
    $config.proxy.cidrs = @('192.0.2.1/32')
    $config.keys.csrf['unexpectedSecretField'] = 'synthetic'; Invoke-Check 1
    $config.keys.csrf.Remove('unexpectedSecretField')
    $raw = $config | ConvertTo-Json -Depth 8
    Set-Content -LiteralPath $path -Value ('{"schemaVersion":1,' + $raw.Substring($raw.IndexOf('{') + 1))
    & (Get-Process -Id $PID).Path -NoProfile -File $script -Path $path *> $null
    if ($LASTEXITCODE -eq 0) { throw 'Duplicate field accepted' }
    $config.observedAt = '2999-01-01T00:00:00Z'; Invoke-Check 1
    Write-Output 'Redacted security configuration validator: 12 synthetic scenarios passed.'
} finally {
    if (Test-Path -LiteralPath $path) { Remove-Item -LiteralPath $path }
}
