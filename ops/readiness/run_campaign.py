"""Run the disposable local acceptance campaign. No deployment or Git operations."""
import argparse
import datetime as dt
import json
import os
from pathlib import Path
import platform
import re
import shutil
import subprocess
import sys
import uuid

from evaluate import ROOT, load, sha, source_identity
from automation_identity import automation_identity
from operations import operational_log
from verify_evidence import build, verify

PY = sys.executable
PS = 'pwsh'


def now():
    return dt.datetime.now(dt.timezone.utc).isoformat()


def relative(path):
    return path.resolve().relative_to(ROOT).as_posix()


def write(path, value):
    path.write_text(json.dumps(value, indent=2) + '\n', encoding='utf-8')


def environment_record():
    versions = {}
    for name, command in {
        'python': [PY, '--version'], 'pwsh': [PS, '--version'],
        'node': ['node', '--version'], 'npm': ['npm', '--version'],
        'java': ['java', '-version'], 'maven': ['mvn', '--version'],
        'docker': ['docker', '--version'],
    }.items():
        if os.name == 'nt' and name in ('npm', 'maven'):
            command[0] += '.cmd'
        try:
            result = subprocess.run(command, cwd=ROOT, capture_output=True, text=True,
                                    timeout=20, check=False)
            first = (result.stdout + result.stderr).splitlines()[0]
            match = re.search(r'\d+(?:\.\d+)+(?:[-+][A-Za-z0-9.]+)?', first)
            versions[name] = dict(command=command, exitCode=result.returncode, version=match.group() if match else None)
        except (OSError, subprocess.TimeoutExpired, IndexError):
            versions[name] = dict(command=command, exitCode=127, version=None)
    return dict(schemaVersion=1, scope='local-disposable', hostPlatform=platform.system(),
                hostRelease=platform.release(), versions=versions,
                dockerContextVerification='Recorded by sanctioned disposable regression')


def execute(command, log, timeout=1800):
    try:
        with log.open('ab') as output:
            output.write(('Command: ' + json.dumps(command) + '\n').encode())
            output.flush()
            return subprocess.run(command, cwd=ROOT, stdout=output, stderr=subprocess.STDOUT,
                                  timeout=timeout, check=False).returncode
    except subprocess.TimeoutExpired:
        return 124
    except OSError:
        return 127


def ps(script, *args):
    return [PS, '-NoProfile', '-File', script, *map(str, args)]


def resource_summary(directory):
    run, log = load(directory / 'run.json'), directory / 'resource.log'
    if run['exitCode'] or run.get('cleanupVerified') is not True or run['logSha256'].lower() != sha(log):
        raise ValueError('Resource run failed or log changed')
    text = log.read_text(encoding='utf-8-sig')
    records = [json.loads(line.strip()) for line in text.splitlines() if line.strip().startswith('{"schemaVersion":2,')]
    import importlib.util
    spec = importlib.util.spec_from_file_location('resource_summary', ROOT / 'ops/closure-resource/summarize-local.py')
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    summary = module.summarize(records)
    if 'Local resource workspace removed' not in text:
        raise ValueError('Resource cleanup not confirmed')
    return dict(scope='local-disposable', targetApproval=False, formats=summary, measurements=records,
                runRecordSha256=sha(directory / 'run.json'), logSha256=sha(log))


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--resume-regression', type=Path, help='Reuse a completed current operational regression')
    parser.add_argument('--repetitions', type=int, choices=range(2, 6), default=2)
    parser.add_argument('--measurement-timeout', type=int, choices=range(1, 601), default=180)
    parser.add_argument('--memory-mib', type=int, choices=range(512, 4097), default=1024)
    args = parser.parse_args()
    if args.resume_regression:
        regression = args.resume_regression.resolve()
        relative(regression)
        record = load(regression / 'run.json')
        operational_log(ROOT, regression / 'run.json', regression / 'regression.log', require_failure_probes=True)
    run_id = uuid.uuid4().hex
    package = ROOT / 'docs/evidence' / ('operational-readiness-' + run_id)
    work = ROOT / '.local' / ('operational-readiness-' + run_id)
    package.mkdir(parents=True, exist_ok=False)
    work.mkdir(parents=True, exist_ok=False)
    identity, start = source_identity(), now()
    tooling_identity = automation_identity()
    checks = []
    regression = work / 'regression'
    if args.resume_regression:
        regression = args.resume_regression.resolve()
        start = record['startUtc']
    write(package / 'environment.json', environment_record())
    checkpoint = work / 'campaign-state.json'

    def save_state(state, active=None):
        temporary = checkpoint.with_suffix('.tmp')
        write(temporary, dict(schemaVersion=1, runId=run_id, state=state, activeStage=active,
                              sourceIdentity=identity, checks=checks, updatedUtc=now(),
                              cleanup='UNVERIFIED' if state != 'FINISHED' else 'SEE_CAMPAIGN_RECORD'))
        temporary.replace(checkpoint)

    def stage(name, commands, prior=None, validate=None, expected=None):
        log = package / (name + '.log')
        log.touch(exist_ok=False)
        begin = prior or now()
        codes = []
        expected = expected or [0] * len(commands)
        save_state('RUNNING', name)
        try:
            for command, wanted in zip(commands, expected, strict=True):
                codes.append(execute(command, log))
                if codes[-1] != wanted:
                    break
        except KeyboardInterrupt:
            save_state('INTERRUPTED', name)
            print('Interrupted. Cleanup unverified. Inspect the owned disposable project before resuming.', flush=True)
            raise
        code = 0 if codes == expected else 1
        if validate and code == 0:
            try:
                validate()
            except (ValueError, KeyError, OSError, TypeError) as error:
                with log.open('a', encoding='utf-8') as stream:
                    stream.write('Validation failed: ' + str(error) + '\n')
                code = 1
        finish = now()
        checks.append(dict(name=name, startUtc=begin, endUtc=finish, exitCode=code, commands=commands,
                           commandExitCodes=codes, expectedExitCodes=expected, log=relative(log), logSha256=sha(log)))
        save_state('RUNNING')
        print(name, code, flush=True)
        return code

    if args.resume_regression:
        stage('regression', [], prior=start)
        shutil.copyfile(regression / 'regression.log', package / 'regression.log')
        checks[-1]['logSha256'] = sha(package / 'regression.log')
        checks[-1]['commands'] = [record['command']]
        checks[-1]['commandExitCodes'] = [record['exitCode']]
        checks[-1]['expectedExitCodes'] = [0]
        checks[-1]['endUtc'] = record['endUtc']
    else:
        stage('regression', [ps('ops/verification/Invoke-CrossStudioRegression.ps1',
                               '-OutputDirectory', regression, '-OperationalProbes')])
        if (regression / 'regression.log').exists():
            shutil.copyfile(regression / 'regression.log', package / 'regression.log')
            checks[-1]['logSha256'] = sha(package / 'regression.log')
    if (regression / 'run.json').exists():
        shutil.copyfile(regression / 'run.json', package / 'regression-run.json')
    resource = work / 'resources'

    def copy_resources():
        write(package / 'resource-summary.json', resource_summary(resource))
        for src, dst in [('resource.log', 'resource-raw.log'), ('run.json', 'resource-run.json')]:
            shutil.copyfile(resource / src, package / dst)

    stage('resources', [ps('ops/closure-resource/Invoke-LocalResourceEvidence.ps1', '-OutputDirectory', resource,
                           '-Repetitions', args.repetitions, '-TimeoutSeconds', args.measurement_timeout,
                           '-MemoryMiB', args.memory_mib)],
          validate=copy_resources)
    stage('visual', [[PY, '-B', 'ops/readiness/collect_visual.py', '--run-record', str(package / 'regression-run.json'),
                      '--log', str(package / 'regression.log'), '--output', str(package / 'visual')]])

    def check_ops():
        write(package / 'operations-report.json', operational_log(ROOT, package / 'regression-run.json', package / 'regression.log',
                                                                 require_failure_probes=True))

    stage('operations', [[PY, '-B', 'ops/readiness/operations.py', '--run-record', str(package / 'regression-run.json'),
                          '--log', str(package / 'regression.log')]], validate=check_ops)
    stage('validators', [[PY, '-B', '-m', 'unittest', 'discover', '-s', 'ops/readiness', '-p', 'test_*.py'],
                         ['node', '--test', 'ops/hosted-studios/guard.test.mjs'],
                           ['node', '--check', 'ops/hosted-studios/run.mjs'],
                           [PY, '-B', 'ops/acceptance/test_session_affinity_disposable.py'],
                           [PY, '-B', 'ops/verification/run-current-closure-checks.py']])
    evidence = package / 'local-evidence.json'
    shutil.copyfile(ROOT / 'ops/readiness/requirements.json', package / 'requirements.json')
    preflight_commands = [
        [PY, '-B', 'ops/readiness/prepare_local_evidence.py', '--run-record',
                        str(package / 'regression-run.json'), '--log', str(package / 'regression.log'),
                        '--validator-log', str(package / 'validators.log'), '--validation-record',
                        str(package / 'validator-report.json'),
                        '--output', str(evidence)],
        [PY, '-B', 'ops/readiness/evaluate.py', '--evidence', relative(evidence),
                        '--registry', relative(package / 'requirements.json'),
                        '--local-run', relative(package / 'regression-run.json'), '--output', str(package / 'evaluation')],
        [PY, '-B', 'ops/readiness/decision_package.py', '--evaluation',
                        str(package / 'evaluation/evaluation.json'), '--registry', str(package / 'requirements.json'),
                        '--output', str(package / 'decision-requests.json')],
        [PY, '-B', 'ops/readiness/blocker_inventory.py', '--evaluation', str(package / 'evaluation/evaluation.json'),
         '--output', str(package / 'blocker-inventory.json')],
        [PY, '-B', 'ops/readiness/audit_paper_history.py', '--output', str(package / 'paper-history.json')],
    ]
    def check_preflight():
        if load(package / 'evaluation/evaluation.json')['release'] != 'BLOCKED':
            raise ValueError('Local preflight must remain blocked')
    stage('preflight', preflight_commands, validate=check_preflight, expected=[0, 2, 0, 0, 0])
    reglog = package / 'regression.log'
    projects = set(re.findall(r'makerverse-e2e-[0-9a-f]{32}', reglog.read_text(encoding='utf-8-sig'))) if reglog.exists() else set()
    cleanup_commands = [ps('ops/readiness/Test-DisposableCleanup.ps1', '-Project', next(iter(projects)))] if len(projects) == 1 else []
    def cleanup_check():
        if len(projects) != 1 or 'CleanupVerified ' not in (package / 'cleanup.log').read_text(encoding='utf-8-sig'):
            raise ValueError('Disposable project cleanup unverified')
        write(package / 'cleanup-report.json', dict(status='PASS_LOCAL', project=next(iter(projects))))
    if not cleanup_commands:
        cleanup_commands = [[PY, '-c', 'raise SystemExit(1)']]
    stage('cleanup', cleanup_commands, validate=cleanup_check)
    after = source_identity()
    tooling_after = automation_identity()
    success = all(c['exitCode'] == 0 for c in checks) and after == identity and tooling_after == tooling_identity
    result = dict(schemaVersion=3, runId=run_id, startUtc=start, endUtc=now(), sourceIdentity=identity,
                  sourceIdentityAfterRun=after, environment=dict(platform=sys.platform, python=sys.version.split()[0],
                  scope='local-disposable'), environmentRecordSha256=sha(package / 'environment.json'),
                  automationIdentity=tooling_identity, automationIdentityAfterRun=tooling_after,
                  checks=checks, cleanup='PASS_LOCAL' if checks[-1]['exitCode'] == 0 else 'FAILED',
                  disposition='BLOCKED' if success else 'FAILED')
    write(package / 'campaign-run.json', result)
    save_state('FINISHED')
    build(package, package / 'campaign-run.json')
    try:
        report = verify(package / 'manifest.json')
    except (ValueError, KeyError, TypeError, OSError) as error:
        print('Campaign failed:', error, '\nEvidence:', package)
        return 1
    print(json.dumps(report, indent=2), '\nEvidence:', package)
    return 2


if __name__ == '__main__':
    raise SystemExit(main())
