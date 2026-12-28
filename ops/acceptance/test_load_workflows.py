import io
import unittest
import zipfile
from unittest.mock import patch

import load_workflows as load


class LoadTests(unittest.TestCase):
    def test_percentiles_and_failure_rates(self):
        report = load.summarize([
            ('burst', 'save', .01, True, None, 10),
            ('burst', 'save', .10, False, 'network_or_timeout', 11),
            ('sustained', 'read', .02, True, None, 12)], 3)
        row = report['operations'][0]
        self.assertEqual((row['p50Ms'], row['p95Ms'], row['p99Ms']), (10, 100, 100))
        self.assertEqual(row['timeoutOrNetworkErrors'], 1)
        self.assertEqual(report['phases']['burst']['failed'], 1)
        self.assertEqual(len(report['raw']), 3)
        self.assertIsNone(load.percentile([], .99))

    def test_client_rejects_external_paths_before_network(self):
        client = load.Client()
        with patch.object(client.http, 'open') as network:
            for path in ('https://example.com', '//example.com', '/other'):
                with self.assertRaises(load.Failure):
                    client.request(path)
            network.assert_not_called()

    def test_run_rejects_missing_or_invalid_disposable_project_before_setup(self):
        for name in ('', 'production', 'makerverse-e2e-abc', 'makerverse-e2e-' + 'g' * 32):
            with patch.dict(load.os.environ, {'MAKERVERSE_E2E_PROJECT': name}), patch.object(load, 'setup_user') as setup:
                with self.assertRaisesRegex(load.Failure, 'disposable_project_required'):
                    load.run(1)
                setup.assert_not_called()

    def test_workflow_checks_exports_and_revokes_access(self):
        project = '11111111-1111-4111-8111-111111111111'
        revision = '22222222-2222-4222-8222-222222222222'
        user_id = '33333333-3333-4333-8333-333333333333'
        archive = io.BytesIO()
        with zipfile.ZipFile(archive, 'w') as z:
            z.writestr('sheet.svg', '<svg/>')
        state = dict(revoked=False, title=None, workflow_state='OPEN')
        class Fake:
            email = 'test@example.invalid'
            user_id = '33333333-3333-4333-8333-333333333333'
            def csrf(self): return 'test'
            def json(self, path, *args, **kwargs):
                if path.endswith('/sharing'):
                    return {}
                if path.endswith('/workflow'):
                    if args:
                        state['title'] = args[0]['title']
                        return {}
                    return dict(items=[dict(id=revision, title=state['title'], version=1,
                                            state=state['workflow_state'])])
                if '/workflow/' in path:
                    state['workflow_state'] = args[0]['state']
                    return {}
                if path.endswith('/assistance'):
                    if state['revoked']: raise load.Failure('http_404')
                    return {}
                if path.endswith('/configuration'):
                    return dict(revision=dict(revisionId=revision))
                if path == '/api/v1/projects':
                    return dict(project=dict(projectId=project))
                return dict(projectId=project, revisionId=revision)
            def request(self, path, *args, **kwargs):
                if kwargs.get('method') == 'DELETE':
                    state['revoked'] = True
                    return b''
                fmt = args[0]['format']
                return b'%PDF-1.7' if fmt == 'PDF' else b'a,b\n1,2' if fmt == 'CSV' else archive.getvalue()
        owner, other, records = Fake(), Fake(), []
        other.user_id = user_id
        load.workflow(owner, other, 0, 'burst', records)
        # The real server enforces revocation across separate sessions.
        self.assertTrue(state['revoked'])
        self.assertEqual(state['workflow_state'], 'IN_PROGRESS')
        self.assertTrue(all(r[3] for r in records))


if __name__ == '__main__':
    unittest.main()
