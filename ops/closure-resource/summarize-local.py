"""Summarize recorded disposable measurements without approving target limits."""
import argparse
import json
import math
from pathlib import Path
import statistics

FIELDS = ('sequentialBytes', 'sequentialMs', 'concurrentMs', 'processCpuNs', 'processPeakRssBytes',
          'jvmHeapPeakUsedBytes', 'jvmNonHeapPeakUsedBytes', 'cgroupPeakCurrentBytes', 'cgroupLimitBytes')


def summarize(runs):
    groups = {}
    for run in runs:
        if run.get('schemaVersion') != 2 or run.get('format') not in ('CSV', 'PDF') or run.get('placements') != 2000:
            raise ValueError('Unexpected workload')
        if run.get('correctnessVerified') is not True:
            raise ValueError('Correctness failed')
        for key in FIELDS:
            value = run.get(key)
            if type(value) not in (int, float) or not math.isfinite(value) or value <= 0:
                raise ValueError('Missing or invalid metric: ' + key)
        for key in ('artifactSha256', 'catalogueSha256'):
            value = run.get(key, '')
            if len(value) != 64 or any(c not in '0123456789abcdef' for c in value):
                raise ValueError('Invalid fingerprint')
        groups.setdefault(run['format'], []).append(run)
    if set(groups) != {'CSV', 'PDF'} or any(len(g) < 2 for g in groups.values()):
        raise ValueError('Two independent runs per format required')
    if len({r['catalogueSha256'] for r in runs}) != 1:
        raise ValueError('Catalogue identity changed')
    return {fmt: {'runs': len(group), 'throughputPlacementsPerSecond': {
        'sequential': {'min': min(2000000 / r['sequentialMs'] for r in group),
                       'median': statistics.median(2000000 / r['sequentialMs'] for r in group),
                       'max': max(2000000 / r['sequentialMs'] for r in group)},
        'concurrent': {'min': min(4000000 / r['concurrentMs'] for r in group),
                       'median': statistics.median(4000000 / r['concurrentMs'] for r in group),
                       'max': max(4000000 / r['concurrentMs'] for r in group)}}, 'metrics': {
        key: {'min': min(r[key] for r in group), 'median': statistics.median(r[key] for r in group),
              'max': max(r[key] for r in group)} for key in FIELDS},
        'unavailable': [key for key in ('nativeSnapshotAvailable', 'workerAllocationBytes')
                        if any(r.get(key) in (False, None) for r in group)]}
        for fmt, group in groups.items()}


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('measurements', type=Path)
    args = parser.parse_args()
    try:
        print(json.dumps({'scope': 'local-disposable', 'targetApproval': False,
                          'formats': summarize(json.loads(args.measurements.read_text(encoding='utf-8-sig')))}, indent=2))
    except (ValueError, KeyError, TypeError, OSError) as error:
        parser.exit(1, f'Measurements rejected: {error}\n')
