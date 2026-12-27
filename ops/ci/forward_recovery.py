"""Verify evidence for forward recovery. This command never deploys or authorizes.

The rehearsal receipt pin must come from a separately protected evidence channel.
Published scan evidence is fetched and authenticated from GitHub on each run.
"""
import argparse
import datetime as dt
import hashlib
import io
import json
from pathlib import Path
import re
import sys
import zipfile

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "go-campaign"))
from github_hosted_binding import GitHub, digest, timestamp  # noqa: E402
from release_authorization import parse  # noqa: E402
from verify_wp14_candidate import validate  # noqa: E402

REPOSITORY = "hruthik28/makerverse"
# Reviewed Git blob identities. Changes require an explicit review of the
# publication boundary before updating these pins.
PUBLICATION_SOURCES = {
    ".github/workflows/candidate.yml": "687a598bc8e653fa7d89df2cfdaf8f4348014a38",
    "ops/ci/verify-environment.py": "2d6f83d50ecb5984326bdcffafe2bfb0a03004ad",
    "ops/ci/scan-image.sh": "9177a1e20823f4827a4946b40a4e088a6f7ea791",
    "ops/ci/security_evidence.py": "caa47d6f4983b974608e4070e805df27bd0c9ec5",
    "ops/ci/candidate_evidence.py": "5afcc7ca3c602412b7c0a868c4fad752c7c15d5e",
}
CHECKS = {"isolatedRestore", "candidateCreateUpdateRestart", "recoveryReadExports",
          "dataIntegrity", "migrationCompatibility", "interruptedDeploymentRecovery",
          "cleanState", "populatedState", "businessWritesRejected", "backgroundJobsDisabled"}


def validate_receipt(raw, pin, candidate_commit, candidate_digest, recovery_commit, recovery_digest):
    if (not re.fullmatch(r"[0-9a-f]{64}", pin or "") or digest(raw) != pin
            or any(not re.fullmatch(r"[0-9a-f]{40}", c or "") for c in (candidate_commit, recovery_commit))
            or any(not re.fullmatch(r"sha256:[0-9a-f]{64}", d or "") for d in (candidate_digest, recovery_digest))):
        raise ValueError("Invalid independently pinned recovery identity")
    report = parse(raw)
    if (not isinstance(report, dict) or set(report) != {"schemaVersion", "mode", "recoveryMode", "candidate", "recovery",
                                                        "snapshotSha256", "checks"}
            or report["schemaVersion"] != 1 or report["mode"] != "forward" or report["recoveryMode"] != "read-only"
            or report["candidate"] != {"commit": candidate_commit, "digest": candidate_digest}
            or report["recovery"] != {"commit": recovery_commit, "digest": recovery_digest}
            or not re.fullmatch(r"[0-9a-f]{64}", report["snapshotSha256"])
            or not isinstance(report["checks"], dict) or set(report["checks"]) != CHECKS
            or any(value is not True for value in report["checks"].values())):
        raise ValueError("Incomplete or mismatched forward rehearsal")
    return report


def verify_publication_sources(api, commit):
    for path, expected in PUBLICATION_SOURCES.items():
        source = api.get("/contents/" + path + "?ref=" + commit)
        if source.get("type") != "file" or source.get("sha") != expected:
            raise ValueError("Unreviewed publication workflow or verifier")


def published_artifact(api, run_id, commit, image_digest, now=None):
    """Verify the authenticated hosted scan and manifest for an immutable image."""
    now = now or dt.datetime.now(dt.timezone.utc)
    if (not re.fullmatch(r"[1-9][0-9]*", str(run_id)) or not re.fullmatch(r"[0-9a-f]{40}", commit)
            or not re.fullmatch(r"sha256:[0-9a-f]{64}", image_digest)):
        raise ValueError("Invalid published identity")
    run = api.get("/actions/runs/" + str(run_id))
    attempt = run.get("run_attempt")
    if type(attempt) is not int or attempt < 1:
        raise ValueError("Invalid workflow attempt")
    run = api.get("/actions/runs/" + str(run_id) + "/attempts/" + str(attempt))
    workflow = api.get("/actions/workflows/candidate.yml")
    if (str(run["id"]) != str(run_id) or run["run_attempt"] != attempt
            or run["repository"]["full_name"] != REPOSITORY or run["head_repository"]["full_name"] != REPOSITORY
            or run["workflow_id"] != workflow["id"] or workflow["path"] != ".github/workflows/candidate.yml"
            or run["status"] != "completed" or run["conclusion"] != "success"):
        raise ValueError("Candidate workflow provenance mismatch")
    verify_publication_sources(api, commit)
    ancestry = api.get("/compare/" + commit + "...main")
    if ancestry["merge_base_commit"]["sha"] != commit or ancestry["status"] not in ("ahead", "identical"):
        raise ValueError("Published source is not on main")
    start, end = timestamp(run["run_started_at"]), timestamp(run["updated_at"])
    if start > end or end > now:
        raise ValueError("Invalid workflow interval")
    jobs = api.get("/actions/runs/" + str(run_id) + "/attempts/" + str(attempt) + "/jobs?per_page=100")
    if jobs["total_count"] != len(jobs["jobs"]) or any(
            j["status"] != "completed" or j["conclusion"] != "success" for j in jobs["jobs"]):
        raise ValueError("Incomplete candidate jobs")
    publish = [job for job in jobs["jobs"] if job.get("name") == "publish"]
    if len(publish) != 1 or not any(
            step.get("name") == "Verify protected environment" and step.get("conclusion") == "success"
            for step in publish[0].get("steps", [])):
        raise ValueError("Protected publication verification did not pass")
    listing = api.get("/actions/runs/" + str(run_id) + "/artifacts?per_page=100")
    if listing["total_count"] != len(listing["artifacts"]):
        raise ValueError("Incomplete candidate artifacts")
    matches = [a for a in listing["artifacts"] if a["name"] == "candidate-security-evidence"]
    if len(matches) != 1:
        raise ValueError("Ambiguous candidate evidence")
    item = matches[0]
    if (item["expired"] or not start <= timestamp(item["created_at"]) <= end
            or str(item["workflow_run"]["id"]) != str(run_id)
            or item["workflow_run"]["head_sha"] != commit
            or not re.fullmatch(r"sha256:[0-9a-f]{64}", item.get("digest", ""))):
        raise ValueError("Candidate evidence provenance mismatch")
    archive = api.archive(item["id"])
    if "sha256:" + digest(archive) != item["digest"]:
        raise ValueError("Candidate evidence archive digest mismatch")
    with zipfile.ZipFile(io.BytesIO(archive)) as z:
        entries = z.infolist()
        if (len(entries) != 2 or {e.filename for e in entries} != {"manifest.json", "image.json"}
                or any(e.file_size > 1024 * 1024 for e in entries)):
            raise ValueError("Unexpected candidate evidence inventory")
        manifest, scan = parse(z.read("manifest.json")), z.read("image.json")
    validate(run, jobs, manifest, scan, REPOSITORY, commit, image_digest)
    return {"commit": commit, "digest": image_digest, "runId": str(run_id),
            "runAttempt": attempt, "evidenceArchiveSha256": item["digest"]}


def main():
    p = argparse.ArgumentParser()
    for name in ("candidate-run", "candidate-commit", "candidate-digest", "recovery-run",
                 "recovery-commit", "recovery-digest", "receipt", "receipt-sha256"):
        p.add_argument("--" + name, required=True)
    args = p.parse_args()
    try:
        receipt = validate_receipt(Path(args.receipt).read_bytes(), args.receipt_sha256,
                                   args.candidate_commit, args.candidate_digest,
                                   args.recovery_commit, args.recovery_digest)
        api = GitHub()
        candidate = published_artifact(api, args.candidate_run, args.candidate_commit, args.candidate_digest)
        recovery = published_artifact(api, args.recovery_run, args.recovery_commit, args.recovery_digest)
    except (OSError, ValueError, TypeError, KeyError, zipfile.BadZipFile):
        raise SystemExit("Forward recovery evidence verification failed.") from None
    print(json.dumps({"status": "VERIFIED_EVIDENCE_ONLY", "mode": receipt["mode"], "recoveryMode": receipt["recoveryMode"],
                      "candidate": candidate, "recovery": recovery,
                      "snapshotSha256": receipt["snapshotSha256"],
                      "sameArtifact": args.candidate_digest == args.recovery_digest}, sort_keys=True))


if __name__ == "__main__":
    main()
