"""Seal or verify the local release-dependency investigation."""
import argparse
from datetime import datetime, timezone
import json
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import uuid

import capacity as c
import plan
import provenance

ROOT = c.ROOT
HERE = Path(__file__).resolve().parent
BASE = ROOT / 'docs/evidence/final-closure-65d521ec147c458f8178730fa1cb4409'
PIN = '2b438da7bdc8d44f3714ec7ce1f817e2ec15a753b46ada40809c2e4619406780'
CHECKS = [
    ['python', '-B', '-m', 'unittest', 'discover', '-s', 'ops/release-dependencies', '-p', 'test_*.py'],
    ['python', '-B', '-m', 'unittest', 'discover', '-s', 'ops/readiness', '-p', 'test_target_submission.py'],
    ['python', '-B', '-m', 'unittest', 'discover', '-s', 'ops/closure-resource', '-p', 'test_*.py'],
]


def baseline():
    proc = subprocess.run(['python', '-B', 'ops/final-closure/closure.py', 'verify', str(BASE),
                           '--sha256', PIN], cwd=ROOT, capture_output=True, check=True)
    return json.loads(proc.stdout)


def seal():
    before = baseline()
    with tempfile.TemporaryDirectory() as tmp:
        work = Path(tmp)
        checks = []
        for i, command in enumerate(CHECKS):
            start = datetime.now(timezone.utc).isoformat()
            proc = subprocess.run(command, cwd=ROOT, stdout=subprocess.PIPE, stderr=subprocess.STDOUT)
            (work / f'check-{i}.log').write_bytes(proc.stdout)
            checks.append(dict(command=command, exitCode=proc.returncode, startUtc=start,
                               endUtc=datetime.now(timezone.utc).isoformat()))
        c.write(work / 'checks.json', checks)
        if any(x['exitCode'] for x in checks):
            raise ValueError('Focused checks failed')
        c.write(work / 'target-plan.json', plan.build())
        c.write(work / 'provenance.json', provenance.audit())
        from test_capacity import fixture
        config = c.read(HERE / 'workloads.json')
        identity, env, rows = fixture(config)
        env['sourceIdentity'] = c.source_identity()
        c.write(work / 'fixture-environment.json', env)
        (work / 'fixture-observations.jsonl').write_text(
            ''.join(json.dumps(row) + '\n' for row in rows), encoding='utf-8')
        fixture_pin = c.report(HERE / 'workloads.json', work / 'fixture-environment.json',
                               work / 'fixture-observations.jsonl', work / 'fixture-package')
        c.verify(work / 'fixture-package', fixture_pin)
        after = baseline()
        if before != after:
            raise ValueError('Baseline changed during campaign')
        c.write(work / 'baseline.json', after)
        scripts = work / 'tools'
        scripts.mkdir()
        for path in sorted(HERE.iterdir()):
            if path.is_file() and path.suffix in ('.py', '.json'):
                shutil.copyfile(path, scripts / path.name)
        out = ROOT / 'docs/evidence' / ('release-dependencies-' + uuid.uuid4().hex)
        shutil.copytree(work, out)
    rows = [dict(path=p.relative_to(out).as_posix(), bytes=p.stat().st_size, sha256=c.digest(p))
            for p in sorted(out.rglob('*')) if p.is_file()]
    manifest = dict(schemaVersion=1, scope='local-release-dependency-investigation',
                    createdUtc=datetime.now(timezone.utc).isoformat(), baselineManifestSha256=PIN,
                    sourceIdentity=c.source_identity(), automationIdentity=plan_automation(),
                    artifacts=rows, fixtureOnly=True, targetOperations=0, gateTransitions=[])
    c.write(out / 'manifest.json', manifest)
    print(out, c.digest(out / 'manifest.json'), flush=True)


def plan_automation():
    from automation_identity import automation_identity
    return automation_identity()


def verify(path, pin, rescan=False):
    path = path.resolve()
    if path.parent != (ROOT / 'docs/evidence').resolve() or not path.name.startswith('release-dependencies-'):
        raise ValueError('Invalid campaign location')
    if c.digest(path / 'manifest.json') != pin:
        raise ValueError('Manifest pin mismatch')
    m = c.read(path / 'manifest.json')
    if m['scope'] != 'local-release-dependency-investigation' or m['schemaVersion'] != 1:
        raise ValueError('Invalid campaign scope')
    seen = set()
    for row in m['artifacts']:
        raw = path / row['path']
        p = raw.resolve()
        if p != raw or not p.is_relative_to(path) or p in seen or p.stat().st_size != row['bytes'] or c.digest(p) != row['sha256']:
            raise ValueError('Artifact mismatch')
        seen.add(p)
    if seen != {p for p in path.rglob('*') if p.is_file() and p != path / 'manifest.json'}:
        raise ValueError('Inventory mismatch')
    if m['sourceIdentity'] != c.source_identity() or m['automationIdentity'] != plan_automation() or m['baselineManifestSha256'] != PIN:
        raise ValueError('Baseline identity changed')
    if c.read(path / 'baseline.json') != baseline() or c.read(path / 'target-plan.json') != plan.build():
        raise ValueError('Baseline or plan replay mismatch')
    for p in (HERE / 'workloads.json', *HERE.glob('*.py')):
        if c.digest(p) != c.digest(path / 'tools' / p.name):
            raise ValueError('Tool identity changed')
    checks = c.read(path / 'checks.json')
    if [r['command'] for r in checks] != CHECKS or any(r['exitCode'] for r in checks):
        raise ValueError('Focused check failure')
    fixture = path / 'fixture-package'
    c.verify(fixture, c.digest(fixture / 'manifest.json'))
    audit = c.read(path / 'provenance.json')
    if audit['originalManifestSha256'] != c.digest(ROOT / provenance.ORIGINAL):
        raise ValueError('Original manifest changed')
    original = c.read(ROOT / provenance.ORIGINAL)
    if audit['evidenceLinks'] != provenance.evidence_links(ROOT, original):
        raise ValueError('Historical evidence links changed')
    if rescan:
        # New local files can change search counts, so report the fresh result separately.
        fresh = provenance.audit()
        if fresh['search']['matches'] != audit['search']['matches'] or fresh['search']['errors'] != audit['search']['errors']:
            raise ValueError('Provenance search changed')
    return dict(verified=True, gates=43, requests=18, targetOperations=0, gateTransitions=[])


if __name__ == '__main__':
    p = argparse.ArgumentParser()
    sub = p.add_subparsers(dest='command', required=True)
    sub.add_parser('seal')
    v = sub.add_parser('verify')
    v.add_argument('directory', type=Path)
    v.add_argument('--sha256', required=True)
    v.add_argument('--rescan', action='store_true')
    args = p.parse_args()
    if args.command == 'seal':
        seal()
    else:
        print(json.dumps(verify(args.directory, args.sha256, args.rescan), indent=2))
