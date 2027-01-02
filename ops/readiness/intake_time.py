"""Challenge-bound independent time proof. No local wall-clock fallback."""
import datetime as dt
import time

from evaluate import ROOT, load, load_verified, read_managed_trust_pin, timestamp, verify_signature
from authority_contracts import check_role
from receipt_journal import canonical, hash_bytes

MAX_CHALLENGE_SECONDS = 120
MAX_PROOF_UNCERTAINTY_SECONDS = 2


def trusted_bounds(policy_path, pin, proof_path, challenge, started_ns, expected, monotonic_ns=time.monotonic_ns):
    if read_managed_trust_pin() != pin:
        raise ValueError("Independent managed pin mismatch")
    policy = load_verified(policy_path, pin)
    proof = load(proof_path)
    fields = {"id", "gate", "kind", "authorityIdentity", "keyId", "signature", "challenge",
              "earliestUtc", "latestUtc", "sourceIdentity", "registrySha256", "environmentId",
              "sourceCommit", "imageDigest"}
    if (set(proof) != fields or proof["gate"] != "intake-time-authority" or proof["kind"] != "authorization"
            or proof["challenge"] != challenge or any(proof[k] != v for k, v in expected.items())):
        raise ValueError("Time proof scope or challenge mismatch")
    keys = [k for k in policy["keys"] if k["keyId"] == proof["keyId"]]
    if len(keys) != 1:
        raise ValueError("Untrusted time authority")
    verify_signature(proof, keys[0])
    check_role(proof, policy, load(ROOT / "ops/readiness/authority-contracts.json")["contracts"])
    elapsed = (monotonic_ns() - started_ns) / 1_000_000_000
    earliest, latest = timestamp(proof["earliestUtc"]), timestamp(proof["latestUtc"])
    if (not 0 <= elapsed <= MAX_CHALLENGE_SECONDS or latest < earliest
            or (latest - earliest).total_seconds() > MAX_PROOF_UNCERTAINTY_SECONDS):
        raise ValueError("Time uncertainty or challenge age exceeded")
    return {"earliest": earliest, "latest": latest + dt.timedelta(seconds=MAX_CHALLENGE_SECONDS),
            "deadlineNs": started_ns + MAX_CHALLENGE_SECONDS * 1_000_000_000,
            "authoritySha256": hash_bytes(proof["authorityIdentity"].encode("utf-8")),
            "keyIdSha256": hash_bytes(proof["keyId"].encode("utf-8")),
            "proofSha256": hash_bytes(canonical(proof))}
