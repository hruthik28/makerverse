"""Locate the pinned Paper source in local Git trees without publishing source."""
import argparse
import hashlib
import json
from pathlib import Path
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / 'ops/ci'))
from audit_paper_git_objects import expected_hash, SOURCE


def git(*args):
    return subprocess.check_output(['git', *args], cwd=ROOT)


def matching_blob(tree, expected):
    entry = git('ls-tree', '-rz', tree, '--', SOURCE)
    if not entry:
        return None
    metadata, path = entry.rstrip(b'\0').split(b'\t', 1)
    _, kind, oid = metadata.decode().split()
    if kind != 'blob' or path.decode() != SOURCE:
        return None
    return oid if hashlib.sha256(git('cat-file', 'blob', oid)).hexdigest() == expected else None


def audit():
    expected = expected_hash(ROOT)
    refs = git('for-each-ref', '--format=%(objecttype) %(objectname)').decode().splitlines()
    trees = [line.split()[1] for line in refs if line.startswith('tree ')]
    commits = git('rev-list', '--all').decode().splitlines()
    matches = [(tree, matching_blob(tree, expected)) for tree in trees]
    blobs = sorted({blob for _, blob in matches if blob})
    associated = [commit for commit in commits if matching_blob(commit, expected)]
    return dict(schemaVersion=1, expectedSha256=expected, originalPath=SOURCE,
                matchingBlobCount=len(blobs), matchingLocalTreeReferences=sum(bool(blob) for _, blob in matches),
                commitsContainingBlob=associated, executionCustodyEstablished=False,
                localCommitAvailabilityEstablished=bool(associated),
                hostedAvailabilityEstablished=False)


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('--output', type=Path, required=True)
    args = parser.parse_args()
    result = audit()
    args.output.write_bytes((json.dumps(result, indent=2) + '\n').encode())
