"""Read-only search for the Paper bytes pinned by the original manifest.

A matching Git blob establishes byte identity only. It cannot establish the
original execution custody or authorize a gate transition.
"""
import argparse
import hashlib
import json
from pathlib import Path
import re
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[2]
MANIFEST = "docs/evidence/paper-final-20261218/manifest.json"
MANIFEST_SHA256 = "8ae7e1c5a8030629289f465a83e1534fdc190b97deec17f5647bca7873f8208c"
SOURCE = "backend/src/test/java/com/makerverse/platform/projects/PaperProjectPersistencePostgresIntegrationTest.java"


def expected_hash(root):
    raw = (root / MANIFEST).read_bytes()
    if hashlib.sha256(raw).hexdigest() != MANIFEST_SHA256:
        raise ValueError("Original Paper manifest does not match its pin")
    value = json.loads(raw)["inspectedSourceSha256"][SOURCE]
    if not re.fullmatch(r"[0-9a-f]{64}", value):
        raise ValueError("Invalid historical SHA-256")
    return value


def scan_stream(stream, expected):
    if not re.fullmatch(r"[0-9a-f]{64}", expected):
        raise ValueError("Invalid expected SHA-256")
    counts, matches = {}, []
    while header := stream.readline():
        oid, kind, size = header.decode("ascii").strip().split()
        if not re.fullmatch(r"[0-9a-f]{40}|[0-9a-f]{64}", oid) or kind not in {"blob", "tree", "commit", "tag"}:
            raise ValueError("Invalid Git object header")
        remaining = int(size)
        if remaining < 0:
            raise ValueError("Invalid Git object size")
        counts[kind] = counts.get(kind, 0) + 1
        digest = hashlib.sha256()
        while remaining:
            block = stream.read(min(1024 * 1024, remaining))
            if not block:
                raise ValueError("Truncated Git object")
            if kind == "blob":
                digest.update(block)
            remaining -= len(block)
        if stream.read(1) != b"\n":
            raise ValueError("Invalid Git object framing")
        if kind == "blob" and digest.hexdigest() == expected:
            matches.append(oid)
    return counts, matches


def audit(root):
    expected = expected_hash(root)
    process = subprocess.Popen(["git", "cat-file", "--batch-all-objects", "--batch"],
                               cwd=root, stdout=subprocess.PIPE, stderr=subprocess.DEVNULL)
    try:
        counts, matches = scan_stream(process.stdout, expected)
        if process.wait() != 0:
            raise ValueError("Git object scan failed")
    finally:
        process.stdout.close()
        if process.poll() is None:
            process.kill()
            process.wait()
    associations = []
    for oid in matches:
        commits = subprocess.check_output(
            ["git", "log", "--all", "--format=%H", "--find-object=" + oid, "--", SOURCE],
            cwd=root, text=True).splitlines()
        for commit in commits:
            tree = subprocess.check_output(["git", "ls-tree", "-z", commit, "--", SOURCE], cwd=root)
            if tree and tree.split(b"\t", 1)[0].split()[-1].decode("ascii") == oid:
                associations.append(commit)
    registry = json.loads((root / "ops/readiness/requirements.json").read_text(encoding="utf8"))
    recorded = next(g["historicalSha256"] for g in registry["gates"] if g["id"] == "paper-history")
    return dict(manifestSha256=MANIFEST_SHA256, expectedSourceSha256=expected,
                registryMatchesManifest=recorded == expected, objectCounts=counts,
                matchingBlobCount=len(matches), reachablePathCommits=sorted(set(associations)),
                originalExecutionCustodyEstablished=False, gateAccepted=False)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--output", type=Path)
    args = parser.parse_args()
    report = audit(ROOT)
    report["observedUtc"] = __import__("datetime").datetime.now(__import__("datetime").timezone.utc).isoformat()
    result = json.dumps(report, indent=2, sort_keys=True) + "\n"
    if args.output:
        with args.output.open("x", encoding="utf8") as stream:
            stream.write(result)
    else:
        sys.stdout.write(result)


if __name__ == "__main__":
    main()
