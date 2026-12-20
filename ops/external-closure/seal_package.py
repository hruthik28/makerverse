"""Seal a completed external closure package with a complete hash inventory."""
import argparse
import datetime as dt
import json
from pathlib import Path
import shutil
import sys

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / 'ops/readiness'))
from evaluate import load, safe, sha


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--package', required=True, type=Path)
    args = parser.parse_args()
    package = args.package.resolve()
    if (package.parent != (ROOT / 'docs/evidence').resolve() or not package.name.startswith('external-closure-')
            or (package / 'manifest.json').exists() or (package / 'current-references.json').exists()):
        parser.error('Expected an unsealed external closure package')
    if load(package / 'execution.json')['result'] != 'PASS_LOCAL_CLOSURE_CHECKS':
        parser.error('Closure checks must succeed before sealing')
    requests = load(package / 'decision-requests.json')['requests']
    references = {(a['path'], a['sha256']) for r in requests for a in r['supportingArtifacts']
                  if a['path'].startswith('docs/') and not a['path'].startswith('docs/evidence/')}
    entries = []
    for name, digest in sorted(references):
        original = safe(ROOT, name)
        if sha(original) != digest:
            raise ValueError('Changed current reference: ' + name)
        copy = package / 'current-references' / name
        copy.parent.mkdir(parents=True, exist_ok=True)
        with copy.open('xb') as stream:
            stream.write(original.read_bytes())
        entries.append(dict(original=name, path=copy.relative_to(ROOT).as_posix(), sha256=digest))
    with (package / 'current-references.json').open('x', encoding='utf-8') as stream:
        json.dump(dict(schemaVersion=1, references=entries), stream, indent=2)
        stream.write('\n')
    files = sorted(p for p in package.rglob('*') if p.is_file())
    scripts = sorted((ROOT / 'ops/external-closure').glob('*.py'))
    manifest = dict(schemaVersion=1, scope='external-closure-local-review',
                    createdAt=dt.datetime.now(dt.timezone.utc).isoformat(),
                    artifacts=[dict(path=p.relative_to(ROOT).as_posix(), sha256=sha(p)) for p in files],
                    closureTools=[dict(path=p.relative_to(ROOT).as_posix(), sha256=sha(p)) for p in scripts])
    with (package / 'manifest.json').open('x', encoding='utf-8') as stream:
        json.dump(manifest, stream, indent=2)
        stream.write('\n')
    print('Manifest SHA-256', sha(package / 'manifest.json'))


if __name__ == '__main__':
    main()
