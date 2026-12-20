"""Inspect local configuration metadata without connecting to any target."""
import argparse
import json
import os
from pathlib import Path
import re
import subprocess

ROOT = Path(__file__).resolve().parents[2]
VARIABLE = re.compile(r'\b(?:MAKERVERSE|SPRING|POSTGRES|PG|AWS|AZURE|GCP|KMS|VAULT|OTEL|SENTRY|FLYWAY|DOCKER|KUBERNETES|KUBE|BACKUP|CLOCK)_[A-Z0-9_]+\b')
ENV_NAME = re.compile(r'MAKERVERSE|DATABASE|POSTGRES|^PG|KMS|VAULT|STAGING|PROD|DEPLOY|BACKUP|CLOCK|OTEL|SENTRY|AWS|AZURE|GCP', re.I)
SKIP = {'.git', 'node_modules', 'target', 'dist', 'test-results', 'graphify-out',
        '.local', '__pycache__', 'docs', 'evidence', '.venv'}


def inspect():
    commands = []
    def call(command):
        try:
            result = subprocess.run(command, cwd=ROOT, capture_output=True, text=True,
                                    timeout=20, check=False)
            code, output = result.returncode, result.stdout
        except (OSError, subprocess.TimeoutExpired):
            code, output = 127, ''
        commands.append(dict(command=command, exitCode=code))
        return code, output

    contexts = []
    code, names = call(['docker', 'context', 'ls', '--format', '{{.Name}}'])
    if code == 0:
        for name in names.splitlines():
            if not re.fullmatch(r'[A-Za-z0-9_.-]+', name):
                continue
            status, output = call(['docker', 'context', 'inspect', name])
            kind = 'unknown'
            if status == 0:
                try:
                    endpoint = json.loads(output)[0]['Endpoints']['docker']['Host']
                    if (name, endpoint) in (('default', 'npipe:////./pipe/docker_engine'),
                                           ('desktop-linux', 'npipe:////./pipe/dockerDesktopLinuxEngine')):
                        kind = 'allowlisted-local-desktop'
                    elif endpoint.startswith(('unix:', 'npipe:')):
                        kind = 'other-local-socket'
                    else:
                        kind = 'remote-or-unclassified'
                except (ValueError, KeyError, IndexError, TypeError):
                    pass
            contexts.append(dict(name=name, endpointClass=kind, daemonContacted=False,
                                 targetAuthorization='NOT_ESTABLISHED'))
    head_code, _ = call(['git', 'rev-parse', '--verify', 'HEAD'])
    persistent_names = {}
    if os.name == 'nt':
        for scope in ('User', 'Machine'):
            expression = ("[Environment]::GetEnvironmentVariables('" + scope +
                          "').Keys | ConvertTo-Json -Compress")
            status, output = call(['pwsh', '-NoProfile', '-Command', expression])
            try:
                names = json.loads(output) if status == 0 else []
                if isinstance(names, str):
                    names = [names]
                persistent_names[scope] = sorted(k for k in names if ENV_NAME.search(k))
            except (ValueError, TypeError):
                persistent_names[scope] = None
    files, env_files = [], []
    for directory, dirs, names in os.walk(ROOT):
        dirs[:] = sorted(d for d in dirs if d not in SKIP)
        for name in sorted(names):
            path = Path(directory) / name
            relative = path.relative_to(ROOT).as_posix()
            if name.startswith('.env'):
                env_files.append(relative)
                continue
            if path.suffix.lower() not in ('.yaml', '.yml', '.json', '.ps1', '.py', '.sh', '.properties', '.xml', '.tf', '.toml', '.conf') and name != 'Dockerfile':
                continue
            if path.stat().st_size > 500000:
                continue
            variables = sorted(set(VARIABLE.findall(path.read_text(encoding='utf-8-sig', errors='replace'))))
            if variables:
                files.append(dict(path=relative, variableNames=variables))
    candidates, policies = [], []
    for folder in ('docs/evidence', 'docs/closure', 'ops/readiness'):
        for path in (ROOT / folder).rglob('*.json'):
            try:
                if path.stat().st_size > 1000000:
                    continue
                data = json.loads(path.read_text(encoding='utf-8-sig'))
                if isinstance(data, dict):
                    if {'signature', 'keyId', 'authorityIdentity', 'gate'} <= set(data):
                        candidates.append(path.relative_to(ROOT).as_posix())
                    if data.get('schemaVersion') == 2 and {'keys', 'records'} <= set(data):
                        policies.append(path.relative_to(ROOT).as_posix())
            except (OSError, ValueError, UnicodeError):
                continue
    return dict(schemaVersion=1, scope='local-metadata-only', commands=commands,
                processEnvironmentVariableNames=sorted(k for k in os.environ if ENV_NAME.search(k)),
                persistentEnvironmentVariableNames=persistent_names,
                environmentFileNames=env_files, configurationReferences=files, dockerContexts=contexts,
                signedAttestationCandidates=sorted(candidates), trustPolicyCandidates=sorted(policies),
                submissionSearchScope='docs/evidence, docs/closure, ops/readiness JSON up to 1 MB',
                gitHeadAvailable=head_code == 0, targetConnectionsAttempted=0,
                targetAuthorizationEstablished=False)


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('--output', required=True, type=Path)
    args = parser.parse_args()
    with args.output.open('x', encoding='utf-8') as stream:
        json.dump(inspect(), stream, indent=2)
        stream.write('\n')
