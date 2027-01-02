import datetime as dt
import hashlib
import json
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

from intake_authority import (validate_intake, validate_scope,
                              validate_supplement, validate_target_binding, write_rejection_report)
from evaluate import ROOT
from receipt_journal import append_receipt, known_receipts
import sqlite3
from contextlib import closing
import time


class IntakeTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.now = dt.datetime(2027, 1, 2, 12, tzinfo=dt.timezone.utc)
        self.expected = dict(sourceIdentity="source-set-sha256:" + "1" * 64,
                             registrySha256="2" * 64, environmentId="test-target",
                             sourceCommit="3" * 40, imageDigest="sha256:" + "4" * 64)
        self.scope = dict(schemaVersion=1, recordId="decision", gate="visual-owner", kind="owner",
                          **self.expected, windowStart="2027-01-02T11:00:00Z",
                          windowEnd="2027-01-02T13:00:00Z", nonce="5" * 32)
        self.record = dict(id="decision", gate="visual-owner", kind="owner",
                           sourceIdentity=self.expected["sourceIdentity"],
                           registrySha256=self.expected["registrySha256"],
                           environmentKind="target", environmentId="test-target",
                           verifiedAt="2027-01-02T11:30:00Z", expiresAt="2027-01-02T14:00:00Z")
        self.save_scope()

    def save_scope(self):
        data = json.dumps(self.scope).encode()
        (self.root / "scope.json").write_bytes(data)
        self.record["intakeScope"] = dict(path="scope.json", sha256=hashlib.sha256(data).hexdigest())

    def test_rejection_audit_is_private_hash_bound_and_never_overwrites(self):
        bundle = self.root / "submitted.json"
        bundle.write_text(json.dumps({"records": [{"id": "untrusted-personal-value"}]}), encoding="utf8")
        report = self.root / "rejection.json"
        write_rejection_report(report, bundle.name, ValueError("Invalid authority signature"), root=self.root)
        content = report.read_text(encoding="utf8")
        value = json.loads(content)
        self.assertEqual(value["status"], "REJECTED")
        self.assertEqual(value["reason"], "INVALID_SIGNATURE")
        self.assertEqual(value["submittedBundleSha256"], hashlib.sha256(bundle.read_bytes()).hexdigest())
        self.assertEqual(len(value["submittedSummarySha256"]), 1)
        self.assertNotIn("untrusted-personal-value", content)
        with self.assertRaises(FileExistsError):
            write_rejection_report(report, bundle.name, ValueError("other"), root=self.root)
        self.assertEqual(content, report.read_text(encoding="utf8"))

    def test_rejection_audit_handles_missing_bundle_and_committed_journal(self):
        report = self.root / "output-failure.json"
        write_rejection_report(report, "../outside.json", OSError("private path"),
                               journal_committed=True, root=self.root)
        value = json.loads(report.read_text(encoding="utf8"))
        self.assertEqual(value["status"], "OUTPUT_FAILED_AFTER_JOURNAL_COMMIT")
        self.assertIsNone(value["submittedBundleSha256"])
        self.assertEqual(value["submittedSummarySha256"], [])
        self.assertNotIn("private path", report.read_text(encoding="utf8"))

    def test_both_managed_pin_checks_report_the_same_rejection(self):
        for index, message in enumerate(("Independent managed trust pin mismatch",
                                         "Independent managed pin mismatch")):
            report = self.root / f"pin-rejection-{index}.json"
            write_rejection_report(report, "absent.json", ValueError(message), root=self.root)
            value = json.loads(report.read_text(encoding="utf8"))
            self.assertEqual(value["status"], "REJECTED")
            self.assertEqual(value["reason"], "TRUST_PIN_MISMATCH")

    def test_cli_rejection_does_not_create_journal_or_success_report(self):
        import subprocess
        import sys
        journal = self.root / "journal.sqlite"
        output = self.root / "accepted.json"
        rejection = self.root / "rejected.json"
        command = [sys.executable, "-B", str(ROOT / "ops/readiness/intake_authority.py"),
                   "--trust-policy", "unused", "--trust-sha256", "0" * 64,
                   "--evidence", "ops/readiness/nonexistent-fixture.json",
                   "--baseline-evidence", "unused", "--time-proof", "unused",
                   "--environment-id", "synthetic", "--source-commit", "invalid",
                   "--image-digest", "invalid", "--receipt-db", str(journal),
                   "--journal-head", "0" * 64, "--output", str(output),
                   "--rejection-report", str(rejection)]
        result = subprocess.run(command, capture_output=True, text=True, timeout=15)
        self.assertNotEqual(result.returncode, 0)
        self.assertEqual(json.loads(rejection.read_text())["status"], "REJECTED")
        self.assertFalse(journal.exists())
        self.assertFalse(output.exists())

    def test_rejects_changed_scope_wrong_candidate_and_expiry(self):
        validate_scope(self.root, self.record, self.expected, self.now)
        (self.root / "scope.json").write_text("{}")
        with self.assertRaises(ValueError):
            validate_scope(self.root, self.record, self.expected, self.now)
        self.save_scope()
        with self.assertRaises(ValueError):
            validate_scope(self.root, self.record, {**self.expected, "sourceCommit": "6" * 40}, self.now)
        self.record["expiresAt"] = "2027-01-02T11:59:00Z"
        with self.assertRaises(ValueError):
            validate_scope(self.root, self.record, self.expected, self.now)

    def test_authorization_must_precede_and_cover_window(self):
        self.record["kind"] = self.scope["kind"] = "authorization"
        self.save_scope()
        with self.assertRaises(ValueError):
            validate_scope(self.root, self.record, self.expected, self.now)
        self.record["verifiedAt"] = "2027-01-02T10:00:00Z"
        validate_scope(self.root, self.record, self.expected, self.now)
        self.record["expiresAt"] = "2027-01-02T12:30:00Z"
        with self.assertRaises(ValueError):
            validate_scope(self.root, self.record, self.expected, self.now)

    def test_receipts_are_atomic_and_replay_is_rejected(self):
        db = self.root / "receipts.sqlite"
        context = dict(self.expected, earliestUtc=self.now.isoformat())
        def append(rows):
            head = "0" * 64
            if db.exists():
                from receipt_journal import read_chain
                with closing(sqlite3.connect(db)) as connection:
                    head, _ = read_chain(connection)
            return append_receipt(db, rows, [], context, time.monotonic_ns() + 10**10, head)
        append([("id1", "hash1", "nonce1")])
        with self.assertRaises(ValueError):
            append([("id2", "hash2", "nonce2"), ("id3", "hash3", "nonce1")])
        self.assertNotIn(("id2", "hash2"), known_receipts(db))
        append([("id2", "hash2", "nonce2")])
        with self.assertRaises(ValueError):
            append([("id1", "hash1", "nonce1")])

    def test_untrusted_input_never_creates_receipt(self):
        db = self.root / "receipts.sqlite"
        with patch("intake_authority.trusted_records", side_effect=ValueError("untrusted")):
            with self.assertRaises(ValueError):
                validate_intake(self.root, "policy", "pin", {"records": []},
                                {"gates": []}, self.expected, self.now, db,
                                baseline={"records": []}, earliest=self.now,
                                time_proof_hash="0" * 64, deadline_ns=time.monotonic_ns() + 10**10)
        self.assertFalse(db.exists())

    def test_missing_scope_and_wrong_target_identity_are_rejected(self):
        del self.record["intakeScope"]
        with self.assertRaises(ValueError):
            validate_scope(self.root, self.record, self.expected, self.now)
        data = json.dumps(dict(attachments=[dict(role="target-identity", path="identity.json", sha256="0" * 64)])).encode()
        (self.root / "submission.json").write_bytes(data)
        self.record["evidence"] = [dict(path="submission.json", sha256=hashlib.sha256(data).hexdigest())]
        with self.assertRaises(ValueError):
            validate_target_binding(self.root, self.record, {"kind": "target"}, self.scope, self.expected)

    def test_supplement_requires_complete_hash_bound_observations(self):
        operations = {"acceptance-ssl": {"kinds": ["authorization"], "authorizationChecks": ["recovery"]}}
        self.record.update(gate="acceptance-ssl", kind="authorization", authorizedAction="acceptance-ssl")
        raw = self.root / "recovery.txt"
        raw.write_text("synthetic fixture")
        check = dict(name="recovery", observedAt="2027-01-02T11:00:00Z",
                     path=raw.name, sha256=hashlib.sha256(raw.read_bytes()).hexdigest(), result="PASS")
        document = dict(schemaVersion=1, gate="acceptance-ssl", kind="authorization",
                        scopeSha256=self.record["intakeScope"]["sha256"],
                        authorizationReference=None, checks=[check])
        def save():
            path = self.root / "supplement.json"
            path.write_text(json.dumps(document))
            self.record["evidence"] = [dict(path=path.name, sha256=hashlib.sha256(path.read_bytes()).hexdigest())]
        save()
        validate_supplement(self.root, self.record, self.scope, operations, {})
        raw.write_text("tampered")
        with self.assertRaises(ValueError):
            validate_supplement(self.root, self.record, self.scope, operations, {})
        document["checks"] = []
        save()
        with self.assertRaises(ValueError):
            validate_supplement(self.root, self.record, self.scope, operations, {})

    def test_authority_requests_map_to_real_gates_and_paper_dependencies(self):
        registry = json.loads((ROOT / "ops/readiness/requirements.json").read_text())
        gates = {g["id"]: g for g in registry["gates"]}
        operations = json.loads((ROOT / "ops/readiness/supplemental-authorities.json").read_text())["operations"]
        requests = json.loads((ROOT / "docs/closure/external-closure-requests-20270101.json").read_text())["requests"]
        self.assertTrue(all(r["gate"] in gates or r["gate"] in operations for r in requests))
        self.assertTrue(all(g in gates for op in operations.values() for g in op["gates"]))
        self.assertIn("paper-history", gates["paper-owner"]["dependsOn"])
        for gate in ("paper-owner", "resource-policy-comparison", "proxy-target", "clock-target",
                     "recovery-target", "security-target", "cursor-target", "rollback-target"):
            self.assertIn(gate, gates["paper-activation"]["dependsOn"])


if __name__ == "__main__":
    unittest.main()
