"""Fail closed when a release environment lacks the required GitHub protections."""
import json
import subprocess
import sys


def protected(environment, policies):
    branch = environment.get("deployment_branch_policy") or {}
    allowed = policies.get("branch_policies", [])
    return (branch.get("custom_branch_policies") is True
            and policies.get("total_count") == 1 and len(allowed) == 1
            and allowed[0].get("name") == "main" and allowed[0].get("type", "branch") == "branch")


def main():
    if len(sys.argv) != 3 or sys.argv[2] not in {"production", "candidate-publish"}:
        raise SystemExit("Expected repository and protected environment.")
    endpoint = "repos/" + sys.argv[1] + "/environments/" + sys.argv[2]
    try:
        from pathlib import Path
        root = Path(__file__).resolve().parents[2]
        sys.path.insert(0, str(root / 'ops/readiness'))
        from evaluate import load
        from governance import validate_governance
        policy = validate_governance(root, load(root / 'ops/readiness/requirements.json'))
        def read(path):
            result = subprocess.run(["gh", "api", path], check=True, capture_output=True, text=True)
            return json.loads(result.stdout)
        if not protected(read(endpoint), read(endpoint + "/deployment-branch-policies?per_page=100")):
            raise ValueError("Unprotected environment")
    except (OSError, subprocess.CalledProcessError, ValueError, KeyError):
        raise SystemExit("Owner governance and main-only environment policy must be configured.") from None
    print("Protected environment configuration verified.")


if __name__ == "__main__":
    main()
