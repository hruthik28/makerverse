"""Offline preflight, aggregation and integrity checks for capacity observations."""
import argparse
from collections import defaultdict
from datetime import datetime, timezone
import hashlib
import json
import math
from pathlib import Path
import re
import shutil
import sys
import tempfile

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / 'ops/readiness'))
from evaluate import source_identity

META = {'schemaVersion', 'environmentKind', 'environmentId', 'authorizationReference',
        'sourceIdentity', 'artifactSha256', 'configurationSha256', 'windowStart', 'windowEnd',
        'cpuCores', 'memoryLimitBytes', 'databaseIdentity', 'dataset', 'telemetryReference',
        'representativenessReference'}
SAMPLE = {'runId', 'profile', 'operation', 'phase', 'at', 'latencyMs', 'status', 'cpuPercent',
          'rssBytes', 'databaseMs', 'responseBytes', 'inFlight'}


def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def unique(pairs):
    data = {}
    for key, value in pairs:
        if key in data:
            raise ValueError('Duplicate field')
        data[key] = value
    return data


def parse(text):
    return json.loads(text, object_pairs_hook=unique,
                      parse_constant=lambda _: (_ for _ in ()).throw(ValueError('Nonfinite number')))


def read(path):
    return parse(path.read_text(encoding='utf-8-sig'))


def stamp(value):
    if not isinstance(value, str):
        raise ValueError('Timestamp required')
    t = datetime.fromisoformat(value.replace('Z', '+00:00'))
    if t.tzinfo is None or t.utcoffset() is None:
        raise ValueError('Timezone required')
    return t.astimezone(timezone.utc)


def number(value, minimum=0):
    try:
        valid = type(value) in (int, float) and math.isfinite(value) and value >= minimum
    except OverflowError:
        valid = False
    if not valid:
        raise ValueError('Invalid numeric observation')
    return value


def reference(value):
    if not isinstance(value, str) or not re.fullmatch(r'[A-Za-z0-9][A-Za-z0-9._/-]{0,127}', value):
        raise ValueError('Controlled non-secret reference required')


def preflight(meta, config, identity):
    if set(meta) != META or meta['schemaVersion'] != 1:
        raise ValueError('Environment schema mismatch')
    if meta['environmentKind'] not in ('local-fixture', 'representative-isolated'):
        raise ValueError('Isolated environment required')
    for key in ('environmentId', 'authorizationReference', 'databaseIdentity',
                'telemetryReference', 'representativenessReference'):
        reference(meta[key])
    if meta['sourceIdentity'] != identity:
        raise ValueError('Source identity mismatch')
    for key in ('artifactSha256', 'configurationSha256'):
        if not isinstance(meta[key], str) or not re.fullmatch('[0-9a-f]{64}', meta[key]):
            raise ValueError('Invalid artifact identity')
    if stamp(meta['windowEnd']) <= stamp(meta['windowStart']):
        raise ValueError('Invalid authorization window')
    number(meta['cpuCores'], 0.01)
    number(meta['memoryLimitBytes'], 1)
    if set(meta['dataset']) != set(config['dataset']):
        raise ValueError('Dataset dimensions missing')
    for key, minimum in config['dataset'].items():
        if type(meta['dataset'][key]) is not int or meta['dataset'][key] < minimum:
            raise ValueError('Dataset below proposed profile: ' + key)
    if config['schemaVersion'] != 1 or config['status'] != 'PROPOSED_NOT_APPROVED':
        raise ValueError('Unexpected workload specification')
    return dict(structurallyValid=True, authorityVerified=False,
                targetExecutionAuthorized=False, environmentKind=meta['environmentKind'])


def percentile(values, p):
    values = sorted(values)
    return values[max(0, math.ceil(len(values)*p/100)-1)]


def summarize(meta, config, observations, identity):
    preflight(meta, config, identity)
    start, end = stamp(meta['windowStart']), stamp(meta['windowEnd'])
    groups = defaultdict(list)
    for row in observations:
        if set(row) != SAMPLE or row['profile'] not in config['profiles'] or row['phase'] not in config['phases']:
            raise ValueError('Unknown or incomplete observation')
        at = stamp(row['at'])
        reference(row['runId'])
        profile = config['profiles'][row['profile']]
        if row['operation'] not in profile.get('mixPercent', {row['profile']: 100}):
            raise ValueError('Unexpected workload operation')
        if not start <= at <= end:
            raise ValueError('Observation outside authorized window')
        for key in ('latencyMs', 'cpuPercent', 'rssBytes', 'databaseMs', 'responseBytes', 'inFlight'):
            number(row[key])
        if type(row['inFlight']) is not int or row['cpuPercent'] > meta['cpuCores'] * 100:
            raise ValueError('Invalid concurrency or CPU accounting')
        if row['rssBytes'] > meta['memoryLimitBytes'] or type(row['status']) is not int or not 100 <= row['status'] <= 599:
            raise ValueError('Invalid status or memory accounting')
        if row['inFlight'] > config['profiles'][row['profile']]['concurrency']:
            raise ValueError('Observed concurrency exceeds profile')
        groups[(row['profile'], row['phase'], row['runId'])].append((at, row))
    results = []
    run_ids = {row['runId'] for row in observations}
    if len(run_ids) < config['repetitions']:
        raise ValueError('Independent repetitions missing')
    for name, profile in config['profiles'].items():
        for phase, requirement in config['phases'].items():
            intervals = []
            for run_id in sorted(run_ids):
                samples = groups[(name, phase, run_id)]
                if phase not in profile.get('phases', config['phases']):
                    if samples:
                        raise ValueError('Unexpected phase: ' + name + '/' + phase)
                    continue
                if len(samples) < requirement['minimumSamples']:
                    raise ValueError('Missing samples: ' + name + '/' + phase)
                elapsed = (max(t for t, _ in samples)-min(t for t, _ in samples)).total_seconds()
                if elapsed < requirement['seconds'] * 0.9:
                    raise ValueError('Insufficient observation duration: ' + name + '/' + phase)
                times = sorted(t for t, _ in samples)
                intervals.append((times[0], times[-1]))
                if any((b-a).total_seconds() > requirement['seconds'] / 5 for a, b in zip(times, times[1:])):
                    raise ValueError('Observation coverage gap: ' + name + '/' + phase)
                rows = [r for _, r in samples]
                if max(r['inFlight'] for r in rows) != profile['concurrency']:
                    raise ValueError('Proposed concurrency not observed: ' + name + '/' + phase)
                for operation, expected in profile.get('mixPercent', {}).items():
                    actual = sum(r['operation'] == operation for r in rows) * 100 / len(rows)
                    if abs(actual - expected) > 5:
                        raise ValueError('Workload mix outside proposed tolerance: ' + operation)
                if not set(profile.get('requiredStatuses', [])) <= {r['status'] for r in rows}:
                    raise ValueError('Required status not observed: ' + name + '/' + phase)
                metrics = {key: {f'p{p}': percentile([r[key] for r in rows], p) for p in (50, 95, 99)}
                           for key in ('latencyMs', 'cpuPercent', 'rssBytes', 'databaseMs', 'responseBytes')}
                results.append(dict(runId=run_id, profile=name, phase=phase, samples=len(rows), elapsedSeconds=elapsed,
                                    expectedStatusFailures=sum(r['status'] not in profile['expectedStatuses'] for r in rows),
                                    peakRssBytes=max(r['rssBytes'] for r in rows),
                                    peakInFlight=max(r['inFlight'] for r in rows), percentiles=metrics))
            ordered = sorted(intervals)
            if any(a[1] >= b[0] for a, b in zip(ordered, ordered[1:])):
                raise ValueError('Repetition intervals overlap: ' + name + '/' + phase)
        # The reviewed proposal specifies warmup before measured phases. A
        # structurally complete set of samples can still falsify that ordering.
        for run_id in sorted(run_ids):
            previous_end = None
            for phase in config['phases']:
                if phase not in profile.get('phases', config['phases']):
                    continue
                times = [at for at, _ in groups[(name, phase, run_id)]]
                if previous_end is not None and min(times) <= previous_end:
                    raise ValueError('Phase order or overlap invalid: ' + name + '/' + run_id)
                previous_end = max(times)
    return dict(schemaVersion=1, environment=meta, results=results, authorityVerified=False,
                approvedLimits=False, releaseAuthorized=False,
                limitations=['Telemetry authenticity and representativeness require authenticated intake.',
                             'Per-request database duration requires correlated instrumentation.',
                             'Percentiles use nearest rank; CPU is the supplied interval percentage.'])


def observations(path):
    return [parse(line) for line in path.read_text(encoding='utf-8-sig').splitlines() if line.strip()]


def write(path, data):
    with path.open('x', encoding='utf-8') as f:
        json.dump(data, f, indent=2, allow_nan=False)
        f.write('\n')


def report(config, environment, raw, output):
    if read(config) != read(ROOT / 'ops/release-dependencies/workloads.json'):
        raise ValueError('Workload specification differs from the reviewed proposal')
    result = summarize(read(environment), read(config), observations(raw), source_identity())
    output.mkdir(parents=True, exist_ok=False)
    for src, name in ((config, 'workloads.json'), (environment, 'environment.json'), (raw, 'observations.jsonl')):
        shutil.copyfile(src, output / name)
    write(output / 'report.json', result)
    artifacts = [dict(path=p.name, bytes=p.stat().st_size, sha256=digest(p))
                 for p in sorted(output.iterdir())]
    write(output / 'manifest.json', dict(schemaVersion=1, scope='untrusted-capacity-report', artifacts=artifacts))
    return digest(output / 'manifest.json')


def verify(directory, pin):
    if digest(directory / 'manifest.json') != pin:
        raise ValueError('Manifest pin mismatch')
    manifest = read(directory / 'manifest.json')
    expected = {'workloads.json', 'environment.json', 'observations.jsonl', 'report.json'}
    if manifest.get('scope') != 'untrusted-capacity-report' or manifest.get('schemaVersion') != 1:
        raise ValueError('Invalid manifest')
    if {r['path'] for r in manifest['artifacts']} != expected or len(manifest['artifacts']) != len(expected):
        raise ValueError('Invalid artifact inventory')
    if {p.name for p in directory.iterdir()} != expected | {'manifest.json'}:
        raise ValueError('Unexpected package content')
    for row in manifest['artifacts']:
        path = directory / row['path']
        if path.is_symlink() or path.stat().st_size != row['bytes'] or digest(path) != row['sha256']:
            raise ValueError('Artifact integrity failure')
    if read(directory / 'workloads.json') != read(ROOT / 'ops/release-dependencies/workloads.json'):
        raise ValueError('Workload specification changed')
    result = summarize(read(directory / 'environment.json'), read(directory / 'workloads.json'),
                       observations(directory / 'observations.jsonl'), source_identity())
    if result != read(directory / 'report.json'):
        raise ValueError('Report replay mismatch')
    return dict(verified=True, authorityVerified=False, releaseAuthorized=False)


def main():
    parser = argparse.ArgumentParser()
    sub = parser.add_subparsers(dest='command', required=True)
    pre = sub.add_parser('preflight')
    pre.add_argument('--config', type=Path, required=True)
    pre.add_argument('--environment', type=Path, required=True)
    run = sub.add_parser('report')
    for key in ('config', 'environment', 'observations', 'output'):
        run.add_argument('--' + key, type=Path, required=True)
    capture = sub.add_parser('collect', help='Read normalized, redacted JSONL from local stdin')
    for key in ('config', 'environment', 'output'):
        capture.add_argument('--' + key, type=Path, required=True)
    check = sub.add_parser('verify')
    check.add_argument('directory', type=Path)
    check.add_argument('--sha256', required=True)
    a = parser.parse_args()
    try:
        if a.command == 'preflight':
            result = preflight(read(a.environment), read(a.config), source_identity())
        elif a.command == 'report':
            result = dict(manifestSha256=report(a.config, a.environment, a.observations, a.output))
        elif a.command == 'collect':
            # Validate the entire stream before creating an evidence package.
            raw = sys.stdin.buffer.read(256 * 1024 * 1024 + 1)
            if len(raw) > 256 * 1024 * 1024:
                raise ValueError('Observation stream exceeds collection limit')
            rows = [parse(line) for line in raw.decode('utf-8').splitlines() if line.strip()]
            summarize(read(a.environment), read(a.config), rows, source_identity())
            with tempfile.TemporaryDirectory() as tmp:
                path = Path(tmp) / 'observations.jsonl'
                path.write_bytes(raw)
                result = dict(manifestSha256=report(a.config, a.environment, path, a.output))
        else:
            result = verify(a.directory, a.sha256)
        print(json.dumps(result, indent=2))
        return 0
    except (ValueError, KeyError, TypeError, OSError) as error:
        print('Rejected:', error, file=sys.stderr)
        return 1


if __name__ == '__main__':
    raise SystemExit(main())
