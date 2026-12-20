"""Verify the preserved baseline using hash-pinned copies of superseded handoff documents."""
import argparse
import json
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / 'ops/readiness'))
import verify_evidence
from evaluate import load, safe, sha

BASELINE = ROOT / 'docs/evidence/operational-readiness-2eefd6cb714b45f285acf1f58f93610c/manifest.json'
PIN = 'ae9ca87a8b8495400c93f8ff8206b9684a5bf873979dc1969161ef7ab9e1312a'


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--references', required=True, type=Path)
    args = parser.parse_args()
    if sha(BASELINE) != PIN:
        raise ValueError('Baseline manifest pin mismatch')
    mapping = load(args.references)
    if mapping['schemaVersion'] != 1 or mapping['baselineManifestSha256'] != PIN:
        raise ValueError('Reference mapping does not bind the baseline')
    requests = load(BASELINE.parent / 'decision-requests.json')['requests']
    expected = {(a['path'], a['sha256']) for r in requests for a in r['supportingArtifacts']
                if a['path'].startswith('docs/') and not a['path'].startswith('docs/evidence/')}
    copies = {}
    for item in mapping['references']:
        key = (item['original'], item['sha256'])
        if key not in expected or key in copies:
            raise ValueError('Unexpected or duplicate historical reference')
        snapshot = safe(ROOT, item['path'])
        if sha(snapshot) != key[1]:
            raise ValueError('Historical snapshot hash mismatch')
        copies[key] = snapshot
    if set(copies) != expected:
        raise ValueError('Incomplete historical reference inventory')
    original = verify_evidence.verify_artifact
    def historical_artifact(root, entry):
        key = (entry['path'], entry['sha256'])
        return copies[key] if key in copies else original(root, entry)
    verify_evidence.verify_artifact = historical_artifact
    report = verify_evidence.verify(BASELINE)
    report['historicalReferenceSnapshots'] = len(copies)
    print(json.dumps(report, indent=2))


if __name__ == '__main__':
    try:
        main()
    except (ValueError, KeyError, TypeError, OSError) as error:
        print('Baseline verification failed:', error, file=sys.stderr)
        raise SystemExit(1)
