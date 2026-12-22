"""Verify the fixed residual evidence inventory without changing historical seals."""
import argparse
import hashlib
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
DIRECTORY = ROOT / 'docs/residual-closure'
FILES = ('baseline.json', 'focused-rehydrated.json', 'github-audit.json', 'historical-audit.json',
         'local-browser.json', 'paper-git-audit.json', 'paper-object-association.json',
         'posix-od07.json', 'readiness.json', 'OD07_TARGET_CHECKLIST.md')


def inventory():
    if DIRECTORY.is_symlink() or not DIRECTORY.resolve().is_relative_to(ROOT.resolve()):
        raise ValueError('Unsafe evidence directory')
    entries = []
    for name in FILES:
        path = DIRECTORY / name
        if path.is_symlink() or not path.is_file() or path.resolve().parent != DIRECTORY.resolve():
            raise ValueError('Unsafe evidence file')
        entries.append(dict(path=name, sha256=hashlib.sha256(path.read_bytes()).hexdigest()))
    return entries


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--create', action='store_true')
    args = parser.parse_args()
    manifest = DIRECTORY / 'manifest.json'
    if args.create:
        with manifest.open('xb') as stream:
            stream.write((json.dumps(dict(schemaVersion=1, scope='residual-local-evidence', files=inventory()),
                                     indent=2) + '\n').encode())
        return
    data = json.loads(manifest.read_bytes())
    if data != dict(schemaVersion=1, scope='residual-local-evidence', files=inventory()):
        raise ValueError('Residual evidence manifest mismatch')
    print('Residual evidence manifest verified')


if __name__ == '__main__':
    main()
