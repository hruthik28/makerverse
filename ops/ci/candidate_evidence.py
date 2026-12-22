"""Bind sanitized image scan evidence to the exact candidate image and commit."""
import argparse
import hashlib
import json
from pathlib import Path
import re


def validate(evidence, image_id, commit, revision):
    if (not re.fullmatch(r"[0-9a-f]{40}", commit) or revision != commit
            or not re.fullmatch(r"sha256:[0-9a-f]{64}", image_id)
            or evidence.get("imageId") != image_id or evidence.get("status") != "PASSED"
            or evidence.get("runtimeJarConsistency") != "PASSED"
            or not re.fullmatch(r"[0-9a-f]{64}", evidence.get("sbomSha256", ""))
            or evidence.get("findings") != []):
        raise ValueError("Candidate and successful scan evidence do not match")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("evidence", type=Path)
    parser.add_argument("image_id")
    parser.add_argument("commit")
    parser.add_argument("revision")
    parser.add_argument("--published", default="")
    parser.add_argument("--repository", default="")
    parser.add_argument("--output", type=Path)
    args = parser.parse_args()
    try:
        raw = args.evidence.read_bytes()
        evidence = json.loads(raw)
        validate(evidence, args.image_id, args.commit, args.revision)
        if args.output:
            repository = args.repository.lower()
            if (not re.fullmatch(r"[a-z0-9_.-]+/[a-z0-9_.-]+", repository)
                    or not re.fullmatch(r"ghcr\.io/" + re.escape(repository) + r"@sha256:[0-9a-f]{64}", args.published)):
                raise ValueError("Invalid published image identity")
            document = {
                "sourceCommit": args.commit, "publishedImage": args.published,
                "localImageId": args.image_id, "sbomSha256": evidence["sbomSha256"],
                "scanEvidenceSha256": hashlib.sha256(raw).hexdigest(),
            }
            args.output.write_text(json.dumps(document, indent=2, sort_keys=True) + "\n", encoding="utf-8")
    except (OSError, ValueError, TypeError, KeyError):
        raise SystemExit("Candidate evidence validation failed.") from None


if __name__ == "__main__":
    main()
