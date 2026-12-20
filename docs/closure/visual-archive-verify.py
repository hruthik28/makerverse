"""Verify all five historical WP11 capture manifests and report provenance limits."""
import hashlib
import json
import re
import runpy
import struct
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
VERIFY_PNG = runpy.run_path(str(ROOT / 'docs/closure/visual-verify.py'))['verify_png']
ARCHIVES = ('wp11-20261218-campaign', 'wp11-20261218-campaign-matrix',
            'wp11-20261218-final', 'wp11-20261218-integrity', 'wp11-20261218-matrix')


def sha256(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def main():
    summaries = []
    for name in ARCHIVES:
        directory = ROOT / 'docs/evidence' / name
        manifest_path = directory / 'manifest.json'
        manifest = json.loads(manifest_path.read_text(encoding='utf-8-sig'))
        identities = [manifest.get('sourceIdentity'), manifest.get('buildIdentity')]
        identity = next((value for value in identities if value), None)
        if not identity or not re.fullmatch(r'(source-set|frontend-source)-sha256:[0-9a-fA-F]{64}', identity):
            raise ValueError(f'Missing source identity in {name}')
        counts = {'recorded': 0, 'filenameInferred': 0, 'missing': 0}
        files = set()
        for capture in manifest['captures']:
            path = (directory / capture['file']).resolve()
            if path.parent != directory.resolve() or path in files or not path.is_file():
                raise ValueError(f'Invalid or duplicate capture in {name}')
            files.add(path)
            if path.stat().st_size != capture['bytes'] or sha256(path) != capture['sha256'].lower():
                raise ValueError(f'Capture integrity mismatch: {path}')
            viewport = capture.get('viewport')
            if isinstance(viewport, str) and re.fullmatch(r'\d+x\d+', viewport):
                counts['recorded'] += 1
            else:
                suffix = re.search(r'-(390|900|1440)\.png$', path.name)
                if suffix and ('matrix' in name or path.name.startswith('matrix-')):
                    width = int(suffix[1])
                    viewport = f'{width}x' + str({390: 844, 900: 900, 1440: 960}[width])
                    counts['filenameInferred'] += 1
                else:
                    viewport = None
                    counts['missing'] += 1
            VERIFY_PNG(path, viewport)
            width, height = struct.unpack('>II', path.read_bytes()[16:24])
            if not width or not height:
                raise ValueError(f'Empty image: {path}')
        summaries.append({'archive': name, 'manifestSha256': sha256(manifest_path),
                          'sourceIdentity': identity, 'browserVersion': manifest.get('browserVersion'),
                          'captures': len(files), 'viewportMetadata': counts})
    print(json.dumps({'totalCaptures': sum(x['captures'] for x in summaries),
                      'archives': summaries}, indent=2))


if __name__ == '__main__':
    main()
