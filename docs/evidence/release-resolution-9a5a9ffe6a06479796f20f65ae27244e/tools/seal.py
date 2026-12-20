"""Seal the focused resolution investigation and verify it independently."""
import argparse
from datetime import datetime, timezone
import json
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import uuid

import coverage as coverage_check
import resolve as r

c = r.c
ROOT = r.ROOT
HERE = Path(__file__).resolve().parent
from automation_identity import automation_identity


def baseline_inventory():
    if c.digest(r.BASE/'manifest.json') != r.PIN:
        raise ValueError('Baseline pin mismatch')
    manifest = c.read(r.BASE/'manifest.json')
    seen = set()
    for row in manifest['artifacts']:
        raw = r.BASE / row['path']
        path = raw.resolve()
        if path != raw or not path.is_relative_to(r.BASE) or path in seen:
            raise ValueError('Unsafe baseline artifact')
        if path.stat().st_size != row['bytes'] or c.digest(path) != row['sha256']:
            raise ValueError('Baseline artifact mismatch')
        seen.add(path)
    if seen != {p for p in r.BASE.rglob('*') if p.is_file() and p != r.BASE/'manifest.json'}:
        raise ValueError('Baseline inventory mismatch')
    if manifest['sourceIdentity'] != c.source_identity() or manifest['automationIdentity'] != automation_identity():
        raise ValueError('Current baseline identity changed')
    return manifest


def seal():
    baseline_inventory()
    with tempfile.TemporaryDirectory() as tmp:
        work = Path(tmp)
        command = [sys.executable, '-B', '-m', 'unittest', 'discover', '-s', 'ops/release-resolution', '-p', 'test_*.py']
        run = subprocess.run(command, cwd=ROOT, stdout=subprocess.PIPE, stderr=subprocess.STDOUT)
        (work/'tests.log').write_bytes(run.stdout)
        c.write(work/'test-run.json', dict(command=command[1:], exitCode=run.returncode))
        if run.returncode:
            raise ValueError('Focused tests failed')
        c.write(work/'inspection.json', r.inspect())
        c.write(work/'variant-cases.json', coverage_check.cases())
        tools = work/'tools'
        tools.mkdir()
        for file in sorted(HERE.glob('*.py')):
            shutil.copyfile(file, tools/file.name)
        out = ROOT/'docs/evidence'/('release-resolution-' + uuid.uuid4().hex)
        shutil.copytree(work, out)
    manifest = dict(schemaVersion=1, scope='local-release-resolution',
        createdUtc=datetime.now(timezone.utc).isoformat(), baselineSha256=r.PIN,
        sourceIdentity=c.source_identity(), automationIdentity=automation_identity(),
        artifacts=[dict(path=p.relative_to(out).as_posix(), bytes=p.stat().st_size, sha256=c.digest(p))
                   for p in sorted(out.rglob('*')) if p.is_file()])
    c.write(out/'manifest.json', manifest)
    print(out, c.digest(out/'manifest.json'))


def verify(directory, pin):
    directory = directory.resolve()
    if directory.parent != (ROOT/'docs/evidence').resolve() or not directory.name.startswith('release-resolution-'):
        raise ValueError('Invalid package location')
    if c.digest(directory/'manifest.json') != pin:
        raise ValueError('Manifest pin mismatch')
    m = c.read(directory/'manifest.json')
    if m['scope'] != 'local-release-resolution' or m['schemaVersion'] != 1 or m['baselineSha256'] != r.PIN:
        raise ValueError('Invalid manifest')
    seen = set()
    for row in m['artifacts']:
        raw = directory / row['path']
        path = raw.resolve()
        if path != raw or not path.is_relative_to(directory) or path in seen:
            raise ValueError('Unsafe artifact')
        if path.stat().st_size != row['bytes'] or c.digest(path) != row['sha256']:
            raise ValueError('Artifact mismatch')
        seen.add(path)
    if seen != {p for p in directory.rglob('*') if p.is_file() and p != directory/'manifest.json'}:
        raise ValueError('Inventory mismatch')
    baseline_inventory()
    if m['sourceIdentity'] != c.source_identity() or m['automationIdentity'] != automation_identity():
        raise ValueError('Source or automation changed')
    for p in HERE.glob('*.py'):
        if c.digest(p) != c.digest(directory/'tools'/p.name):
            raise ValueError('Tool changed')
    if c.read(directory/'test-run.json')['exitCode'] != 0 or c.read(directory/'variant-cases.json') != coverage_check.cases():
        raise ValueError('Test or variant record mismatch')
    old, new = c.read(directory/'inspection.json'), r.inspect()
    for key in ('baselineManifestSha256', 'sourceIdentity', 'automationIdentity', 'discovery', 'paper', 'decisions',
                'targetOperations', 'approvalsAccepted', 'gateTransitions'):
        if old[key] != new[key]:
            raise ValueError('Inspection changed: ' + key)
    for key in ('originalSha256', 'registrySha256', 'originalManifestSha256', 'differenceMatches',
                'evidenceLinks', 'priorObjectSearchExpected', 'priorObjectSearchUsedOriginal'):
        if old['provenance'][key] != new['provenance'][key]:
            raise ValueError('Provenance changed: ' + key)
    for key in ('matches', 'errors'):
        if old['provenance']['incremental'][key] != new['provenance']['incremental'][key]:
            raise ValueError('New provenance finding: ' + key)
    return dict(verified=True, gateTransitions=[], targetOperations=0, sha256=pin)


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    sub = parser.add_subparsers(dest='command', required=True)
    sub.add_parser('seal')
    check = sub.add_parser('verify')
    check.add_argument('directory', type=Path)
    check.add_argument('--sha256', required=True)
    a = parser.parse_args()
    if a.command == 'seal':
        seal()
    else:
        print(json.dumps(verify(a.directory, a.sha256), indent=2))
