import datetime as dt
import json
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

from evaluate import sha, timestamp
from target_submission import REQUIRED, validate, validate_migration_report


class TargetSubmissionTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.gate = 'deployment-configuration'
        self.identity = 'source-set-sha256:' + 'a' * 64
        self.when = '2026-12-19T11:00:00Z'
        self.now = timestamp('2026-12-19T12:00:00Z')
        raw = self.root / 'raw.txt'
        raw.write_text('synthetic test observation')
        self.data = dict(schemaVersion=1, gate=self.gate, environmentKind='target', environmentId='isolated-test',
                         sourceIdentity=self.identity, observedAt=self.when, authorizationReference='test-authorization',
                         cleanupVerified=True, checks=[], attachments=[])
        for cid in sorted(REQUIRED[self.gate]):
            path = self.root / (cid + '.json')
            observation = dict(schemaVersion=1, gate=self.gate, checkId=cid, environmentId='isolated-test',
                               sourceIdentity=self.identity, authorizationReference='test-authorization',
                               observedAt=self.when, result='PASS', expected='expected', observed='observed',
                               evidence=[dict(path=raw.name, sha256=sha(raw))])
            path.write_text(json.dumps(observation))
            self.data['attachments'].append(dict(role=cid, path=path.name, sha256=sha(path)))
            self.data['checks'].append(dict(id=cid, result='PASS', observedAt=self.when, attachment=cid))
        config = self.root / 'config.json'
        config.write_text(json.dumps(dict(environmentId='isolated-test')))
        self.data['attachments'].append(dict(role='redacted-config', path=config.name, sha256=sha(config)))
        self.validator = patch('target_submission.run_validator')
        self.validator.start()
        self.addCleanup(self.validator.stop)

    def validate(self, max_age=None):
        path = self.root / 'submission.json'
        path.write_text(json.dumps(self.data))
        return validate(self.root, [dict(path=path.name, sha256=sha(path))], self.gate, self.identity,
                        'isolated-test', timestamp(self.when), self.now, max_age, 'test-authorization')

    def test_complete_and_adversarial(self):
        self.assertTrue(self.validate())
        self.data['environmentId'] = 'wrong'
        with self.assertRaises(ValueError): self.validate()
        self.data['environmentId'] = 'isolated-test'
        self.data['cleanupVerified'] = False
        with self.assertRaises(ValueError): self.validate()
        self.data['cleanupVerified'] = True
        with self.assertRaises(ValueError): self.validate(max_age=60)
        self.data['checks'].pop()
        with self.assertRaises(ValueError): self.validate()

    def test_tampered_and_misattributed_observations(self):
        attachment = self.data['attachments'][0]
        path = self.root / attachment['path']
        observation = json.loads(path.read_text())
        observation['sourceIdentity'] = 'other-source'
        path.write_text(json.dumps(observation))
        with self.assertRaises(ValueError): self.validate()
        attachment['sha256'] = sha(path)
        with self.assertRaises(ValueError): self.validate()

    def test_boolean_is_not_a_schema_version(self):
        self.data['schemaVersion'] = True
        with self.assertRaises(ValueError): self.validate()
        self.data['schemaVersion'] = 1
        attachment = self.data['attachments'][0]
        path = self.root / attachment['path']
        observation = json.loads(path.read_text())
        observation['schemaVersion'] = True
        path.write_text(json.dumps(observation))
        attachment['sha256'] = sha(path)
        with self.assertRaises(ValueError): self.validate()

    def test_migration_catalog_and_backup_binding(self):
        catalog = [dict(file='V1__test.sql', sha256='a'*64)]
        report = dict(schemaVersion=1, environmentId='isolated-test', sourceIdentity=self.identity,
                      authorizationReference='test-authorization', observedAt=self.when, migrations=catalog,
                      backupSha256='b'*64, applicationCompatible=True, irreversibleReviewed=True, cleanupVerified=True)
        def check():
            validate_migration_report(report, catalog, 'b'*64, self.identity, 'isolated-test',
                                      'test-authorization', timestamp(self.when))
        check()
        report['migrations'] = []
        with self.assertRaises(ValueError): check()
        report['migrations'] = catalog
        report['backupSha256'] = 'c'*64
        with self.assertRaises(ValueError): check()
