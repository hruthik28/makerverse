"""Run the unchanged focused inventory with verified originals in a disposable clone."""
import argparse
import datetime as dt
import hashlib
import importlib.util
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import tempfile

from audit_historical_references import ROOT, MATRIX, contained, checksums, retained, digest

sys.path.insert(0, str(ROOT / 'ops/readiness'))
from evaluate import source_identity
from validate_offline import validate


def now():
    return dt.datetime.now(dt.timezone.utc).isoformat()


def run(command, cwd):
    return subprocess.run(command, cwd=cwd, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, check=False)


def copy_pin(source, destination, expected):
    data = source.read_bytes()
    if digest(data) != expected:
        raise ValueError('Historical bytes changed during rehydration')
    if destination.exists():
        if digest(destination.read_bytes()) != expected:
            raise ValueError('Historical material conflicts with tracked bytes')
        return
    destination.parent.mkdir(parents=True, exist_ok=True)
    destination.write_bytes(data)


def materialize(retained_root, parent, repo):
    matrix = json.loads((ROOT / MATRIX).read_bytes())
    for ref in matrix['references']:
        retained(ref, retained_root)
        source = contained(retained_root, ref['target'])
        dest = contained(repo, ref['target'])
        if 'runManifestSha256' in ref:
            for filename, key, subdir in (
                ('RUN-SHA256SUMS.txt', 'runManifestSha256', ''),
                ('SOURCE-SHA256SUMS.txt', 'sourceManifestSha256', 'source-snapshot'),
            ):
                copy_pin(contained(source, filename), contained(dest, filename), ref[key])
                for name, sha in checksums(contained(source, filename)):
                    copy_pin(contained(source / subdir, name), contained(dest / subdir, name), sha)
        elif 'manifestSha256' in ref:
            copy_pin(contained(source, 'manifest.json'), contained(dest, 'manifest.json'), ref['manifestSha256'])
            for entry in json.loads((source / 'manifest.json').read_bytes())['files']:
                copy_pin(contained(source, entry['path']), contained(dest, entry['path']), entry['sha256'])
        else:
            copy_pin(source, dest, ref['sha256'])


def main():
    p = argparse.ArgumentParser()
    p.add_argument('--retained-root', type=Path, required=True)
    p.add_argument('--audit', type=Path, required=True)
    p.add_argument('--output', type=Path, required=True)
    args = p.parse_args()
    commit = subprocess.check_output(['git', 'rev-parse', 'HEAD'], cwd=ROOT).decode().strip()
    identity = source_identity(ROOT)
    start = now()
    with tempfile.TemporaryDirectory(prefix='makerverse-focused-') as temp:
        parent = Path(temp)
        repo = parent / 'repo'
        result = run(['git', '-c', 'core.autocrlf=false', 'clone', '--quiet', '--shared', '--no-checkout',
                      str(ROOT), str(repo)], ROOT)
        if result.returncode:
            raise ValueError('Disposable clone failed')
        for command in (['git', 'config', 'core.autocrlf', 'false'], ['git', 'checkout', '--quiet', '--detach', commit]):
            if run(command, repo).returncode:
                raise ValueError('Disposable checkout failed')
        if source_identity(repo) != identity:
            raise ValueError('Disposable source differs from current source')
        materialize(args.retained_root.resolve(), parent, repo)
        npm = 'npm.cmd' if os.name == 'nt' else 'npm'
        install = run([npm, 'ci', '--offline', '--no-audit', '--no-fund'], repo / 'frontend')
        if install.returncode:
            install = run([npm, 'ci', '--no-audit', '--no-fund'], repo / 'frontend')
        if install.returncode:
            raise ValueError('Locked frontend dependency installation failed')
        spec = importlib.util.spec_from_file_location('focused_inventory', repo / 'ops/verification/run-current-closure-checks.py')
        module = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(module)
        checks = []
        for directory, command in module.CHECKS:
            began = now()
            result = run(command, repo / directory)
            output = result.stdout.decode('utf-8', errors='replace')
            skipped = sum(int(value) for pair in re.findall(r'(?i)skipped=(\d+)|(\d+) skipped', output)
                          for value in pair if value)
            if result.returncode or skipped:
                for line in output.splitlines():
                    if line.startswith(('ArtifactEntries=', 'Link:', 'Protected hash:', 'Capture:', 'Artifact:')):
                        print(line, flush=True)
                raise ValueError('Focused check failed or skipped: ' + command[-1])
            safe_command = [Path(command[0]).name, *command[1:]]
            checks.append(dict(directory=directory, command=safe_command, startUtc=began, endUtc=now(),
                               exitCode=0, skipped=0, outputSha256=digest(result.stdout)))
            print('Passed', command[-1], flush=True)
        after = source_identity(repo)
        if after != identity or source_identity(ROOT) != identity:
            raise ValueError('Source changed during focused verification')
        report = dict(environment='local', checks=checks)
        validate(report)
    # No historical material or temporary checkout is retained.
    report.update(schemaVersion=1, scope='local-disposable-rehydrated', sourceCommit=commit,
                  sourceIdentityBeforeRun=identity, sourceIdentityAfterRun=after,
                  historicalAuditSha256=digest(args.audit.read_bytes()), startUtc=start, endUtc=now(),
                  cleanupVerified=not parent.exists())
    if not report['cleanupVerified']:
        raise ValueError('Disposable checkout cleanup failed')
    with args.output.open('xb') as stream:
        stream.write((json.dumps(report, indent=2) + '\n').encode())


if __name__ == '__main__':
    main()
