import copy
import json
from pathlib import Path
import tempfile
import unittest

from evaluate import sha, timestamp
from security_observations import CURSOR_OUTCOMES, validate_security_observations


class SecurityObservationTests(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.root = Path(self.tmp.name)
        self.identity = 'source-set-sha256:' + 'a' * 64
        self.time = '2026-12-19T11:00:00Z'
        self.now = timestamp('2026-12-19T12:00:00Z')
        self.target = dict(schemaVersion=1, environmentId='synthetic-target', sourceIdentity=self.identity,
                           sourceCommit='b' * 40, imageDigest='sha256:' + 'c' * 64,
                           authorizationReference='synthetic-window', observedAt=self.time)
        self.attachments = {}
        self.put('target-identity', self.target)

    def put(self, role, obj):
        path = self.root / (role + '.json')
        path.write_text(json.dumps(obj), encoding='utf-8')
        self.attachments[role] = path

    def validate(self, gate):
        return validate_security_observations(self.root, self.attachments, gate, self.identity,
            'synthetic-target', 'synthetic-window', timestamp(self.time), self.now, 7200)

    def cursor(self):
        cases = []
        for cid, outcome in CURSOR_OUTCOMES.items():
            path = self.root / (cid + '.json')
            detail = dict(self.target, caseId=cid, outcome=outcome, keyReference='key-synthetic',
                          sourceEvidenceSha256='d' * 64)
            path.write_text(json.dumps(detail))
            cases.append(dict(id=cid, outcome=outcome, observedAt=self.time,
                              evidence=dict(path=path.name, sha256=sha(path))))
        return dict(self.target, cases=cases)

    def test_cursor_requires_every_bound_case_and_unchanged_evidence(self):
        data = self.cursor()
        self.put('cursor-observations', data)
        self.validate('cursor-target')
        for field, value in (('sourceCommit', 'd' * 40), ('authorizationReference', 'other')):
            changed = dict(data, **{field: value})
            self.put('cursor-observations', changed)
            with self.subTest(field=field), self.assertRaises(ValueError):
                self.validate('cursor-target')
        changed = copy.deepcopy(data)
        changed['cases'][-1]['outcome'] = 'PASS'
        self.put('cursor-observations', changed)
        with self.assertRaises(ValueError):
            self.validate('cursor-target')
        self.put('cursor-observations', data)
        (self.root / 'active-encrypt.json').write_text('changed')
        with self.assertRaises(ValueError):
            self.validate('cursor-target')

    def test_cursor_rejects_stale_replayed_and_malformed_observations(self):
        data = self.cursor()
        for change in ('stale', 'future', 'duplicate', 'invalid-id', 'boolean-version', 'wrong-image'):
            altered = copy.deepcopy(data)
            if change == 'stale':
                altered['observedAt'] = '2026-12-19T08:00:00Z'
            elif change == 'future':
                altered['observedAt'] = '2026-12-19T13:00:00Z'
            elif change == 'duplicate':
                altered['cases'][-1] = altered['cases'][0]
            elif change == 'invalid-id':
                altered['cases'][0]['id'] = []
            elif change == 'boolean-version':
                altered['schemaVersion'] = True
            else:
                altered['imageDigest'] = 'sha256:' + 'f' * 64
            self.put('cursor-observations', altered)
            with self.subTest(change=change), self.assertRaises(ValueError):
                self.validate('cursor-target')

    def ingress(self):
        target = dict(self.target, addressMappingVerified=True, sourcePolicySha256='d' * 64,
                      sourceObservationsSha256='e' * 64)
        self.put('target-identity', target)
        policy = dict(schemaVersion=1, environmentId=target['environmentId'], sourceCommit=target['sourceCommit'],
                      imageDigest=target['imageDigest'], trustedPeerCidrs=['192.0.2.0/24'],
                      expectedClients={k: '198.51.100.1' for k in ('baseline','spoofed-header','duplicate-header')})
        cases = []
        for i, cid in enumerate(('baseline','spoofed-header','duplicate-header','direct-access')):
            direct = cid == 'direct-access'
            correlation = 'synthetic-' + str(i)
            cases.append(dict(id=cid, correlationId=correlation, edgeRequestId=None if direct else correlation,
                              appRequestId=None if direct else correlation, observedAt=self.time,
                              appObserved=not direct, outcome='denied' if direct else 'accepted',
                              peerIp=None if direct else '192.0.2.1', canonicalHeaderCount=None if direct else 1,
                              canonicalClientIp=None if direct else '198.51.100.1'))
        observations = {k: policy[k] for k in ('schemaVersion','environmentId','sourceCommit','imageDigest')}
        observations['cases'] = cases
        return policy, observations

    def test_ingress_requires_mapping_and_rejects_private_or_spoofed_addresses(self):
        policy, observations = self.ingress()
        self.put('ingress-policy', policy)
        self.put('ingress-observations', observations)
        self.validate('proxy-target')
        changed = copy.deepcopy(observations)
        changed['cases'][1]['canonicalClientIp'] = '10.0.0.1'
        self.put('ingress-observations', changed)
        with self.assertRaises(ValueError):
            self.validate('proxy-target')
        self.put('ingress-observations', observations)
        self.put('target-identity', dict(self.target, addressMappingVerified=False, sourcePolicySha256='d' * 64,
                                         sourceObservationsSha256='e' * 64))
        with self.assertRaises(ValueError):
            self.validate('proxy-target')
        self.put('target-identity', dict(self.target, addressMappingVerified=True, sourcePolicySha256='invalid',
                                         sourceObservationsSha256='e' * 64))
        with self.assertRaises(ValueError):
            self.validate('proxy-target')


if __name__ == '__main__':
    unittest.main()
