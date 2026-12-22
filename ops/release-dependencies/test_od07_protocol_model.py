"""Deterministic protocol simulation. No execution, networking or real keys."""
import concurrent.futures
import copy
import hashlib
import hmac
import json
import threading
import unittest


def encode(value):
    # Restrict the fixture format to avoid floats and ambiguous object keys.
    def check(item):
        if type(item) in (str, int, bool) or item is None:
            return
        if type(item) is list:
            for child in item:
                check(child)
            return
        if type(item) is dict and all(type(key) is str for key in item):
            for child in item.values():
                check(child)
            return
        raise ValueError('unsupported fixture value')
    check(value)
    return json.dumps(value, sort_keys=True, separators=(',', ':'), ensure_ascii=True).encode('ascii')


def sha(data):
    return hashlib.sha256(data).hexdigest()


class FixtureTrust:
    """Public symmetric fixture keys simulate separate signing roles."""
    def __init__(self):
        self.keys = {'controller-1': ('controller', b'fixture-controller'),
                     'telemetry-1': ('telemetry', b'fixture-telemetry'),
                     'infra-1': ('infra', b'fixture-infra'),
                     'controller-2': ('controller', b'fixture-controller-next')}
        self.revoked = set()

    def sign(self, role, key, body):
        purpose, secret = self.keys[key]
        if purpose != role:
            raise ValueError('wrong role')
        data = encode(['od07-fixture-v1', role, key, body])
        return {'key': key, 'body': body, 'mac': hmac.new(secret, data, hashlib.sha256).hexdigest()}

    def verify(self, role, envelope):
        if set(envelope) != {'key', 'body', 'mac'}:
            raise ValueError('envelope')
        key = envelope['key']
        if key not in self.keys or key in self.revoked:
            raise ValueError('untrusted key')
        expected = self.sign(role, key, envelope['body'])['mac']
        if not hmac.compare_digest(expected, envelope['mac']):
            raise ValueError('signature')
        return envelope['body']


class LedgerModel:
    """Single trusted serial ledger and independent rollback anchor simulation.

    Every lock-protected mutation stands for one durable transaction. The
    anchor represents an external committed log head, not a local file.
    """
    def __init__(self):
        self.lock = threading.RLock()
        self.now = 100
        self.state = {'seq': 0, 'auth': {}, 'runs': {}, 'leases': {},
                      'epochs': {}, 'receipts': {}, 'events': []}
        self.anchor = sha(encode(self.state))

    def seal(self, event, execution):
        self.state['seq'] += 1
        self.state['events'].append([self.state['seq'], self.now, event, execution])
        self.anchor = sha(encode(self.state))

    def issue(self, execution, nonce, target, end):
        with self.lock:
            if (execution in self.state['auth'] or end <= self.now or
                    any(a['nonce'] == nonce for a in self.state['auth'].values())):
                raise ValueError('duplicate or expired authorization')
            scope = sha(encode([target, 'synthetic-source', 'synthetic-workload',
                                'synthetic-collector', 'synthetic-policy']))
            self.state['auth'][execution] = dict(nonce=nonce, target=target, end=end, scope=scope,
                                                  status='issued', consumed=False)
            self.seal('issued', execution)

    def acquire(self, execution, controller, ttl):
        with self.lock:
            a = self.state['auth'][execution]
            target = a['target']
            if (a['status'] != 'issued' or a['consumed'] or self.now >= a['end'] or
                    target in self.state['leases'] or ttl <= 0):
                raise ValueError('acquisition denied')
            # Reservation, consumption and lease acquisition commit together.
            epoch = self.state['epochs'].get(target, 0) + 1
            self.state['epochs'][target] = epoch
            a.update(status='consumed', consumed=True)
            self.state['runs'][execution] = dict(phase='leased', target=target,
                                                  controller=controller, epoch=epoch,
                                                  until=min(self.now + ttl, a['end']), started=None)
            self.state['leases'][target] = execution
            self.seal('reserved-and-leased', execution)
            return epoch

    @staticmethod
    def validate_fence(epoch):
        # All live-authority callers, including gate, must use an exact
        # positive integer. Python otherwise treats True and 1.0 as equal to 1.
        if type(epoch) is not int or epoch <= 0:
            raise ValueError('invalid fencing token')

    def live(self, execution, controller, epoch):
        self.validate_fence(epoch)
        r = self.state['runs'].get(execution)
        a = self.state['auth'].get(execution)
        if (not r or not a or a['status'] != 'consumed' or self.now >= a['end'] or
                r['phase'] not in ('leased', 'running') or self.now >= r['until'] or
                r['controller'] != controller or r['epoch'] != epoch or
                self.state['epochs'].get(r['target']) != epoch or
                self.state['leases'].get(r['target']) != execution):
            raise ValueError('stale or unauthorized controller')
        return r

    def start(self, execution, controller, epoch):
        with self.lock:
            r = self.live(execution, controller, epoch)
            if r['phase'] != 'leased':
                raise ValueError('already started')
            r.update(phase='running', started=self.now)
            self.seal('running', execution)

    def gate(self, execution, controller, epoch, ledger_available):
        # Simulates an enforcement point that cannot use a cached lease.
        with self.lock:
            self.validate_fence(epoch)
            if not ledger_available:
                raise ValueError('authority unavailable')
            self.live(execution, controller, epoch)

    def renew(self, execution, controller, epoch, ttl):
        with self.lock:
            r = self.live(execution, controller, epoch)
            if ttl <= 0:
                raise ValueError('invalid lease')
            r['until'] = min(self.now + ttl, self.state['auth'][execution]['end'])
            self.seal('renewed', execution)

    def stop(self, execution, phase):
        r = self.state['runs'].get(execution)
        if r and r['phase'] in ('leased', 'running'):
            r['phase'] = phase
            target = r['target']
            self.state['epochs'][target] += 1
            # Retain the target lease in quarantine until cleanup is verified.

    def reconcile(self, execution, independently_clean):
        with self.lock:
            r = self.state['runs'][execution]
            if (independently_clean is not True or r['phase'] not in ('failed', 'interrupted') or
                    self.state['leases'].get(r['target']) != execution):
                raise ValueError('cleanup not established')
            self.state['leases'].pop(r['target'])
            self.seal('cleanup-reconciled', execution)

    def revoke(self, execution):
        with self.lock:
            self.state['auth'][execution]['status'] = 'revoked'
            self.stop(execution, 'interrupted')
            self.seal('revoked', execution)

    def advance(self, now):
        with self.lock:
            if now < self.now:
                raise ValueError('trusted time rollback')
            self.now = now
            for execution, a in self.state['auth'].items():
                if self.now >= a['end'] and a['status'] not in ('revoked', 'expired'):
                    a['status'] = 'expired'
                    self.stop(execution, 'interrupted')
                    self.seal('expired', execution)
            for execution, r in self.state['runs'].items():
                if r['phase'] in ('leased', 'running') and self.now >= r['until']:
                    self.stop(execution, 'interrupted')
                    self.seal('lease-expired', execution)

    def recover(self, execution):
        with self.lock:
            self.stop(execution, 'interrupted')
            self.seal('recovery-quarantine', execution)

    def fail(self, execution, controller, epoch):
        with self.lock:
            self.live(execution, controller, epoch)
            self.stop(execution, 'failed')
            self.seal('failed', execution)

    def restore(self, snapshot):
        with self.lock:
            if sha(encode(snapshot)) != self.anchor:
                raise ValueError('rollback or divergent ledger')
            self.state = copy.deepcopy(snapshot)

    def complete(self, execution, controller, epoch, receipt, telemetry, cleanup, artifact, trust):
        with self.lock:
            r = self.live(execution, controller, epoch)
            if r['phase'] != 'running' or execution in self.state['receipts']:
                raise ValueError('receipt replay or invalid phase')
            c = trust.verify('controller', receipt)
            t = trust.verify('telemetry', telemetry)
            i = trust.verify('infra', cleanup)
            expected = dict(execution=execution, epoch=epoch, target=r['target'],
                            scope=self.state['auth'][execution]['scope'])
            if (any(any(type(obj.get(k)) is not type(v) or obj.get(k) != v
                        for k, v in expected.items()) for obj in (c, t, i)) or
                    set(c) != set(expected) | {'start', 'end', 'artifact', 'telemetry', 'cleanup', 'outcome'} or
                    set(t) != set(expected) | {'start', 'end', 'artifact'} or
                    set(i) != set(expected) | {'stopped', 'revoked'} or
                    c['outcome'] != 'complete' or c['start'] != r['started'] or
                    not c['start'] <= c['end'] <= self.now or
                    (t['start'], t['end']) != (c['start'], c['end']) or
                    c['artifact'] != sha(artifact) or t['artifact'] != sha(artifact) or
                    c['telemetry'] != sha(encode(telemetry)) or c['cleanup'] != sha(encode(cleanup)) or
                    i['stopped'] is not True or i['revoked'] is not True):
                raise ValueError('evidence binding')
            self.state['receipts'][execution] = sha(encode(receipt))
            r['phase'] = 'completed'
            self.state['leases'].pop(r['target'])
            self.state['epochs'][r['target']] += 1
            self.seal('completed', execution)


class ProtocolModelTests(unittest.TestCase):
    def setUp(self):
        self.ledger = LedgerModel()
        self.ledger.issue('exec', 'nonce', 'target', 200)

    def running(self):
        epoch = self.ledger.acquire('exec', 'controller', 50)
        self.ledger.start('exec', 'controller', epoch)
        return epoch

    def evidence(self, epoch, key='controller-1'):
        trust = FixtureTrust()
        artifact = b'synthetic evidence'
        common = dict(execution='exec', epoch=epoch, target='target',
                      scope=self.ledger.state['auth']['exec']['scope'])
        telemetry = trust.sign('telemetry', 'telemetry-1',
                               dict(common, start=100, end=100, artifact=sha(artifact)))
        cleanup = trust.sign('infra', 'infra-1', dict(common, stopped=True, revoked=True))
        receipt = trust.sign('controller', key, dict(common, start=100, end=100,
                             artifact=sha(artifact), telemetry=sha(encode(telemetry)),
                             cleanup=sha(encode(cleanup)), outcome='complete'))
        return trust, artifact, receipt, telemetry, cleanup

    def test_concurrent_acquisition_and_duplicate_identity(self):
        barrier = threading.Barrier(8)
        def contender(n):
            barrier.wait()
            try:
                return self.ledger.acquire('exec', str(n), 10)
            except ValueError:
                return None
        with concurrent.futures.ThreadPoolExecutor(max_workers=8) as pool:
            results = list(pool.map(contender, range(8)))
        self.assertEqual(sum(x is not None for x in results), 1)
        with self.assertRaises(ValueError):
            self.ledger.issue('other', 'nonce', 'other-target', 200)
        with self.assertRaises(ValueError):
            self.ledger.issue('exec', 'other', 'target', 200)

    def test_stale_fence_and_lease_cannot_renew_or_start(self):
        epoch = self.running()
        self.ledger.advance(150)
        self.ledger.issue('next', 'next-nonce', 'target', 220)
        with self.assertRaises(ValueError):
            self.ledger.acquire('next', 'new-controller', 20)
        with self.assertRaises(ValueError):
            self.ledger.reconcile('exec', False)
        self.ledger.reconcile('exec', True)
        newer = self.ledger.acquire('next', 'new-controller', 20)
        self.assertGreater(newer, epoch)
        for operation in (lambda: self.ledger.renew('exec', 'controller', epoch, 10),
                          lambda: self.ledger.start('exec', 'controller', epoch),
                          lambda: self.ledger.renew('next', 'controller', epoch, 10)):
            with self.assertRaises(ValueError):
                operation()

    def test_live_and_gate_require_positive_integer_fences(self):
        epoch = self.running()
        self.assertEqual(epoch, 1)
        self.assertEqual(self.ledger.live('exec', 'controller', epoch)['epoch'], epoch)
        self.ledger.gate('exec', 'controller', epoch, True)
        for invalid in (True, False, 0, -1, 1.0, 1.5, '1', '', None, [], {}):
            with self.subTest(token=invalid):
                with self.assertRaises(ValueError):
                    self.ledger.live('exec', 'controller', invalid)
                with self.assertRaises(ValueError):
                    self.ledger.gate('exec', 'controller', invalid, True)
        for stale in (epoch + 1,):
            with self.assertRaises(ValueError):
                self.ledger.live('exec', 'controller', stale)
            with self.assertRaises(ValueError):
                self.ledger.gate('exec', 'controller', stale, True)
        with self.assertRaises(TypeError):
            self.ledger.live('exec', 'controller')
        with self.assertRaises(TypeError):
            self.ledger.gate('exec', 'controller', ledger_available=True)

    def test_revocation_and_expiry(self):
        epoch = self.running()
        self.ledger.revoke('exec')
        with self.assertRaises(ValueError):
            self.ledger.renew('exec', 'controller', epoch, 10)
        self.assertEqual(self.ledger.state['runs']['exec']['phase'], 'interrupted')
        with self.assertRaises(ValueError):
            self.ledger.acquire('exec', 'other', 10)
        self.ledger.issue('late', 'late-nonce', 'target', 110)
        self.ledger.advance(110)
        with self.assertRaises(ValueError):
            self.ledger.acquire('late', 'other', 10)
        with self.assertRaises(ValueError):
            self.ledger.advance(109)

    def test_revocation_acquisition_race(self):
        barrier = threading.Barrier(2)
        def acquire():
            barrier.wait()
            try:
                self.ledger.acquire('exec', 'controller', 10)
            except ValueError:
                pass
        def revoke():
            barrier.wait()
            self.ledger.revoke('exec')
        with concurrent.futures.ThreadPoolExecutor(max_workers=2) as pool:
            a, b = pool.submit(acquire), pool.submit(revoke)
            a.result()
            b.result()
        self.assertEqual(self.ledger.state['auth']['exec']['status'], 'revoked')
        if 'exec' in self.ledger.state['runs']:
            self.assertEqual(self.ledger.state['runs']['exec']['phase'], 'interrupted')
            self.ledger.reconcile('exec', True)
        self.assertFalse(self.ledger.state['leases'])
        with self.assertRaises(ValueError):
            self.ledger.acquire('exec', 'controller', 10)

    def test_crash_recovery_and_rollback(self):
        before = copy.deepcopy(self.ledger.state)
        epoch = self.ledger.acquire('exec', 'controller', 10)
        with self.assertRaises(ValueError):
            self.ledger.restore(before)
        self.ledger.recover('exec')
        self.assertTrue(self.ledger.state['auth']['exec']['consumed'])
        self.assertEqual(self.ledger.state['runs']['exec']['phase'], 'interrupted')
        with self.assertRaises(ValueError):
            self.ledger.start('exec', 'controller', epoch)
        with self.assertRaises(ValueError):
            self.ledger.acquire('exec', 'controller', 10)

    def test_receipt_binding_replay_and_key_revocation(self):
        epoch = self.running()
        trust, artifact, receipt, telemetry, cleanup = self.evidence(epoch)
        with self.assertRaises(ValueError):
            self.ledger.complete('exec', 'controller', epoch, receipt, telemetry, cleanup, b'changed', trust)
        with self.assertRaises((ValueError, KeyError)):
            self.ledger.complete('exec', 'controller', epoch, receipt, {}, cleanup, artifact, trust)
        trust.revoked.add('controller-1')
        with self.assertRaises(ValueError):
            self.ledger.complete('exec', 'controller', epoch, receipt, telemetry, cleanup, artifact, trust)
        trust, artifact, receipt, telemetry, cleanup = self.evidence(epoch, 'controller-2')
        trust.revoked.add('controller-1')
        self.ledger.complete('exec', 'controller', epoch, receipt, telemetry, cleanup, artifact, trust)
        with self.assertRaises(ValueError):
            self.ledger.complete('exec', 'controller', epoch, receipt, telemetry, cleanup, artifact, trust)

    def test_forged_and_cross_role_receipts(self):
        epoch = self.running()
        trust, artifact, receipt, telemetry, cleanup = self.evidence(epoch)
        forged = copy.deepcopy(receipt)
        forged['body']['epoch'] += 1
        with self.assertRaises(ValueError):
            self.ledger.complete('exec', 'controller', epoch, forged, telemetry, cleanup, artifact, trust)
        guest_claim = trust.sign('controller', 'controller-1', telemetry['body'])
        with self.assertRaises(ValueError):
            self.ledger.complete('exec', 'controller', epoch, receipt, guest_claim, cleanup, artifact, trust)

    def test_interrupted_before_receipt_never_completes(self):
        epoch = self.running()
        trust, artifact, receipt, telemetry, cleanup = self.evidence(epoch)
        self.ledger.recover('exec')
        with self.assertRaises(ValueError):
            self.ledger.complete('exec', 'controller', epoch, receipt, telemetry, cleanup, artifact, trust)
        self.assertFalse(self.ledger.state['receipts'])

    def test_failed_run_and_uncommitted_reservation(self):
        # A crash before the atomic transaction leaves the issued record intact.
        before = copy.deepcopy(self.ledger.state)
        self.ledger.restore(before)
        self.assertFalse(self.ledger.state['auth']['exec']['consumed'])
        epoch = self.running()
        self.ledger.fail('exec', 'controller', epoch)
        self.assertEqual(self.ledger.state['runs']['exec']['phase'], 'failed')
        with self.assertRaises(ValueError):
            self.ledger.acquire('exec', 'controller', 10)

    def test_telemetry_revocation_and_cleanup_binding(self):
        epoch = self.running()
        trust, artifact, receipt, telemetry, cleanup = self.evidence(epoch)
        trust.revoked.add('telemetry-1')
        with self.assertRaises(ValueError):
            self.ledger.complete('exec', 'controller', epoch, receipt, telemetry, cleanup, artifact, trust)
        trust.revoked.clear()
        false_cleanup = trust.sign('infra', 'infra-1', dict(cleanup['body'], stopped=False))
        false_receipt = trust.sign('controller', 'controller-1',
                                   dict(receipt['body'], cleanup=sha(encode(false_cleanup))))
        with self.assertRaises(ValueError):
            self.ledger.complete('exec', 'controller', epoch, false_receipt, telemetry, false_cleanup, artifact, trust)

    def test_partition_and_delayed_message_fail_closed(self):
        epoch = self.running()
        self.ledger.gate('exec', 'controller', epoch, True)
        with self.assertRaises(ValueError):
            self.ledger.gate('exec', 'controller', epoch, False)
        self.ledger.revoke('exec')
        with self.assertRaises(ValueError):
            self.ledger.gate('exec', 'controller', epoch, True)


if __name__ == '__main__':
    unittest.main()
