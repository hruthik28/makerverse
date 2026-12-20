"""Validate an offline, redacted internal security review submission."""
import argparse
import datetime
import hashlib
import json
from pathlib import Path

REQUIRED = {'authentication-session', 'reset-verification', 'csrf-origin', 'ownership',
            'rate-limits', 'redaction', 'database-privileges', 'findings-disposition'}


def unique(pairs):
    result = {}
    for key, value in pairs:
        if key in result:
            raise ValueError('Duplicate field')
        result[key] = value
    return result


def validate(manifest, environment):
    manifest = Path(manifest).resolve()
    data = json.loads(manifest.read_text(encoding='utf-8-sig'), object_pairs_hook=unique)
    if data['schemaVersion'] != 1 or not environment or data['environmentId'] != environment:
        raise ValueError('Environment mismatch')
    if data['reviewMethod'] != 'ai-internal' or type(data['unresolvedRequiredFindings']) is not int or data['unresolvedRequiredFindings'] != 0:
        raise ValueError('Review incomplete')
    for field in ('reviewReference', 'observedAt'):
        if not isinstance(data[field], str) or not data[field].strip() or '<' in data[field]:
            raise ValueError('Missing review metadata')
    observed = datetime.datetime.fromisoformat(data['observedAt'].replace('Z', '+00:00'))
    if observed.tzinfo is None or observed > datetime.datetime.now(datetime.timezone.utc):
        raise ValueError('Invalid observation time')
    seen = set()
    for case in data['cases']:
        if case['id'] not in REQUIRED or case['id'] in seen or case['result'] != 'PASS':
            raise ValueError('Missing, duplicate or failed case')
        seen.add(case['id'])
        name = Path(case['file'])
        if name.name != str(name) or name.is_absolute():
            raise ValueError('Invalid evidence name')
        path = manifest.parent / name
        if path.is_symlink() or not path.is_file() or path.resolve().parent != manifest.parent:
            raise ValueError('Invalid evidence path')
        if hashlib.sha256(path.read_bytes()).hexdigest() != case['sha256'].lower():
            raise ValueError('Evidence hash mismatch')
    if seen != REQUIRED:
        raise ValueError('Missing review case')
    return len(seen)


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('manifest')
    parser.add_argument('--environment', required=True)
    args = parser.parse_args()
    try:
        print('Structurally verified review cases:', validate(args.manifest, args.environment))
    except (OSError, ValueError, KeyError, TypeError):
        parser.exit(1, 'Review submission rejected.\n')
