"""Renew local-only release evidence from authenticated current-main CI."""
import datetime as dt
import importlib.util
import json
from pathlib import Path
import subprocess
import sys
import tempfile

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / 'ops/go-campaign'))
from github_hosted_binding import GitHub, REVIEW_PATH, artifact, check_run, collect  # noqa: E402
from evaluate import load, timestamp  # noqa: E402

spec = importlib.util.spec_from_file_location('campaign_prepare_local_evidence',
    ROOT / 'ops/go-campaign/prepare_local_evidence.py')
module = importlib.util.module_from_spec(spec)
spec.loader.exec_module(module)
prepare = module.prepare


def latest_run(api, workflow, commit):
    listing = api.get('/actions/workflows/' + workflow + '/runs?head_sha=' + commit +
                      '&event=push&per_page=100')
    runs = listing['workflow_runs']
    if listing['total_count'] != len(runs):
        raise ValueError('Incomplete hosted run listing')
    matching = [r for r in runs if r['head_sha'] == commit and r['head_branch'] == 'main'
                and r['event'] == 'push']
    if not matching:
        raise ValueError('Current-main hosted run unavailable')
    latest = max(matching, key=lambda r: (timestamp(r['created_at']), r['id']))
    if latest['status'] != 'completed' or latest['conclusion'] != 'success':
        raise ValueError('Latest current-main hosted run has not passed')
    return str(latest['id']), latest['run_attempt']


def merge_local(original, renewed):
    """Replace only the local gates actually renewed by the CI validator."""
    old = original['records']
    new = renewed['records']
    for rows in (old, new):
        if len({r['gate'] for r in rows}) != len(rows):
            raise ValueError('Ambiguous evidence gate')
    if not new or any(r.get('scope') != 'local' or r.get('status') != 'PASS_LOCAL' for r in new):
        raise ValueError('Renewal may contain only verified local evidence')
    by_gate = {r['gate']: r for r in old}
    for row in new:
        previous = by_gate.get(row['gate'])
        if previous and previous.get('scope') != 'local':
            raise ValueError('Cannot replace non-local evidence')
        by_gate[row['gate']] = row
    result = list(by_gate.values())
    if len({r['id'] for r in result}) != len(result):
        raise ValueError('Duplicate evidence identity')
    return dict(schemaVersion=1, records=result)


def renew(root, commit, destination, api=None):
    """Create a fresh index under the ignored local directory, with no gate promotion."""
    if subprocess.check_output(['git', 'status', '--porcelain', '--untracked-files=all'], cwd=root):
        raise ValueError('Clean checkout required')
    head = subprocess.check_output(['git', 'rev-parse', 'HEAD'], cwd=root, text=True).strip()
    if head != commit:
        raise ValueError('Candidate must be the checked out commit')
    local_root = root / '.local'
    destination = destination.resolve()
    if (local_root.is_symlink() or not destination.is_relative_to(local_root.absolute()) or
            destination == local_root.absolute() or destination.exists()):
        raise ValueError('A new ignored local destination is required')
    api = api or GitHub()
    if api.get('/branches/main')['commit']['sha'] != commit:
        raise ValueError('Candidate is not current main')
    ci_id, ci_attempt = latest_run(api, 'ci.yml', commit)
    review_id, review_attempt = latest_run(api, REVIEW_PATH.rsplit('/', 1)[-1], commit)
    now = dt.datetime.now(dt.timezone.utc)
    age = load(root / 'ops/readiness/requirements.json')['localAnchor']['runMaxAgeSeconds']
    run, _, start, end = check_run(api, ci_id, ci_attempt, '.github/workflows/ci.yml', commit, now, age)
    raw, metadata = artifact(api, run, 'current-source-regression', 'receipt.json', start, end)
    # collect independently checks the exact workflow definitions, all jobs,
    # security artifacts, dependency review and source/tool identities.
    with tempfile.TemporaryDirectory() as temporary:
        receipt = Path(temporary) / 'receipt.json'
        receipt.write_bytes(raw)
        binding = collect(root, receipt, ci_attempt, review_id, review_attempt, api=api, now=now)
        destination.parent.mkdir(parents=True, exist_ok=True)
        prepare(receipt, metadata['memberSha256'],
                'https://github.com/hruthik28/makerverse/actions/runs/' + ci_id, destination)
    original = load(root / 'ops/readiness/current-evidence.json')
    local = load(destination / 'evidence.json')
    (destination / 'evidence.json').write_text(json.dumps(merge_local(original, local), indent=2) + '\n',
                                               encoding='utf-8')
    (destination / 'hosted-binding.json').write_text(json.dumps(binding, indent=2) + '\n', encoding='utf-8')
    return destination / 'evidence.json'
