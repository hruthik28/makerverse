"""Hash finalized AI-only evidence. Run only after verification and documentation."""
import hashlib
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
DIRECTORY = ROOT / 'docs/evidence/ai-only-20261219'
STATES = ('PASS', 'BLOCKED', 'NOT_AUTHORIZED', 'NOT_SATISFIED', 'DEFERRED', 'FAIL')


def read(name):
    return json.loads((DIRECTORY / name).read_text(encoding='utf-8-sig'))


def main():
    regression = read('regression-run.json')
    resource = read('linux-resource-run.json')
    checks = read('focused-checks.json')
    identity = (DIRECTORY / 'source-after.txt').read_text(encoding='utf-8-sig').strip()
    if regression['exitCode'] or resource['exitCode'] or any(c['exitCode'] for c in checks['checks']):
        raise ValueError('A required verification failed')
    if regression['sourceIdentityBeforeRun'] != identity or regression['sourceIdentityAfterRun'] != identity:
        raise ValueError('Source identity mismatch')
    for name, record in [('regression.txt', regression), ('linux-resource.txt', resource)]:
        if hashlib.sha256((DIRECTORY / name).read_bytes()).hexdigest() != record['logSha256'].lower():
            raise ValueError('Log hash mismatch')
    paths = {p for p in DIRECTORY.rglob('*') if p.is_file() and p.name != 'manifest.json'}
    paths.update(ROOT / p for p in (
        'docs/AI_ONLY_COMPLETION_REPORT.md', 'docs/AI_ONLY_REQUIREMENTS_TRACEABILITY.md',
        'docs/AI_ONLY_SECURITY_REVIEW.md', 'docs/AI_ONLY_VISUAL_ACCEPTANCE.md',
        'docs/AI_ONLY_RESOURCE_ACCEPTANCE.md', 'docs/AI_ONLY_EVIDENCE_INDEX.md',
        'docs/closure/BLOCKER_REGISTER.md', 'docs/PROJECT_STATUS.md', 'docs/IMPLEMENTATION_PLAN.md',
        'docs/TEST_STRATEGY.md', 'backend/src/main/java/com/makerverse/platform/security/ClientAddressResolver.java',
        'backend/src/test/java/com/makerverse/platform/security/ClientAddressResolverTest.java',
        'ops/verification/build-ai-only-package.py', 'ops/verification/collect-ai-visual.py',
        'ops/verification/verify-ai-traceability.py', 'ops/verification/run-closure-checks.py',
        'docs/closure/visual-archive-verify.py', 'docs/closure/visual-verify.py'))
    for folder, pattern in [('ops/closure', '*'), ('ops/closure-resource', '*'), ('frontend/tests', '*')]:
        paths.update(p for p in (ROOT / folder).glob(pattern) if p.is_file() and p.suffix in ('.py','.ps1','.sh','.ts'))
    rows = [dict(id=k, status=v) for k,v in [('book','PASS'), ('brick','PASS'), ('paper','NOT_SATISFIED'),
            ('wp11','BLOCKED'), ('wp12','BLOCKED'), ('wp13','BLOCKED'), ('wp14','BLOCKED'),
            ('or05','BLOCKED'), ('or08','BLOCKED'), ('release','NOT_AUTHORIZED')]]
    artifacts = [dict(path=p.relative_to(ROOT).as_posix(), sha256=hashlib.sha256(p.read_bytes()).hexdigest()) for p in sorted(paths)]
    manifest = dict(schemaVersion=1, date='2026-12-19', scope='AI-only local verification', sourceIdentity=identity,
                    artifacts=artifacts, dispositions=rows, counts={s:sum(r['status']==s for r in rows) for s in STATES})
    output = DIRECTORY / 'manifest.json'
    output.write_text(json.dumps(manifest, indent=2) + '\n', encoding='utf-8')
    print(f'{len(artifacts)} artifacts; manifest SHA256 {hashlib.sha256(output.read_bytes()).hexdigest()}')


if __name__ == '__main__':
    main()
