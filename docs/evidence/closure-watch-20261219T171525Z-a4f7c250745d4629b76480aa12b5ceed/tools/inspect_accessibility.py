"""Inspect a redacted manual accessibility bundle without granting conformance."""
from pathlib import Path, PurePosixPath

from inspect_submission import ROOT, digest, read_json, timestamp


def inspect_accessibility(folder, pin, identity, environment, authorization, now):
    folder = Path(folder).absolute()
    if folder.resolve() != folder or not folder.is_dir() or digest(folder / 'manifest.json') != pin:
        raise ValueError('Accessibility manifest identity mismatch')
    manifest = read_json(folder / 'manifest.json')
    if set(manifest) != {'schema', 'files'} or manifest['schema'] != 1:
        raise ValueError('Unsupported accessibility inventory')
    files = {}
    for item in manifest['files']:
        name = item['path']
        rel = PurePosixPath(name)
        if (set(item) != {'path', 'bytes', 'sha256'} or not rel.parts or rel.is_absolute() or '..' in rel.parts
                or '\\' in name or ':' in name or rel.as_posix() != name or name in files or name == 'manifest.json'):
            raise ValueError('Invalid accessibility artifact path')
        path = folder.joinpath(*rel.parts)
        if (path.resolve() != path or not path.is_file() or path.suffix.lower() not in ('.json', '.txt', '.png', '.pdf', '.md')
                or path.stat().st_size != item['bytes'] or digest(path) != item['sha256']):
            raise ValueError('Accessibility artifact identity mismatch')
        files[name] = path
    actual = {p for p in folder.rglob('*') if p.is_file()}
    if any(p.is_symlink() or p.resolve() != p for p in folder.rglob('*')) or actual != set(files.values()) | {folder / 'manifest.json'}:
        raise ValueError('Accessibility inventory mismatch')
    record = read_json(files['submission.json'])
    template = read_json(ROOT / 'docs/closure/manual-accessibility-submission.template.json')
    if (record.get('schemaVersion') != 1 or record.get('sourceIdentity') != identity or
            not environment or record.get('environmentId') != environment or not authorization or
            record.get('authorizationReference') != authorization or not record.get('evaluatorReference') or
            timestamp(record['sessionUtc']) > now):
        raise ValueError('Accessibility session identity or authorization mismatch')
    if not record.get('buildReference') or record.get('standard') != template['standard']:
        raise ValueError('Accessibility build or standard mismatch')
    for key, id_key in (('scenarios', 'id'), ('criteria', 'criterion')):
        entries = record[key]
        ids = [entry[id_key] for entry in entries]
        expected = {entry[id_key] for entry in template[key]}
        if len(ids) != len(set(ids)) or set(ids) != expected:
            raise ValueError('Accessibility criterion inventory mismatch')
        for entry in entries:
            if entry['status'] not in ('PASS', 'FAIL', 'BLOCKED', 'NOT_EXECUTED', 'NOT_APPLICABLE'):
                raise ValueError('Unknown accessibility result')
            if entry['status'] in ('PASS', 'FAIL') and not entry.get('evidence'):
                raise ValueError('Observed accessibility result requires evidence')
            if entry['status'] in ('PASS', 'FAIL'):
                fields = ('steps', 'observedSpeechOrBehavior') if key == 'scenarios' else ('scope', 'rationale')
                if any(not entry.get(field) for field in fields):
                    raise ValueError('Observed accessibility result requires context')
                if key == 'scenarios':
                    context = ('browserVersion', 'readerAndVersion', 'inputMethod', 'zoom', 'displayScale')
                    if any(not record.get(field) for field in context):
                        raise ValueError('Accessibility session context required')
                    if entry[id_key] == 'A08' and any(not record.get(field) for field in ('deviceModel', 'deviceOs', 'orientation')):
                        raise ValueError('Physical tablet context required')
            for reference in entry.get('evidence', []):
                if (set(reference) != {'path', 'sha256'} or reference['path'] not in files or
                        digest(files[reference['path']]) != reference['sha256']):
                    raise ValueError('Accessibility evidence reference mismatch')
            if entry['status'] == 'NOT_APPLICABLE' and not entry.get('rationale'):
                raise ValueError('Nonapplicable criterion requires rationale')
    return dict(scenarios=len(record['scenarios']), criteria=len(record['criteria']))
