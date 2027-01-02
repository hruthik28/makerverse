"""Evaluate the AI-only model against a verified, current-source canonical campaign."""
import argparse
from collections import Counter
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
import uuid
from datetime import datetime, timezone

ROOT = Path(__file__).resolve().parents[2]
HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(ROOT / 'ops/readiness'))
from evaluate import source_identity
from automation_identity import automation_identity
from paper_decisions import OWNER_GATES
from verify_evidence import verify as verify_canonical

CLASSES = {'AI_EXECUTABLE', 'AI_VERIFIABLE_LOCAL', 'PRODUCT_OWNER_DECISION',
           'ENVIRONMENT_DEPENDENT', 'EXTERNAL_INFRASTRUCTURE_DEPENDENT', 'NOT_APPLICABLE',
           'NOT_AUTHORIZED', 'IMPLEMENTED_UNVERIFIED', 'FAILED'}
PAPER_LOCAL = {'paper-four-families-dimensions-and-topology', 'paper-cuts-folds-labels-and-instructions',
               'paper-sheet-fit-and-estimates', 'paper-pdf-and-svg-zip',
               'paper-save-and-canonical-identity', 'paper-persistence-and-security'}


def load(path):
    def unique(items):
        result = {}
        for key, value in items:
            if key in result:
                raise ValueError('Duplicate JSON key')
            result[key] = value
        return result
    return json.loads(path.read_text(encoding='utf-8-sig'), object_pairs_hook=unique)


def sha(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def safe(name):
    path = ROOT / name
    if not isinstance(name, str) or Path(name).is_absolute() or '..' in Path(name).parts or '\\' in name:
        raise ValueError('Invalid repository path')
    if path.resolve() != path or not path.is_file():
        raise ValueError('Missing or linked file')
    return path


def visual_evidence(campaign, gates):
    visual = load(campaign / 'visual/report.json')
    log = (campaign / 'regression.log').read_text(encoding='utf-8-sig')
    tests = ('accessibility.spec.ts', 'qa-accessibility-closure.spec.ts', 'visual-matrix.spec.ts')
    for test in tests:
        if not re.search(r'^\s*ok\s+\d+\s+tests[\\/]' + re.escape(test) + ':', log, re.M):
            raise ValueError('Missing successful visual test ' + test)
    if (visual['sourceIdentity'] != source_identity() or len(visual['captures']) != 60 or
            len(visual['stateCaptures']) != 19 or gates['responsive-and-accessible-workflows']['status'] != 'PASS_LOCAL'):
        raise ValueError('Current visual evidence is incomplete')
    return ['Current canonical capture inventory and PNG hashes verified',
            'Successful axe, keyboard, zoom, responsive and touch browser tests recorded',
            'Selected states only. Manual assistive-technology and physical-device evaluation remain unverified']


def paper_readiness(by_id, dependencies):
    """Require every registered Paper criterion, including provenance and operations."""
    if len(dependencies) != len(OWNER_GATES) or set(dependencies) != OWNER_GATES:
        raise ValueError('Incomplete Paper readiness dependency inventory')
    if not OWNER_GATES <= set(by_id):
        raise ValueError('Missing Paper readiness gate')
    missing = []
    for gate in sorted(OWNER_GATES):
        expected = ('PASS_LOCAL' if gate in PAPER_LOCAL else
                    'PASS_OWNER_APPROVED' if gate == 'paper-history' else 'PASS_TARGET')
        if by_id[gate]['after'] != expected:
            missing.append(gate)
    return missing


def derive(evaluation, policy, visual_checks):
    gates = evaluation['gates']
    rules = policy['rules']
    ids = {g['id'] for g in gates}
    if len(gates) != 43 or len(ids) != 43 or not set(rules) <= ids:
        raise ValueError('Gate inventory mismatch')
    if any(r['class'] not in CLASSES for r in rules.values()):
        raise ValueError('Unknown classification')
    results = []
    for gate in gates:
        gid, before = gate['id'], gate['status']
        if before == 'FAILED':
            raise ValueError('Canonical gate failed: ' + gid)
        rule = rules.get(gid)
        if rule is None:
            if before != 'PASS_LOCAL':
                raise ValueError('Unclassified gate ' + gid)
            cls, after, reason, checks = 'AI_VERIFIABLE_LOCAL', before, 'Current-source canonical local evidence passed.', gate['checks']
        else:
            cls, after, reason, checks = rule['class'], before, rule['reason'], gate['checks']
            if rule.get('rule') == 'visual':
                if gid != 'visual-owner' or before != 'BLOCKED_OWNER_DECISION' or not visual_checks:
                    raise ValueError('Visual criterion lacks verified evidence')
                after, checks = 'PASS_LOCAL', visual_checks
            elif rule.get('rule') == 'paper-readiness':
                if gid != 'paper-owner' or before != 'BLOCKED_OWNER_DECISION':
                    raise ValueError('Unexpected Paper readiness baseline')
            elif rule.get('rule') is not None:
                raise ValueError('Unknown evaluation rule')
            if cls == 'NOT_APPLICABLE' and before != 'NOT_APPLICABLE':
                raise ValueError('Applicability requires a registered decision')
            if before in ('PASS_LOCAL', 'PASS_TARGET', 'PASS_OWNER_APPROVED') and gid != 'visual-owner':
                raise ValueError('Policy must be reviewed for newly satisfied gate ' + gid)
        closure = ('Verify current-source visual capture integrity and the recorded automated browser checks.'
                   if gid == 'visual-owner' and after == 'PASS_LOCAL' else gate['closure'])
        results.append(dict(id=gid, before=before, after=after, classification=cls,
                            reason=reason, closure=closure, checks=checks))
    by_id = {g['id']: g for g in results}
    paper = by_id['paper-owner']
    paper_dependencies = [d['id'] for d in next(g for g in gates if g['id'] == 'paper-owner')['dependencies']]
    missing = paper_readiness(by_id, paper_dependencies)
    if PAPER_LOCAL.intersection(missing):
        paper['after'] = 'NOT_SATISFIED'
        paper['classification'] = 'AI_EXECUTABLE'
        paper['checks'] = ['Private Paper criteria need current local verification']
    else:
        paper['after'] = 'BLOCKED_EXTERNAL_EVIDENCE' if missing else 'PASS_TARGET'
        paper['checks'] = ['Private Paper criteria verified locally',
                           'Missing prerequisite evidence: ' + ', '.join(missing) if missing else 'All registered Paper prerequisites verified']
    paper['closure'] = 'Verify all registered Paper criteria, including provenance, clock, proxy, recovery and resource evidence. Obtain separate activation authorization.'
    if by_id['visual-owner']['after'] == 'PASS_LOCAL' and by_id['responsive-and-accessible-workflows']['after'] != 'PASS_LOCAL':
        raise ValueError('Visual dependency is unsatisfied')
    return results


def assess(manifest, pin):
    path = safe(manifest)
    if not re.fullmatch(r'[0-9a-f]{64}', pin) or sha(path) != pin or path.name != 'manifest.json':
        raise ValueError('Canonical manifest pin mismatch')
    verified = verify_canonical(path)
    campaign = path.parent
    evaluation = load(campaign / 'evaluation/evaluation.json')
    gates = {g['id']: g for g in evaluation['gates']}
    policy = load(HERE / 'policy.json')
    results = derive(evaluation, policy, visual_evidence(campaign, gates))
    old_requests = load(campaign / 'decision-requests.json')['requests']
    by_id = {g['id']: g for g in results}
    if len(old_requests) != 18 or len({r['gate'] for r in old_requests}) != 18:
        raise ValueError('Request inventory mismatch')
    requests = [dict(id=r['gate'], previousStatus=r['currentStatus'], status=by_id[r['gate']]['after'],
                     classification=by_id[r['gate']]['classification'], reason=by_id[r['gate']]['reason'])
                for r in old_requests]
    release = ('READY_FOR_AUTHORIZED_RELEASE' if by_id['release']['after'] == 'PASS_OWNER_APPROVED' else 'BLOCKED')
    if any(g['after'] == 'FAILED' for g in results):
        release = 'FAILED'
    return dict(schemaVersion=1, model=policy['model'], sourceIdentity=source_identity(),
                automationIdentity=automation_identity(), canonicalManifest=manifest, canonicalSha256=pin,
                canonicalVerification=verified['status'], policySha256=sha(HERE / 'policy.json'),
                evaluatorSha256=sha(HERE / 'assess.py'), testsSha256=sha(HERE / 'test_assess.py'),
                gates=results, requests=requests,
                beforeCounts=dict(Counter(g['before'] for g in results)),
                afterCounts=dict(Counter(g['after'] for g in results)),
                classifications=dict(Counter(g['classification'] for g in results)),
                release=release, targetOperations=0, approvalsAccepted=0)


def seal(manifest, pin, output):
    result = assess(manifest, pin)
    env = os.environ.copy()
    env['AI_ONLY_TEST_MANIFEST'] = manifest
    tests = subprocess.run([sys.executable, '-B', '-m', 'unittest', 'discover', '-s', str(HERE),
                            '-p', 'test_*.py'], cwd=ROOT, env=env, stdout=subprocess.PIPE, stderr=subprocess.STDOUT)
    if tests.returncode or not re.search(rb'Ran [1-9]\d* tests?', tests.stdout) or b'\nOK' not in tests.stdout:
        raise ValueError('AI-only focused tests failed')
    if (source_identity() != result['sourceIdentity'] or automation_identity() != result['automationIdentity'] or
            sha(HERE / 'policy.json') != result['policySha256'] or sha(HERE / 'assess.py') != result['evaluatorSha256'] or
            sha(HERE / 'test_assess.py') != result['testsSha256']):
        raise ValueError('Source or assessment tooling changed during verification')
    output = output.resolve()
    if not output.is_relative_to(ROOT / 'docs/evidence'):
        raise ValueError('Evidence output must be under docs/evidence')
    output.mkdir(parents=True, exist_ok=False)
    (output / 'assessment.json').write_text(json.dumps(result, indent=2) + '\n', encoding='utf-8')
    for name in ('policy.json', 'assess.py', 'test_assess.py'):
        shutil.copyfile(HERE / name, output / name)
    (output / 'focused-tests.log').write_bytes(tests.stdout)
    files = [dict(path=p.name, bytes=p.stat().st_size, sha256=sha(p)) for p in sorted(output.iterdir())]
    record = dict(schemaVersion=1, scope='ai-only-local-assessment', createdAt=datetime.now(timezone.utc).isoformat(),
                  sourceIdentity=result['sourceIdentity'], artifacts=files)
    (output / 'manifest.json').write_text(json.dumps(record, indent=2) + '\n', encoding='utf-8')
    return sha(output / 'manifest.json')


def verify(directory, pin):
    directory = directory.resolve()
    manifest = directory / 'manifest.json'
    if not re.fullmatch(r'[0-9a-f]{64}', pin) or sha(manifest) != pin:
        raise ValueError('Assessment manifest pin mismatch')
    data = load(manifest)
    expected = {'assessment.json', 'policy.json', 'assess.py', 'test_assess.py', 'focused-tests.log'}
    if data['scope'] != 'ai-only-local-assessment' or {r['path'] for r in data['artifacts']} != expected or len(data['artifacts']) != len(expected):
        raise ValueError('Assessment inventory mismatch')
    if {p.name for p in directory.iterdir()} != expected | {'manifest.json'}:
        raise ValueError('Unexpected assessment files')
    for row in data['artifacts']:
        path = directory / row['path']
        if path.resolve() != path or path.stat().st_size != row['bytes'] or sha(path) != row['sha256']:
            raise ValueError('Assessment artifact changed')
    result = load(directory / 'assessment.json')
    log = (directory / 'focused-tests.log').read_bytes()
    if not re.search(rb'Ran [1-9]\d* tests?', log) or b'\nOK' not in log:
        raise ValueError('Focused test result missing')
    if (sha(directory / 'policy.json') != sha(HERE / 'policy.json') or
            sha(directory / 'assess.py') != sha(HERE / 'assess.py') or
            sha(directory / 'test_assess.py') != sha(HERE / 'test_assess.py') or
            result != assess(result['canonicalManifest'], result['canonicalSha256']) or
            result['sourceIdentity'] != data['sourceIdentity']):
        raise ValueError('Assessment replay mismatch')
    return dict(verified=True, gates=len(result['gates']), requests=len(result['requests']), release=result['release'])


def main():
    parser = argparse.ArgumentParser()
    sub = parser.add_subparsers(dest='command', required=True)
    create = sub.add_parser('seal')
    create.add_argument('--canonical-manifest', required=True)
    create.add_argument('--canonical-sha256', required=True)
    create.add_argument('--output', type=Path)
    check = sub.add_parser('verify')
    check.add_argument('directory', type=Path)
    check.add_argument('--sha256', required=True)
    args = parser.parse_args()
    if args.command == 'seal':
        out = args.output or ROOT / 'docs/evidence' / ('ai-only-assessment-' + uuid.uuid4().hex)
        print(json.dumps(dict(package=str(out), manifestSha256=seal(args.canonical_manifest, args.canonical_sha256, out)), indent=2))
    else:
        print(json.dumps(verify(args.directory, args.sha256), indent=2))


if __name__ == '__main__':
    try:
        main()
    except (ValueError, KeyError, OSError, TypeError) as error:
        print('AI-only assessment rejected:', error, file=sys.stderr)
        raise SystemExit(1)
