"""Fingerprint the executable acceptance tooling and its checked contracts."""
import hashlib
from pathlib import Path

from evaluate import ROOT, sha


def automation_identity(root=ROOT):
    paths = set()
    for folder in ('ops/readiness', 'ops/security', 'ops/closure', 'ops/closure-resource',
                   'ops/recovery', 'ops/verification', 'frontend/scripts'):
        for path in (root / folder).rglob('*'):
            if path.is_file() and '__pycache__' not in path.parts and path.suffix in ('.py', '.ps1', '.sh', '.json'):
                paths.add(path.relative_to(root).as_posix())
    paths.update(path.relative_to(root).as_posix() for path in (root / 'ops/hosted-studios').rglob('*.mjs') if path.is_file())
    paths.update(('ops/acceptance/session_affinity.py', 'ops/acceptance/test_session_affinity_disposable.py'))
    paths.update(('docs/closure/visual-verify.py', 'docs/closure/visual-review.json',
                  'docs/closure/visual-review-current.json', 'docs/closure/visual-review-post-qa.json'))
    lines = [path + ' ' + sha(root / path) for path in sorted(paths)]
    return 'automation-sha256:' + hashlib.sha256(('\n'.join(lines) + '\n').encode('utf-8')).hexdigest()
