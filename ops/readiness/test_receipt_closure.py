"""Disposable synthetic signatures only. No production policy or trust pin is installed."""
import base64
from concurrent.futures import ThreadPoolExecutor
from contextlib import closing
import datetime as dt
import hashlib
import json
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import time
import unittest
from unittest.mock import patch

from authority_contracts import audit, check_role
from evaluate import ROOT, registry_identity, signing_bytes
from intake_authority import validate_intake, validate_scope
from intake_time import trusted_bounds
from receipt_journal import append_receipt as journal_append, known_receipts, read_chain
from test_evaluate import generate_test_rsa_key


def append_receipt(database, receipts, transitions, context, deadline_ns):
    # Disposable fixture helper only. Production operators retain the checkpoint independently.
    import sqlite3
    head = "0" * 64
    if database.exists():
        with closing(sqlite3.connect(database)) as db:
            head, _ = read_chain(db)
    return journal_append(database, receipts, transitions, context, deadline_ns, head)


class ReceiptClosureTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.n, cls.private = generate_test_rsa_key()

    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        for name in ("ops/readiness/requirements.json", "ops/readiness/supplemental-authorities.json",
                     "ops/readiness/authority-contracts.json", "docs/OWNER_DECISIONS.md"):
            dst = self.root / name
            dst.parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(ROOT / name, dst)
        self.registry = json.loads((self.root / "ops/readiness/requirements.json").read_text(encoding="utf-8"))
        self.expected = dict(sourceIdentity="source-set-sha256:" + "1" * 64,
                             registrySha256=registry_identity(self.registry), environmentId="synthetic-test",
                             sourceCommit="2" * 40, imageDigest="sha256:" + "3" * 64)
        self.now = dt.datetime(2027, 1, 2, 12, tzinfo=dt.timezone.utc)
        self.key = dict(keyId="fixture-only", modulusHex=format(self.n, "x"), exponent=65537,
                        authorityIdentity="synthetic-test-owner", kinds=["authorization"],
                        gates=["shared-assistance", "intake-time-authority"],
                        roles=["product-owner", "time-authority"])
        self.policy = self.root / "policy.json"
        self.db = self.root / "receipts.sqlite"

    def sign(self, record):
        record = dict(record)
        record.pop("signature", None)
        digest = bytes.fromhex("3031300d060960864801650304020105000420") + hashlib.sha256(signing_bytes(record)).digest()
        size = (self.n.bit_length() + 7) // 8
        encoded = b"\x00\x01" + b"\xff" * (size - len(digest) - 3) + b"\x00" + digest
        record["signature"] = base64.b64encode(pow(int.from_bytes(encoded, "big"), self.private,
                                                   self.n).to_bytes(size, "big")).decode()
        return record

    def write(self, name, value):
        path = self.root / name
        path.write_bytes(json.dumps(value, sort_keys=True).encode())
        return dict(path=name, sha256=hashlib.sha256(path.read_bytes()).hexdigest())

    def fixture(self):
        scope = dict(schemaVersion=1, recordId="fixture-decision", gate="shared-assistance",
                     kind="authorization", **self.expected, windowStart="2027-01-02T11:30:00Z",
                     windowEnd="2027-01-02T13:00:00Z", nonce="a" * 32)
        scope_ref = self.write("scope.json", scope)
        raw = self.write("decision.txt", {"synthetic": True})
        record = self.sign(dict(id="fixture-decision", gate="shared-assistance", kind="authorization",
            status="PASS_OWNER_APPROVED", decision="APPROVED", authorizedAction="shared-assistance",
            authorityIdentity=self.key["authorityIdentity"], authorityReference="synthetic-test-only",
            keyId=self.key["keyId"], sourceIdentity=self.expected["sourceIdentity"],
            registrySha256=self.expected["registrySha256"], environmentKind="target",
            environmentId=self.expected["environmentId"], verifiedAt="2027-01-02T11:00:00Z",
            expiresAt="2027-01-02T14:00:00Z", evidence=[raw], intakeScope=scope_ref))
        ref = self.write("record.json", record)
        self.write("policy.json", dict(schemaVersion=2, keys=[self.key], records=[ref]))
        item = dict(id=record["id"], gate=record["gate"], status=record["status"],
                    scope=record["kind"], provenance="current", verifiedAt=record["verifiedAt"],
                    sourceIdentity=record["sourceIdentity"], artifacts=record["evidence"])
        return record, {"schemaVersion": 1, "records": [item]}

    def pin(self):
        return hashlib.sha256(self.policy.read_bytes()).hexdigest()

    def ingest(self, evidence):
        with patch("evaluate.read_managed_trust_pin", side_effect=self.pin):
            return validate_intake(self.root, self.policy, self.pin(), evidence, self.registry,
                                   self.expected, self.now + dt.timedelta(seconds=120), self.db,
                                   baseline={"schemaVersion": 1, "records": []}, earliest=self.now,
                                   time_proof_hash="b" * 64, deadline_ns=time.monotonic_ns() + 10**10,
                                   time_authority={"authoritySha256": "d" * 64, "keyIdSha256": "e" * 64},
                                   journal_head="0" * 64)

    def test_signed_receipt_changes_only_its_gate(self):
        _, evidence = self.fixture()
        report = self.ingest(evidence)
        self.assertEqual(report["candidateEvidenceForReview"], evidence)
        self.assertEqual([t["gate"] for t in report["transitions"] if t["transitionType"] == "RECEIPT"],
                         ["shared-assistance"])
        for transition in report["transitions"]:
            if transition["transitionType"] == "DEPENDENCY":
                self.assertEqual(transition["causalReceiptIdentities"], ["fixture-decision"])
        self.assertEqual(report["transitions"][0]["priorDisposition"], "NOT_AUTHORIZED")
        self.assertEqual(report["transitions"][0]["newDisposition"], "PASS_OWNER_APPROVED")
        preview = {g["id"]: g["status"] for g in report["evaluationPreview"]}
        self.assertNotEqual(preview["paper-activation"], "PASS_OWNER_APPROVED")
        self.assertNotEqual(preview["release"], "PASS_OWNER_APPROVED")
        with self.assertRaises(ValueError):
            self.ingest(evidence)
        self.assertEqual(len(known_receipts(self.db)), 1)

    def test_tampering_and_wrong_candidate_leave_no_receipts(self):
        record, evidence = self.fixture()
        (self.root / "decision.txt").write_text("altered", encoding="utf-8")
        with self.assertRaises(ValueError):
            self.ingest(evidence)
        self.assertFalse(self.db.exists())
        self.fixture()
        for field, value in (("sourceCommit", "4" * 40), ("imageDigest", "sha256:" + "4" * 64),
                             ("environmentId", "other"), ("registrySha256", "4" * 64)):
            old = self.expected[field]
            self.expected[field] = value
            with self.subTest(field=field), self.assertRaises(ValueError):
                self.ingest(evidence)
            self.expected[field] = old
        self.assertFalse(self.db.exists())

    def test_signature_pin_role_and_scope_rejections(self):
        record, evidence = self.fixture()
        with patch("evaluate.read_managed_trust_pin", return_value="0" * 64):
            with self.assertRaises(ValueError):
                validate_intake(self.root, self.policy, self.pin(), evidence, self.registry, self.expected,
                                self.now, self.db, baseline={"records": []}, earliest=self.now,
                                time_proof_hash="b" * 64, deadline_ns=time.monotonic_ns() + 10**10,
                                   time_authority={"authoritySha256": "d" * 64, "keyIdSha256": "e" * 64},
                                   journal_head="0" * 64)
        record["authorizedAction"] = "release"
        ref = self.write("record.json", record)  # signature no longer matches
        self.write("policy.json", dict(schemaVersion=2, keys=[self.key], records=[ref]))
        with self.assertRaises(ValueError):
            self.ingest(evidence)
        with self.assertRaises(ValueError):
            check_role({"gate": "release", "kind": "authorization", "keyId": "fixture-only"},
                       {"keys": [self.key]}, json.loads((ROOT / "ops/readiness/authority-contracts.json").read_text())["contracts"])
        self.assertFalse(self.db.exists())

    def test_challenge_time_proof_and_rollback(self):
        self.fixture()
        challenge = "c" * 64
        proof = self.sign(dict(id="fixture-time", gate="intake-time-authority", kind="authorization",
            authorityIdentity=self.key["authorityIdentity"], keyId=self.key["keyId"], challenge=challenge,
            earliestUtc="2027-01-02T12:00:00Z", latestUtc="2027-01-02T12:00:01Z", **self.expected))
        self.write("time.json", proof)
        start = 10**12
        with patch("intake_time.read_managed_trust_pin", side_effect=self.pin):
            bounds = trusted_bounds(self.policy, self.pin(), self.root / "time.json", challenge, start,
                                    self.expected, lambda: start + 10**9)
            self.assertGreater(bounds["latest"], bounds["earliest"])
            for elapsed in (-1, 121 * 10**9):
                with self.assertRaises(ValueError):
                    trusted_bounds(self.policy, self.pin(), self.root / "time.json", challenge, start,
                                   self.expected, lambda: start + elapsed)
            with self.assertRaises(ValueError):
                trusted_bounds(self.policy, self.pin(), self.root / "time.json", "d" * 64, start,
                               self.expected, lambda: start)
            proof["latestUtc"] = "2027-01-02T12:10:00Z"
            proof = self.sign(proof)
            self.write("time.json", proof)
            with self.assertRaises(ValueError):
                trusted_bounds(self.policy, self.pin(), self.root / "time.json", challenge, start,
                               self.expected, lambda: start)
        context = dict(self.expected, earliestUtc=self.now.isoformat())
        append_receipt(self.db, [("a", "b", "c")], [], context, time.monotonic_ns() + 10**10)
        with self.assertRaises(ValueError):
            append_receipt(self.db, [("d", "e", "f")], [],
                           {**context, "earliestUtc": (self.now - dt.timedelta(seconds=1)).isoformat()},
                           time.monotonic_ns() + 10**10)

    def test_concurrent_and_restart_replay_and_expired_transaction(self):
        context = dict(self.expected, earliestUtc=self.now.isoformat())
        def attempt(_):
            try:
                append_receipt(self.db, [("id", "hash", "nonce")], [], context, time.monotonic_ns() + 10**10)
                return True
            except ValueError:
                return False
        with ThreadPoolExecutor(max_workers=2) as pool:
            self.assertEqual(sorted(pool.map(attempt, range(2))), [False, True])
        code = ("import sys,time;sys.path.insert(0,sys.argv[1]);from receipt_journal import append_receipt;"
                "append_receipt(sys.argv[2],[('id','hash','nonce')],[],"
                "{'earliestUtc':'2027-01-02T12:00:00+00:00'},time.monotonic_ns()+10**10,'0'*64)")
        result = subprocess.run([sys.executable, "-B", "-c", code, str(ROOT / "ops/readiness"), str(self.db)],
                                capture_output=True)
        self.assertNotEqual(result.returncode, 0)
        with self.assertRaises(ValueError):
            append_receipt(self.db, [("x", "y", "z")], [], context, 0)
        self.assertNotIn(("x", "y"), known_receipts(self.db))

    def test_journal_tamper_and_stale_gate_baseline(self):
        import sqlite3
        context = dict(self.expected, earliestUtc=self.now.isoformat())
        transition = dict(gate="shared-assistance", priorReceiptIdentity=None, receiptIdentity="first",
                          priorDisposition="NOT_AUTHORIZED", newDisposition="PASS_OWNER_APPROVED")
        append_receipt(self.db, [("a", "b", "c")], [transition], context, time.monotonic_ns() + 10**10)
        with self.assertRaises(ValueError):
            append_receipt(self.db, [("d", "e", "f")], [transition], context, time.monotonic_ns() + 10**10)
        with closing(sqlite3.connect(self.db)) as db, db:
            db.execute("UPDATE journal SET payload = '{}' WHERE sequence=1")
        with self.assertRaises(ValueError):
            known_receipts(self.db)

    def test_checkpoint_and_independent_time_signer(self):
        _, evidence = self.fixture()
        with patch("evaluate.read_managed_trust_pin", side_effect=self.pin):
            with self.assertRaisesRegex(ValueError, "Independent time authority"):
                validate_intake(self.root, self.policy, self.pin(), evidence, self.registry, self.expected,
                                self.now + dt.timedelta(seconds=120), self.db,
                                baseline={"records": []}, earliest=self.now, time_proof_hash="b" * 64,
                                deadline_ns=time.monotonic_ns() + 10**10, journal_head="0" * 64,
                                time_authority={"authoritySha256": hashlib.sha256(
                                    self.key["authorityIdentity"].encode()).hexdigest(), "keyIdSha256": "e" * 64})
        self.assertFalse(self.db.exists())
        context = dict(self.expected, earliestUtc=self.now.isoformat())
        head = journal_append(self.db, [("a", "b", "c")], [], context, time.monotonic_ns() + 10**10, "0" * 64)
        with self.assertRaisesRegex(ValueError, "checkpoint"):
            journal_append(self.db, [("d", "e", "f")], [], context, time.monotonic_ns() + 10**10, "0" * 64)
        self.assertEqual(len(known_receipts(self.db)), 1)
        self.assertNotEqual(head["sha256"], "0" * 64)

    def test_graph_is_complete(self):
        self.assertEqual(audit(self.root)["reachable"], 43)


if __name__ == "__main__":
    unittest.main()
