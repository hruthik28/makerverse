"""Collect opt-in Linux target-equivalent export evidence. Owner approval remains separate."""
import argparse
import csv
import datetime as dt
import json
import io
import os
from pathlib import Path
import re
import shutil
import signal
import subprocess
import tempfile
import uuid

from evaluate import ROOT, sha, source_identity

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


def run_workload(work, output, fmt, concurrency, timeout):
    log = work / 'workload.log'
    command = ['mvn', '-B', '-DforkCount=1', '-DreuseForks=false',
               '-Dmakerverse.measure.target=true', f'-Dmakerverse.measure.format={fmt}',
               f'-Dmakerverse.measure.concurrency={concurrency}', f'-Dmakerverse.measure.output={output}',
               '-Dtest=BrickExportAllocationEvidenceTest#sampleIsolatedJvmMemoryDuringConcurrentExports', 'test']
    with log.open('wb') as stream:
        process = subprocess.Popen(command, cwd=work / 'backend', stdout=stream, stderr=subprocess.STDOUT,
                                   start_new_session=True)
        try:
            code = process.wait(timeout=timeout)
        except subprocess.TimeoutExpired:
            os.killpg(process.pid, signal.SIGTERM)
            try:
                process.wait(timeout=10)
            except subprocess.TimeoutExpired:
                os.killpg(process.pid, signal.SIGKILL)
                process.wait()
            raise ValueError('Target workload timed out') from None
    if code != 0:
        raise ValueError('Target workload failed; Maven output withheld')
    return sample_from_log(log, output, fmt, concurrency)


def write_json(path, data):
    path.write_text(json.dumps(data, indent=2, allow_nan=False) + '\n', encoding='utf-8')


def reference(path):
    return dict(file=path.name, sha256=sha(path))


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--target-equivalent', action='store_true', required=True,
                        help='Operator confirms this environment is approved for target-equivalent collection')
    for key in ('environment-id', 'authorization-reference', 'reviewer', 'configuration-reference', 'workload-reference'):
        parser.add_argument('--' + key, required=True)
    parser.add_argument('--output', type=Path, required=True)
    parser.add_argument('--repetitions', type=int, choices=range(2, 6), default=2)
    parser.add_argument('--timeout-seconds', type=int, choices=range(1, 601), default=180, metavar='1-600')
    args = parser.parse_args()
    if os.name != 'posix' or not Path('/sys/fs/cgroup/memory.max').is_file():
        parser.error('Linux cgroup v2 required')
    for value in (args.environment_id, args.authorization_reference, args.reviewer,
                  args.configuration_reference, args.workload_reference):
        if not re.fullmatch(r'[A-Za-z0-9][A-Za-z0-9._/-]{0,127}', value):
            parser.error('Use controlled non-secret references')
    output = args.output.resolve()
    if output.is_relative_to(ROOT) or output.exists():
        parser.error('Use a new output directory outside the source tree')
    output.mkdir(parents=True)
    identity = source_identity()
    samples = []
    try:
        # The source copy and Maven outputs are disposable. Export files remain in the evidence directory.
        with tempfile.TemporaryDirectory(prefix='makerverse-target-') as tmp:
            work = Path(tmp)
            (work / 'backend').mkdir()
            shutil.copy2(ROOT / 'backend/pom.xml', work / 'backend/pom.xml')
            shutil.copytree(ROOT / 'backend/src', work / 'backend/src')
            for fmt in ('CSV', 'PDF'):
                for concurrency in (1, 2):
                    for _ in range(args.repetitions):
                        run_id = uuid.uuid4().hex
                        artifact = output / (run_id + '.' + fmt.lower())
                        data = run_workload(work, artifact, fmt, concurrency, args.timeout_seconds)
                        samples.append((run_id, artifact, data))
        if work.exists() or source_identity() != identity:
            raise ValueError('Cleanup or source identity mismatch')
        runs = []
        for run_id, artifact, data in samples:
            run = {key: data[key] for key in FIELDS}
            run.update(runId=run_id, format=data['format'], concurrency=data['concurrency'], placements=2000,
                       exitCode=0, cleanupVerified=True)
            measurement = output / (run_id + '-measurement.json')
            write_json(measurement, dict(run, samplingIntervalMs=10, timeoutSeconds=args.timeout_seconds))
            correctness = output / (run_id + '-correctness.json')
            write_json(correctness, dict(verified=True, artifactSha256=data['artifactSha256'],
                                          revisionFingerprint=data['revisionFingerprint'],
                                          catalogueFingerprint=data['catalogueFingerprint']))
            run.update(correctnessVerified=True, output=reference(artifact), measurement=reference(measurement),
                       correctness=reference(correctness))
            runs.append(run)
        manifest = dict(schemaVersion=1, environmentKind='target-equivalent', environmentId=args.environment_id,
                        authorizationReference=args.authorization_reference, reviewer=args.reviewer,
                        configurationReference=args.configuration_reference, workloadReference=args.workload_reference,
                        observedAt=dt.datetime.now(dt.timezone.utc).isoformat(), sourceIdentity=identity,
                        memoryAccountingMethod='10ms JVM RSS/heap/nonheap and cgroup memory.current sampling; '
                        'container and cgroup peak are the same cgroup reading including Maven overhead', runs=runs)
        write_json(output / 'manifest.json', manifest)
        import importlib.util
        spec = importlib.util.spec_from_file_location('resource_validate', ROOT / 'ops/closure-resource/validate.py')
        validator = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(validator)
        validator.validate(output / 'manifest.json')
    except (OSError, ValueError, KeyError, TypeError) as error:
        (output / 'collection-failed.txt').write_text(str(error) + '\n', encoding='utf-8')
        parser.exit(1, f'Collection failed: {error}\n')
    print('Target evidence collected. Independent target attestation and OD-07 approval remain required.')
    return 0


if __name__ == '__main__':
    raise SystemExit(main())
