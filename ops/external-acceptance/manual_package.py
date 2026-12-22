"""Prepare and inspect manual evidence locally. No approval or browser access."""
import argparse
import datetime as dt
import hashlib
import json
from pathlib import Path
import re
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / 'ops/readiness'))
sys.path.insert(0, str(ROOT / 'ops/external-intake'))
from evaluate import load, sha, source_identity
from inspect_accessibility import inspect_accessibility

STATES = {
    'dashboard-desktop': ('/', 1440, 960), 'dashboard-narrow': ('/', 390, 844),
    'paper-shell': ('/#/workspace/p1/paper', 1440, 960),
    'book-shell': ('/#/workspace/p2/book', 1440, 960),
    'brick-shell': ('/#/workspace/p3/brick', 1440, 960),
}


def build_digest(value):
    if not isinstance(value, str) or not re.fullmatch(r'sha256:[0-9a-f]{64}', value):
        raise ValueError('An independently identified build SHA-256 is required')
    return value


def commit():
    return subprocess.check_output(['git', 'rev-parse', 'HEAD'], cwd=ROOT, text=True).strip()


def reviewed_commit(requested=None):
    current = commit()
    selected = requested or current
    if not re.fullmatch(r'[0-9a-f]{40}', selected):
        raise ValueError('Full source commit required')
    if selected != current:
        from ci_regression import committed_identities
        if committed_identities(ROOT, selected)[0] != source_identity():
            raise ValueError('Reviewed commit differs from current application source')
    return selected


def frontend_hash():
    digest = hashlib.sha256()
    for path in sorted((ROOT / 'frontend/src').rglob('*'), key=lambda p: p.relative_to(ROOT / 'frontend').as_posix()):
        if path.is_file():
            digest.update((path.relative_to(ROOT / 'frontend').as_posix() + '\0' + sha(path)).encode('utf-8'))
    return digest.hexdigest()


def build_identity(directory):
    directory = directory.absolute()
    if directory.resolve() != directory or not directory.is_dir():
        raise ValueError('Unlinked build directory required')
    files = []
    for path in sorted(directory.rglob('*')):
        if path.is_symlink() or path.resolve() != path:
            raise ValueError('Linked build artifact')
        if path.is_file():
            files.append(dict(path=path.relative_to(directory).as_posix(), sha256=sha(path)))
    if not files or not (directory / 'index.html').is_file():
        raise ValueError('Frontend build missing')
    digest = hashlib.sha256()
    for row in files:
        digest.update((row['path'] + '\0' + row['sha256']).encode('utf-8'))
    return dict(schemaVersion=1, scope='frontend-build-tree', sourceCommit=commit(),
                sourceIdentity=source_identity(), buildReference='sha256:' + digest.hexdigest(), files=files)


def manual_template(build):
    record = load(ROOT / 'docs/closure/manual-accessibility-submission.template.json')
    record.update(sourceIdentity=source_identity(), sourceCommit=commit(), buildReference=build_digest(build))
    record['physicalScenarios'] = [
        dict(id='P01', orientation='portrait', status='NOT_EXECUTED', deviceModel=None, deviceOs=None,
             browserVersion=None, readerAndVersion=None, steps=None, observedSpeechOrBehavior=None, evidence=[]),
        dict(id='P02', orientation='landscape', status='NOT_EXECUTED', deviceModel=None, deviceOs=None,
             browserVersion=None, readerAndVersion=None, steps=None, observedSpeechOrBehavior=None, evidence=[]),
    ]
    return record


def physical_complete(record, folder):
    from inspect_submission import bundle_file, digest
    rows = record.get('physicalScenarios', [])
    if len(rows) != 2 or {r.get('id') for r in rows} != {'P01', 'P02'}:
        raise ValueError('Physical orientation inventory incomplete')
    complete = True
    for row in rows:
        if row.get('orientation') != {'P01': 'portrait', 'P02': 'landscape'}[row['id']]:
            raise ValueError('Physical orientation mismatch')
        if row.get('status') not in ('PASS', 'FAIL', 'BLOCKED', 'NOT_EXECUTED'):
            raise ValueError('Invalid physical result')
        if row['status'] in ('PASS', 'FAIL'):
            fields = ('deviceModel', 'deviceOs', 'browserVersion', 'readerAndVersion', 'steps', 'observedSpeechOrBehavior')
            if any(not row.get(f) for f in fields) or not row.get('evidence'):
                raise ValueError('Physical observation context required')
        for ref in row.get('evidence', []):
            if set(ref) != {'path', 'sha256'} or digest(bundle_file(folder, ref['path'])) != ref['sha256']:
                raise ValueError('Physical evidence hash mismatch')
        complete &= row['status'] == 'PASS'
    return complete


def inspect_manual(folder, pin, environment, authorization, build):
    folder = folder.absolute()
    build_digest(build)
    counts = inspect_accessibility(folder, pin, source_identity(), environment, authorization,
                                   dt.datetime.now(dt.timezone.utc))
    record = load(folder / 'submission.json')
    if record.get('sourceCommit') != commit() or record.get('buildReference') != build:
        raise ValueError('Manual evidence build or commit mismatch')
    physical = physical_complete(record, folder)
    complete = physical and all(r['status'] in ('PASS', 'NOT_APPLICABLE') for r in record['scenarios'] + record['criteria'])
    return dict(status='STRUCTURALLY_COMPLETE' if complete else 'INCOMPLETE',
                counts=counts, authorityVerified=False, acceptanceGranted=False)


def visual_draft(folder, manifest_pin, build, expected_commit, expected_frontend, identity):
    folder = folder.absolute()
    if folder.resolve() != folder or not folder.is_dir():
        raise ValueError('Unlinked capture directory required')
    manifest = folder / 'manifest.json'
    if manifest.is_symlink() or sha(manifest) != manifest_pin:
        raise ValueError('Capture manifest pin mismatch')
    data = load(manifest)
    if (data.get('schemaVersion') != 1 or data.get('scope') != 'synthetic-prototype' or
            data.get('identity', {}).get('commit') != expected_commit or
            data['identity'].get('frontendSourceSha256') != expected_frontend or
            data.get('ownerDisposition') != 'PENDING'):
        raise ValueError('Capture source or scope mismatch')
    entries = data.get('entries', [])
    if len(entries) != len(STATES) or {e.get('id') for e in entries} != set(STATES):
        raise ValueError('Capture inventory mismatch')
    items = []
    for entry in entries:
        route, width, height = STATES[entry['id']]
        image = folder / (entry['id'] + '.png')
        if (entry.get('route'), entry.get('width'), entry.get('height')) != (route, width, height):
            raise ValueError('Capture state mismatch')
        if image.is_symlink() or not image.is_file() or sha(image) != entry.get('sha256'):
            raise ValueError('Capture image mismatch')
        with image.open('rb') as stream:
            if stream.read(8) != b'\x89PNG\r\n\x1a\n':
                raise ValueError('PNG required')
        items.append(dict(id=entry['id'], image=image.name, sha256=entry['sha256'], route=route,
                          width=width, height=height, disposition='PENDING', reviewer=None,
                          reviewedAt=None, findings=None))
    return dict(schemaVersion=1, scope='unsigned-visual-review', sourceCommit=expected_commit,
                sourceIdentity=identity, buildReference=build_digest(build), captureManifestSha256=manifest_pin,
                browserVersion=data['identity'].get('browser'), items=items, ownerDecision=None)


def inspect_visual(review_path, directory, pin, build, source_commit=None):
    review = load(review_path)
    draft = visual_draft(directory, pin, build, reviewed_commit(source_commit), frontend_hash(), source_identity())
    for key in ('schemaVersion', 'scope', 'sourceCommit', 'sourceIdentity', 'buildReference',
                'captureManifestSha256', 'browserVersion'):
        if review.get(key) != draft[key]:
            raise ValueError('Visual review identity mismatch')
    items = review.get('items', [])
    if len(items) != len(draft['items']):
        raise ValueError('Visual review inventory mismatch')
    expected = {item['id']: item for item in draft['items']}
    seen = set()
    complete = True
    now = dt.datetime.now(dt.timezone.utc)
    from evaluate import timestamp
    for item in items:
        name = item.get('id')
        if name not in expected or name in seen:
            raise ValueError('Duplicate or unknown visual state')
        seen.add(name)
        for key in ('image', 'sha256', 'route', 'width', 'height'):
            if item.get(key) != expected[name][key]:
                raise ValueError('Reviewed image identity mismatch')
        status = item.get('disposition')
        if status not in ('PENDING', 'PASS', 'FAIL', 'BLOCKED'):
            raise ValueError('Invalid visual disposition')
        if status != 'PENDING':
            if not item.get('reviewer') or not item.get('findings') or timestamp(item.get('reviewedAt')) > now:
                raise ValueError('Attributable visual findings required')
        complete &= status == 'PASS'
    decision = review.get('ownerDecision')
    if decision is None:
        complete = False
    elif (not isinstance(decision, dict) or not decision.get('authorityReference') or
          not decision.get('rationale') or decision.get('disposition') not in ('APPROVE', 'REJECT', 'DEFER') or
          timestamp(decision.get('decidedAt')) > now):
        raise ValueError('Invalid owner decision worksheet')
    else:
        complete &= decision['disposition'] == 'APPROVE'
    return dict(status='STRUCTURALLY_COMPLETE' if complete else 'INCOMPLETE',
                authorityVerified=False, acceptanceGranted=False)


def main():
    p = argparse.ArgumentParser()
    sub = p.add_subparsers(dest='command', required=True)
    b = sub.add_parser('build-identity')
    b.add_argument('--directory', type=Path, required=True)
    b.add_argument('--output', type=Path, required=True)
    t = sub.add_parser('manual-template')
    t.add_argument('--build-sha256', required=True)
    t.add_argument('--output', type=Path, required=True)
    v = sub.add_parser('visual-draft')
    v.add_argument('--directory', type=Path, required=True)
    v.add_argument('--manifest-sha256', required=True)
    v.add_argument('--build-sha256', required=True)
    v.add_argument('--output', type=Path, required=True)
    v.add_argument('--source-commit')
    i = sub.add_parser('inspect-manual')
    i.add_argument('--directory', type=Path, required=True)
    i.add_argument('--manifest-sha256', required=True)
    i.add_argument('--environment', required=True)
    i.add_argument('--authorization', required=True)
    i.add_argument('--build-sha256', required=True)
    vcheck = sub.add_parser('inspect-visual')
    vcheck.add_argument('--review', type=Path, required=True)
    vcheck.add_argument('--directory', type=Path, required=True)
    vcheck.add_argument('--manifest-sha256', required=True)
    vcheck.add_argument('--build-sha256', required=True)
    vcheck.add_argument('--source-commit')
    args = p.parse_args()
    try:
        if args.command == 'build-identity':
            result = build_identity(args.directory)
            with args.output.open('x', encoding='utf-8', newline='\n') as f:
                json.dump(result, f, indent=2)
                f.write('\n')
            return 0
        if args.command == 'inspect-visual':
            result = inspect_visual(args.review, args.directory, args.manifest_sha256, args.build_sha256, args.source_commit)
            print(json.dumps(result, indent=2))
            return 0 if result['status'] == 'STRUCTURALLY_COMPLETE' else 2
        if args.command == 'inspect-manual':
            result = inspect_manual(args.directory, args.manifest_sha256, args.environment,
                                    args.authorization, args.build_sha256)
            print(json.dumps(result, indent=2))
            return 0 if result['status'] == 'STRUCTURALLY_COMPLETE' else 2
        if args.command == 'manual-template':
            result = manual_template(args.build_sha256)
        else:
            result = visual_draft(args.directory, args.manifest_sha256, args.build_sha256,
                                  reviewed_commit(args.source_commit), frontend_hash(), source_identity())
        with args.output.open('x', encoding='utf-8', newline='\n') as stream:
            json.dump(result, stream, indent=2)
            stream.write('\n')
        return 0
    except (ValueError, KeyError, TypeError, OSError) as error:
        print('Manual package rejected:', error, file=sys.stderr)
        return 1


if __name__ == '__main__':
    raise SystemExit(main())
