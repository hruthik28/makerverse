"""Authenticate current-main CI and dependency-review evidence using GitHub.

No offline JSON record can establish hosted success. Verification re-fetches
metadata and archive bytes with a read-only GitHub token on each invocation.
"""
import argparse
import datetime as dt
import hashlib
import io
import json
import os
from pathlib import Path
import re
import subprocess
import urllib.error
import urllib.parse
import urllib.request
import zipfile

from evaluate_current_supplemental import ROOT, load, source_identity, timestamp, validate_ci
from ci_regression import working_tool_identity

REPO = 'hruthik28/makerverse'
API = 'https://api.github.com/repos/' + REPO
REVIEW_PATH = '.github/workflows/main-dependency-review.yml'
REVIEW_DIGEST = 'b673a5c7af3b8859503ba3ba754252d59e1aae40df3a6e37638eb7f6a5e4d9ea'
CI_DIGEST = '0f9fdc03a6c7b9d3891414acb24dadfb3039468efa03180f72ed707d35bf4888'
# Reviewed V1 change adds only the CI authorization and workload test steps.
CI_DIGEST_V1 = '883b715b2529bf754f0ba5f10404cb455bbf4c51afca38db5d078ad23b62b6c6'
SCOPE = 'github-authenticated-main-ci-and-review'
MAX_ARCHIVE = 32 * 1024 * 1024
CI_JOBS = {'frontend', 'backend', 'packaged', 'dependencies', 'scoped-verification'}
BINDING_TOOLS = (REVIEW_PATH, 'ops/go-campaign/github_hosted_binding.py',
                 'ops/go-campaign/evaluate_current_supplemental.py',
                 'ops/external-acceptance/control_center.py')


def digest(data):
    return hashlib.sha256(data).hexdigest()


def git(root, *args):
    return subprocess.check_output(['git', *args], cwd=root).decode().strip()


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *args, **kwargs):
        return None


class GitHub:
    def __init__(self):
        self.token = os.environ.get('GH_TOKEN') or os.environ.get('GITHUB_TOKEN')
        if not self.token:
            raise ValueError('Read-only GitHub token required for authenticated verification')

    def request(self, suffix):
        return urllib.request.Request(API + suffix, headers={
            'Authorization': 'Bearer ' + self.token,
            'Accept': 'application/vnd.github+json',
            'X-GitHub-Api-Version': '2022-11-28',
            'User-Agent': 'makerverse-evidence-verifier'})

    def get(self, suffix):
        try:
            with urllib.request.urlopen(self.request(suffix), timeout=30) as response:
                return json.load(response)
        except (OSError, ValueError) as exc:
            raise ValueError('GitHub metadata unavailable or invalid') from exc

    def archive(self, artifact_id):
        # The API redirects to a signed storage URL. Never forward the token.
        try:
            opener = urllib.request.build_opener(NoRedirect())
            try:
                response = opener.open(self.request('/actions/artifacts/' + str(artifact_id) + '/zip'), timeout=30)
            except urllib.error.HTTPError as exc:
                if exc.code not in (301, 302, 303, 307, 308):
                    raise
                url = exc.headers.get('Location', '')
                parsed = urllib.parse.urlsplit(url)
                host = parsed.hostname or ''
                if (parsed.scheme != 'https' or parsed.username or parsed.password or
                        not (host.endswith('.blob.core.windows.net') or
                             host.endswith('.actions.githubusercontent.com') or
                             host == 'objects.githubusercontent.com')):
                    raise ValueError('Untrusted artifact storage redirect')
                response = urllib.request.urlopen(urllib.request.Request(url), timeout=60)
            with response:
                data = response.read(MAX_ARCHIVE + 1)
            if len(data) > MAX_ARCHIVE:
                raise ValueError('Artifact archive exceeds size limit')
            return data
        except OSError as exc:
            raise ValueError('GitHub artifact unavailable') from exc


def interval(run, now, max_age):
    start, end = timestamp(run['run_started_at']), timestamp(run['updated_at'])
    if start > end or end > now or (now - start).total_seconds() > max_age:
        raise ValueError('Hosted run is future, stale or has an invalid interval')
    return start, end


def check_run(api, run_id, attempt, path, sha, now, max_age):
    if not re.fullmatch(r'[1-9][0-9]*', str(run_id)) or type(attempt) is not int or attempt < 1:
        raise ValueError('Invalid hosted run identity')
    run_id = str(run_id)
    latest = api.get('/actions/runs/' + run_id)
    run = api.get('/actions/runs/' + run_id + '/attempts/' + str(attempt))
    workflow = api.get('/actions/workflows/' + path.rsplit('/', 1)[-1])
    if (str(latest['id']) != run_id or latest['run_attempt'] != attempt or
            str(run['id']) != run_id or run['run_attempt'] != attempt or
            run['repository']['full_name'] != REPO or run['head_repository']['full_name'] != REPO or
            run['event'] != 'push' or run['head_branch'] != 'main' or run['head_sha'] != sha or
            run['path'] != path or run['workflow_id'] != workflow['id'] or
            workflow['path'] != path or workflow['state'] != 'active' or
            run['status'] != 'completed' or run['conclusion'] != 'success'):
        raise ValueError('Hosted workflow identity or conclusion mismatch')
    start, end = interval(run, now, max_age)
    listing = api.get('/actions/runs/' + run_id + '/attempts/' + str(attempt) + '/jobs?per_page=100')
    jobs = listing['jobs']
    if listing['total_count'] != len(jobs) or len({j['name'] for j in jobs}) != len(jobs):
        raise ValueError('Incomplete or duplicate hosted jobs')
    if any(j['conclusion'] != 'success' or j['status'] != 'completed' for j in jobs):
        raise ValueError('Hosted job did not succeed')
    return run, jobs, start, end


def job_interval(run, jobs, name):
    """Successful jobs can retain their original times on a failed-jobs rerun."""
    matches = [j for j in jobs if j['name'] == name]
    if len(matches) != 1:
        raise ValueError('Missing or ambiguous artifact producer job')
    job = matches[0]
    start, end = timestamp(job['started_at']), timestamp(job['completed_at'])
    if (job.get('status') != 'completed' or job.get('conclusion') != 'success'
            or str(job.get('run_id')) != str(run['id']) or job.get('head_sha') != run['head_sha']
            or start > end or end > timestamp(run['updated_at'])):
        raise ValueError('Invalid artifact producer job')
    return start, end


def artifact(api, run, name, member, start, end):
    listing = api.get('/actions/runs/' + str(run['id']) + '/artifacts?per_page=100')
    if listing['total_count'] != len(listing['artifacts']):
        raise ValueError('Incomplete artifact listing')
    matches = [a for a in listing['artifacts'] if a['name'] == name
               and start <= timestamp(a['created_at']) <= end]
    if len(matches) != 1:
        raise ValueError('Missing or ambiguous hosted artifact')
    item = matches[0]
    created = timestamp(item['created_at'])
    if (item['expired'] or not start <= created <= end or
            str(item['workflow_run']['id']) != str(run['id']) or
            item['workflow_run']['head_sha'] != run['head_sha'] or
            not re.fullmatch(r'sha256:[0-9a-f]{64}', item.get('digest', ''))):
        raise ValueError('Hosted artifact provenance mismatch')
    raw = api.archive(item['id'])
    if 'sha256:' + digest(raw) != item['digest']:
        raise ValueError('Hosted archive digest mismatch')
    try:
        with zipfile.ZipFile(io.BytesIO(raw)) as archive:
            infos = archive.infolist()
            if len(infos) != 1 or infos[0].filename != member or infos[0].file_size > MAX_ARCHIVE:
                raise ValueError('Unexpected artifact inventory')
            content = archive.read(infos[0])
    except (zipfile.BadZipFile, RuntimeError) as exc:
        raise ValueError('Invalid hosted archive') from exc
    return content, dict(artifactId=item['id'], archiveSha256=item['digest'],
                         memberSha256=digest(content), createdAt=item['created_at'])


def collect(root, receipt_path, ci_attempt, review_id, review_attempt, api=None, now=None):
    api = api or GitHub()
    now = now or dt.datetime.now(dt.timezone.utc)
    raw = receipt_path.read_bytes()
    receipt = json.loads(raw)
    identity = source_identity(root)
    validate_ci(root, receipt, identity)
    if git(root, 'status', '--porcelain', '--untracked-files=all'):
        raise ValueError('Clean checkout required for hosted verification')
    sha = git(root, 'rev-parse', 'HEAD')
    base = git(root, 'rev-parse', 'HEAD^1')
    if receipt['sourceCommit'] != sha or api.get('/branches/main')['commit']['sha'] != sha:
        raise ValueError('Current main source commit mismatch')
    if (receipt['sourceIdentity'] != identity or receipt['toolIdentity'] != working_tool_identity(root)):
        raise ValueError('Source or tooling identity mismatch')
    registry_version = load(root / 'ops/readiness/requirements.json').get('schemaVersion')
    for path, expected in ((REVIEW_PATH, {REVIEW_DIGEST}),
                           ('.github/workflows/ci.yml', {CI_DIGEST_V1 if registry_version == 3 else CI_DIGEST})):
        workflow_bytes = subprocess.check_output(['git', 'show', sha + ':' + path], cwd=root)
        if digest(workflow_bytes.replace(b'\r\n', b'\n')) not in expected:
            raise ValueError('Untrusted hosted workflow definition')
        if (root / path).read_bytes().replace(b'\r\n', b'\n') != workflow_bytes.replace(b'\r\n', b'\n'):
            raise ValueError('Working hosted workflow differs from commit')
    tool_lines = []
    for path in BINDING_TOOLS:
        committed = subprocess.check_output(['git', 'show', sha + ':' + path], cwd=root).replace(b'\r\n', b'\n')
        if committed != (root / path).read_bytes().replace(b'\r\n', b'\n'):
            raise ValueError('Working binding tool differs from commit')
        tool_lines.append(path + ' ' + digest(committed))
    binding_identity = digest(('\n'.join(tool_lines) + '\n').encode())
    age = load(root / 'ops/readiness/requirements.json')['localAnchor']['runMaxAgeSeconds']
    ci, jobs, start, end = check_run(api, receipt['runId'], ci_attempt, '.github/workflows/ci.yml', sha, now, age)
    if {j['name'] for j in jobs} != CI_JOBS:
        raise ValueError('Hosted CI job inventory mismatch')
    receipt_start, receipt_end = timestamp(receipt['startUtc']), timestamp(receipt['endUtc'])
    packaged_start, packaged_end = job_interval(ci, jobs, 'packaged')
    if not packaged_start <= receipt_start <= receipt_end <= packaged_end:
        raise ValueError('CI receipt outside hosted run interval')
    review, review_jobs, rs, re_ = check_run(api, review_id, review_attempt, REVIEW_PATH, sha, now, age)
    if len(review_jobs) != 1 or review_jobs[0]['name'] != 'dependency-review':
        raise ValueError('Dependency review job inventory mismatch')
    steps = review_jobs[0]['steps']
    for name in ('Bind review to push ancestry', 'Review main dependencies', 'Record review binding',
                 'Upload review binding'):
        if len([s for s in steps if s['name'] == name and s['conclusion'] == 'success']) != 1:
            raise ValueError('Dependency review step incomplete')
    files = {}
    for name, member in (('current-source-regression', 'receipt.json'),
                         ('image-security-evidence', 'image.json'),
                         ('dependency-security-evidence', 'dependencies.json')):
        producer = 'dependencies' if name == 'dependency-security-evidence' else 'packaged'
        job_start, job_end = job_interval(ci, jobs, producer)
        content, files[name] = artifact(api, ci, name, member, job_start, job_end)
        if name == 'current-source-regression':
            if content != raw:
                raise ValueError('CI receipt differs from hosted artifact')
        else:
            security = json.loads(content)
            if security.get('status') != 'PASSED' or security.get('findings') != []:
                raise ValueError('Hosted security findings incomplete')
    review_start, review_end = job_interval(review, review_jobs, 'dependency-review')
    content, files['main-dependency-review'] = artifact(api, review, 'main-dependency-review',
                                                       'main-review.json', review_start, review_end)
    expected = dict(schemaVersion=1, baseSha=base, headSha=sha, runId=str(review_id), attempt=review_attempt)
    if json.loads(content) != expected:
        raise ValueError('Dependency review ancestry binding mismatch')
    return dict(schemaVersion=1, scope=SCOPE, repository=REPO, sourceCommit=sha, sourceIdentity=identity,
                toolIdentity=receipt['toolIdentity'], bindingToolIdentity=binding_identity,
                baseSha=base, runId=receipt['runId'],
                runAttempt=ci_attempt, ciWorkflowId=ci['workflow_id'], reviewRunId=str(review_id),
                reviewAttempt=review_attempt, reviewWorkflowId=review['workflow_id'],
                ciInterval=[start.isoformat(), end.isoformat()], reviewInterval=[rs.isoformat(), re_.isoformat()],
                receiptSha256=digest(raw), artifacts=files, conclusion='success')


def verify(root, directory, record):
    if record.get('scope') != SCOPE:
        raise ValueError('Unsupported authenticated binding')
    actual = collect(root, directory / 'ci-regression.json', record['runAttempt'],
                     record['reviewRunId'], record['reviewAttempt'])
    if actual != record:
        raise ValueError('Authenticated hosted binding differs from retained record')
    return True


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('--receipt', type=Path, required=True)
    parser.add_argument('--ci-attempt', type=int, required=True)
    parser.add_argument('--review-run', required=True)
    parser.add_argument('--review-attempt', type=int, required=True)
    parser.add_argument('--output', type=Path, required=True)
    args = parser.parse_args()
    result = collect(ROOT, args.receipt, args.ci_attempt, args.review_run, args.review_attempt)
    with args.output.open('x', encoding='utf-8', newline='\n') as output:
        json.dump(result, output, indent=2, sort_keys=True)
        output.write('\n')
