"""Search local bytes against the original Paper manifest without altering history."""
import argparse
from datetime import datetime
import hashlib
import json
import os
from pathlib import Path
import re
import tarfile
import zipfile

ROOT = Path(__file__).resolve().parents[2]
ORIGINAL = 'docs/evidence/paper-final-20261218/manifest.json'
SOURCE = 'backend/src/test/java/com/makerverse/platform/projects/PaperProjectPersistencePostgresIntegrationTest.java'
SKIP = {'.git', '.aws', '.codex', '.agents', 'node_modules', '.venv', '__pycache__', 'graphify-out'}
ARCHIVES = ('.zip', '.jar', '.tar', '.tar.gz', '.tgz')
MEMBER_LIMIT = 16 * 1024 * 1024


def stream_hash(stream):
    h = hashlib.sha256()
    for block in iter(lambda: stream.read(1024 * 1024), b''):
        h.update(block)
    return h.hexdigest()


def file_hash(path):
    with path.open('rb') as f:
        return stream_hash(f)


def timestamp(value):
    t = datetime.fromisoformat(value.replace('Z', '+00:00'))
    if t.tzinfo is None or t.utcoffset() is None:
        raise ValueError('Timezone required for provenance')
    return t


def evidence_links(root, original):
    later = json.loads((root / 'docs/evidence/paper-domain-gaps-20261218/manifest.json').read_text(encoding='utf-8'))
    if later['previousManifest'] != ORIGINAL or later['previousManifestSha256'] != file_hash(root / ORIGINAL):
        raise ValueError('Historical manifest chain mismatch')
    created = timestamp(original['createdUtc'])
    for key in ('sanctioned', 'frontend', 'focused'):
        run = original[key]
        if not timestamp(run['startUtc']) <= timestamp(run['endUtc']) <= created:
            raise ValueError('Historical run chronology mismatch')
    differences = json.loads((root / 'docs/evidence/acceptance-gates-20261219/paper-source-differences.json').read_text(encoding='utf-8'))
    row = next(r for r in differences if r['path'] == SOURCE)
    if row['historicalManifest'] != ORIGINAL or row['historicalSha256'] != original['inspectedSourceSha256'][SOURCE]:
        raise ValueError('Historical source reference mismatch')
    logs = []
    for name, expected in original['logs'].items():
        p = root / name
        if not p.resolve().is_relative_to((root / '.local').resolve()) or p.is_symlink():
            raise ValueError('Invalid historical log path')
        actual = file_hash(p) if p.is_file() else None
        logs.append(dict(path=name, expectedSha256=expected, actualSha256=actual,
                         matches=actual == expected))
    return dict(chainVerified=True, chronologyVerified=True, sourceReferenceVerified=True,
                logs=logs, containerSourceAttested=False)


def search(root, expected):
    if not re.fullmatch('[0-9a-f]{64}', expected):
        raise ValueError('Original SHA-256 must contain 64 hexadecimal characters')
    matches, errors, skipped = [], [], []
    files = members = 0
    for directory, dirs, names in os.walk(root, followlinks=False):
        dirs[:] = sorted(d for d in dirs if d not in SKIP and not (Path(directory)/d).is_symlink())
        for name in sorted(names):
            path = Path(directory) / name
            rel = path.relative_to(root).as_posix()
            if path.is_symlink() or name.startswith('.env') or name.lower().endswith(('.key', '.pem', '.p12', '.pfx')):
                skipped.append(rel)
                continue
            try:
                value = file_hash(path)
                files += 1
                if value == expected:
                    matches.append(rel)
                if not name.lower().endswith(ARCHIVES):
                    continue
                if zipfile.is_zipfile(path):
                    with zipfile.ZipFile(path) as archive:
                        for item in archive.infolist():
                            if item.is_dir():
                                continue
                            if item.file_size > MEMBER_LIMIT:
                                skipped.append(rel + '!' + item.filename)
                                continue
                            with archive.open(item) as stream:
                                value = stream_hash(stream)
                            members += 1
                            if value == expected:
                                matches.append(rel + '!' + item.filename)
                elif name.lower().endswith(('.tar', '.tar.gz', '.tgz')):
                    with tarfile.open(path) as archive:
                        for item in archive:
                            if not item.isfile():
                                continue
                            if item.size > MEMBER_LIMIT:
                                skipped.append(rel + '!' + item.name)
                                continue
                            with archive.extractfile(item) as stream:
                                value = stream_hash(stream)
                            members += 1
                            if value == expected:
                                matches.append(rel + '!' + item.name)
            except (OSError, ValueError, zipfile.BadZipFile, tarfile.TarError, RuntimeError) as error:
                errors.append(dict(path=rel, error=type(error).__name__))
    return dict(filesHashed=files, archiveMembersHashed=members, matches=matches,
                errors=errors, skipped=skipped, excludedDirectories=sorted(SKIP),
                archiveMemberLimitBytes=MEMBER_LIMIT)


def audit(root=ROOT):
    original = json.loads((root / ORIGINAL).read_text(encoding='utf-8-sig'))
    expected = original['inspectedSourceSha256'][SOURCE]
    registry = json.loads((root / 'ops/readiness/requirements.json').read_text(encoding='utf-8-sig'))
    gate = next(g for g in registry['gates'] if g['id'] == 'paper-history')
    recorded = gate['historicalSha256']
    result = search(root, expected)
    return dict(originalManifest=ORIGINAL, originalManifestSha256=file_hash(root / ORIGINAL),
                originalCreatedUtc=original['createdUtc'], originalRun=original['sanctioned'],
                sourcePath=SOURCE, originalSha256=expected, registrySha256=recorded,
                registryHashValid=bool(re.fullmatch('[0-9a-f]{64}', recorded)),
                registryMatchesOriginal=recorded == expected,
                currentSha256=file_hash(root / SOURCE), evidenceLinks=evidence_links(root, original), search=result,
                disposition='CANDIDATE_REQUIRES_PROVENANCE' if result['matches'] else 'ORIGINAL_BYTES_NOT_FOUND',
                gateAccepted=False,
                limitation='Raw file bytes are hashed without newline or encoding normalization. '
                           'The original manifest describes inspected files after the run and does not attest container source hashes.')


def main():
    p = argparse.ArgumentParser()
    p.add_argument('--output', type=Path)
    a = p.parse_args()
    result = json.dumps(audit(), indent=2) + '\n'
    if a.output:
        with a.output.open('x', encoding='utf-8') as f:
            f.write(result)
    else:
        print(result, end='')


if __name__ == '__main__':
    main()
