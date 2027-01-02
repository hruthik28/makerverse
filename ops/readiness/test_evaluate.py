import copy
import base64
import hashlib
import math
import secrets
from unittest.mock import patch
import datetime as dt
import json
from pathlib import Path
import tempfile
import unittest

from evaluate import evaluate, sha, trusted_records, timestamp, source_identity, registry_identity, signing_bytes


def generate_test_rsa_key():
    # Ephemeral test-only key, generated locally. Never used by the application.
    def prime():
        while True:
            n = secrets.randbits(1024) | (3 << 1022) | 1
            if math.gcd(n - 1, 65537) != 1:
                continue
            d, s = n - 1, 0
            while d % 2 == 0:
                d //= 2
                s += 1
            for _ in range(40):
                x = pow(secrets.randbelow(n - 3) + 2, d, n)
                if x in (1, n - 1):
                    continue
                for _ in range(s - 1):
                    x = pow(x, 2, n)
                    if x == n - 1:
                        break
                else:
                    break
            else:
                return n
    p, q = prime(), prime()
    n = p * q
    return n, pow(65537, -1, (p - 1) * (q - 1))


class EvaluationTests(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.root = Path(self.tmp.name)
        self.now = timestamp('2026-12-19T12:00:00Z')
        self.when = '2026-12-19T11:00:00Z'
        self.identity = 'source-set-sha256:' + 'a' * 64
        self.log = self.root / 'log.txt'
        self.log.write_text('[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0\n2 passed (1.0m)\n')
        self.run = self.root / 'run.json'
        self.run.write_text(json.dumps(dict(exitCode=0, startUtc='2026-12-19T10:00:00Z', endUtc=self.when,
            sourceIdentityBeforeRun=self.identity, sourceIdentityAfterRun=self.identity, logSha256=sha(self.log))))
        self.art = [dict(path=p.name, sha256=sha(p)) for p in (self.run, self.log)]
        self.registry = dict(schemaVersion=1, localAnchor=dict(runSha256=sha(self.run), logSha256=sha(self.log),
            sourceIdentity=self.identity, backend=[2,0,0,0], browserPassed=2),
            gates=[dict(id='local', kind='local', closure='Run tests')])
        self.record = dict(id='local-record', gate='local', status='PASS_LOCAL', scope='local', provenance='current',
            verifiedAt=self.when, sourceIdentity=self.identity, artifacts=self.art, runRecord='run.json', log='log.txt')
        self.evidence = dict(schemaVersion=1, records=[self.record])

    def results(self, trusted=None):
        return {r['id']: r['status'] for r in evaluate(self.root, self.registry, self.evidence, self.identity, self.now, trusted)}

    def test_local_and_absent(self):
        self.assertEqual(self.results()['local'], 'PASS_LOCAL')
        self.evidence['records'] = []
        self.assertEqual(self.results()['local'], 'IMPLEMENTED_UNVERIFIED')

    def test_corruption_missing_time_source_and_status(self):
        for key, value in [('status','UNKNOWN'), ('verifiedAt','bad'), ('verifiedAt','2027-01-01T00:00:00Z'),
                           ('sourceIdentity','wrong'), ('provenance','historical')]:
            old = self.record[key]; self.record[key] = value
            self.assertEqual(self.results()['local'], 'FAILED', key)
            self.record[key] = old
        self.log.write_text('partial')
        self.assertEqual(self.results()['local'], 'FAILED')
        self.log.unlink()
        self.assertEqual(self.results()['local'], 'FAILED')

    def test_expired_and_partial_or_failed_logs(self):
        self.registry['gates'][0]['maxAgeSeconds'] = 30
        self.assertEqual(self.results()['local'], 'FAILED')
        del self.registry['gates'][0]['maxAgeSeconds']
        for content in ('[INFO] Tests run: 2, Failures: 1, Errors: 0, Skipped: 0\n2 passed (1.0s)',
                        '[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0\n'):
            self.log.write_text(content)
            self.art[1]['sha256'] = sha(self.log)
            run = json.loads(self.run.read_text()); run['logSha256'] = sha(self.log)
            self.run.write_text(json.dumps(run)); self.art[0]['sha256'] = sha(self.run)
            self.registry['localAnchor'].update(runSha256=sha(self.run), logSha256=sha(self.log))
            self.assertEqual(self.results()['local'], 'FAILED')

    def test_selected_run_requires_fresh_complete_regression(self):
        self.registry['localAnchor']['runMaxAgeSeconds'] = 60
        def selected():
            return evaluate(self.root, self.registry, self.evidence, self.identity, self.now,
                            local_run='run.json')[0]['status']
        self.assertEqual(selected(), 'FAILED')
        self.registry['localAnchor']['runMaxAgeSeconds'] = 7200
        self.assertEqual(selected(), 'FAILED')  # Missing sanctioned command.
        run = json.loads(self.run.read_text())
        run['command'] = 'powershell -NoProfile -ExecutionPolicy Bypass -File frontend/scripts/test-e2e.ps1 -OperationalProbes'
        self.log.write_text(self.log.read_text() + 'Volume makerverse-e2e-' + 'a'*32 + '_makerverse-db Removed\n')
        run['logSha256'] = sha(self.log)
        self.art[1]['sha256'] = sha(self.log)
        self.run.write_text(json.dumps(run))
        self.art[0]['sha256'] = sha(self.run)
        self.assertEqual(selected(), 'PASS_LOCAL')
        run['exitCode'] = 1
        self.run.write_text(json.dumps(run))
        self.art[0]['sha256'] = sha(self.run)
        self.assertEqual(selected(), 'FAILED')

    def test_success_with_failed_cleanup_is_rejected(self):
        run = json.loads(self.run.read_text())
        run['command'] = 'powershell -NoProfile -ExecutionPolicy Bypass -File frontend/scripts/test-e2e.ps1 -OperationalProbes'
        self.registry['localAnchor']['runMaxAgeSeconds'] = 7200
        self.log.write_text(self.log.read_text() + 'Scoped E2E cleanup failed\n')
        run['logSha256'] = sha(self.log)
        self.run.write_text(json.dumps(run))
        self.art[0]['sha256'], self.art[1]['sha256'] = sha(self.run), sha(self.log)
        result = evaluate(self.root, self.registry, self.evidence, self.identity, self.now, local_run='run.json')
        self.assertEqual(result[0]['status'], 'FAILED')

    def test_dependencies_and_all_gate_kinds(self):
        self.registry['gates'] += [dict(id=k, kind=k, closure='Evidence needed') for k in ('target','owner','authorization')]
        self.registry['gates'].append(dict(id='unimplemented', kind='local', implemented=False, closure='Implement'))
        self.registry['gates'].append(dict(id='release', kind='authorization', closure='Approve', dependsOn=['target','owner']))
        status = self.results()
        self.assertEqual(status['target'], 'BLOCKED_EXTERNAL_EVIDENCE')
        self.assertEqual(status['owner'], 'BLOCKED_OWNER_DECISION')
        self.assertEqual(status['authorization'], 'NOT_AUTHORIZED')
        self.assertEqual(status['unimplemented'], 'NOT_SATISFIED')
        self.assertEqual(status['release'], 'NOT_AUTHORIZED')
        self.registry['gates'][-1]['dependsOn'] = ['missing']
        with self.assertRaises(ValueError): self.results()
        self.registry['gates'][-1]['dependsOn'] = ['release']
        with self.assertRaises(ValueError): self.results()

    def test_release_requires_approval_and_every_dependency(self):
        self.registry['gates'].append(dict(id='release', kind='authorization', closure='Approve', dependsOn=['local']))
        release = dict(id='release-record', gate='release', status='PASS_OWNER_APPROVED', scope='authorization',
                       provenance='current', verifiedAt=self.when, sourceIdentity=self.identity, artifacts=self.art)
        approval = dict(gate='release', kind='authorization', status='PASS_OWNER_APPROVED',
                        sourceIdentity=self.identity, verifiedAt=self.when, evidence=self.art,
                        registrySha256=registry_identity(self.registry),
                        authorityReference='synthetic-test-only', authorityIdentity='test-owner',
                        authorizedAction='release', decision='APPROVED')
        self.evidence['records'].append(release)
        self.assertEqual(self.results()['release'], 'FAILED')
        self.assertEqual(self.results({'release-record': (approval, {})})['release'], 'PASS_OWNER_APPROVED')
        self.evidence['records'].remove(self.record)
        self.assertEqual(self.results({'release-record': (approval, {})})['release'], 'NOT_SATISFIED')

    def test_attestations_are_scoped_and_required(self):
        self.enterContext(patch('evaluate.validate_target_authorization'))
        self.target_validation = patch('target_submission.validate', return_value=True)
        self.target_validation.start()
        self.addCleanup(self.target_validation.stop)
        for kind, expected, decision in [('target','PASS_TARGET','VERIFIED'), ('owner','PASS_OWNER_APPROVED','APPROVED'),
                                          ('authorization','PASS_OWNER_APPROVED','APPROVED')]:
            self.registry['gates'].append(dict(id=kind,kind=kind,closure='Approve',dependsOn=['local']))
            record = dict(id=kind,gate=kind,status=expected,scope=kind,provenance='current',verifiedAt=self.when,
                          sourceIdentity=self.identity,artifacts=self.art)
            if kind == 'target': record['environmentId'] = 'test'
            self.evidence['records'].append(record)
            self.assertEqual(self.results()[kind], 'FAILED')
            att = dict(gate=kind,kind=kind,status=expected,decision=decision,sourceIdentity=self.identity,
                       registrySha256=registry_identity(self.registry),
                       authorityIdentity='test-owner', authorizedAction=kind,
                       verifiedAt=self.when,evidence=self.art,authorityReference='synthetic',environmentId='test',environmentKind='target')
            if kind == 'target':
                att.update(expiresAt='2026-12-19T13:00:00Z', authorizationReference='test-authorization')
            self.assertEqual(self.results({kind:(att,{})})[kind],expected)
            att['decision'] = 'PENDING'
            self.assertEqual(self.results({kind:(att,{})})[kind],'FAILED')
            att['decision'] = decision
            att['expiresAt'] = '2026-12-19T11:30:00Z'
            self.assertEqual(self.results({kind:(att,{})})[kind],'FAILED')
            att.pop('expiresAt')
            if kind == 'target':
                record['environmentId'] = 'wrong'
            elif kind == 'authorization':
                att['authorizedAction'] = 'paper-activation'
            else:
                att['authorityIdentity'] = ''
            self.assertEqual(self.results({kind:(att,{})})[kind],'FAILED')

    def test_applicability_provenance_and_duplicate_ids(self):
        decision = self.root/'decision.txt'; decision.write_text('Explicit scoped decision')
        self.registry['gates'].append(dict(id='na',kind='applicability',closure='Review',
            decision=dict(path=decision.name,sha256=sha(decision),quote='Explicit scoped decision')))
        self.registry['gates'].append(dict(id='history',kind='provenance',closure='Snapshot',historicalSha256=sha(decision)))
        self.assertEqual(self.results()['na'],'NOT_APPLICABLE')
        self.assertEqual(self.results()['history'],'NOT_SATISFIED')
        self.evidence['records'].append(dict(id='snapshot',gate='history',status='PASS_LOCAL',provenance='current',
            verifiedAt=self.when,sourceIdentity=self.identity,artifacts=[dict(path=decision.name,sha256=sha(decision))]))
        self.assertEqual(self.results()['history'],'FAILED')  # Matching bytes alone do not establish custody.
        self.evidence['records'].append(copy.deepcopy(self.record))
        with self.assertRaises(ValueError): self.results()

    def test_provenance_requires_scoped_custody_or_formal_exception(self):
        snapshot = self.root / 'snapshot'
        snapshot.write_bytes(b'historical synthetic fixture')
        data = snapshot.read_bytes()
        blob = hashlib.sha1(b'blob ' + str(len(data)).encode() + bytes(1) + data).hexdigest()
        self.registry['gates'].append(dict(id='history', kind='provenance', closure='Custody',
                                           historicalSha256=sha(snapshot)))
        disposition = self.root / 'disposition.json'
        document = dict(schemaVersion=1, disposition='ORIGINAL_CUSTODY_VERIFIED',
            historicalSha256=sha(snapshot), gitBlob=blob, sourceIdentity=self.identity,
            registrySha256=registry_identity(self.registry), authorityReference='test-custodian',
            reviewedAt=self.when, registryReconciliationReference='test-reconciliation',
            originalExecutionEvidenceSha256=None, exceptionReference=None)
        raw = self.root / 'original-run.log'
        raw.write_bytes(b'synthetic original execution fixture')
        document['originalExecutionEvidenceSha256'] = sha(raw)
        statement = self.root / 'custody.json'
        statement.write_text(json.dumps(dict(schemaVersion=1, kind='original-execution-custody',
            **{k: document[k] for k in ('historicalSha256', 'gitBlob', 'sourceIdentity', 'registrySha256',
                'authorityReference', 'registryReconciliationReference', 'originalExecutionEvidenceSha256')},
            executionReference='synthetic-run')))
        disposition.write_text(json.dumps(document))
        artifacts = [dict(path=p.name, sha256=sha(p)) for p in (snapshot, disposition, statement, raw)]
        record = dict(id='history-record', gate='history', status='PASS_OWNER_APPROVED',
            provenance='current', verifiedAt=self.when, sourceIdentity=self.identity,
            artifacts=artifacts, custodyAttestation='custody')
        self.evidence['records'].append(record)
        self.assertEqual(self.results()['history'], 'FAILED')
        attestation = dict(gate='history', kind='owner', status='PASS_OWNER_APPROVED', decision='APPROVED',
            sourceIdentity=self.identity, registrySha256=registry_identity(self.registry),
            authorityIdentity='test-owner', authorityReference='test-custodian',
            verifiedAt=self.when, evidence=copy.deepcopy(artifacts))
        trusted = {'custody': (attestation, {})}
        self.assertEqual(self.results(trusted)['history'], 'PASS_OWNER_APPROVED')
        raw.write_bytes(b'altered original execution fixture')
        self.assertEqual(self.results(trusted)['history'], 'FAILED')
        raw.write_bytes(b'synthetic original execution fixture')
        attestation['sourceIdentity'] = 'wrong'
        self.assertEqual(self.results(trusted)['history'], 'FAILED')
        attestation['sourceIdentity'] = self.identity
        document.update(disposition='OWNER_EXCEPTION_APPROVED', originalExecutionEvidenceSha256=None,
                        exceptionReference='test-exception')
        disposition.write_text(json.dumps(document))
        self.assertEqual(self.results(trusted)['history'], 'FAILED')  # Changed signed evidence.
        artifacts[1]['sha256'] = sha(disposition)
        exception = self.root / 'exception.json'
        exception.write_text(json.dumps(dict(schemaVersion=1, kind='paper-provenance-exception',
            **{k: document[k] for k in ('historicalSha256', 'sourceIdentity', 'registrySha256',
                                         'authorityReference', 'exceptionReference')},
            rationale='synthetic rationale', risk='synthetic risk', compensatingControls='synthetic controls')))
        artifacts[:] = artifacts[:2] + [dict(path=exception.name, sha256=sha(exception))]
        attestation['evidence'] = copy.deepcopy(artifacts)  # Newly verified test attestation.
        self.assertEqual(self.results(trusted)['history'], 'PASS_OWNER_APPROVED')
        bad_exception = json.loads(exception.read_text())
        bad_exception['risk'] = ''
        exception.write_text(json.dumps(bad_exception))
        artifacts[2]['sha256'] = sha(exception)
        attestation['evidence'] = copy.deepcopy(artifacts)
        self.assertEqual(self.results(trusted)['history'], 'FAILED')
        document['exceptionReference'] = None
        disposition.write_text(json.dumps(document))
        artifacts[1]['sha256'] = sha(disposition)
        self.assertEqual(self.results(trusted)['history'], 'FAILED')

    def test_trust_pin_and_path_escape(self):
        policy = self.root/'policy.json'; policy.write_text('{"schemaVersion":1,"records":[]}')
        with self.assertRaises(ValueError): trusted_records(self.root, policy, sha(policy))
        with self.assertRaises(ValueError): trusted_records(self.root, policy, '0'*64)
        self.record['artifacts'] = [dict(path='../outside',sha256='0'*64)]
        self.assertEqual(self.results()['local'],'FAILED')

    def test_self_asserted_policy_cannot_replace_managed_pin(self):
        policy = self.root / 'policy.json'
        policy.write_text('{"schemaVersion":2,"keys":[],"records":[]}')
        with patch('evaluate.read_managed_trust_pin', return_value='0' * 64):
            with self.assertRaisesRegex(ValueError, 'Independent managed trust pin mismatch'):
                trusted_records(self.root, policy, sha(policy))
        with patch('evaluate.read_managed_trust_pin', side_effect=ValueError('unavailable')):
            with self.assertRaisesRegex(ValueError, 'unavailable'):
                trusted_records(self.root, policy, sha(policy))

    def test_target_execution_window_is_separately_bound(self):
        from evaluate import validate_target_authorization
        gate = dict(id='cursor-target')
        rh = registry_identity(self.registry)
        target = dict(schemaVersion=1, sourceIdentity=self.identity, environmentId='test', sourceCommit='b' * 40,
                      imageDigest='sha256:' + 'c' * 64, authorizationReference='window', observedAt=self.when)
        target_path = self.root / 'target.json'
        target_path.write_text(json.dumps(target))
        submission = self.root / 'submission.json'
        submission.write_text(json.dumps(dict(observedAt=self.when, authorizationReference='window',
            checks=[dict(observedAt=self.when)], attachments=[dict(role='target-identity', path=target_path.name,
                                                                  sha256=sha(target_path))])))
        scope = self.root / 'scope.json'
        scope_data = dict(schemaVersion=1, gate=gate['id'], sourceIdentity=self.identity, registrySha256=rh,
            environmentId='test', sourceCommit=target['sourceCommit'], imageDigest=target['imageDigest'],
            windowStart='2026-12-19T10:30:00Z', windowEnd='2026-12-19T11:30:00Z',
            stopConditions='test-stop', cleanupReference='test-cleanup')
        def write_scope():
            scope.write_text(json.dumps(scope_data))
            authorization['evidence'] = [dict(path=scope.name, sha256=sha(scope))]
        authorization = dict(gate=gate['id'], kind='authorization', authorizedAction=gate['id'],
            status='PASS_OWNER_APPROVED', decision='APPROVED', sourceIdentity=self.identity,
            registrySha256=rh, environmentKind='target', environmentId='test', authorityIdentity='test-owner',
            keyId='test-authorization-key', authorityReference='test-reference', verifiedAt='2026-12-19T10:00:00Z', expiresAt='2026-12-19T12:00:00Z')
        write_scope()
        record = dict(artifacts=[dict(path=submission.name, sha256=sha(submission))])
        attestation = dict(authorizationReference='window', environmentId='test', authorityIdentity='test-verifier', keyId='test-verifier-key')
        def check(trusted):
            validate_target_authorization(self.root, gate, record, attestation, trusted, self.identity, rh)
        with self.assertRaises(ValueError): check({})
        trusted = {'window': (authorization, {})}
        check(trusted)
        for field in ('authorityIdentity', 'keyId'):
            original = attestation[field]
            attestation[field] = authorization[field]
            with self.assertRaises(ValueError): check(trusted)
            attestation[field] = original
        for field, value in [('windowEnd', '2026-12-19T10:45:00Z'), ('sourceCommit', 'd' * 40),
                             ('environmentId', 'other')]:
            previous = scope_data[field]
            scope_data[field] = value
            write_scope()
            with self.subTest(field=field), self.assertRaises(ValueError): check(trusted)
            scope_data[field] = previous
        write_scope()
        authorization['authorizedAction'] = 'other'
        with self.assertRaises(ValueError): check(trusted)

    def test_pinned_malformed_attestation_is_rejected(self):
        att = self.root / 'attestation.json'
        policy = self.root / 'policy.json'
        att.write_text(json.dumps(dict(id='forged', kind='owner', decision='APPROVED')))
        policy.write_text(json.dumps(dict(schemaVersion=1, records=[dict(path=att.name, sha256=sha(att))])))
        with self.assertRaises(ValueError):
            trusted_records(self.root, policy, sha(policy))

    def test_signed_authority_policy_rejects_tampering_and_wrong_key_scope(self):
        n, private = generate_test_rsa_key()
        key = dict(keyId='test-key', modulusHex=format(n, 'x'), exponent=65537,
                   authorityIdentity='test-owner', kinds=['authorization'], gates=['release'],
                   roles=['release-authority'])
        record = dict(id='signed', gate='release', kind='authorization', status='PASS_OWNER_APPROVED',
                      sourceIdentity=self.identity, registrySha256=registry_identity(self.registry),
                      verifiedAt=self.when, authorityReference='test-reference', authorityIdentity='test-owner',
                      authorizedAction='release', decision='APPROVED', evidence=self.art, keyId='test-key')
        digest = bytes.fromhex('3031300d060960864801650304020105000420') + hashlib.sha256(signing_bytes(record)).digest()
        size = (n.bit_length() + 7) // 8
        encoded = b'\x00\x01' + b'\xff' * (size - len(digest) - 3) + b'\x00' + digest
        record['signature'] = base64.b64encode(pow(int.from_bytes(encoded, 'big'), private, n).to_bytes(size, 'big')).decode()
        att = self.root / 'att.json'
        policy = self.root / 'policy.json'
        self.enterContext(patch('evaluate.read_managed_trust_pin', side_effect=lambda: sha(policy)))
        def write_policy():
            att.write_text(json.dumps(record))
            policy.write_text(json.dumps(dict(schemaVersion=2, keys=[key], records=[dict(path=att.name, sha256=sha(att))])))
        write_policy()
        self.assertIn('signed', trusted_records(self.root, policy, sha(policy)))
        record['authorizedAction'] = 'paper-activation'
        write_policy()
        with self.assertRaises(ValueError): trusted_records(self.root, policy, sha(policy))
        record['authorizedAction'] = 'release'
        key['gates'] = ['paper-activation']
        write_policy()
        with self.assertRaises(ValueError): trusted_records(self.root, policy, sha(policy))
        key['gates'] = ['release']
        del record['signature']
        write_policy()
        with self.assertRaises(ValueError): trusted_records(self.root, policy, sha(policy))

    def test_repository_baseline(self):
        from evaluate import ROOT, load
        registry = load(ROOT/'ops/readiness/requirements.json')
        evidence = load(ROOT/'ops/readiness/evidence.json')
        result = {r['id']:r['status'] for r in evaluate(ROOT, registry, evidence,
                  registry['localAnchor']['sourceIdentity'],
                  timestamp(evidence['records'][0]['verifiedAt']) + dt.timedelta(seconds=1))}
        self.assertEqual(result['release'], 'NOT_AUTHORIZED')
        self.assertNotIn('FAILED', result.values())


if __name__ == '__main__': unittest.main()
