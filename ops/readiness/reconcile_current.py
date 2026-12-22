"""Reconcile published historical hashes with available Git objects without changing them."""
import argparse
import hashlib
import json
from pathlib import Path
import subprocess

from evaluate import ROOT, load, source_identity

HISTORICAL = 'source-set-sha256:7e2528da9e6383cd76d8096adeecf3d54c1d90bdf09c4bec5db13975a7f4e919'


def git(*args, data=None):
    return subprocess.check_output(['git', *args], cwd=ROOT, input=data)


def sha(data):
    return hashlib.sha256(data).hexdigest()


def reconcile():
    commits = git('rev-list', 'HEAD', '3f2ddb5e7bd0c00c529aaa648ea1ce0ae868f267').decode().splitlines()
    head_tree = {}
    for entry in git('ls-tree', '-rz', '--full-tree', 'HEAD').split(b'\0'):
        if entry:
            meta, path = entry.split(b'\t', 1)
            head_tree[path.decode()] = meta.decode().split()[2]
    cache, crlf_cache, matches, converted_matches, artifacts = {}, {}, [], [], {}
    manifest = load(ROOT / 'docs/evidence/ai-only-20261219/manifest.json')
    historical_artifacts = {a['path']: a['sha256'] for a in manifest['artifacts']}
    for commit in commits:
        tree = {}
        for entry in git('ls-tree', '-rz', '--full-tree', commit).split(b'\0'):
            if entry:
                meta, path = entry.split(b'\t', 1)
                _, kind, oid = meta.decode().split()
                if kind == 'blob':
                    tree[path.decode()] = oid
        scoped = [p for p in tree if p.startswith(('backend/src/', 'frontend/src/', 'frontend/tests/'))]
        scoped += [p for p in ('backend/pom.xml', 'frontend/package.json', 'frontend/package-lock.json',
                   'frontend/vite.config.ts', 'frontend/playwright.config.ts', 'frontend/tsconfig.json',
                   'frontend/tsconfig.app.json', 'frontend/tsconfig.node.json', 'compose.yaml') if p in tree]
        needed = {tree[p] for p in scoped + [p for p in historical_artifacts if p in tree]} - cache.keys()
        if needed:
            ids = sorted(needed)
            data = git('cat-file', '--batch', data=('\n'.join(ids) + '\n').encode())
            pos = 0
            for oid in ids:
                end = data.index(b'\n', pos)
                actual, kind, size = data[pos:end].decode().split()
                if actual != oid or kind != 'blob':
                    raise ValueError('Invalid Git object')
                pos = end + 1
                raw = data[pos:pos + int(size)]
                cache[oid] = sha(raw)
                try:
                    raw.decode('utf-8')
                    if b'\0' not in raw:
                        crlf_cache[oid] = sha(raw.replace(b'\r\n', b'\n').replace(b'\n', b'\r\n'))
                except UnicodeDecodeError:
                    pass
                pos += int(size) + 1
        lines = [p + ' ' + cache[tree[p]].upper() for p in sorted(scoped)]
        if 'source-set-sha256:' + sha(('\n'.join(lines) + '\n').encode()) == HISTORICAL:
            matches.append(commit)
        converted = [p + ' ' + crlf_cache.get(tree[p], cache[tree[p]]).upper() for p in sorted(scoped)]
        if 'source-set-sha256:' + sha(('\n'.join(converted) + '\n').encode()) == HISTORICAL:
            converted_matches.append(commit)
        for path, expected in historical_artifacts.items():
            if path in tree and expected in (cache[tree[path]], crlf_cache.get(tree[path])):
                objects = artifacts.setdefault(path, [])
                if not any(obj['blob'] == tree[path] for obj in objects):
                    objects.append(dict(commit=commit, blob=tree[path],
                                        representation='GIT_BYTES' if cache[tree[path]] == expected else 'CRLF_CONVERSION'))
    rows = []
    for path, expected in historical_artifacts.items():
        current = cache.get(head_tree.get(path))
        rows.append(dict(path=path, historicalSha256=expected, currentSha256=current,
                         matchingGitObjects=artifacts.get(path, []),
                         disposition='CURRENT_MATCH' if current == expected else
                         ('HISTORICAL_GIT_BYTES' if any(o['representation'] == 'GIT_BYTES' for o in artifacts[path])
                          else 'LINE_ENDING_ONLY') if path in artifacts else 'HISTORICAL_BYTES_UNAVAILABLE'))
    catalog = load(ROOT / 'ops/readiness/migrations.json')
    migrations = []
    for item in catalog:
        path = 'backend/src/main/resources/db/migration/' + item['file']
        blob = git('rev-parse', 'HEAD:' + path).decode().strip()
        raw = git('cat-file', 'blob', blob)
        current = (ROOT / path).read_bytes()
        migrations.append(dict(path=path, blob=blob, expected=item['sha256'],
                               gitSha256=sha(raw), workingSha256=sha(current),
                               gitMatches=sha(raw) == item['sha256'],
                               lineEndingOnly=current.replace(b'\r\n', b'\n') == raw))
    if not all(row['gitMatches'] for row in migrations):
        raise ValueError('Migration Git bytes differ from sealed catalog')
    return dict(schemaVersion=1, currentCommit=git('rev-parse', 'HEAD').decode().strip(),
                currentSourceIdentity=source_identity(), historicalSourceIdentity=HISTORICAL,
                historicalRunCommit='NOT_RECORDED', matchingSourceCommits=matches,
                crlfConvertedSourceMatches=converted_matches,
                searchedCommits=len(commits), historicalArtifacts=rows, migrations=migrations,
                paper=dict(originalManifestSha256=sha((ROOT / 'docs/evidence/paper-final-20261218/manifest.json').read_bytes()),
                    recordedHash=load(ROOT / 'docs/evidence/paper-final-20261218/manifest.json')['inspectedSourceSha256'][
                        'backend/src/test/java/com/makerverse/platform/projects/PaperProjectPersistencePostgresIntegrationTest.java'],
                    registryHash=next(g['historicalSha256'] for g in
                        load(ROOT / 'ops/readiness/requirements.json')['gates'] if g['id'] == 'paper-history'),
                    disposition='HISTORICAL_PROVENANCE_UNRESOLVED',
                    custody='Retained-byte matches do not establish original execution custody'))


if __name__ == '__main__':
    p = argparse.ArgumentParser()
    p.add_argument('--output', required=True, type=Path)
    args = p.parse_args()
    result = reconcile()
    args.output.write_bytes((json.dumps(result, indent=2) + '\n').encode())
