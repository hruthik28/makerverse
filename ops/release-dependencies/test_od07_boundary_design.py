"""Offline design examples only. These models do not enforce OS security."""
import concurrent.futures
from contextlib import closing
import hashlib
import hmac
import json
import sqlite3
import tempfile
import unittest
from pathlib import Path


def canonical(value):
    return json.dumps(value, sort_keys=True, separators=(',', ':')).encode()


def digest(value):
    return hashlib.sha256(value).hexdigest()


def fixture_mac(value):
    # Public test fixture key. This is not the proposed signing system.
    return hmac.new(b'offline-test-fixture', canonical(value), hashlib.sha256).hexdigest()


def matches_scope(record, mac, expected, now, revoked):
    return (hmac.compare_digest(fixture_mac(record), mac) and
            record['nonce'] not in revoked and record['start'] <= now < record['end'] and
            record['scope'] == expected)


def reserve(database, record):
    # A disposable database models the uniqueness and lease transaction.
    # This is deliberately not an authorization service.
    with closing(sqlite3.connect(database, timeout=10)) as db, db:
        try:
            db.execute('BEGIN IMMEDIATE')
            db.execute('INSERT INTO used VALUES (?, ?)', (record['issuer'], record['nonce']))
            db.execute('INSERT INTO leases VALUES (?, ?)', (record['target'], record['nonce']))
            return True
        except sqlite3.IntegrityError:
            db.rollback()
            return False


def destination_allowed(host, address, port, redirect, policy):
    # Models a decision over already resolved inputs. No DNS or sockets.
    return (host == policy['host'] and address in policy['addresses'] and
            port == policy['port'] and redirect is None)


def bounded_outcome(output_bytes, limit, elapsed, deadline, processes, process_limit):
    return output_bytes <= limit and elapsed < deadline and processes <= process_limit


def acceptable_receipt(receipt, mac, expected, independent):
    return (hmac.compare_digest(fixture_mac(receipt), mac) and receipt['scope'] == expected and
            receipt['outcome'] == 'complete' and independent['execution'] == receipt['execution'] and
            independent['cleanup'] is True and independent['telemetryHash'] == receipt['telemetryHash'])


def final_state(interrupted, guest_stopped, credentials_revoked, scratch_accounted):
    # Model the controller's decision, not an operating-system teardown.
    if not all((guest_stopped, credentials_revoked, scratch_accounted)):
        return 'cleanup_failed'
    return 'interrupted' if interrupted else 'complete'


class BoundaryDesignTests(unittest.TestCase):
    def setUp(self):
        self.scope = {'source': digest(b'source'), 'workload': digest(b'workload'),
                      'collector': digest(b'collector'), 'policy': digest(b'policy'),
                      'target': 'synthetic-target'}
        self.record = {'issuer': 'fixture', 'nonce': 'one', 'target': 'synthetic-target',
                       'start': 10, 'end': 20, 'scope': self.scope.copy()}

    def test_scope_time_revocation_and_substitution(self):
        mac = fixture_mac(self.record)
        self.assertTrue(matches_scope(self.record, mac, self.scope, 15, set()))
        self.assertFalse(matches_scope(self.record, mac, self.scope, 20, set()))
        self.assertFalse(matches_scope(self.record, mac, self.scope, 15, {'one'}))
        for field in self.scope:
            with self.subTest(field=field):
                changed = dict(self.scope, **{field: 'changed'})
                self.assertFalse(matches_scope(self.record, mac, changed, 15, set()))
        self.assertFalse(matches_scope(self.record, '0' * 64, self.scope, 15, set()))

    def test_atomic_replay_and_target_lease(self):
        with tempfile.TemporaryDirectory() as directory:
            database = str(Path(directory) / 'ledger.db')
            with closing(sqlite3.connect(database)) as db, db:
                db.execute('CREATE TABLE used (issuer TEXT, nonce TEXT, PRIMARY KEY (issuer, nonce))')
                db.execute('CREATE TABLE leases (target TEXT PRIMARY KEY, nonce TEXT)')
            with concurrent.futures.ThreadPoolExecutor(max_workers=8) as pool:
                winners = list(pool.map(lambda _: reserve(database, self.record), range(8)))
            self.assertEqual(sum(winners), 1)
            self.assertFalse(reserve(database, dict(self.record, nonce='two')))
            with closing(sqlite3.connect(database)) as db, db:
                db.execute('DELETE FROM leases')  # cleanup does not delete consumed nonces
            self.assertFalse(reserve(database, self.record))
            self.assertTrue(reserve(database, dict(self.record, nonce='two')))

    def test_environment_allowlist(self):
        host = {'LANG': 'C', 'HOST_CREDENTIAL': 'synthetic', 'HOME': 'host-home'}
        guest = {key: host[key] for key in ('LANG',) if key in host}
        self.assertEqual(guest, {'LANG': 'C'})

    def test_egress_dns_and_redirect_decisions(self):
        policy = {'host': 'synthetic.invalid', 'addresses': {'192.0.2.1'}, 'port': 443}
        self.assertTrue(destination_allowed('synthetic.invalid', '192.0.2.1', 443, None, policy))
        for address, port, redirect in [('192.0.2.2', 443, None), ('192.0.2.1', 80, None),
                                        ('192.0.2.1', 443, 'elsewhere.invalid')]:
            self.assertFalse(destination_allowed('synthetic.invalid', address, port, redirect, policy))

    def test_limits_fail_closed(self):
        self.assertTrue(bounded_outcome(9, 10, 1, 2, 1, 2))
        for values in [(11, 10, 1, 2, 1, 2), (1, 10, 2, 2, 1, 2), (1, 10, 1, 2, 3, 2)]:
            self.assertFalse(bounded_outcome(*values))

    def test_partial_or_mutated_evidence(self):
        artifact = b'synthetic observation'
        expected = digest(artifact)
        self.assertNotEqual(expected, digest(artifact + b'changed'))
        self.assertNotEqual(expected, digest(b''))

    def test_receipt_requires_independent_cleanup_and_telemetry(self):
        receipt = {'execution': 'one', 'scope': self.scope, 'outcome': 'complete',
                   'telemetryHash': digest(b'telemetry')}
        independent = {'execution': 'one', 'cleanup': True, 'telemetryHash': receipt['telemetryHash']}
        mac = fixture_mac(receipt)
        self.assertTrue(acceptable_receipt(receipt, mac, self.scope, independent))
        self.assertFalse(acceptable_receipt(receipt, '0' * 64, self.scope, independent))
        self.assertFalse(acceptable_receipt(receipt, mac, self.scope, dict(independent, cleanup=False)))
        self.assertFalse(acceptable_receipt(receipt, mac, self.scope, dict(independent, telemetryHash='changed')))
        interrupted = dict(receipt, outcome='interrupted')
        self.assertFalse(acceptable_receipt(interrupted, fixture_mac(interrupted), self.scope, independent))

    def test_interruption_and_cleanup_fail_closed(self):
        self.assertEqual(final_state(True, True, True, True), 'interrupted')
        self.assertEqual(final_state(False, True, True, True), 'complete')
        for state in [(False, True, True), (True, False, True), (True, True, False)]:
            self.assertEqual(final_state(False, *state), 'cleanup_failed')
