"""Archive and compare the completed local disposable browser repeat."""
import argparse
import datetime as dt
import hashlib
import json
from pathlib import Path
import re
import shutil
import sys

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / 'ops/readiness'))
from evaluate import load, sha, source_identity, timestamp
from collect_visual import validate_metadata

BASE = ROOT / 'docs/evidence/operational-readiness-2eefd6cb714b45f285acf1f58f93610c'


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--package', type=Path, required=True)
    parser.add_argument('--log', type=Path, required=True)
    parser.add_argument('--exit-code', type=int, required=True)
    args = parser.parse_args()
    package = args.package.resolve()
    if (package.parent != (ROOT / 'docs/evidence').resolve() or
            not re.fullmatch(r'external-closure-[0-9a-f]{32}', package.name) or
            (package / 'visual-repeat.json').exists() or args.exit_code != 0):
        parser.error('A successful new disposable repeat is required')
    raw = args.log.read_bytes()
    text = raw.decode('utf-16' if raw.startswith((b'\xff\xfe', b'\xfe\xff')) else 'utf-8-sig', errors='replace')
    projects = set(re.findall(r'makerverse-e2e-[0-9a-f]{32}', text))
    if (not re.search(r'\b20 passed \(', text) or len(projects) != 1 or
            not re.search(r'Volume ' + re.escape(next(iter(projects))) + r'_makerverse-db Removed', text) or
            'Scoped E2E cleanup failed' in text):
        raise ValueError('Browser success or scoped cleanup missing')
    baseline = load(BASE / 'visual/report.json')
    identity = source_identity()
    if baseline['sourceIdentity'] != identity:
        raise ValueError('Source identity changed')
    start = getattr(args.log.stat(), 'st_birthtime', args.log.stat().st_ctime)
    end = args.log.stat().st_mtime
    output = package / 'visual-repeat'
    output.mkdir(exist_ok=False)
    comparisons = []
    for group, folder in (('captures', 'visual-matrix'), ('stateCaptures', 'visual')):
        for old in baseline[group]:
            image = ROOT / 'frontend/test-results' / folder / old['file']
            metadata_path = image.with_suffix('.json')
            metadata = load(metadata_path)
            width, height = map(int, old['viewport'].split('x'))
            validate_metadata(metadata, image.stem, width, height, image, start, end)
            shutil.copyfile(image, output / image.name)
            shutil.copyfile(metadata_path, output / metadata_path.name)
            comparisons.append(dict(group=group, file=image.name, baselineSha256=old['sha256'],
                                    repeatSha256=sha(image), identical=old['sha256'] == sha(image),
                                    metadataSha256=sha(metadata_path)))
    report = dict(schemaVersion=1, scope='local-disposable-visual-diagnostic', sourceIdentity=identity,
                  command=['powershell', '-NoProfile', '-ExecutionPolicy', 'Bypass', '-File',
                           'frontend/scripts/test-e2e.ps1', '-BackendTestFilter',
                           'PaperProjectHttpPostgresIntegrationTest', '-RunBrowserTests'],
                  exitCode=args.exit_code, logSha256=hashlib.sha256(raw).hexdigest(),
                  logCreatedUtc=dt.datetime.fromtimestamp(start, dt.timezone.utc).isoformat(),
                  logLastWriteUtc=dt.datetime.fromtimestamp(end, dt.timezone.utc).isoformat(),
                  project=next(iter(projects)), cleanup='PASS_LOCAL', comparisons=comparisons,
                  limitation='Byte differences can reflect loading or synthetic account data. Review differences before visual disposition.')
    with (package / 'visual-repeat.json').open('x', encoding='utf-8') as stream:
        json.dump(report, stream, indent=2)
        stream.write('\n')
    print('Archived', len(comparisons), 'local visual comparisons')


if __name__ == '__main__':
    main()
