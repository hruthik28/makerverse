"""Collect and verify a local, append-only V1 closure campaign."""
import argparse
from collections import Counter
from datetime import datetime, timezone
import hashlib
import importlib.util
import json
from pathlib import Path
import re
import shutil
import subprocess
import sys
import uuid

ROOT = Path(__file__).resolve().parents[2]
HERE = Path(__file__).resolve().parent
CANON = 'docs/evidence/operational-readiness-ab5c8bee9a2c46e69205b7f3496d8cf2'
CANON_PIN = '567ce9ba6d9f24f6c5c5817f49496540c0d777582e8d70595cc532ee7e010190'
OLD = 'docs/evidence/operational-readiness-44b49c23074d45e19f36681432090050'
OLD_PIN = '8d79eaf7cd07b73eb9548a1826bd965b0bb56aec2251cc59fd67ca60b62d80d2'
RESIDUAL = 'docs/evidence/residual-evidence-b33df94f49364a00b7a16ba677a2a758'
RESIDUAL_PIN = 'a49cef14f273c2e91a661789f8ea8f2f9fffd75e6640a37ecfa8feca0da7c0a7'
ASSESS = 'docs/evidence/ai-only-assessment-efb5f9edfd7746ce98d03d20fefb5c39'
ASSESS_PIN = '869c501ddc936c030728b9cb18efc4254e027f4f424de95cd65ecf1f28e96fe4'
CHECKS = [
    ('intake', ['python', '-B', '-m', 'unittest', 'discover', '-s', 'ops/external-intake', '-p', 'test_*.py']),
    ('target', ['python', '-B', '-m', 'unittest', 'discover', '-s', 'ops/readiness', '-p', 'test_target_submission.py']),
    ('evaluator', ['python', '-B', '-m', 'unittest', 'discover', '-s', 'ops/readiness', '-p', 'test_evaluate.py']),
    ('resource', ['python', '-B', '-m', 'unittest', 'discover', '-s', 'ops/closure-resource', '-p', 'test_*.py']),
    ('handoff', ['pwsh', '-NoProfile', '-File', 'ops/closure/Test-SecurityHandoff.Tests.ps1']),
    ('security', ['pwsh', '-NoProfile', '-File', 'ops/security/Test-TargetSecurityEvidence.Tests.ps1']),
    ('configuration', ['pwsh', '-NoProfile', '-File', 'ops/security/Test-RedactedSecurityConfiguration.Tests.ps1']),
    ('recovery', ['pwsh', '-NoProfile', '-File', 'ops/recovery/Test-RecoveryEvidence.Tests.ps1']),
    ('migration-catalog', ['python', '-B', 'ops/readiness/verify_migrations.py']),
    ('paper-provenance', ['python', '-B', 'ops/verification/search-paper-provenance.py']),
    ('closure-tests', ['python', '-B', '-m', 'unittest', 'discover', '-s', 'ops/final-closure', '-p', 'test_*.py']),
]


def sha(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def load(path):
    return json.loads(path.read_text(encoding='utf-8-sig'))


def write(path, data):
    with path.open('x', encoding='utf-8') as f:
        json.dump(data, f, indent=2, ensure_ascii=False, allow_nan=False)
        f.write('\n')


def module(name, path):
    spec = importlib.util.spec_from_file_location(name, ROOT / path)
    result = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(result)
    return result


def historical():
    directory = ROOT / OLD
    manifest = directory / 'manifest.json'
    if sha(manifest) != OLD_PIN:
        raise ValueError('Historical manifest pin mismatch')
    data = load(manifest)
    seen = set()
    for row in data['artifacts']:
        p = (ROOT / row['path']).resolve()
        if not p.is_relative_to(directory) or p in seen or sha(p) != row['sha256']:
            raise ValueError('Historical artifact mismatch')
        seen.add(p)
    if seen != {p.resolve() for p in directory.rglob('*') if p.is_file() and p != manifest}:
        raise ValueError('Historical inventory mismatch')
    run = load(ROOT / data['runRecord'])
    if ROOT / data['runRecord'] not in seen or run['runId'] != data['runId'] or run['sourceIdentity'] != data['sourceIdentity']:
        raise ValueError('Historical run identity mismatch')
    for check in run['checks']:
        p = ROOT / check['log']
        if p not in seen or sha(p) != check['logSha256']:
            raise ValueError('Historical log mismatch')
    return dict(sha256=OLD_PIN, artifacts=len(seen), scope='Historical byte integrity and run links; current-source replay is inapplicable.')


def baseline():
    for directory, pin in ((CANON, CANON_PIN), (RESIDUAL, RESIDUAL_PIN), (ASSESS, ASSESS_PIN)):
        if sha(ROOT / directory / 'manifest.json') != pin:
            raise ValueError('Baseline pin mismatch: ' + directory)
    residual = module('closure_residual', 'ops/residual-verification/seal.py').verify(ROOT / RESIDUAL, RESIDUAL_PIN)
    evaluator = module('closure_assess', 'ops/ai-only/assess.py')
    assessment = load(ROOT / ASSESS / 'assessment.json')
    replay = evaluator.assess(CANON + '/manifest.json', CANON_PIN)
    if replay != assessment:
        raise ValueError('Current assessment replay mismatch')
    requirements = load(ROOT / CANON / 'requirements.json')['gates']
    by_id = {r['id']: r for r in requirements}
    if len(by_id) != 43 or set(by_id) != {g['id'] for g in assessment['gates']} or len(assessment['requests']) != 18:
        raise ValueError('Gate or request inventory mismatch')
    mapping = load(HERE / 'investigations.json')
    if set(mapping) != {g['id'] for g in assessment['gates'] if g['after'] != 'PASS_LOCAL'}:
        raise ValueError('Investigation coverage mismatch')
    rows = []
    for gate in assessment['gates']:
        req = by_id[gate['id']]
        row = dict(id=gate['id'], previous=gate['after'], final=gate['after'],
                   requirement=req['requirement'], dependencies=req.get('dependsOn', []),
                   reason=gate['reason'], checks=gate['checks'])
        if gate['id'] in mapping:
            work, ref, blocker, action, impact = mapping[gate['id']]
            if not (ROOT / ref).is_file():
                raise ValueError('Missing investigation reference: ' + ref)
            row.update(work=work, reference=ref, referenceSha256=sha(ROOT / ref),
                       blocker=blocker, action=action, impact=impact)
        rows.append(row)
    return dict(sourceIdentity=assessment['sourceIdentity'], automationIdentity=assessment['automationIdentity'],
                counts=dict(Counter(g['final'] for g in rows)), release=assessment['release'],
                gates=rows, requests=assessment['requests'], historical=historical(),
                residual=residual, transitions=[])


def discover():
    sys.path.insert(0, str(ROOT / 'ops/external-intake'))
    import closure_watch as watch
    return dict(inbox=watch.discover(), accessibility=watch.discover(ROOT, watch.ACCESS_INBOXES),
                local=watch.discover_local_records())


def seal(latency):
    latency = latency.resolve()
    if latency.parent.parent != (ROOT / 'docs/evidence').resolve() or not latency.parent.name.startswith('closure-local-'):
        raise ValueError('Unexpected latency evidence path')
    measured = load(latency)
    if len(measured['results']) != 4 or any(r['samples'] != 20 for r in measured['results']):
        raise ValueError('Incomplete latency probe')
    report = baseline()
    out = ROOT / 'docs/evidence' / ('final-closure-' + uuid.uuid4().hex)
    out.mkdir()
    write(out / 'gates.json', report)
    write(out / 'discovery.json', discover())
    shutil.copyfile(latency, out / 'latency.json')
    shutil.copyfile(HERE / 'investigations.json', out / 'investigations.json')
    scripts = out / 'scripts'
    scripts.mkdir()
    for p in sorted(HERE.glob('*.py')):
        shutil.copyfile(p, scripts / p.name)
    checks = []
    for name, command in CHECKS:
        started = datetime.now(timezone.utc).isoformat()
        proc = subprocess.run(command, cwd=ROOT, stdout=subprocess.PIPE, stderr=subprocess.STDOUT)
        (out / (name + '.log')).write_bytes(proc.stdout)
        checks.append(dict(name=name, command=command, exitCode=proc.returncode,
                           startedAt=started, endedAt=datetime.now(timezone.utc).isoformat()))
    write(out / 'checks.json', checks)
    refs = {r['reference']: r['referenceSha256'] for r in report['gates'] if 'reference' in r}
    artifacts = [dict(path=p.relative_to(out).as_posix(), bytes=p.stat().st_size, sha256=sha(p))
                 for p in sorted(out.rglob('*')) if p.is_file()]
    manifest = dict(schemaVersion=1, scope='local-final-closure', createdAt=datetime.now(timezone.utc).isoformat(),
                    sourceIdentity=report['sourceIdentity'], automationIdentity=report['automationIdentity'],
                    baselinePins={OLD: OLD_PIN, CANON: CANON_PIN, RESIDUAL: RESIDUAL_PIN, ASSESS: ASSESS_PIN},
                    referenceHashes=refs, artifacts=artifacts)
    write(out / 'manifest.json', manifest)
    print(str(out), sha(out / 'manifest.json'), flush=True)
    if any(c['exitCode'] for c in checks):
        raise ValueError('Focused checks failed; preserve package and inspect logs')
    return out


def verify_inventory(directory, manifest):
    seen = set()
    for row in manifest['artifacts']:
        raw = directory / row['path']
        p = raw.resolve()
        if (Path(row['path']).is_absolute() or '..' in Path(row['path']).parts or p != raw or
                not p.is_relative_to(directory) or p in seen or p.stat().st_size != row['bytes'] or sha(p) != row['sha256']):
            raise ValueError('Artifact mismatch')
        seen.add(p)
    if seen != {p for p in directory.rglob('*') if p.is_file() and p != directory / 'manifest.json'}:
        raise ValueError('Inventory mismatch')


def verify(directory, pin):
    directory = directory.resolve()
    if directory.parent != (ROOT / 'docs/evidence').resolve() or not re.fullmatch(r'final-closure-[0-9a-f]{32}', directory.name):
        raise ValueError('Invalid package path')
    if not re.fullmatch(r'[0-9a-f]{64}', pin) or sha(directory / 'manifest.json') != pin:
        raise ValueError('Manifest pin mismatch')
    manifest = load(directory / 'manifest.json')
    if manifest['scope'] != 'local-final-closure' or manifest['schemaVersion'] != 1:
        raise ValueError('Invalid manifest')
    verify_inventory(directory, manifest)
    report = baseline()
    if report != load(directory / 'gates.json') or any(manifest[k] != report[k] for k in ('sourceIdentity', 'automationIdentity')):
        raise ValueError('Baseline replay mismatch')
    refs = {r['reference']: r['referenceSha256'] for r in report['gates'] if 'reference' in r}
    if manifest['referenceHashes'] != refs or load(directory / 'investigations.json') != load(HERE / 'investigations.json'):
        raise ValueError('Investigation references changed')
    for p in HERE.glob('*.py'):
        if sha(p) != sha(directory / 'scripts' / p.name):
            raise ValueError('Campaign tool changed')
    checks = load(directory / 'checks.json')
    if [(c['name'], c['command']) for c in checks] != CHECKS or any(c['exitCode'] != 0 for c in checks):
        raise ValueError('Focused check failure or inventory mismatch')
    return dict(verified=True, gates=len(report['gates']), requests=len(report['requests']),
                counts=report['counts'], release=report['release'], sha256=pin)


def main():
    parser = argparse.ArgumentParser()
    sub = parser.add_subparsers(dest='command', required=True)
    s = sub.add_parser('seal')
    s.add_argument('--latency', type=Path, required=True)
    v = sub.add_parser('verify')
    v.add_argument('directory', type=Path)
    v.add_argument('--sha256', required=True)
    args = parser.parse_args()
    if args.command == 'seal':
        seal(args.latency)
    else:
        print(json.dumps(verify(args.directory, args.sha256), indent=2))


if __name__ == '__main__':
    main()
