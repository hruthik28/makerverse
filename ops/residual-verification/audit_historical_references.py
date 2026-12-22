"""Read-only audit of historical link targets and retained checksum manifests."""
import argparse
import hashlib
import json
from pathlib import Path, PurePosixPath
import re
import subprocess

ROOT = Path(__file__).resolve().parents[2]
MATRIX = 'docs/evidence/historical-recovery-fd6a804/recovery-matrix.json'


def digest(data):
    return hashlib.sha256(data).hexdigest()


def contained(root, name):
    p = PurePosixPath(name.replace('\\', '/'))
    if p.is_absolute() or '..' in p.parts or ':' in name:
        raise ValueError('Unsafe historical member')
    candidate = root.joinpath(*p.parts)
    if candidate.is_symlink() or not candidate.resolve().is_relative_to(root.resolve()):
        raise ValueError('Historical member escapes retained root')
    return candidate


def checksums(path):
    rows = []
    for line in path.read_text(encoding='utf-8-sig').splitlines():
        match = re.fullmatch(r'([0-9a-fA-F]{64})\s+\*?(.+)', line)
        if not match:
            raise ValueError('Invalid historical checksum entry')
        rows.append((match[2], match[1].lower()))
    if len({name for name, _ in rows}) != len(rows):
        raise ValueError('Duplicate historical checksum entry')
    return rows


def retained(reference, root):
    target = contained(root, reference['target'])
    anchors, members = {}, []
    if 'runManifestSha256' in reference:
        for filename, key, subdir in (
            ('RUN-SHA256SUMS.txt', 'runManifestSha256', ''),
            ('SOURCE-SHA256SUMS.txt', 'sourceManifestSha256', 'source-snapshot'),
        ):
            manifest = contained(target, filename)
            expected = reference[key]
            anchors[filename] = expected
            if digest(manifest.read_bytes()) != expected:
                raise ValueError('Retained manifest differs from recorded anchor')
            base = contained(root, reference['target'] + '/' + subdir) if subdir else target
            members.extend((base, name, sha) for name, sha in checksums(manifest))
    elif 'manifestSha256' in reference:
        manifest = contained(target, 'manifest.json')
        anchors['manifest.json'] = reference['manifestSha256']
        if digest(manifest.read_bytes()) != reference['manifestSha256']:
            raise ValueError('Retained QA manifest differs from recorded anchor')
        for entry in json.loads(manifest.read_bytes())['files']:
            member = contained(target, entry['path'])
            if member.stat().st_size != entry['bytes']:
                raise ValueError('Retained QA member size differs')
            members.append((target, entry['path'], entry['sha256']))
    else:
        anchors['file'] = reference['sha256']
        members.append((target.parent, target.name, reference['sha256']))
    for base, name, expected in members:
        if digest(contained(base, name).read_bytes()) != expected:
            raise ValueError('Retained historical member differs from recorded hash')
    return anchors, [sha for _, _, sha in members]


def git(*args):
    return subprocess.check_output(['git', *args], cwd=ROOT)


def scan_objects(wanted, target_names):
    listing = git('cat-file', '--batch-all-objects',
                  '--batch-check=%(objectname) %(objecttype) %(objectsize)').decode().splitlines()
    blobs = [(oid, int(size)) for oid, kind, size in (line.split() for line in listing) if kind == 'blob']
    matches, mentions = {}, set()
    needles = [n.encode() for n in target_names] + [h.encode() for h in wanted]
    proc = subprocess.Popen(['git', 'cat-file', '--batch'], cwd=ROOT, stdin=subprocess.PIPE, stdout=subprocess.PIPE)
    try:
        for oid, size in blobs:
            proc.stdin.write((oid + '\n').encode())
            proc.stdin.flush()
            header = proc.stdout.readline().decode().split()
            if header != [oid, 'blob', str(size)]:
                raise ValueError('Unexpected Git object')
            h = hashlib.sha256()
            remaining = size
            text = bytearray() if size <= 2 * 1024**2 else None
            while remaining:
                block = proc.stdout.read(min(remaining, 1024**2))
                if not block:
                    raise ValueError('Truncated Git object')
                remaining -= len(block)
                h.update(block)
                if text is not None:
                    text.extend(block)
            if proc.stdout.read(1) != b'\n':
                raise ValueError('Invalid Git object delimiter')
            sha = h.hexdigest()
            if sha in wanted:
                matches.setdefault(sha, []).append(oid)
            if text is not None and any(n in text for n in needles):
                mentions.add(oid)
    finally:
        proc.stdin.close()
        proc.stdout.close()
        if proc.wait() != 0:
            raise ValueError('Git object scan failed')
    return matches, mentions, len(blobs)


def audit(retained_root):
    matrix = json.loads((ROOT / MATRIX).read_bytes())
    rows, wanted, names = [], set(), set()
    for ref in matrix['references']:
        anchors, members = retained(ref, retained_root)
        wanted.update(anchors.values())
        wanted.update(members)
        names.add(PurePosixPath(ref['target']).name)
        rows.append(dict(target=ref['target'], originalReference=ref['originalReference'],
                         checksumAnchor=ref['checksumAnchor'], anchors=anchors,
                         verifiedMemberCount=len(members), memberHashes=sorted(set(members)),
                         disposition='RETAINED_BYTES_MATCH_RECORDED_HASHES',
                         custody='Original execution custody remains unestablished',
                         repositoryAvailability='ABSENT_FROM_CHECKOUT'))
    matches, mentions, blob_count = scan_objects(wanted, names)
    reachable = {}
    for line in git('rev-list', '--objects', '--all').decode('utf-8', errors='replace').splitlines():
        oid, _, path = line.partition(' ')
        if path:
            reachable[oid] = path
    tracked = set(git('ls-tree', '-rz', '--name-only', 'HEAD').decode('utf-8').split('\0'))
    for row in rows:
        hashes = set(row.pop('memberHashes')) | set(row['anchors'].values())
        # Local checkpoint object IDs can disclose unpublished material. Publish
        # counts only, with public checksum anchors retained separately.
        row['gitMatchingHashCount'] = len(hashes & matches.keys())
    return dict(schemaVersion=1, scope='historical-reference-audit',
                sourceCommit=git('rev-parse', 'HEAD').decode().strip(),
                gitBlobsScanned=blob_count, matchingReferenceBlobs=len(mentions),
                reachableReferencePaths=sorted({reachable[o] for o in mentions if o in reachable and reachable[o] in tracked}),
                references=rows, limitations=[
                    'Git object hashes establish byte identity only.',
                    'Retained original bundles remain outside the clean checkout.',
                    'No private historical bytes are copied into this report.',
                ])


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('--retained-root', type=Path, required=True)
    parser.add_argument('--output', type=Path, required=True)
    args = parser.parse_args()
    result = audit(args.retained_root.resolve())
    with args.output.open('xb') as stream:
        stream.write((json.dumps(result, indent=2) + '\n').encode())
    print('Verified retained targets:', len(result['references']), 'Git blobs:', result['gitBlobsScanned'])
