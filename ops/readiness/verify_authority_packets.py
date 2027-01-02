"""Verify unsigned packet completeness and exact regeneration without target access."""
import argparse
import datetime as dt
import json
from pathlib import Path
import tempfile

from build_authority_packets import (ROOT, CONTRACTS, REGISTRY, build, digest, load,
                                     registry_identity, source_identity)
from evaluate import evaluate


def verify_manifest(directory):
    manifest = load(directory / "sha256-manifest.json")
    actual = {p.relative_to(directory).as_posix(): digest(p)
              for p in directory.rglob("*") if p.is_file() and p != directory / "sha256-manifest.json"}
    if manifest != actual:
        raise ValueError("Packet manifest inventory or digest mismatch")
    return len(actual)


def verify(directory):
    count = verify_manifest(directory)
    registry = load(ROOT / REGISTRY)
    contracts = load(ROOT / CONTRACTS)["contracts"]
    packet = load(directory / "requests.json")
    requests = packet["requests"]
    expected = {(role, gid, kind) for gid, contract in contracts.items()
                for kind, roles in contract["roles"].items() for role in roles}
    actual = {(r["role"], r["gate"], r["kind"]) for r in requests if r["gate"] is not None}
    if actual != expected or len({r["requestId"] for r in requests}) != len(requests):
        raise ValueError("Authority contract coverage mismatch")
    results = evaluate(ROOT, registry, load(ROOT / "ops/readiness/evidence.json"),
                       source_identity(), dt.datetime.now(dt.timezone.utc))
    statuses = {r["id"]: r["status"] for r in results}
    tracker = load(directory / "gate-tracker.json")
    if (len(tracker) != len(statuses) or {r["gate"]: r["status"] for r in tracker} != statuses
            or packet["registrySha256"] != registry_identity(registry)):
        raise ValueError("Evaluator or registry differs from packet baseline")
    with tempfile.TemporaryDirectory() as temp:
        regenerated = Path(temp) / "packets"
        build(ROOT, regenerated)
        if verify_manifest(regenerated) != count:
            raise ValueError("Regenerated packet inventory differs")
        if (directory / "sha256-manifest.json").read_bytes() != (regenerated / "sha256-manifest.json").read_bytes():
            raise ValueError("Packet content differs from reviewed generator")
    return dict(status="PASS_LOCAL", gates=len(statuses), requests=len(requests),
                authorityContracts=len(contracts), files=count, releaseAuthorized=False)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--directory", type=Path, required=True)
    args = parser.parse_args()
    try:
        print(json.dumps(verify(args.directory.resolve()), sort_keys=True))
    except (ValueError, KeyError, OSError, TypeError) as error:
        print("REJECTED:", error)
        raise SystemExit(1)
