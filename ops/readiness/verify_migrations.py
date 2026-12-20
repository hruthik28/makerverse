"""Verify the reviewed local migration catalog and optionally a live regression record."""
import argparse
import json
import sys

from evaluate import ROOT, load
from operations import migrations, operational_log
from pathlib import Path


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--run-record', type=Path)
    parser.add_argument('--log', type=Path)
    args = parser.parse_args()
    try:
        if bool(args.run_record) != bool(args.log):
            raise ValueError('Run record and log must be supplied together')
        catalog = load(ROOT / 'ops/readiness/migrations.json')
        irreversible = migrations(ROOT, catalog)
        result = dict(scope='local-disposable', catalog='PASS', migrations=len(catalog),
                      potentiallyIrreversible=irreversible, targetVerified=False,
                      liveVerification='IMPLEMENTED_UNVERIFIED')
        if args.run_record:
            operational_log(ROOT, args.run_record, args.log, require_failure_probes=True)
            result['liveVerification'] = 'PASS_LOCAL'
        print(json.dumps(result, indent=2))
        return 0
    except (ValueError, KeyError, TypeError, OSError) as error:
        print('Migration verification failed: ' + str(error), file=sys.stderr)
        return 1


if __name__ == '__main__':
    raise SystemExit(main())
