"""Verify a sealed closure-watch package using an independently retained digest."""
import argparse
import hashlib
import json
from pathlib import Path, PurePosixPath
import sys


def digest(path):
    h = hashlib.sha256()
    with path.open('rb') as stream:
        for chunk in iter(lambda: stream.read(1024 * 1024), b''):
            h.update(chunk)
    return h.hexdigest()


def load(path):
    def unique(pairs):
        value = {}
        for key, item in pairs:
            if key in value:
                raise ValueError('Duplicate JSON key')
            value[key] = item
        return value
    return json.loads(path.read_text(encoding='utf-8-sig'), object_pairs_hook=unique)


def verify(directory, pin, root):
    directory = Path(directory).absolute()
    manifest = directory / 'manifest.json'
    if directory.resolve() != directory or manifest.is_symlink() or digest(manifest) != pin:
        raise ValueError('Manifest identity mismatch')
    data = load(manifest)
    if data['schemaVersion'] != 1 or data['scope'] != 'offline-closure-watch':
        raise ValueError('Unsupported watch manifest')
    expected = set()
    for entry in data['artifacts']:
        name = entry['path']
        rel = PurePosixPath(name)
        if not rel.parts or rel.is_absolute() or '..' in rel.parts or '\\' in name or ':' in name or rel.as_posix() != name:
            raise ValueError('Invalid artifact path')
        path = directory.joinpath(*rel.parts)
        if path.resolve() != path or not path.is_file() or name in expected or name == 'manifest.json':
            raise ValueError('Linked, duplicate or missing artifact')
        if path.stat().st_size != entry['bytes'] or digest(path) != entry['sha256']:
            raise ValueError('Artifact identity mismatch: ' + name)
        expected.add(name)
    actual = set()
    for path in directory.rglob('*'):
        if path.is_symlink() or path.resolve() != path:
            raise ValueError('Linked package entry')
        if path.is_file() and path != manifest:
            actual.add(path.relative_to(directory).as_posix())
    if actual != expected or not {'report.json', 'report.md', 'canonical-verification.log',
                                  'tools/closure_watch.py', 'tools/scoped_evaluation.py',
                                  'tools/inspect_accessibility.py',
                                  'tools/verify_watch.py'} <= expected:
        raise ValueError('Package inventory mismatch')
    report = load(directory / 'report.json')
    if report['sourceIdentity'] != data['sourceIdentity'] or report['observedAt'] != data['createdAt']:
        raise ValueError('Report identity mismatch')
    if 'intakeIdentity' in report:
        tools = sorted((directory / 'tools').glob('*.py'))
        lines = [p.name + ' ' + digest(p) for p in tools]
        identity = 'intake-sha256:' + hashlib.sha256(('\n'.join(lines) + '\n').encode()).hexdigest()
        if report['intakeIdentity'] != identity:
            raise ValueError('Intake tool snapshot identity mismatch')
    from current_baseline import registered, LEGACY_PATH
    name = report.get('canonicalManifestPath', LEGACY_PATH + '/manifest.json')
    allowed = registered(root)
    if name not in allowed or report['canonicalManifestSha256'] != allowed[name][0]:
        raise ValueError('Canonical baseline is not independently registered')
    campaign = (root / name).parent
    canonical_pin = report['canonicalManifestSha256']
    if report['sourceIdentity'] != allowed[name][1]:
        raise ValueError('Canonical source mismatch')
    if digest(campaign / 'manifest.json') != canonical_pin or report['canonicalManifestSha256'] != canonical_pin:
        raise ValueError('Canonical baseline pin mismatch')
    inventory = load(campaign / 'manifest.json')['artifacts']
    for name in ('evaluation/evaluation.json', 'decision-requests.json'):
        relative = (campaign / name).relative_to(root).as_posix()
        entry = next(e for e in inventory if e['path'] == relative)
        if digest(root / relative) != entry['sha256']:
            raise ValueError('Canonical baseline artifact changed')
    baseline = {g['id']: g['status'] for g in load(campaign / 'evaluation/evaluation.json')['gates']}
    gates = {g['id']: g for g in report['gates']}
    if len(gates) != 43 or len(report['gates']) != 43 or gates.keys() != baseline.keys():
        raise ValueError('Gate inventory mismatch')
    transitions = [dict(gate=k, before=baseline[k], after=gates[k]['status'])
                   for k in sorted(gates) if baseline[k] != gates[k]['status']]
    if sorted(report['transitions'], key=lambda t: t['gate']) != transitions:
        raise ValueError('Transition mismatch')
    if not {t['gate'] for t in transitions} <= set(report['reevaluatedGates']):
        raise ValueError('Transition outside evaluated scope')
    release = 'FAILED' if any(g['status'] == 'FAILED' for g in gates.values()) else (
        'READY_FOR_AUTHORIZED_RELEASE' if gates['release']['status'] == 'PASS_OWNER_APPROVED' else 'BLOCKED')
    if report['release'] != release or report['targetOperations'] != 0:
        raise ValueError('Release or operation summary mismatch')
    return dict(verified=True, artifacts=len(expected), gates=len(gates), transitions=len(transitions), release=release)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('directory', type=Path)
    parser.add_argument('--sha256', required=True)
    args = parser.parse_args()
    root = Path(__file__).resolve().parents[2]
    try:
        print(json.dumps(verify(args.directory, args.sha256, root), indent=2))
        return 0
    except (ValueError, KeyError, TypeError, OSError, StopIteration) as error:
        print('Watch verification failed:', error, file=sys.stderr)
        return 1


if __name__ == '__main__':
    raise SystemExit(main())
