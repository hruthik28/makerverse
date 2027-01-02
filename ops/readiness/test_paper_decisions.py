"""Synthetic offline Paper decision fixtures. No real approvals are represented."""
import hashlib
import json
from pathlib import Path
import tempfile
import unittest

from paper_decisions import OWNER_GATES, validate_owner, validate_activation


class PaperDecisionTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.identity = dict(sourceIdentity="synthetic-source", registrySha256="a" * 64)

    def ref(self, name, value):
        data = json.dumps(value, sort_keys=True).encode()
        (self.root / name).write_bytes(data)
        return dict(path=name, sha256=hashlib.sha256(data).hexdigest())

    def test_owner_requires_every_bound_criterion(self):
        records = {g: dict(gate=g, artifacts=[dict(sha256="b" * 64)]) for g in OWNER_GATES}
        doc = dict(schemaVersion=1, kind="paper-readiness-disposition", disposition="SATISFIED",
                   authorityReference="synthetic-only", **self.identity, unresolvedConditions=[],
                   criteria=[dict(gate=g, recordId=g, artifactSha256="b" * 64, disposition="SATISFIED")
                             for g in sorted(OWNER_GATES)])
        def check():
            att = dict(authorityReference="synthetic-only", **self.identity, evidence=[self.ref("owner.json", doc)])
            validate_owner(self.root, att, records)
        check()
        doc["criteria"][0]["artifactSha256"] = "c" * 64
        with self.assertRaises(ValueError): check()
        doc["criteria"].pop()
        with self.assertRaises(ValueError): check()

    def test_activation_requires_exact_scope_and_separate_dependencies(self):
        scope = dict(environmentId="synthetic", sourceCommit="b" * 40, imageDigest="sha256:" + "c" * 64,
                     **self.identity, windowStart="2027-01-02T12:00:00Z", windowEnd="2027-01-02T13:00:00Z")
        trusted = {g: (dict(gate=g, **self.identity), dict(sha256="d" * 64))
                   for g in ("od07-owner", "rollback-target", "paper-owner")}
        link = lambda g: dict(recordId=g, recordSha256="d" * 64)
        doc = dict(schemaVersion=1, kind="paper-activation-scope", **scope, projectType="PAPER",
                   routes=["/api/v1/paper/workspace"], stopConditions="synthetic stop",
                   limitsReference=link("od07-owner"), rollbackReference=link("rollback-target"),
                   ownerDispositionReference=link("paper-owner"))
        def check():
            att = dict(**self.identity, intakeScope=self.ref("scope.json", scope),
                       evidence=[self.ref("activation.json", doc)])
            validate_activation(self.root, att, trusted)
        check()
        doc["environmentId"] = "wrong"
        with self.assertRaises(ValueError): check()
        doc["environmentId"] = "synthetic"
        doc["routes"] = ["/api/v1/admin"]
        with self.assertRaises(ValueError): check()
        doc["routes"] = ["/api/v1/paper/workspace"]
        del trusted["paper-owner"]
        with self.assertRaises(ValueError): check()


if __name__ == "__main__":
    unittest.main()
