import copy
import hashlib
import json
from pathlib import Path
import tempfile
import unittest

from verify_ingress_observations import read_document, validate


class IngressObservationTests(unittest.TestCase):
    def setUp(self):
        self.policy = dict(schemaVersion=1, environmentId="synthetic-target",
                           sourceCommit="a" * 40, imageDigest="sha256:" + "b" * 64,
                           trustedPeerCidrs=["192.0.2.0/24"],
                           expectedClients={name: "198.51.100.1" for name in
                                            ("baseline", "spoofed-header", "duplicate-header")})
        self.raw = json.dumps(self.policy, sort_keys=True).encode()
        self.pin = hashlib.sha256(self.raw).hexdigest()
        self.observations = {key: self.policy[key] for key in
                             ("schemaVersion", "environmentId", "sourceCommit", "imageDigest")}
        cases = []
        for index, name in enumerate(("baseline", "spoofed-header", "duplicate-header", "direct-access")):
            correlation = f"synthetic-{index}"
            direct = name == "direct-access"
            cases.append(dict(id=name, correlationId=correlation,
                              edgeRequestId=None if direct else correlation,
                              appRequestId=None if direct else correlation,
                              observedAt="2020-01-01T00:00:00Z", appObserved=not direct,
                              outcome="denied" if direct else "accepted",
                              peerIp=None if direct else "192.0.2.10",
                              canonicalHeaderCount=None if direct else 1,
                              canonicalClientIp=None if direct else "198.51.100.1"))
        self.observations["cases"] = cases

    def check(self, observations):
        return validate(self.raw, self.policy, observations, self.pin)

    def test_valid_structure_does_not_close_gate(self):
        self.assertEqual(self.check(self.observations),
                         dict(status="STRUCTURALLY_VALID", telemetryAuthenticated=False, gateClosed=False))

    def test_rejects_identity_header_peer_correlation_and_direct_bypass(self):
        changes = [(0, "peerIp", "203.0.113.1"), (1, "canonicalClientIp", "203.0.113.1"),
                   (2, "canonicalHeaderCount", 2), (2, "appRequestId", "different"),
                   (3, "appObserved", True), (3, "outcome", "accepted")]
        for index, field, value in changes:
            with self.subTest(field=field):
                observed = copy.deepcopy(self.observations)
                observed["cases"][index][field] = value
                with self.assertRaises(ValueError):
                    self.check(observed)
        observed = copy.deepcopy(self.observations)
        observed["imageDigest"] = "sha256:" + "c" * 64
        with self.assertRaises(ValueError):
            self.check(observed)

    def test_rejects_pin_mismatch_duplicate_cases_and_unrestricted_peers(self):
        with self.assertRaises(ValueError):
            validate(self.raw, self.policy, self.observations, "0" * 64)
        observed = copy.deepcopy(self.observations)
        observed["cases"][1] = observed["cases"][0]
        with self.assertRaises(ValueError):
            self.check(observed)
        self.policy["trustedPeerCidrs"] = ["0.0.0.0/0"]
        raw = json.dumps(self.policy).encode()
        with self.assertRaises(ValueError):
            validate(raw, self.policy, self.observations, hashlib.sha256(raw).hexdigest())

    def test_rejects_duplicate_json_and_oversized_input(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "input.json"
            for content in (b'{"x":1,"x":2}', b" " * 65537):
                path.write_bytes(content)
                with self.assertRaises(ValueError):
                    read_document(path)


if __name__ == "__main__":
    unittest.main()
