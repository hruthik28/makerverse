param([string] $Root = (Join-Path $PSScriptRoot '../..'))
$ErrorActionPreference = 'Stop'
# Signature triage only. Never emit matching text or captured values.
$rules = [ordered]@{
    PrivateKey = '-----BEGIN (?:RSA |EC |OPENSSH |DSA |ENCRYPTED )?PRIVATE KEY-----'
    CloudAccessKey = '\b(?:AKIA|ASIA)[A-Z0-9]{16}\b'
    Jwt = '\beyJ[A-Za-z0-9_-]{12,}\.[A-Za-z0-9_-]{12,}\.[A-Za-z0-9_-]{12,}\b'
    CredentialUri = '(?i)\b(?:postgres(?:ql)?|smtp|https?)://[^\s/:@]+:[^\s/@]+@'
    LiteralAssignment = '(?i)\b(?:password|passwd|secret|api[_-]?key|access[_-]?token|encryption[_-]?key)\b\s*[:=]\s*["''][A-Za-z0-9+/=_-]{12,}["'']'
}
$skip = @('.git','node_modules','target','dist','test-results','.playwright','coverage','.gradle')
$extensions = @('.java','.ts','.tsx','.js','.jsx','.mjs','.py','.json','.jsonl','.xml','.yml','.yaml','.sql','.ps1','.sh','.md','.txt','.log','.properties','.toml','.html','.css','.csv','.example','.env','.conf','.xml','.svg','.lock')
$base = [IO.Path]::GetFullPath($Root)
$pending = [Collections.Generic.Stack[string]]::new()
$pending.Push($base)
$files = 0; $skipped = 0; $findings = 0; $unreadable = 0
while ($pending.Count) {
    $dir = $pending.Pop()
    foreach ($entry in [IO.Directory]::EnumerateFileSystemEntries($dir)) {
        $attr = [IO.File]::GetAttributes($entry)
        if ($attr -band [IO.FileAttributes]::ReparsePoint) { $skipped++; continue }
        if ($attr -band [IO.FileAttributes]::Directory) {
            if ([IO.Path]::GetFileName($entry) -in $skip) { $skipped++; continue }
            $pending.Push($entry); continue
        }
        $name = [IO.Path]::GetFileName($entry)
        if ([IO.Path]::GetExtension($entry).ToLowerInvariant() -notin $extensions -and $name -notlike '.env*' -and $name -notin @('Dockerfile','AGENTS.md','Makefile','.gitignore','.dockerignore')) { $skipped++; continue }
        if ([IO.FileInfo]::new($entry).Length -gt 32MB) { $skipped++; continue }
        try {
            $lineNo = 0
            foreach ($line in [IO.File]::ReadLines($entry)) {
                $lineNo++
                foreach ($rule in $rules.GetEnumerator()) {
                    if ([regex]::IsMatch($line, $rule.Value, [Text.RegularExpressions.RegexOptions]::CultureInvariant, [TimeSpan]::FromSeconds(1))) {
                        $findings++
                        Write-Output ("{0}:{1} {2}" -f [IO.Path]::GetRelativePath($base,$entry),$lineNo,$rule.Key)
                    }
                }
            }
            $files++
        } catch { $unreadable++ }
    }
}
Write-Output "ScannedTextFiles=$files SkippedEntries=$skipped UnreadableFiles=$unreadable SignatureFindings=$findings"
