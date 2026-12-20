"""Check a redacted intake bundle without executing or accepting its contents."""
import argparse
import datetime as dt
import hashlib
import json
from pathlib import Path, PurePosixPath
import re
import sys

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / 'ops/readiness'))
from evaluate import source_identity

CAMPAIGN = ROOT / 'docs/evidence/operational-readiness-fda2f828295b4e56b0569656b54cf602'
MANIFEST_PIN = '16b925c882e99f9fb78fe0f198e6539a7a07d1c3d13563bf4ca528b482b021a0'
HEX = re.compile(r'[0-9a-f]{64}')


def digest(path):
    h = hashlib.sha256()
    with path.open('rb') as stream:
        for chunk in iter(lambda: stream.read(1024 * 1024), b''):
            h.update(chunk)
    return h.hexdigest()


def read_json(path):
    if path.stat().st_size > 4 * 1024 * 1024:
        raise ValueError('Intake JSON exceeds the staging size limit')
    def unique(pairs):
        result = {}
        for key, value in pairs:
            if key in result:
                raise ValueError('Duplicate JSON field')
            result[key] = value
        return result
    return json.loads(path.read_text(encoding='utf-8-sig'), object_pairs_hook=unique)


def requests():
    from current_baseline import resolve
    campaign, pin, _ = resolve()
    manifest = campaign / 'manifest.json'
    if digest(manifest) != pin:
        raise ValueError('Canonical manifest pin mismatch')
    records = read_json(manifest)['artifacts']
    name = (campaign / 'decision-requests.json').relative_to(ROOT).as_posix()
    entry = next(item for item in records if item['path'] == name)
    if digest(ROOT / name) != entry['sha256']:
        raise ValueError('Canonical request register changed')
    return {row['gate']: row for row in read_json(ROOT / name)['requests']}


def timestamp(value):
    if not isinstance(value, str):
        raise ValueError('Timestamp required')
    result = dt.datetime.fromisoformat(value.replace('Z', '+00:00'))
    if result.tzinfo is None or result.utcoffset() is None:
        raise ValueError('Timezone required')
    return result


def bundle_file(root, name):
    if not isinstance(name, str) or '\\' in name or ':' in name:
        raise ValueError('Invalid bundle path')
    rel = PurePosixPath(name)
    if rel.is_absolute() or not rel.parts or any(p in ('.', '..') for p in rel.parts) or rel.as_posix() != name:
        raise ValueError('Invalid bundle path')
    path = root.joinpath(*rel.parts)
    if path.resolve() != path or any(p.is_symlink() for p in [path, *path.parents] if p != root.parent):
        raise ValueError('Linked bundle path')
    if not path.is_file():
        raise ValueError('Missing bundle file')
    return path


def inspect(root, manifest_pin, expected_source, expected_environment, now):
    root = Path(root).absolute()
    if root.resolve() != root or not root.is_dir() or not HEX.fullmatch(manifest_pin):
        raise ValueError('Invalid bundle directory or pin')
    manifest = bundle_file(root, 'manifest.json')
    if digest(manifest) != manifest_pin:
        raise ValueError('Intake manifest pin mismatch')
    data = read_json(manifest)
    fields = {'schemaVersion', 'evidenceId', 'gate', 'sourceIdentity', 'environmentId',
              'authorityReference', 'authorizationReference', 'observedAt', 'receivedAt',
              'supersedesManifestSha256', 'artifacts'}
    if set(data) != fields or data['schemaVersion'] != 1:
        raise ValueError('Invalid intake envelope')
    if not re.fullmatch(r'EXT-EVD-\d{8}-\d{4}', str(data['evidenceId'])):
        raise ValueError('Invalid evidence ID')
    rows = requests()
    if data['gate'] not in rows or data['sourceIdentity'] != expected_source:
        raise ValueError('Gate or source mismatch')
    kind = rows[data['gate']]['kind']
    target = kind in ('target', 'resource-policy')
    if target and (not expected_environment or data['environmentId'] != expected_environment):
        raise ValueError('Target environment mismatch')
    if not target and data['environmentId'] is not None:
        raise ValueError('Unexpected target environment')
    if not isinstance(data['authorityReference'], str) or not data['authorityReference'].strip():
        raise ValueError('Authority reference required')
    if target and (not isinstance(data['authorizationReference'], str) or not data['authorizationReference'].strip()):
        raise ValueError('Target execution authorization reference required')
    if not target and data['authorizationReference'] is not None:
        raise ValueError('Unexpected target authorization reference')
    observed, received = timestamp(data['observedAt']), timestamp(data['receivedAt'])
    if not observed <= received <= now:
        raise ValueError('Invalid observation or receipt time')
    if data['evidenceId'][8:16] != received.astimezone(dt.timezone.utc).strftime('%Y%m%d'):
        raise ValueError('Evidence ID must use UTC receipt date')
    previous = data['supersedesManifestSha256']
    if previous is not None and (not isinstance(previous, str) or not HEX.fullmatch(previous) or previous == manifest_pin):
        raise ValueError('Invalid superseded manifest hash')
    artifacts = data['artifacts']
    if not isinstance(artifacts, list) or not artifacts:
        raise ValueError('Artifacts required')
    roles, files = {}, set()
    for entry in artifacts:
        if set(entry) != {'role', 'path', 'bytes', 'sha256'} or not isinstance(entry['role'], str) or not entry['role'].strip():
            raise ValueError('Invalid artifact entry')
        path = bundle_file(root, entry['path'])
        if path == manifest or path in files or entry['role'] in roles:
            raise ValueError('Duplicate artifact or role')
        allowed = {'.json', '.txt', '.csv', '.md', '.png', '.pdf'}
        if kind == 'provenance' and entry['role'] == 'historical-snapshot':
            allowed.add('.java')
        if path.suffix.lower() not in allowed:
            raise ValueError('Unsupported redacted artifact format')
        if type(entry['bytes']) is not int or path.stat().st_size != entry['bytes'] or digest(path) != entry['sha256']:
            raise ValueError('Artifact size or hash mismatch')
        roles[entry['role']] = path
        files.add(path)
    inventory = set()
    pending = [root]
    while pending:
        for path in pending.pop().iterdir():
            if path.is_symlink() or path.resolve() != path:
                raise ValueError('Linked bundle entry')
            if path.is_dir():
                pending.append(path)
            elif path.is_file():
                inventory.add(path)
            else:
                raise ValueError('Unsupported bundle entry')
    if inventory != files | {manifest}:
        raise ValueError('Unlisted bundle files')
    required = {'historical-snapshot'} if kind == 'provenance' else {'signed-attestation'}
    if kind == 'target':
        required.add('target-submission')
    if kind == 'resource-policy':
        required = {'resource-manifest', 'approved-limits', 'target-attestation', 'limit-attestation'}
    if not required <= roles.keys():
        raise ValueError('Missing required intake roles')
    if kind != 'resource-policy' and 'signed-attestation' in roles:
        record = read_json(roles['signed-attestation'])
        if (record.get('gate') != data['gate'] or record.get('sourceIdentity') != expected_source or
                not record.get('signature') or record.get('authorityReference') != data['authorityReference']):
            raise ValueError('Attestation binding mismatch')
        if kind == 'target' and (record.get('environmentId') != expected_environment or
                record.get('authorizationReference') != data['authorizationReference']):
            raise ValueError('Attestation environment or authorization mismatch')
    if 'target-submission' in roles:
        submission = read_json(roles['target-submission'])
        if (submission.get('gate') != data['gate'] or submission.get('sourceIdentity') != expected_source or
                submission.get('environmentKind') != 'target' or submission.get('environmentId') != expected_environment or
                submission.get('authorizationReference') != data['authorizationReference']):
            raise ValueError('Target submission binding mismatch')
    if kind == 'provenance':
        registry = read_json(ROOT / 'ops/readiness/requirements.json')
        gate = next(g for g in registry['gates'] if g['id'] == data['gate'])
        if digest(roles['historical-snapshot']) != gate['historicalSha256']:
            raise ValueError('Historical bytes do not match the recorded hash')
    if kind == 'resource-policy':
        for role, gate in (('target-attestation', 'resource-target'), ('limit-attestation', 'od07-owner')):
            record = read_json(roles[role])
            if record.get('gate') != gate or record.get('sourceIdentity') != expected_source or not record.get('signature'):
                raise ValueError('Resource attestation binding mismatch')
            if role == 'target-attestation' and (record.get('environmentId') != expected_environment or
                    record.get('authorizationReference') != data['authorizationReference']):
                raise ValueError('Resource target environment mismatch')
    return dict(status='STAGED_UNAUTHENTICATED', evidenceId=data['evidenceId'], gate=data['gate'],
                manifestSha256=manifest_pin, artifacts=len(files),
                nextAction='Verify authority and run the governing evaluator before any disposition.')


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('directory', type=Path)
    parser.add_argument('--manifest-sha256', required=True)
    parser.add_argument('--expected-environment')
    args = parser.parse_args()
    try:
        print(json.dumps(inspect(args.directory, args.manifest_sha256, source_identity(),
                                 args.expected_environment, dt.datetime.now(dt.timezone.utc)), indent=2))
        return 0
    except (ValueError, KeyError, TypeError, OSError, StopIteration) as error:
        print('Intake rejected:', error, file=sys.stderr)
        return 1


if __name__ == '__main__':
    raise SystemExit(main())
