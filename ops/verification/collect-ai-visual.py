"""Preserve the sanctioned run's visual matrix with explicit provenance limits."""
import hashlib
import json
from pathlib import Path
import re
import runpy
import shutil

ROOT = Path(__file__).resolve().parents[2]
VERIFY = runpy.run_path(str(ROOT / 'docs/closure/visual-verify.py'))['verify_png']
RUN = ROOT / 'docs/evidence/ai-only-20261219/regression-run.json'
OUT = RUN.parent / 'visual-matrix'


def main():
    run = json.loads(RUN.read_text(encoding='utf-8-sig'))
    if run['exitCode'] or run['sourceIdentityBeforeRun'] != run['sourceIdentityAfterRun']:
        raise ValueError('Successful stable regression required')
    files = sorted((ROOT / 'frontend/test-results/visual-matrix').glob('*.png'))
    if len(files) != 60:
        raise ValueError('Expected 60 matrix captures')
    if OUT.exists():
        raise ValueError('Output already exists')
    records = []
    for file in files:
        match = re.fullmatch(r'(.+)-(390|900|1440)\.png', file.name)
        if not match:
            raise ValueError('Unexpected capture name')
        width = int(match[2]); height = {390:844, 900:900, 1440:960}[width]
        VERIFY(file, f'{width}x{height}')
        records.append(dict(file=file.name, state=match[1], viewport=f'{width}x{height}',
                            bytes=file.stat().st_size, sha256=hashlib.sha256(file.read_bytes()).hexdigest()))
    OUT.mkdir()
    for file in files:
        shutil.copyfile(file, OUT / file.name)
    (OUT / 'captures.json').write_text(json.dumps(dict(scope='Synthetic prototype route matrix',
        sourceIdentity=run['sourceIdentityAfterRun'], browserVersion=None,
        browserVersionNote='Not recorded by the sanctioned runner', captures=records), indent=2) + '\n', encoding='utf-8')
    print('Preserved', len(records), 'validated captures')


if __name__ == '__main__':
    main()
