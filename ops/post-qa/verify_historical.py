"""Verify pinned historical package bytes without asserting current applicability."""
import hashlib
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
PINS = {
    'operational-readiness-2eefd6cb714b45f285acf1f58f93610c': 'ae9ca87a8b8495400c93f8ff8206b9684a5bf873979dc1969161ef7ab9e1312a',
    'external-closure-0e1da9ecdcda453ca6b740c22caaee02': '2a8fe27fa3134efc41e8abd225fcb19c9e27ca94daeedd263709f884c46e572f',
}


def sha(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


for name, pin in PINS.items():
    directory = ROOT / 'docs/evidence' / name
    manifest = directory / 'manifest.json'
    if sha(manifest) != pin:
        raise ValueError('Historical manifest pin mismatch: ' + name)
    data = json.loads(manifest.read_text(encoding='utf-8-sig'))
    seen = set()
    for entry in data['artifacts']:
        path = (ROOT / entry['path']).resolve()
        if not path.is_relative_to(directory.resolve()) or path in seen or sha(path) != entry['sha256']:
            raise ValueError('Historical artifact mismatch: ' + entry['path'])
        seen.add(path)
    actual = {p.resolve() for p in directory.rglob('*') if p.is_file() and p != manifest}
    if seen != actual:
        raise ValueError('Historical inventory mismatch: ' + name)
    print('VERIFIED historical bytes', name, len(seen), pin)
print('Historical integrity only. Current source applicability is evaluated separately.')
