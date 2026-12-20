"""Run the existing benchmark inside an authorized, isolated Linux environment."""
import argparse
import datetime as dt
import importlib.util
import json
import os
from pathlib import Path
import re
import signal
import subprocess
import uuid

from evaluate import ROOT, sha, source_identity


def main():
    p = argparse.ArgumentParser()
    p.add_argument('--environment-id', required=True)
    p.add_argument('--authorization-reference', required=True)
    p.add_argument('--output', type=Path, required=True)
    p.add_argument('--repetitions', type=int, choices=range(2, 6), default=2)
    args = p.parse_args()
    if os.name != 'posix' or ROOT != Path('/source') or not Path('/sys/fs/cgroup/memory.max').is_file():
        p.error('Run only in the prepared isolated Linux environment with source mounted at /source')
    if any(not re.fullmatch(r'[A-Za-z0-9][A-Za-z0-9._/-]{0,127}', value)
           for value in (args.environment_id, args.authorization_reference)):
        p.error('Use controlled environment and authorization references')
    output = args.output.resolve()
    if output.is_relative_to(ROOT):
        p.error('Output must be outside the read-only source mount')
    output.mkdir(parents=True, exist_ok=False)
    start = dt.datetime.now(dt.timezone.utc).isoformat()
    identity = source_identity()
    command = ['sh', '/source/ops/closure-resource/run-local-linux.sh', str(args.repetitions)]
    log = output / 'benchmark.log'
    with log.open('wb') as stream:
        process = subprocess.Popen(command, cwd=ROOT, stdout=stream, stderr=subprocess.STDOUT, start_new_session=True)
        try:
            code = process.wait(timeout=6000)
        except subprocess.TimeoutExpired:
            os.killpg(process.pid, signal.SIGTERM)
            try:
                process.wait(timeout=10)
            except subprocess.TimeoutExpired:
                os.killpg(process.pid, signal.SIGKILL)
                process.wait()
            code = 124
    end = dt.datetime.now(dt.timezone.utc).isoformat()
    record = dict(schemaVersion=1, runId=uuid.uuid4().hex, scope='isolated-instrumentation',
                  environmentId=args.environment_id, authorizationReference=args.authorization_reference,
                  sourceIdentity=identity, sourceIdentityAfterRun=source_identity(), command=command,
                  startUtc=start, endUtc=end, exitCode=code, logSha256=sha(log), targetApproval=False)
    if code == 0:
        try:
            text = log.read_text(encoding='utf-8-sig')
            measurements = [json.loads(line) for line in text.splitlines() if line.startswith('{"schemaVersion":2,')]
            spec = importlib.util.spec_from_file_location('summary', ROOT / 'ops/closure-resource/summarize-local.py')
            module = importlib.util.module_from_spec(spec)
            spec.loader.exec_module(module)
            formats = module.summarize(measurements)
            if 'Local resource workspace removed' not in text or record['sourceIdentityAfterRun'] != identity:
                raise ValueError('Cleanup or source identity mismatch')
            for name, data in [('measurements.json', measurements), ('summary.json', formats)]:
                (output / name).write_text(json.dumps(data, indent=2) + '\n', encoding='utf-8')
            record['cleanupVerified'] = True
            record['artifacts'] = [dict(file=name, sha256=sha(output / name))
                                   for name in ('benchmark.log', 'measurements.json', 'summary.json')]
        except (ValueError, KeyError, OSError) as error:
            code = 1
            record.update(exitCode=code, validationError=str(error))
    (output / 'benchmark-run.json').write_text(json.dumps(record, indent=2) + '\n', encoding='utf-8')
    return code


if __name__ == '__main__':
    raise SystemExit(main())
