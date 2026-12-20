import datetime as dt
import json
from pathlib import Path
import tempfile
import unittest

from inspect_submission import digest, inspect, requests
from build_register import build

SOURCE = 'source-set-sha256:' + 'a' * 64
NOW = dt.datetime(2026, 12, 19, 12, tzinfo=dt.timezone.utc)


class IntakeTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name).resolve()
        self.data = dict(schemaVersion=1, evidenceId='EXT-EVD-20261219-0001', gate='proxy-target',
                         sourceIdentity=SOURCE, environmentId='isolated-test',
                         authorityReference='review-ref', authorizationReference='exercise-ref',
                         observedAt='2026-12-19T10:00:00Z', receivedAt='2026-12-19T11:00:00Z',
                         supersedesManifestSha256=None, artifacts=[])
        self.add('signed-attestation', dict(gate='proxy-target', sourceIdentity=SOURCE,
                 environmentId='isolated-test', authorizationReference='exercise-ref',
                 authorityReference='review-ref', signature='synthetic-invalid-signature'))
        self.add('target-submission', dict(gate='proxy-target', sourceIdentity=SOURCE,
                 environmentKind='target', environmentId='isolated-test', authorizationReference='exercise-ref'))

    def add(self, role, content):
        path = self.root / (role + '.json')
        path.write_text(json.dumps(content), encoding='utf-8')
        self.data['artifacts'].append(dict(role=role, path=path.name, bytes=path.stat().st_size, sha256=digest(path)))

    def check(self, environment='isolated-test', source=SOURCE):
        manifest = self.root / 'manifest.json'
        manifest.write_text(json.dumps(self.data), encoding='utf-8')
        return inspect(self.root, digest(manifest), source, environment, NOW)

    def test_staging_never_authenticates(self):
        self.assertEqual(self.check()['status'], 'STAGED_UNAUTHENTICATED')

    def test_source_and_environment_must_match(self):
        with self.assertRaises(ValueError):
            self.check(environment='other')
        with self.assertRaises(ValueError):
            self.check(source='source-set-sha256:' + 'b' * 64)

    def test_tampering_and_unlisted_files_rejected(self):
        (self.root / 'extra.txt').write_text('extra', encoding='utf-8')
        with self.assertRaises(ValueError):
            self.check()
        (self.root / 'extra.txt').unlink()
        (self.root / 'target-submission.json').write_text('{}', encoding='utf-8')
        with self.assertRaises(ValueError):
            self.check()

    def test_missing_role_and_path_traversal_rejected(self):
        self.data['artifacts'][0]['path'] = '../outside.json'
        with self.assertRaises(ValueError):
            self.check()
        self.data['artifacts'] = []
        with self.assertRaises(ValueError):
            self.check()

    def test_future_and_unzoned_times_rejected(self):
        for value in ('2026-12-19T13:00:00Z', '2026-12-19T11:00:00'):
            self.data['receivedAt'] = value
            with self.assertRaises(ValueError):
                self.check()

    def test_duplicate_json_fields_and_manifest_pin_rejected(self):
        manifest = self.root / 'manifest.json'
        manifest.write_text('{"schemaVersion":1,"schemaVersion":1}', encoding='utf-8')
        with self.assertRaises(ValueError):
            inspect(self.root, '0' * 64, SOURCE, 'isolated-test', NOW)
        with self.assertRaises(ValueError):
            inspect(self.root, digest(manifest), SOURCE, 'isolated-test', NOW)

    def test_linked_files_rejected(self):
        link = self.root / 'linked.txt'
        try:
            link.symlink_to(self.root / 'target-submission.json')
        except OSError:
            self.skipTest('Symlink creation unavailable')
        with self.assertRaises(ValueError):
            self.check()

    def test_register_covers_all_requests(self):
        register = build()
        self.assertEqual(len(register['requests']), 18)
        self.assertEqual({r['gate'] for r in register['requests']}, set(requests()))
        self.assertTrue(all(r['decision'] is None for r in register['requests']))
        self.assertEqual(sum(r['kind'] in ('target', 'resource-policy') for r in register['requests']), 10)


if __name__ == '__main__':
    unittest.main()
