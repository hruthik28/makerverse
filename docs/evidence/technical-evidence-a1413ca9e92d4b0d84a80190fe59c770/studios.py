"""Extract machine-readable studio measurements from a verified canonical campaign."""
import argparse
import hashlib
import json
from pathlib import Path
import re
import shutil

ROOT = Path(__file__).resolve().parents[2]

def main():
    p=argparse.ArgumentParser(); p.add_argument('manifest',type=Path); p.add_argument('--sha256',required=True)
    p.add_argument('--output',type=Path,required=True); a=p.parse_args()
    if hashlib.sha256(a.manifest.read_bytes()).hexdigest() != a.sha256: raise ValueError('Manifest pin mismatch')
    import sys
    sys.path.insert(0,str(ROOT/'ops/readiness'))
    from verify_evidence import verify
    verify(a.manifest.resolve())
    log=(a.manifest.parent/'regression.log').read_text(encoding='utf-8-sig')
    lines=[s.strip() for s in log.splitlines() if any(x in s for x in (
        'Local Paper workload:', 'Book export synthetic cases=', 'Brick local allocation:',
        'Brick concurrent latency:', 'Local concurrent Brick PDF candidate:', 'Local Brick export candidate run'))]
    if len([s for s in lines if 'Local Paper workload:' in s]) != 4 or not any('Book export synthetic cases=' in s for s in lines):
        raise ValueError('Expected studio measurements missing')
    a.output.mkdir(parents=True,exist_ok=True)
    (a.output/'studios.json').write_text(json.dumps(dict(scope='local-disposable',canonicalManifestSha256=a.sha256,
        measurementLines=lines),indent=2)+'\n',encoding='utf-8')
    shutil.copyfile(a.manifest.parent/'resource-summary.json',a.output/'resource-summary.json')

if __name__ == '__main__': main()
