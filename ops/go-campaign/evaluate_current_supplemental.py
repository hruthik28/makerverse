"""Evaluate new source-bound local evidence without changing the sealed baseline."""
import argparse
from collections import Counter
import datetime as dt
import json
import re
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / 'ops/readiness'))
sys.path.insert(0, str(ROOT / 'ops/residual-verification'))
from evaluate import evaluate, load, sha, source_identity, timestamp  # noqa: E402
from ci_regression import validate as validate_ci  # noqa: E402
from evaluate_residual import validate_inventory  # noqa: E402


def validate_hosted(record, receipt, receipt_sha):
    if (record.get('schemaVersion') != 1 or record.get('scope') != 'hosted-disposable-ci' or
            record.get('sourceCommit') != receipt['sourceCommit'] or record.get('runId') != receipt['runId'] or
            record.get('conclusion') != 'success' or record.get('receiptSha256') != receipt_sha or
            type(record.get('runAttempt')) is not int or record['runAttempt'] < 1):
        raise ValueError('Hosted receipt binding mismatch')
    jobs = record.get('jobs', [])
    if (len(jobs) != 5 or {j['name'] for j in jobs} !=
            {'frontend', 'backend', 'packaged', 'dependencies', 'scoped-verification'} or
            any(j['conclusion'] != 'success' for j in jobs) or
            not any(j['name'] == 'dependencies' and
                    any(s['name'] == 'Review pull request dependencies' and s['conclusion'] == 'success'
                        for s in j.get('steps', [])) for j in jobs)):
        raise ValueError('Hosted jobs or dependency review incomplete')
    security = record.get('security', {})
    if (set(security) != {'image-security-evidence', 'dependency-security-evidence'} or
            any(s.get('status') != 'PASSED' or s.get('findings') != 0 or
                type(s.get('artifactId')) is not int or s['artifactId'] < 1 or
                not re.fullmatch(r'sha256:[0-9a-f]{64}', s.get('archiveSha256', ''))
                for s in security.values())):
        raise ValueError('Hosted security evidence incomplete')
    return True


CORE_FILES = {'ci-regression.json', 'evidence.json', 'audit.json', 'focused.json', 'verification.json'}


def verify_manifest(directory):
    if (directory / 'manifest.json').is_symlink():
        raise ValueError('Unsafe evidence manifest')
    manifest = load(directory / 'manifest.json')
    if manifest.get('schemaVersion') != 1 or manifest.get('scope') != 'current-local-verification':
        raise ValueError('Unsupported evidence manifest')
    files = manifest.get('files', {})
    if set(files) != CORE_FILES:
        raise ValueError('Evidence manifest inventory mismatch')
    for name, digest in files.items():
        path = directory / name
        if path.is_symlink() or not path.is_file() or sha(path) != digest:
            raise ValueError('Evidence manifest hash mismatch')
    return True


def evaluate_current(directory, *, verify_github=False):
    directory = directory.resolve()
    if not directory.is_relative_to(ROOT) or not directory.is_dir():
        raise ValueError('Repository evidence directory required')
    verify_manifest(directory)
    relative = directory.relative_to(ROOT).as_posix()
    receipt_path = directory / 'ci-regression.json'
    receipt = load(receipt_path)
    identity = source_identity(ROOT)
    now = dt.datetime.now(dt.timezone.utc)
    registry = load(ROOT / 'ops/readiness/requirements.json')
    validate_ci(ROOT, receipt, identity)
    max_age = registry['localAnchor']['runMaxAgeSeconds']
    age = (now - timestamp(receipt['endUtc'])).total_seconds()
    if age < 0:
        raise ValueError('CI receipt is in the future')
    expired = age > max_age
    audit = load(directory / 'audit.json')
    report = load(directory / 'focused.json')
    if audit.get('sourceCommit') != receipt['sourceCommit'] or report.get('sourceCommit') != receipt['sourceCommit']:
        raise ValueError('Focused source commit mismatch')
    # Expiration must not hide a malformed inventory from the monitor.
    validate_inventory(ROOT, report, audit, identity, now, float('inf') if expired else max_age,
                       audit_path=relative + '/audit.json')
    results = evaluate(ROOT, registry, load(directory / 'evidence.json'), identity, now)
    failed = [r for r in results if r['status'] == 'FAILED']
    stale_checks = {'Expired evidence', 'Selected CI regression is too old for current acceptance'}
    if any(not (expired and r['kind'] == 'local' and set(r['checks']) & stale_checks and
                set(r['checks']) <= stale_checks | {'artifact hashes, timestamp and source identity verified'})
           for r in failed):
        raise ValueError('Original evaluator rejected evidence')
    if expired:
        raise ValueError('CI receipt expired')
    if not verify_github:
        raise ValueError('Authenticated hosted verification required')
    from github_hosted_binding import verify
    verify(ROOT, directory, load(directory / 'verification.json'))
    gate = next(r for r in results if r['id'] == 'evidence-and-release')
    definition = next(g for g in registry['gates'] if g['id'] == gate['id'])
    if gate['status'] != 'IMPLEMENTED_UNVERIFIED' or definition['kind'] != 'local' or not definition.get('offlineValidation'):
        raise ValueError('Unexpected original gate definition')
    gate.update(status='PASS_LOCAL', closure=None, artifacts=[relative + '/' + name for name in
                ('ci-regression.json', 'focused.json', 'audit.json', 'verification.json')])
    gate['checks'].append('Source-bound focused checks and retained-byte inventory verified')
    by_id = {r['id']: r['status'] for r in results}
    for result in results:
        for dep in result['dependencies']:
            dep['status'] = by_id[dep['id']]
    return dict(schemaVersion=1, scope='supplemental-local-integrity', evaluatedAt=now.isoformat(),
                sourceIdentity=identity, productionDecision='NO_GO',
                counts=dict(Counter(r['status'] for r in results)), gates=results,
                limitations=['Original evaluator and sealed historical records remain unchanged.',
                             'Retained byte matches do not establish original execution custody.',
                             'No target or owner authorization is established.'])


if __name__ == '__main__':
    p = argparse.ArgumentParser()
    p.add_argument('--directory', type=Path, required=True)
    p.add_argument('--output', type=Path, required=True)
    p.add_argument('--verify-github', action='store_true')
    args = p.parse_args()
    result = evaluate_current(args.directory, verify_github=args.verify_github)
    with args.output.open('x', encoding='utf-8') as stream:
        json.dump(result, stream, indent=2)
        stream.write('\n')
    print('Supplemental local integrity verified; production NO_GO')
