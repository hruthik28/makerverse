"""Inspect evidence references without modifying historical records."""
import hashlib
import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SOURCE_MAPS = ('sourceSha256', 'inspectedSourceSha256')
MAPS = ('logs', 'samples', 'artifactSha256', *SOURCE_MAPS)


def artifact_path(root, manifest, artifact):
    """Resolve repository paths and manifest-local file references consistently."""
    if not isinstance(artifact, dict) or ('path' in artifact) == ('file' in artifact):
        raise ValueError('Ambiguous artifact reference')
    name = artifact.get('path', artifact.get('file'))
    if (not isinstance(name, str) or not name or '\\' in name or ':' in name
            or Path(name).is_absolute() or '..' in Path(name).parts
            or not isinstance(artifact.get('sha256'), str)
            or ('bytes' in artifact and (type(artifact['bytes']) is not int or artifact['bytes'] < 0))
            or not re.fullmatch(r'[0-9a-fA-F]{64}', artifact['sha256'])):
        raise ValueError('Invalid artifact reference')
    target = ((root if 'path' in artifact else manifest.parent) / name).resolve()
    # Older local packages used a bare file name in the path field.
    # Resolve only existing manifest siblings, never arbitrary alternate paths.
    if ('path' in artifact and '/' not in name and not target.exists()
            and (manifest.parent / name).is_file()):
        target = (manifest.parent / name).resolve()
    if not target.is_relative_to(root.resolve()):
        raise ValueError('Artifact outside workspace')
    return target


def audit(root):
    checks, problems = [], []
    identities = {}

    def check(manifest, category, target, expected, size=None):
        path = target.resolve()
        if not path.is_relative_to(root):
            problems.append(f'{manifest}: reference outside workspace')
            return
        identity = (manifest, path)
        if identity in identities and identities[identity] != str(expected).lower():
            problems.append(f'{manifest}: conflicting identity for {path.relative_to(root)}')
        identities[identity] = str(expected).lower()
        actual = hashlib.sha256(path.read_bytes()).hexdigest() if path.is_file() else None
        status = ('missing' if actual is None else 'different' if actual.lower() != str(expected).lower()
                  else 'different-size' if size is not None and path.stat().st_size != size else 'match')
        checks.append(dict(manifest=manifest, category=category, path=path.relative_to(root).as_posix(),
                           expected=expected, actual=actual, status=status))

    for file in sorted((root / 'docs/evidence').rglob('manifest*.json')):
        # The current package is verified separately to avoid a self-referential audit.
        if file == root / 'docs/evidence/blocker-resolution-20261219/manifest.json':
            continue
        name = file.relative_to(root).as_posix()
        data = json.loads(file.read_text(encoding='utf-8-sig'))
        for category in MAPS:
            for path, digest in data.get(category, {}).items():
                check(name, category, root / path, digest)
        for artifact in data.get('artifacts', []):
            try:
                target = artifact_path(root, file, artifact)
            except ValueError:
                problems.append(f'{name}: invalid artifact reference')
                continue
            check(name, 'artifact', target, artifact['sha256'], artifact.get('bytes'))
        for capture in data.get('captures', []):
            check(name, 'capture', file.parent / capture['file'], capture['sha256'], capture.get('bytes'))
        rows = data.get('rows', [])
        ids = [row['id'] for row in rows]
        if len(ids) != len(set(ids)):
            problems.append(f'{name}: duplicate row identity')
        for row in rows:
            check(name, 'row', file.parent / row['artifact'], row['sha256'])
        if 'previousManifest' in data:
            check(name, 'previousManifest', root / data['previousManifest'], data['previousManifestSha256'])

    # Check links in current campaign documents. Historical documents remain immutable.
    links = 0
    docs = list((root / 'docs/closure').glob('*.md'))
    docs += [root / 'docs' / n for n in ('PROJECT_STATUS.md', 'IMPLEMENTATION_PLAN.md', 'TEST_STRATEGY.md',
             'PHASE_7_ACCEPTANCE_EVIDENCE.md', 'CROSS_STUDIO_AUDIT_20261219.md')]
    for file in docs:
        for target in re.findall(r'\[[^\]]*\]\(([^)]+)\)', file.read_text(encoding='utf-8-sig')):
            target = target.split('#')[0]
            if not target or re.match(r'^[a-zA-Z][a-zA-Z0-9+.-]*:', target):
                continue
            links += 1
            path = (file.parent / target.replace('%20', ' ')).resolve()
            if not path.is_relative_to(root) or not path.exists():
                problems.append(f'{file.relative_to(root)}: invalid link {target}')
    return dict(checks=checks, linksChecked=links, problems=problems)


if __name__ == '__main__':
    result = audit(ROOT)
    print(json.dumps(result, indent=2))
    # Historical source differences are reported for disposition, never rewritten.
    raise SystemExit(bool(result['problems'] or any(c['status'] == 'missing' for c in result['checks'])))
