"""Offline adversarial tests. No GitHub credentials or network are used."""
import copy
import datetime as dt
import io
import json
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch
import zipfile

import github_hosted_binding as binding


def archive(name, content):
    stream = io.BytesIO()
    with zipfile.ZipFile(stream, 'w') as z:
        z.writestr(name, content)
    return stream.getvalue()


class FakeGitHub:
    def __init__(self, receipt):
        self.data, self.archives = {}, {}
        self.data['/branches/main'] = {'commit': {'sha': 'a' * 40}}
        for rid, path, names in (
            ('10', '.github/workflows/ci.yml', sorted(binding.CI_JOBS)),
            ('20', binding.REVIEW_PATH, ['dependency-review']),
        ):
            wid = int(rid)
            run = dict(id=wid, run_attempt=1, repository={'full_name': binding.REPO},
                       head_repository={'full_name': binding.REPO}, event='push', head_branch='main',
                       head_sha='a' * 40, path=path, workflow_id=wid, status='completed',
                       conclusion='success', run_started_at='2026-01-01T00:00:00Z',
                       updated_at='2026-01-01T00:10:00Z')
            prefix = '/actions/runs/' + rid
            self.data[prefix] = copy.deepcopy(run)
            self.data[prefix + '/attempts/1'] = run
            self.data['/actions/workflows/' + path.split('/')[-1]] = dict(id=wid, path=path, state='active')
            steps = [dict(name=n, conclusion='success') for n in (
                'Bind review to push ancestry', 'Review main dependencies', 'Record review binding',
                'Upload review binding')]
            self.data[prefix + '/attempts/1/jobs?per_page=100'] = dict(total_count=len(names), jobs=[
                dict(name=n, conclusion='success', status='completed', run_id=wid, head_sha='a' * 40,
                     started_at='2026-01-01T00:00:00Z', completed_at='2026-01-01T00:10:00Z',
                     steps=steps if rid == '20' else [])
                for n in names])
            items = []
            specs = ([('current-source-regression', 'receipt.json', receipt),
                      ('image-security-evidence', 'image.json', b'{"status":"PASSED","findings":[]}'),
                      ('dependency-security-evidence', 'dependencies.json', b'{"status":"PASSED","findings":[]}')]
                     if rid == '10' else
                     [('main-dependency-review', 'main-review.json', json.dumps(dict(
                         schemaVersion=1, baseSha='b' * 40, headSha='a' * 40, runId='20', attempt=1)).encode())])
            for index, (name, member, content) in enumerate(specs):
                aid = wid * 10 + index
                raw = archive(member, content)
                self.archives[aid] = raw
                items.append(dict(id=aid, name=name, expired=False, created_at='2026-01-01T00:05:00Z',
                                  digest='sha256:' + binding.digest(raw),
                                  workflow_run=dict(id=wid, head_sha='a' * 40)))
            self.data[prefix + '/artifacts?per_page=100'] = dict(total_count=len(items), artifacts=items)

    def get(self, path):
        return self.data[path]

    def archive(self, aid):
        return self.archives[aid]


class BindingTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.receipt = Path(self.temp.name) / 'ci-regression.json'
        self.receipt.write_text(json.dumps(dict(sourceCommit='a' * 40, sourceIdentity='identity',
            toolIdentity='tools', runId='10', startUtc='2026-01-01T00:01:00Z',
            endUtc='2026-01-01T00:09:00Z')), encoding='utf-8')
        self.api = FakeGitHub(self.receipt.read_bytes())
        self.now = dt.datetime(2026, 1, 1, 0, 11, tzinfo=dt.timezone.utc)
        self.patches = [
            patch.object(binding, 'git', side_effect=lambda root, *args: (
                '' if args[0] == 'status' else 'b' * 40 if args[-1] == 'HEAD^1' else 'a' * 40)),
            patch.object(binding, 'source_identity', return_value='identity'),
            patch.object(binding, 'working_tool_identity', return_value='tools'),
            patch.object(binding, 'validate_ci'),
            patch.object(binding.subprocess, 'check_output', side_effect=lambda args, **kw:
                         (binding.ROOT / args[-1].split(':', 1)[1]).read_bytes()),
        ]
        for p in self.patches:
            p.start()
            self.addCleanup(p.stop)

    def collect(self):
        return binding.collect(binding.ROOT, self.receipt, 1, '20', 1, api=self.api, now=self.now)

    def test_valid_cross_run_binding(self):
        record = self.collect()
        self.assertEqual(record['baseSha'], 'b' * 40)
        self.assertEqual(record['reviewRunId'], '20')
        self.assertEqual(len(record['artifacts']), 4)

    def test_retained_successful_job_artifact_uses_its_own_window(self):
        run = self.api.data['/actions/runs/10/attempts/1']
        run['run_started_at'] = '2026-01-01T00:04:00Z'
        jobs = self.api.data['/actions/runs/10/attempts/1/jobs?per_page=100']['jobs']
        next(j for j in jobs if j['name'] == 'dependencies')['completed_at'] = '2026-01-01T00:06:00Z'
        self.assertIn('dependency-security-evidence', self.collect()['artifacts'])
        next(j for j in jobs if j['name'] == 'dependencies')['head_sha'] = 'c' * 40
        with self.assertRaisesRegex(ValueError, 'producer job'):
            self.collect()

    def test_rejects_artifact_outside_producer_window(self):
        item = self.api.data['/actions/runs/10/artifacts?per_page=100']['artifacts'][2]
        item['created_at'] = '2026-01-01T00:11:00Z'
        with self.assertRaisesRegex(ValueError, 'artifact'):
            self.collect()

    def test_rejects_wrong_workflow_event_source_jobs_and_review(self):
        original = copy.deepcopy(self.api.data)
        changes = [
            ('/branches/main', lambda x: x['commit'].update(sha='c' * 40)),
            ('/actions/runs/20/attempts/1', lambda x: x.update(event='pull_request')),
            ('/actions/runs/20/attempts/1', lambda x: x['repository'].update(full_name='other/repo')),
            ('/actions/runs/20/attempts/1', lambda x: x.update(head_sha='c' * 40)),
            ('/actions/runs/20/attempts/1', lambda x: x.update(workflow_id=99)),
            ('/actions/runs/20/attempts/1', lambda x: x.update(conclusion='cancelled')),
            ('/actions/runs/20', lambda x: x.update(run_attempt=2)),
            ('/actions/runs/10/attempts/1/jobs?per_page=100',
             lambda x: x['jobs'][0].update(conclusion='skipped')),
            ('/actions/runs/20/attempts/1/jobs?per_page=100',
             lambda x: x['jobs'][0]['steps'][1].update(conclusion='failure')),
            ('/actions/runs/20/attempts/1', lambda x: x.update(updated_at='2025-12-30T00:00:00Z')),
            ('/actions/runs/20/attempts/1', lambda x: x.update(updated_at='2026-01-02T00:00:00Z')),
            ('/actions/workflows/main-dependency-review.yml', lambda x: x.update(state='disabled_manually')),
            ('/actions/runs/20/artifacts?per_page=100', lambda x: x['artifacts'][0].update(expired=True)),
            ('/actions/runs/20/artifacts?per_page=100',
             lambda x: x['artifacts'][0]['workflow_run'].update(head_sha='c' * 40)),
            ('/actions/runs/20/artifacts?per_page=100', lambda x: x['artifacts'].clear()),
        ]
        for key, mutate in changes:
            with self.subTest(key=key, mutate=mutate):
                self.api.data = copy.deepcopy(original)
                mutate(self.api.data[key])
                with self.assertRaises(ValueError):
                    self.collect()

    def test_rejects_modified_archive_and_wrong_tooling(self):
        self.api.archives[200] = b'tampered'
        with self.assertRaisesRegex(ValueError, 'digest mismatch'):
            self.collect()
        with patch.object(binding, 'working_tool_identity', return_value='other'):
            with self.assertRaisesRegex(ValueError, 'identity mismatch'):
                self.collect()

    def test_rejects_wrong_receipt_bytes_and_untrusted_workflow(self):
        self.receipt.write_text(self.receipt.read_text() + ' ', encoding='utf-8')
        with self.assertRaisesRegex(ValueError, 'differs from hosted'):
            self.collect()
        with patch.object(binding, 'REVIEW_DIGEST', '0' * 64):
            with self.assertRaisesRegex(ValueError, 'Untrusted hosted'):
                self.collect()

    def test_record_cannot_self_assert_success(self):
        record = self.collect()
        record['artifacts']['main-dependency-review']['artifactId'] = 999
        with patch.object(binding, 'collect', return_value=self.collect()):
            with self.assertRaisesRegex(ValueError, 'differs'):
                binding.verify(binding.ROOT, self.receipt.parent, record)


if __name__ == '__main__':
    unittest.main()
