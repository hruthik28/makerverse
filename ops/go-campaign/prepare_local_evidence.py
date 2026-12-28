"""Prepare a new local evidence index from an independently verified hosted receipt.

This tool grants no authority. The operator must verify the GitHub run and
artifact provenance before supplying the independently obtained digest.
"""
import argparse
import hashlib
import json
from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / 'ops/readiness'))
from evaluate import load, source_identity  # noqa: E402
from ci_regression import validate  # noqa: E402


def eligible_local_gates(registry, previous):
    previously_local = {r['gate'] for r in previous['records'] if r['status'] == 'PASS_LOCAL'}
    return [gate for gate in registry['gates']
            if gate['kind'] == 'local' and gate.get('implemented') is not False
            and not gate.get('offlineValidation')
            and (gate['id'] in previously_local or
                 (registry.get('schemaVersion') == 3 and gate.get('implemented') is True))]


def prepare(receipt_path, expected_sha, run_url, output):
    if not re.fullmatch(r'[0-9a-f]{64}', expected_sha):
        raise ValueError('Independent SHA-256 required')
    raw = receipt_path.read_bytes()
    if hashlib.sha256(raw).hexdigest() != expected_sha:
        raise ValueError('Receipt digest mismatch')
    receipt = json.loads(raw)
    if run_url != 'https://github.com/hruthik28/makerverse/actions/runs/' + receipt['runId']:
        raise ValueError('Run URL mismatch')
    identity = source_identity(ROOT)
    validate(ROOT, receipt, identity)
    output = output.resolve()
    if not output.is_relative_to(ROOT.resolve()) or output.exists():
        raise ValueError('A new repository-relative output directory is required')
    relative = (output / 'ci-regression.json').relative_to(ROOT).as_posix()
    registry = load(ROOT / 'ops/readiness/requirements.json')
    previous = load(ROOT / 'ops/readiness/current-evidence.json')
    records = []
    for gate in eligible_local_gates(registry, previous):
        validate(ROOT, receipt, identity, gate)
        records.append(dict(id='local-' + gate['id'], gate=gate['id'], status='PASS_LOCAL',
                            scope='local', provenance='current', verifiedAt=receipt['endUtc'],
                            sourceIdentity=identity, commit=receipt['sourceCommit'],
                            ciRegression=relative, artifacts=[dict(path=relative, sha256=expected_sha)]))
    if not records:
        raise ValueError('No eligible local gates')
    output.mkdir(parents=True, exist_ok=False)
    (output / 'ci-regression.json').write_bytes(raw)
    (output / 'evidence.json').write_text(json.dumps(dict(schemaVersion=1, records=records), indent=2) + '\n',
                                         encoding='utf-8', newline='\n')
    return len(records)


if __name__ == '__main__':
    p = argparse.ArgumentParser()
    p.add_argument('--receipt', type=Path, required=True)
    p.add_argument('--sha256', required=True)
    p.add_argument('--run-url', required=True)
    p.add_argument('--output', type=Path, required=True)
    args = p.parse_args()
    print('Prepared local records:', prepare(args.receipt, args.sha256, args.run_url, args.output))
