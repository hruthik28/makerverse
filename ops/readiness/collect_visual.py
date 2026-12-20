"""Archive objective Playwright captures from a completed disposable regression."""
import argparse
import json
from pathlib import Path
import re
import runpy
import shutil

from evaluate import ROOT, load, sha, source_identity, timestamp

verify_png = runpy.run_path(str(ROOT / 'docs/closure/visual-verify.py'))['verify_png']
WIDTHS = {390: 844, 900: 900, 1440: 960}
SCREENS = {'dashboard', 'new-project', 'auth', 'book-entry', 'brick-entry'} | {
    f'{studio}-{state}' for studio in ('paper', 'book', 'brick')
    for state in ('workspace', 'materials', 'validation', 'instructions', 'export')}

# Selected authorized live states. Dynamic project identifiers and account tokens
# are deliberately excluded from the evidence metadata.
STATE_CAPTURES = {
    **{f'auth-{state}-mobile': (390, 'account lifecycle', 'auth-flow.spec.ts')
       for state in ('sign-in', 'verify', 'reset')},
    **{f'book-calculation-{width}': (width, 'authenticated Book calculation', 'book-calculation.spec.ts')
       for width in (390, 900)},
    **{f'book-{state}': (1440, 'authenticated Book calculation', 'book-calculation.spec.ts')
       for state in ('calculation-results', 'invalid-dimension', 'sheet-fit-failure')},
    **{f'{state}{suffix}': (width, 'authenticated project metadata', 'brick-calculation.spec.ts')
       for state in ('project-list-page-2', 'project-detail')
       for width, suffix in ((390, '-390'), (900, '-900'), (1440, ''))},
    'projects-authenticated-empty': (390, 'authenticated project listing', 'brick-calculation.spec.ts'),
    'brick-revision-history': (1440, 'authenticated Brick history', 'brick-calculation.spec.ts'),
    'brick-current-readonly-mobile': (390, 'authenticated Brick current revision', 'brick-calculation.spec.ts'),
    'project-rename-mobile': (390, 'authenticated rename', 'brick-calculation.spec.ts'),
    'project-rename-conflict': (1440, 'simulated rename conflict', 'brick-calculation.spec.ts'),
}


def validate_metadata(metadata, name, width, height, image, start, end):
    if (metadata.get('schemaVersion') != 1 or metadata.get('name') != name or
            metadata.get('viewport') != {'width': width, 'height': height} or
            metadata.get('fullPage') is not True or metadata.get('sha256') != sha(image) or
            not re.fullmatch(r'\d+(?:\.\d+){1,3}', str(metadata.get('browserVersion', '')))):
        raise ValueError('Invalid capture metadata: ' + name)
    captured = timestamp(metadata['capturedAt']).timestamp()
    if not start - 2 <= captured <= end + 2:
        raise ValueError('Capture timestamp outside regression: ' + name)
    verify_png(image, f'{width}x{height}')


def verify_report(report, directory, run):
    start, end = timestamp(run['startUtc']).timestamp(), timestamp(run['endUtc']).timestamp()
    expected_matrix = {(screen, f'{width}x{height}') for screen in SCREENS for width, height in WIDTHS.items()}
    expected_states = set(STATE_CAPTURES)
    for key, expected in (('captures', expected_matrix), ('stateCaptures', expected_states)):
        seen = set()
        for capture in report[key]:
            if key == 'captures':
                pair = (capture['screen'], capture['viewport'])
                if pair not in expected:
                    raise ValueError('Unknown matrix state')
                width, height = map(int, capture['viewport'].split('x'))
                name = f"{capture['screen']}-{width}"
                identity = pair
            else:
                name = capture['state']
                if name not in expected:
                    raise ValueError('Unknown authenticated state')
                width = STATE_CAPTURES[name][0]
                height = WIDTHS[width]
                if (capture['viewport'] != f'{width}x{height}' or capture['test'] != STATE_CAPTURES[name][2]
                        or capture['scope'] != STATE_CAPTURES[name][1]):
                    raise ValueError('Authenticated state metadata mismatch')
                identity = name
            if identity in seen or capture['file'] != name + '.png':
                raise ValueError('Duplicate or invalid visual capture')
            seen.add(identity)
            image = directory / capture['file']
            if image.stat().st_size != capture['bytes'] or sha(image) != capture['sha256']:
                raise ValueError('Visual capture mismatch: ' + name)
            validate_metadata(capture['metadata'], name, width, height, image, start, end)
        if seen != expected:
            raise ValueError('Incomplete visual inventory: ' + key)
    expected_files = {c['file'] for key in ('captures', 'stateCaptures') for c in report[key]}
    if {p.name for p in directory.glob('*.png')} != expected_files:
        raise ValueError('Unexpected visual image inventory')


def collect(run_path, log_path, output):
    run = load(run_path)
    identity = source_identity()
    if (run.get('exitCode') != 0 or run.get('logSha256', '').lower() != sha(log_path)
            or run.get('sourceIdentityBeforeRun') != identity or run.get('sourceIdentityAfterRun') != identity):
        raise ValueError('Successful current regression required')
    log = log_path.read_text(encoding='utf-8-sig')
    for test in ('visual-matrix.spec.ts', 'accessibility.spec.ts', 'prototype.spec.ts', 'auth-flow.spec.ts',
                 'book-calculation.spec.ts', 'brick-calculation.spec.ts', 'paper-disposable-api.spec.ts'):
        if not re.search(r'^\s*ok\s+\d+\s+tests[\\/]' + re.escape(test) + ':', log, re.M):
            raise ValueError('Missing successful browser test: ' + test)
    directory = ROOT / 'frontend/test-results/visual-matrix'
    start, end = timestamp(run['startUtc']).timestamp(), timestamp(run['endUtc']).timestamp()
    captures, state_captures, images = [], [], []

    def record(path, name, width, height):
        if not start - 2 <= path.stat().st_mtime <= end + 2:
            raise ValueError('Screenshot is outside the selected regression: ' + name)
        metadata = load(path.with_suffix('.json'))
        validate_metadata(metadata, name, width, height, path, start, end)
        images.append(path)
        return dict(file=name + '.png', viewport=f'{width}x{height}', bytes=path.stat().st_size,
                    sha256=sha(path), metadata=metadata)

    for screen in sorted(SCREENS):
        for width, height in WIDTHS.items():
            name = f'{screen}-{width}.png'
            path = directory / name
            captures.append(dict(screen=screen, **record(path, name.removesuffix('.png'), width, height)))
    if {p.name for p in directory.glob('*.png')} != {c['file'] for c in captures}:
        raise ValueError('Unexpected screenshot inventory')
    for name, (width, scope, test) in sorted(STATE_CAPTURES.items()):
        state_captures.append(dict(state=name, scope=scope, test=test,
                                   **record(ROOT / 'frontend/test-results/visual' / (name + '.png'),
                                            name, width, WIDTHS[width])))
    output.mkdir(parents=True, exist_ok=False)
    for image in images:
        shutil.copyfile(image, output / image.name)
    report = dict(schemaVersion=2, scope='local-disposable', sourceIdentity=identity,
                  verifiedAt=run['endUtc'], regressionLogSha256=sha(log_path), captures=captures,
                  stateCaptures=state_captures,
                  accessibility=dict(status='PASS_LOCAL', test='accessibility.spec.ts',
                                     scope='Axe covered prototype routes and specified states'),
                  layout=dict(status='PASS_LOCAL', test='visual-matrix.spec.ts',
                              scope='Responsive prototype matrix, authenticated project listing/detail, and selected state checks'),
                  subjectiveReview='BLOCKED_OWNER_DECISION',
                  limits=['Paper screenshots are private prototype samples. Authorized private Paper API is tested separately.',
                          'Visual appearance and full accessibility conformance require separate assessment.'])
    timestamp(report['verifiedAt'])
    (output / 'report.json').write_text(json.dumps(report, indent=2) + '\n', encoding='utf-8')
    return report


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('--run-record', type=Path, required=True)
    parser.add_argument('--log', type=Path, required=True)
    parser.add_argument('--output', type=Path, required=True)
    args = parser.parse_args()
    try:
        report = collect(args.run_record, args.log, args.output)
        print('Verified', len(report['captures']), 'matrix and', len(report['stateCaptures']), 'state captures')
    except (ValueError, KeyError, OSError) as error:
        parser.exit(1, str(error) + '\n')
