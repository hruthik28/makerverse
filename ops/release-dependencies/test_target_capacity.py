"""Synthetic, offline tests for the OD-07 orchestration contract."""
from datetime import timedelta
from contextlib import redirect_stderr
import hashlib
import io
import json
import os
from pathlib import Path
import tempfile
import sys
import unittest
from unittest.mock import patch

import target_capacity as t
from test_capacity import fixture


class TargetCapacityTests(unittest.TestCase):
    def setUp(self):
        if os.name == 'posix':
            old = os.umask(0o077)
            self.addCleanup(os.umask, old)
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.root = Path(self.tmp.name)
        self.config = t.c.read(t.CONFIG)
        _, self.meta, self.rows = fixture(self.config)
        self.meta['sourceIdentity'] = t.c.source_identity()

    def test_plan_is_deterministic_and_preserves_proposal(self):
        a, b = t.plan(), t.plan()
        self.assertEqual(a, b)
        self.assertFalse(a['targetExecutionAuthorized'])
        self.assertEqual(a['status'], 'PROPOSED_NOT_APPROVED')
        self.assertEqual(len(a['jobs']), 76)
        self.assertEqual(len(a['variants']), 42)
        self.assertEqual({j['phase'] for j in a['jobs'] if j['profile'] == 'admission'},
                         {'warmup', 'burst'})

    def test_receipt_rejects_unknown_or_unverified_controls(self):
        receipt = dict(schemaVersion=1, environmentId=self.meta['environmentId'],
                       sourceIdentity=self.meta['sourceIdentity'], artifactSha256=self.meta['artifactSha256'],
                       configurationSha256=self.meta['configurationSha256'], productionAccess=False,
                       permissionsVerified=True, cleanupReady=True, paperPrivateAuthorized=True)
        t.check_receipt(receipt, self.meta)
        for change in ({'productionAccess': True}, {'permissionsVerified': 1},
                       {'paperPrivateAuthorized': False}, {'extra': 'unexpected'}):
            with self.assertRaises(ValueError):
                t.check_receipt(dict(receipt, **change), self.meta)

    def test_authorization_binds_scope_and_time(self):
        self.meta['environmentKind'] = 'representative-isolated'
        environment = self.root / 'environment.json'
        t.c.write(environment, self.meta)
        start = t.c.stamp(self.meta['windowStart'])
        adapter_hash = 'c' * 64
        record = dict(kind='authorization', gate='resource-target', authorizedAction=t.ACTION,
                      sourceIdentity=t.c.source_identity(),
                      registrySha256=t.trust.registry_identity(t.c.read(t.ROOT / 'ops/readiness/requirements.json')),
                      environmentId=self.meta['environmentId'], authorityReference=self.meta['authorizationReference'],
                      verifiedAt=start.isoformat(), expiresAt=self.meta['windowEnd'],
                      authorityIdentity='synthetic-authority', evidence=[{}])
        scope = dict(schemaVersion=1, action=t.ACTION, executionId='synthetic-run',
                     sourceCommit=t.commit(), sourceIdentity=t.c.source_identity(),
                     workloadSha256=t.c.digest(t.CONFIG), environmentSha256=t.c.digest(environment),
                     adapterSha256=adapter_hash, runnerSha256=t.c.digest(Path(t.__file__)),
                     environmentId=self.meta['environmentId'], privatePaperAuthorizationReference='paper-approval')
        with patch.object(t, 'authorization_snapshot', return_value=(record, scope)):
            _, claim, _ = t.authorize(self.root/'policy.json', 'a'*64, 'auth', environment, adapter_hash,
                                      start + timedelta(seconds=1))
            self.assertEqual(len(claim), 64)
            for when, hash_value in ((start - timedelta(seconds=1), adapter_hash),
                                     (t.c.stamp(self.meta['windowEnd']), adapter_hash),
                                     (start + timedelta(seconds=1), 'd'*64)):
                with self.assertRaises(ValueError):
                    t.authorize(self.root/'policy.json', 'a'*64, 'auth', environment, hash_value, when)
            for field in ('sourceCommit', 'sourceIdentity', 'workloadSha256', 'environmentSha256', 'runnerSha256'):
                original = scope[field]
                scope[field] = 'wrong'
                with self.assertRaises(ValueError):
                    t.authorize(self.root/'policy.json', 'a'*64, 'auth', environment, adapter_hash, start)
                scope[field] = original
            scope['privatePaperAuthorizationReference'] = self.meta['authorizationReference']
            with self.assertRaises(ValueError):
                t.authorize(self.root/'policy.json', 'a'*64, 'auth', environment, adapter_hash, start)

    def make_evidence(self):
        t.c.write(self.root / 'environment.json', self.meta)
        payload = self.root / 'payload'
        payload.mkdir(mode=0o700)
        (payload / 'observations.jsonl').write_text(
            ''.join(json.dumps(r) + '\n' for r in self.rows), encoding='utf-8')
        raw = payload / 'raw'
        raw.mkdir()
        (raw / 'fixture.json').write_text('{"synthetic":true}', encoding='utf-8')
        ref = dict(path='fixture.json', sha256=t.c.digest(raw / 'fixture.json'))
        groups = {}
        for row in self.rows:
            key = (row['runId'], row['profile'], row['phase'])
            groups[key] = groups.get(key, 0) + 1
        phases = [dict(runId=k[0], profile=k[1], phase=k[2], requestCount=n,
                       elapsedSeconds=self.config['phases'][k[2]]['seconds'], unexpectedErrors=0,
                       dbPoolPeak=1, dbConnectionsPeak=1, queuePeak=0, heapPeakBytes=100,
                       nonHeapPeakBytes=50, containerPeakBytes=200, cpuIntervalMs=100,
                       recoveryVerified=True, cleanupVerified=True, rawArtifacts=[ref])
                  for k, n in groups.items()]
        telemetry = dict(schemaVersion=1, runtime=dict(application='fixture', java='fixture', driver='fixture'),
                         database=dict(engine='fixture', version='fixture', pool='fixture'),
                         infrastructure=dict(platform='fixture', version='fixture', topology='fixture', limitsReference='fixture'),
                         limitations='fixture', datasetSeed='fixture', catalogueSha256='a' * 64,
                         scenarioSha256='b' * 64, overheadReference='fixture', phases=phases)
        t.c.write(payload / 'telemetry.json', telemetry)
        candidates = {}
        for row in self.rows:
            if row['phase'] == 'steady' and row['status'] == 200:
                candidates.setdefault((row['runId'], row['profile']), []).append(row)
        traces = []
        for run in sorted({r['runId'] for r in self.rows}):
            for case_id, case in t.variants.cases().items():
                row = candidates[(run, case['profile'])].pop()
                traces.append(dict(caseId=case_id, sampleSha256=t.variants.sample_hash(row), runId=run,
                                   sourceIdentity=self.meta['sourceIdentity'], environmentId=self.meta['environmentId'],
                                   artifactSha256=self.meta['artifactSha256'], observedAt=row['at'],
                                   parameters=case['parameters'], status=200,
                                   assertions={k: True for k in case['checks']}))
        t.c.write(payload / 'traces.json', traces)

    def test_synthetic_replay_and_tamper_rejection(self):
        self.make_evidence()
        pin = t.replay(self.root)
        self.assertTrue(t.variants.validate(self.root / 'capacity', pin, self.root / 'traces/index.json')['structurallyValid'])
        self.assertTrue(t.c.read(self.root / 'throughput.json'))
        (self.root / 'payload/raw/fixture.json').write_text('changed', encoding='utf-8')
        with self.assertRaises(ValueError):
            t.telemetry_check(self.root / 'payload/telemetry.json', self.rows, self.root / 'payload/raw')

    def test_missing_or_unsuccessful_telemetry_is_rejected(self):
        self.make_evidence()
        telemetry = t.c.read(self.root / 'payload/telemetry.json')
        telemetry['phases'][0]['cleanupVerified'] = False
        (self.root / 'payload/telemetry.json').write_text(json.dumps(telemetry), encoding='utf-8')
        with self.assertRaises(ValueError):
            t.telemetry_check(self.root / 'payload/telemetry.json', self.rows, self.root / 'payload/raw')

    def test_execution_is_disabled_without_approved_boundary(self):
        with patch.object(t.subprocess, 'Popen', side_effect=AssertionError('must not execute')):
            with self.assertRaisesRegex(ValueError, 'disabled'):
                t.run(object())

    def test_run_cli_rejects_before_any_input_or_process_access(self):
        for args in (['run'], ['run', '--execute', '--adapter', 'synthetic-secret'],
                     ['run', '--help'], ['run', '--policy', 'synthetic-secret']):
            stderr = io.StringIO()
            with patch.object(sys, 'argv', ['tool', *args]), redirect_stderr(stderr), \
                    patch.object(t.subprocess, 'Popen', side_effect=AssertionError('process')), \
                    patch.object(t, 'git', side_effect=AssertionError('git')), \
                    patch.object(t, 'authorize', side_effect=AssertionError('authorization')), \
                    patch.object(Path, 'open', side_effect=AssertionError('file access')):
                self.assertEqual(t.main(), 1)
            self.assertNotIn('synthetic-secret', stderr.getvalue())

    def test_invalid_arguments_do_not_echo_secrets(self):
        stderr = io.StringIO()
        with patch.object(sys, 'argv', ['tool', 'unknown-synthetic-secret']), redirect_stderr(stderr):
            with self.assertRaises(SystemExit):
                t.main()
        self.assertNotIn('synthetic-secret', stderr.getvalue())

    def test_artifact_names_cannot_escape(self):
        for name in ('../outside.json', 'a/b.json', 'file', 'a\\\\b.json'):
            with self.assertRaises(ValueError):
                t.safe_file(self.root, name)


    @classmethod
    def setUpClass(cls):
        from test_evaluate import generate_test_rsa_key
        cls.modulus, cls.private = generate_test_rsa_key()

    def signed_policy(self):
        import base64
        self.meta['environmentKind'] = 'representative-isolated'
        env = self.root / 'signed-environment.json'
        t.c.write(env, self.meta)
        scope = dict(schemaVersion=1, action=t.ACTION, executionId='test-run',
                     sourceCommit=t.commit(), sourceIdentity=t.c.source_identity(),
                     workloadSha256=t.c.digest(t.CONFIG), environmentSha256=t.c.digest(env),
                     adapterSha256='c'*64, runnerSha256=t.c.digest(Path(t.__file__)),
                     environmentId=self.meta['environmentId'], privatePaperAuthorizationReference='paper-approval')
        t.c.write(self.root/'scope.json', scope)
        key = dict(keyId='fixture-key', modulusHex=format(self.modulus, 'x'), exponent=65537,
                   authorityIdentity='fixture-authority', kinds=['authorization'], gates=['resource-target'])
        record = dict(id='fixture-auth', gate='resource-target', kind='authorization',
                      status='PASS_OWNER_APPROVED', sourceIdentity=t.c.source_identity(),
                      registrySha256=t.trust.registry_identity(t.c.read(t.ROOT/'ops/readiness/requirements.json')),
                      verifiedAt=self.meta['windowStart'], expiresAt=self.meta['windowEnd'],
                      authorityReference=self.meta['authorizationReference'], authorityIdentity='fixture-authority',
                      keyId='fixture-key', decision='APPROVED', authorizedAction=t.ACTION,
                      environmentId=self.meta['environmentId'],
                      evidence=[dict(path='scope.json', sha256=t.c.digest(self.root/'scope.json'))])
        def sign(r):
            digest = bytes.fromhex('3031300d060960864801650304020105000420') + hashlib.sha256(t.trust.signing_bytes(r)).digest()
            size = (self.modulus.bit_length()+7)//8
            encoded = b'\x00\x01' + b'\xff'*(size-len(digest)-3) + b'\x00' + digest
            r['signature'] = base64.b64encode(pow(int.from_bytes(encoded, 'big'), self.private, self.modulus).to_bytes(size, 'big')).decode()
        def save(r, resign=True, duplicate=False):
            if resign:
                sign(r)
            (self.root/'record.json').write_text(json.dumps(r), encoding='utf-8')
            ref = dict(path='record.json', sha256=t.c.digest(self.root/'record.json'))
            policy = dict(schemaVersion=2, keys=[key], records=[ref, ref] if duplicate else [ref])
            (self.root/'policy.json').write_text(json.dumps(policy), encoding='utf-8')
            return t.c.digest(self.root/'policy.json')
        return env, record, save, save(record)

    def test_real_signature_policy_and_substitution(self):
        env, record, save, pin = self.signed_policy()
        now = t.c.stamp(self.meta['windowStart']) + timedelta(seconds=1)
        policy = self.root/'policy.json'
        _, claim, paper = t.authorize(policy, pin, 'fixture-auth', env, 'c'*64, now)
        self.assertEqual(paper, 'paper-approval')
        self.assertEqual(len(claim), 64)
        original = policy.read_bytes()
        verify_records = t.trust.trusted_records
        def replace_policy(*args):
            policy.write_text('{}', encoding='utf-8')
            return verify_records(*args)
        with patch.object(t.trust, 'trusted_records', side_effect=replace_policy):
            t.authorize(policy, pin, 'fixture-auth', env, 'c'*64, now)
        with self.assertRaises(ValueError):
            t.authorize(policy, pin, 'fixture-auth', env, 'c'*64, now)
        policy.write_bytes(original)
        with self.assertRaises(ValueError):
            t.authorize(policy, 'a'*64, 'fixture-auth', env, 'c'*64, now)
        with self.assertRaises(ValueError):
            t.authorize(policy, pin, 'other-auth', env, 'c'*64, now)
        record['signature'] = 'invalid'
        bad_pin = save(record, resign=False)
        with self.assertRaises(ValueError):
            t.authorize(policy, bad_pin, 'fixture-auth', env, 'c'*64, now)
        record['verifiedAt'] = '2026-01-01T00:00:00'
        bad_pin = save(record)
        with self.assertRaises(ValueError):
            t.authorize(policy, bad_pin, 'fixture-auth', env, 'c'*64, now)
        record['verifiedAt'] = self.meta['windowStart']
        duplicate_pin = save(record, duplicate=True)
        with self.assertRaises(ValueError):
            t.authorize(policy, duplicate_pin, 'fixture-auth', env, 'c'*64, now)

    @unittest.skipUnless(os.name == 'posix', 'POSIX permissions and links')
    def test_filesystem_attacks(self):
        root = self.root/'private'
        root.mkdir(mode=0o700)
        original = root/'original.json'
        original.write_text('{}')
        os.symlink(original, root/'link.json')
        with self.assertRaises(ValueError):
            t.regular_bytes(root/'link.json')
        (root/'link.json').unlink()
        os.link(original, root/'hard.json')
        with self.assertRaises(ValueError):
            t.regular_bytes(original)
        (root/'hard.json').unlink()
        for name in ('../escape', '/absolute', 'a/../b', 'a\\b', 'a//b'):
            with self.assertRaises(ValueError):
                t.relative_name(name)
        original.chmod(0o644)
        with self.assertRaises(ValueError):
            t.tree_files(root)
        original.chmod(0o600)
        (root/'ORIGINAL.json').write_text('{}')
        with self.assertRaises(ValueError):
            t.tree_files(root)

    @unittest.skipUnless(os.name == 'posix', 'POSIX descriptor and link semantics')
    def test_file_replacement_truncation_and_size_limit(self):
        path = self.root/'record.json'
        replacement = self.root/'replacement.json'
        path.write_text('original')
        replacement.write_text('replaced')
        original_open = t.open_regular
        def substitute(p):
            os.replace(replacement, path)
            return original_open(p)
        with patch.object(t, 'open_regular', side_effect=substitute):
            with self.assertRaises(ValueError):
                t.regular_bytes(path)
        with self.assertRaises(ValueError):
            t.regular_bytes(path, limit=2)
        path.write_bytes(b'')
        self.assertEqual(t.regular_bytes(path), b'')

    def test_secret_and_unexpected_payload_rejected(self):
        self.make_evidence()
        raw = self.root/'payload/raw/fixture.json'
        raw.write_text('{"password":"synthetic-secret"}', encoding='utf-8')
        with self.assertRaises(ValueError):
            t.scan_payload(self.root/'payload')
        raw.write_text('{}', encoding='utf-8')
        (self.root/'payload/extra.txt').write_text('unexpected')
        with self.assertRaises(ValueError):
            t.scan_payload(self.root/'payload')

    def test_missing_phase_and_false_recovery_fail(self):
        self.make_evidence()
        telemetry = t.c.read(self.root/'payload/telemetry.json')
        telemetry['phases'].pop()
        (self.root/'payload/telemetry.json').write_text(json.dumps(telemetry))
        with self.assertRaises(ValueError):
            t.telemetry_check(self.root/'payload/telemetry.json', self.rows, self.root/'payload/raw')

    def test_timestamp_representations(self):
        for bad in ('2026-01-01', '2026-01-01 12:00:00Z', '2026-01-01T12:00:00',
                    '2026-01-01T12:00:00+99:00', 'not-a-clock'):
            with self.assertRaises(ValueError):
                t.timestamp(bad)
        self.assertEqual(t.timestamp('2026-01-01T12:00:00Z'),
                         t.timestamp('2026-01-01T13:00:00+01:00'))

    @unittest.skipUnless(os.name == 'posix', 'Private evidence verification requires POSIX permissions')
    def test_full_private_package_verification_and_tampering(self):
        env, _, _, pin = self.signed_policy()
        policy = self.root/'policy.json'
        start = t.timestamp(self.meta['windowStart'])
        _, claim, _ = t.authorize(policy, pin, 'fixture-auth', env, 'c'*64, start)
        parent = self.root
        self.root = parent/'evidence'
        self.root.mkdir(mode=0o700)
        self.make_evidence()
        capacity_pin = t.replay(self.root)
        receipt = dict(schemaVersion=1, environmentId=self.meta['environmentId'],
                       sourceIdentity=self.meta['sourceIdentity'], artifactSha256=self.meta['artifactSha256'],
                       configurationSha256=self.meta['configurationSha256'], productionAccess=False,
                       permissionsVerified=True, cleanupReady=True, paperPrivateAuthorized=True)
        t.c.write(self.root/'preflight.json', receipt)
        status = dict(state='COMPLETE_UNAUTHENTICATED', startedUtc=start.isoformat(),
                      endedUtc=(t.timestamp(self.meta['windowEnd'])-timedelta(seconds=1)).isoformat(),
                      sourceCommit=t.commit(), sourceIdentity=t.c.source_identity(), adapterSha256='c'*64,
                      policySha256=pin, executionClaim=claim, authorizationRecord='fixture-auth',
                      capacityManifestSha256=capacity_pin)
        t.c.write(self.root/'status.json', status)
        files = t.tree_files(self.root)
        t.c.write(self.root/'manifest.json', dict(schemaVersion=1, scope='od07-collection-unverified',
                  artifacts=[dict(path=p.relative_to(self.root).as_posix(), bytes=p.stat().st_size,
                                  sha256=t.sha(t.regular_bytes(p))) for p in files]))
        manifest_pin = t.c.digest(self.root/'manifest.json')
        with patch.object(t, 'clean_source'):
            self.assertTrue(t.verify(self.root, manifest_pin, policy, pin)['verified'])
            extra = self.root/'unexpected.json'
            extra.write_text('{}')
            manifest_path = self.root/'manifest.json'
            manifest = t.c.read(manifest_path)
            manifest['artifacts'].append(dict(path=extra.name, bytes=extra.stat().st_size,
                                              sha256=t.c.digest(extra)))
            manifest_path.write_text(json.dumps(manifest), encoding='utf-8')
            with self.assertRaises(ValueError):
                t.verify(self.root, t.c.digest(manifest_path), policy, pin)
            extra.unlink()
            manifest['artifacts'].pop()
            manifest_path.write_text(json.dumps(manifest), encoding='utf-8')
            manifest_pin = t.c.digest(manifest_path)
            (self.root/'payload/raw/fixture.json').write_text('{"changed":true}')
            with self.assertRaises(ValueError):
                t.verify(self.root, manifest_pin, policy, pin)
        self.root = parent



if __name__ == '__main__':
    unittest.main()
