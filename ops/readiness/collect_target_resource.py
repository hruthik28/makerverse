"""Parse retained export samples offline. Target collection is disabled."""
import csv
import json
import io
from pathlib import Path
import hashlib

def sha(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()
import re


FIELDS = ('durationMs', 'cpuMs', 'jvmRssBytes', 'heapBytes', 'nonHeapBytes',
          'containerLimitBytes', 'containerPeakBytes', 'cgroupPeakBytes', 'artifactBytes')


def verify_export(output, fmt):
    """Check the retained file independently of the Java equality assertions."""
    raw = output.read_bytes()
    if fmt == 'CSV':
        lines = raw.decode('utf-8').splitlines()
        if not lines or lines[0] != '# MAKERVERSE BRICK SAVED REVISION EXPORT v1':
            raise ValueError('Invalid CSV identity header')
        rows = list(csv.DictReader(io.StringIO('\n'.join(line for line in lines if not line.startswith('#')))))
        if not rows or sum(int(row['requiredQuantity']) for row in rows) != 2000:
            raise ValueError('CSV placement quantity mismatch')
    elif fmt == 'PDF':
        if not raw.startswith(b'%PDF-1.4\n') or not raw.endswith(b'%%EOF\n'):
            raise ValueError('Invalid PDF framing')
        match = re.search(rb'startxref\n([0-9]+)\n%%EOF\n$', raw)
        if not match or raw[int(match[1]):][:5] != b'xref\n':
            raise ValueError('Invalid PDF cross-reference')
        ids = set(re.findall(rb'[0-9a-f]{8}-0000-4000-8000-[0-9a-f]{12}', raw))
        if len(ids) != 2000:
            raise ValueError('PDF placement count mismatch')
    else:
        raise ValueError('Unexpected export format')


def sample_from_log(log, output, fmt, concurrency):
    lines = [line.removeprefix('TargetExportSample ') for line in
             log.read_text(encoding='utf-8', errors='replace').splitlines()
             if line.startswith('TargetExportSample ')]
    if len(lines) != 1:
        raise ValueError('Expected one target sample')
    data = json.loads(lines[0])
    import math
    if data.get('format') != fmt or data.get('concurrency') != concurrency:
        raise ValueError('Target sample workload mismatch')
    if any(type(data.get(k)) not in (int, float) or not math.isfinite(data[k]) or data[k] <= 0 for k in FIELDS):
        raise ValueError('Invalid target sample metrics')
    if not output.is_file() or output.stat().st_size != data['artifactBytes'] or sha(output) != data['artifactSha256']:
        raise ValueError('Retained export differs from measured output')
    verify_export(output, fmt)
    for key in ('revisionFingerprint', 'catalogueFingerprint'):
        if not re.fullmatch('[0-9a-f]{64}', data.get(key, '')):
            raise ValueError('Invalid target fingerprint')
    return data


def main():
    """Execution requires a separately implemented and reviewed isolation boundary."""
    import sys
    print('Target collection DISABLED: an independently authorized execution boundary is not implemented.',
          file=sys.stderr)
    return 2


if __name__ == '__main__':
    raise SystemExit(main())
