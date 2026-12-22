"""Verify the public synthetic visual package. This does not verify owner approval."""
import hashlib
import re
import subprocess
import sys

import manual_package as manual

ROOT = manual.ROOT
DIRECTORY = ROOT / 'docs/evidence/final-acceptance-visual'


def committed_frontend_hash(commit):
    tree = subprocess.check_output(['git', 'ls-tree', '-rz', '--full-tree', commit, '--', 'frontend/src'], cwd=ROOT)
    files = []
    for entry in tree.split(b'\0'):
        if entry:
            meta, name = entry.split(b'\t', 1)
            mode, kind, oid = meta.decode().split()
            if kind != 'blob' or mode not in ('100644', '100755'):
                raise ValueError('Unexpected frontend source entry')
            files.append((name.decode().removeprefix('frontend/'), oid))
    if not files:
        raise ValueError('Committed frontend source missing')
    files.sort()
    raw = subprocess.check_output(['git', 'cat-file', '--batch'], cwd=ROOT,
                                  input=(''.join(oid + '\n' for _, oid in files)).encode())
    digest = hashlib.sha256()
    offset = 0
    for name, expected in files:
        end = raw.index(b'\n', offset)
        oid, kind, size = raw[offset:end].decode().split()
        size = int(size)
        if oid != expected or kind != 'blob' or raw[end + size + 1:end + size + 2] != b'\n':
            raise ValueError('Invalid Git blob framing')
        content = raw[end + 1:end + size + 1]
        digest.update((name + '\0' + hashlib.sha256(content).hexdigest()).encode())
        offset = end + size + 2
    return digest.hexdigest()


def verify(directory):
    build = manual.load(directory / 'build-identity.json')
    manifest = manual.load(directory / 'manifest.json')
    comparison = manual.load(directory / 'comparison-manifest.json')
    pending = manual.load(directory / 'review-pending.json')
    commit = build['sourceCommit']
    from ci_regression import committed_identities
    if not re.fullmatch('[0-9a-f]{40}', commit):
        raise ValueError('Full source commit required')
    if manifest['identity']['frontendSourceSha256'] != committed_frontend_hash(commit):
        raise ValueError('Committed frontend source mismatch')
    if committed_identities(ROOT, commit)[0] != build['sourceIdentity']:
        raise ValueError('Historical build source identity mismatch')
    digest = hashlib.sha256()
    seen = set()
    for row in build['files']:
        name = row['path']
        if name in seen or name.startswith('/') or '..' in name.split('/') or '\\' in name:
            raise ValueError('Invalid build inventory')
        seen.add(name)
        if not re.fullmatch('[0-9a-f]{64}', row['sha256']):
            raise ValueError('Invalid build hash')
        digest.update((name + '\0' + row['sha256']).encode())
    if not seen or 'sha256:' + digest.hexdigest() != build['buildReference']:
        raise ValueError('Build inventory digest mismatch')
    pin = manual.sha(directory / 'manifest.json')
    draft = manual.visual_draft(directory, pin, build['buildReference'], commit,
                                manifest['identity']['frontendSourceSha256'], build['sourceIdentity'])
    if pending != draft:
        raise ValueError('Pending review differs from captured images')
    if comparison['identity'] != manifest['identity'] or comparison['entries'] != manifest['entries']:
        raise ValueError('Visual comparison source or image mismatch')
    expected = {row['id'] for row in manifest['entries']}
    matches = comparison.get('comparison') or []
    if len(matches) != len(expected) or {row['id'] for row in matches} != expected or any(
            row.get('identical') is not True for row in matches):
        raise ValueError('Visual comparison incomplete')
    return dict(status='LOCAL_CAPTURE_INTEGRITY_VERIFIED', ownerDecision='PENDING',
                sourceCommit=commit, buildReference=build['buildReference'])


if __name__ == '__main__':
    try:
        print(verify(DIRECTORY))
    except (ValueError, KeyError, TypeError, OSError, subprocess.CalledProcessError) as error:
        print('Visual snapshot rejected:', error, file=sys.stderr)
        raise SystemExit(1)
