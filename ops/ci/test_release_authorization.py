"""Synthetic signatures exercise verification only. No production keys are used."""
import base64
import datetime as dt
import hashlib
import json
import sys
import unittest
from unittest.mock import patch
from pathlib import Path

import release_authorization as auth
sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'readiness'))
from test_evaluate import generate_test_rsa_key
from evaluate import signing_bytes, registry_identity


class AuthorizationTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.material = [generate_test_rsa_key(), generate_test_rsa_key()]

    def setUp(self):
        self.commit, self.digest = 'a' * 40, 'sha256:' + 'b' * 64
        self.service = 'srv-test123'
        self.now = dt.datetime(2026, 12, 20, 12, tzinfo=dt.timezone.utc)
        self.registry = {'gates': [{'id': 'release', 'dependsOn': ['migration-target', 'rollback-target']},
                                   {'id': 'migration-target', 'kind': 'target'},
                                   {'id': 'rollback-target', 'kind': 'target'}]}
        self.registry['gates'].extend({'id': gate, 'kind': 'local'} for gate in sorted(auth.PAPER | auth.SHARED))
        self.identity = 'source-set-sha256:' + 'c' * 64
        self.policy = {'schemaVersion': 1, 'keys': []}
        for i, (n, _) in enumerate(self.material):
            self.policy['keys'].append(dict(keyId=str(i), modulusHex=format(n, 'x'), exponent=65537,
                authorityIdentity='authority-' + str(i), kinds=[['authorization', 'target'][i]],
                gates=[['release', 'migration-target'][i]]))
        checks = dict.fromkeys(['isolatedRestore', 'backupVerified', 'migrationOrdering',
            'backwardCompatibility', 'rollbackVerified', 'dataIntegrity', 'leastPrivilege'], True)
        raw = json.dumps(dict(sourceCommit=self.commit, imageDigest=self.digest,
                              environmentId=self.service, checks=checks)).encode()
        common = dict(schemaVersion=1, sourceCommit=self.commit, imageDigest=self.digest,
                      environmentId=self.service, scope='book-and-brick', verifiedAt='2026-12-20T11:00:00Z',
                      expiresAt='2026-12-20T13:00:00Z')
        self.bundle = dict(schemaVersion=1,
            release=dict(common, id='approval', keyId='0', authorityIdentity='authority-0', kind='authorization',
                gate='release', decision='APPROVED', evidence=dict(sourceIdentity=self.identity,
                registrySha256=registry_identity(self.registry), gates={'release': 'NOT_AUTHORIZED',
                'migration-target': 'PASS_TARGET', 'rollback-target': 'PASS_TARGET'})),
            migration=dict(common, id='migration', keyId='1', authorityIdentity='authority-1', kind='target',
                gate='migration-target', decision='VERIFIED', evidence=dict(checks=checks,
                reportSha256=hashlib.sha256(raw).hexdigest(), reportB64=base64.b64encode(raw).decode())))
        self.bundle['release']['evidence']['gates'].update({gate: 'NOT_SATISFIED' for gate in auth.PAPER | auth.SHARED})
        self.evaluated = [dict(id=gate, status=status) for gate, status in
                          self.bundle['release']['evidence']['gates'].items()]
        self.sign()

    def sign(self):
        for i, name in enumerate(('release', 'migration')):
            record = self.bundle[name]
            n, private = self.material[i]
            size = (n.bit_length() + 7) // 8
            digest = bytes.fromhex('3031300d060960864801650304020105000420') + hashlib.sha256(signing_bytes(record)).digest()
            encoded = b'\x00\x01' + b'\xff' * (size - len(digest) - 3) + b'\x00' + digest
            record['signature'] = base64.b64encode(pow(int.from_bytes(encoded, 'big'), private, n).to_bytes(size, 'big')).decode()

    def verify(self, pin=None):
        policy = json.dumps(self.policy).encode()
        return auth.verify('approval', self.commit, self.digest, self.service, policy,
            pin or hashlib.sha256(policy).hexdigest(), json.dumps(self.bundle).encode(),
            self.identity, self.registry, self.evaluated, self.now)

    def test_owner_governance_v2_uses_one_pinned_owner_key(self):
        from governance_v2 import POLICY_SHA256
        self.policy = dict(schemaVersion=2, governancePolicySha256=POLICY_SHA256,
                           ownerKeyId='0', keys=[dict(self.policy['keys'][0],
                           kinds=['authorization', 'target'], gates=['release', 'migration-target'])])
        self.bundle['migration']['keyId'] = '0'
        self.bundle['migration']['authorityIdentity'] = 'authority-0'
        original_sign = self.sign
        def sign_owner():
            for name in ('release', 'migration'):
                record = self.bundle[name]
                n, private = self.material[0]
                size = (n.bit_length() + 7) // 8
                digest = bytes.fromhex('3031300d060960864801650304020105000420') + hashlib.sha256(signing_bytes(record)).digest()
                encoded = b'\x00\x01' + b'\xff' * (size - len(digest) - 3) + b'\x00' + digest
                record['signature'] = base64.b64encode(pow(int.from_bytes(encoded, 'big'), private, n).to_bytes(size, 'big')).decode()
        sign_owner()
        self.assertEqual(self.verify()['status'], 'VERIFIED')
        self.policy['governancePolicySha256'] = '0' * 64
        with self.assertRaises(ValueError):
            self.verify()


    def test_valid_signed_records(self):
        self.assertEqual(self.verify()['status'], 'VERIFIED')

    def test_untrusted_pin_signature_and_missing_record(self):
        with self.assertRaises(ValueError):
            self.verify('0' * 64)
        self.bundle['release']['signature'] = 'bad'
        with self.assertRaises(ValueError):
            self.verify()
        del self.bundle['migration']
        with self.assertRaises(ValueError):
            self.verify()

    def test_wrong_scope_expiry_and_unmet_gates(self):
        for field, value in [('sourceCommit', 'd' * 40), ('imageDigest', 'sha256:' + 'd' * 64),
                             ('environmentId', 'srv-other'), ('scope', 'paper'),
                             ('expiresAt', '2026-12-20T11:30:00Z'), ('verifiedAt', '2026-12-20T12:30:00Z')]:
            with self.subTest(field=field):
                old = self.bundle['release'][field]
                self.bundle['release'][field] = value
                self.sign()
                with self.assertRaises(ValueError):
                    self.verify()
                self.bundle['release'][field] = old
        self.bundle['release']['evidence']['gates']['rollback-target'] = 'BLOCKED_EXTERNAL_EVIDENCE'
        self.sign()
        with self.assertRaises(ValueError):
            self.verify()

    def test_signed_map_cannot_override_evaluation(self):
        self.bundle['release']['evidence']['gates']['migration-target'] = 'PASS_LOCAL'
        self.sign()
        with self.assertRaisesRegex(ValueError, 'independently evaluated'):
            self.verify()

    def test_migration_report_tampering(self):
        self.bundle['migration']['evidence']['reportSha256'] = '0' * 64
        self.sign()
        with self.assertRaises(ValueError):
            self.verify()

    def test_governed_release_allows_one_executor_but_requires_exact_owner_grant(self):
        self.check_governed_release(2)

    def test_v3_requires_pinned_executor_policy_and_exact_owner_grant(self):
        self.check_governed_release(3)

    def check_governed_release(self, version):
        # Synthetic signed fixtures exercise verification only.
        self.registry['schemaVersion'] = version
        self.registry['gates'].append(dict(id='visual-owner', kind='owner'))
        self.bundle['release']['evidence']['gates']['visual-owner'] = 'PASS_DELEGATED'
        self.evaluated.append(dict(id='visual-owner', status='PASS_DELEGATED',
                                   artifacts=['docs/governance/AI-GOVERNANCE-2.md']))
        owner = {'path': 'owner.md', 'sha256': 'd' * 64}
        policy = {'ownerDecision': owner, 'delegatedGates': [], 'exclusions': list(auth.SHARED)}
        self.bundle['schemaVersion'] = 2
        self.policy['keys'][0].update(kinds=['authorization', 'target'], gates=['release', 'migration-target'])
        if version == 3:
            self.registry['governance'] = {'policyId': 'test-v3'}
            with self.assertRaisesRegex(ValueError, 'Version 3 executor trust policy'):
                self.verify()
            self.policy = dict(schemaVersion=3, keys=self.policy['keys'][:1], executorKeyId='0',
                               governancePolicySha256=registry_identity(self.registry['governance']))
        for record in (self.bundle['release'], self.bundle['migration']):
            record.update(schemaVersion=2, keyId='0', authorityIdentity='authority-0', ownerDecision=owner,
                          execution=dict(type='AI', executorId='authority-0', tool='test', runId='test-run', command='test'))
            if version == 3:
                record['scope'] = 'v1-included-capabilities'
        instruction = f'APPROVE_PRODUCTION_RELEASE {self.commit} {self.digest} {self.service}'
        self.bundle['release']['releaseGrant'] = dict(schemaVersion=1, decision='APPROVE_PRODUCTION_RELEASE',
            ownerInstruction=instruction, instructionSha256=hashlib.sha256(instruction.encode()).hexdigest(),
            sourceCommit=self.commit, imageDigest=self.digest, serviceId=self.service)
        self.bundle['release']['evidence']['gates']['release'] = 'PASS_DELEGATED'
        self.bundle['release']['evidence']['registrySha256'] = registry_identity(self.registry)
        next(row for row in self.evaluated if row['id'] == 'release')['status'] = 'PASS_DELEGATED'
        n, private = self.material[0]
        for record in (self.bundle['release'], self.bundle['migration']):
            size = (n.bit_length() + 7) // 8
            digest = bytes.fromhex('3031300d060960864801650304020105000420') + hashlib.sha256(signing_bytes(record)).digest()
            encoded = b'\x00\x01' + b'\xff' * (size - len(digest) - 3) + b'\x00' + digest
            record['signature'] = base64.b64encode(pow(int.from_bytes(encoded, 'big'), private, n).to_bytes(size, 'big')).decode()
        with patch('governance.validate_governance', return_value=policy), patch('evaluate.load',
                return_value=dict(sourceCommit=self.commit, imageDigest=self.digest)):
            self.assertEqual(self.verify()['status'], 'VERIFIED')
            self.bundle['release']['releaseGrant']['imageDigest'] = 'sha256:' + 'e' * 64
            with self.assertRaises(ValueError):
                self.verify()


if __name__ == '__main__':
    unittest.main()
