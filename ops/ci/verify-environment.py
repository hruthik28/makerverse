"""Fail closed when a release environment lacks the required GitHub protections."""
import json
import subprocess
import sys


def protected(environment, policies):
    reviewers = any(rule.get("type") == "required_reviewers"
                    and rule.get("reviewers") and rule.get("prevent_self_review") is True
                    for rule in environment.get("protection_rules", []))
    branch = environment.get("deployment_branch_policy") or {}
    allowed = policies.get("branch_policies", [])
    return (reviewers and branch.get("custom_branch_policies") is True
            and policies.get("total_count") == 1 and len(allowed) == 1
            and allowed[0].get("name") == "main" and allowed[0].get("type", "branch") == "branch")


def main():
    if len(sys.argv) != 3 or sys.argv[2] not in {"production", "candidate-publish"}:
        raise SystemExit("Expected repository and protected environment.")
    endpoint = "repos/" + sys.argv[1] + "/environments/" + sys.argv[2]
    try:
        def read(path):
            result = subprocess.run(["gh", "api", path], check=True, capture_output=True, text=True)
            return json.loads(result.stdout)
        if not protected(read(endpoint), read(endpoint + "/deployment-branch-policies?per_page=100")):
            raise ValueError("Unprotected environment")
    except (OSError, subprocess.CalledProcessError, ValueError, KeyError):
        raise SystemExit("Required reviewers, self-review prevention and main-only branch policy must be configured.") from None
    print("Protected environment configuration verified.")


if __name__ == "__main__":
    main()
