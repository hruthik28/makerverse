"""Resolve the explicitly pinned current campaign without changing historical pins."""
import hashlib
import json
from pathlib import Path, PurePosixPath
import re

ROOT = Path(__file__).resolve().parents[2]
LEGACY_PATH = 'docs/evidence/operational-readiness-fda2f828295b4e56b0569656b54cf602'
LEGACY_PIN = '16b925c882e99f9fb78fe0f198e6539a7a07d1c3d13563bf4ca528b482b021a0'
CONFIG = 'docs/closure/v1-current-baseline.json'
HISTORY = 'docs/closure/v1-baseline-history.json'


def validate_entry(root, name, pin, identity=None):
    if not isinstance(name, str) or not re.fullmatch(r'docs/evidence/operational-readiness-[0-9a-f]{32}', name):
        raise ValueError('Invalid canonical campaign path')
    if not isinstance(pin, str) or not re.fullmatch(r'[0-9a-f]{64}', pin):
        raise ValueError('Invalid canonical campaign pin')
    path = root.joinpath(*PurePosixPath(name).parts)
    manifest = path / 'manifest.json'
    if manifest.resolve() != manifest or hashlib.sha256(manifest.read_bytes()).hexdigest() != pin:
        raise ValueError('Canonical campaign pin mismatch')
    actual = json.loads(manifest.read_text(encoding='utf-8-sig'))['sourceIdentity']
    if identity is not None and actual != identity:
        raise ValueError('Canonical campaign source mismatch')
    return path, pin, actual


def resolve(root=ROOT):
    config = root / CONFIG
    if config.exists():
        if config.resolve() != config:
            raise ValueError('Linked baseline configuration')
        data = json.loads(config.read_text(encoding='utf-8'))
        if set(data) != {'schemaVersion', 'campaign', 'manifestSha256', 'sourceIdentity'} or data['schemaVersion'] != 1:
            raise ValueError('Invalid baseline configuration')
        name, pin, identity = data['campaign'], data['manifestSha256'], data['sourceIdentity']
    else:
        name, pin, identity = LEGACY_PATH, LEGACY_PIN, None
    return validate_entry(root, name, pin, identity)


def registered(root=ROOT):
    active = resolve(root)
    entries = [active, validate_entry(root, LEGACY_PATH, LEGACY_PIN)]
    history = root / HISTORY
    if history.exists():
        if history.resolve() != history:
            raise ValueError('Linked baseline history')
        data = json.loads(history.read_text(encoding='utf-8'))
        if set(data) != {'schemaVersion', 'campaigns'} or data['schemaVersion'] != 1:
            raise ValueError('Invalid baseline history')
        for item in data['campaigns']:
            if set(item) != {'campaign', 'manifestSha256', 'sourceIdentity'}:
                raise ValueError('Invalid historical baseline entry')
            entries.append(validate_entry(root, item['campaign'], item['manifestSha256'], item['sourceIdentity']))
    return {(path / 'manifest.json').relative_to(root).as_posix(): (pin, identity)
            for path, pin, identity in entries}
