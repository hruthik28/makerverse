"""Validate the blocker inventory against the governing acceptance registry."""
import argparse
import hashlib
import json
from pathlib import Path
import importlib.util

ROOT = Path(__file__).resolve().parents[2]


def load(path):
    def unique(pairs):
        out = {}
        for key, value in pairs:
            if key in out:
                raise ValueError("Duplicate field: " + key)
            out[key] = value
        return out
    return json.loads(path.read_text(encoding="utf-8-sig"), object_pairs_hook=unique)


def inventory(root=ROOT):
    registry = load(root / "ops/readiness/requirements.json")
    data = load(root / "ops/readiness/blockers.json")
    gates = {g["id"]: g for g in registry["gates"]
             if g["kind"] != "local" or g.get("implemented") is False
             or (registry.get("schemaVersion") == 3 and g["id"] in
                 ("paper-runtime", "shared-assistance-implementation", "shared-workflow-implementation"))}
    rows = data["blockers"]
    if len(rows) != len(gates) or {r["id"] for r in rows} != set(gates):
        raise ValueError("Missing or duplicate nonlocal gate")
    for row in rows:
        gate = gates[row["id"]]
        if row["kind"] != gate["kind"] or row["closure"] != gate["closure"]:
            raise ValueError("Registry mismatch: " + row["id"])
        if row["requirement"] != gate["requirement"] or row["dependsOn"] != gate.get("dependsOn", []):
            raise ValueError("Requirement or dependency mismatch: " + row["id"])
        if type(row["autonomousClosure"]) is not bool or row["applicability"] not in ("APPLICABLE", "NOT_APPLICABLE"):
            raise ValueError("Invalid closure classification: " + row["id"])
        if row["applicability"] == "NOT_APPLICABLE" and gate["kind"] != "applicability":
            raise ValueError("Unsupported applicability exclusion")
        for field in ("reason", "localAction", "authority", "evidence", "command"):
            if not isinstance(row.get(field), str) or not row[field].strip():
                raise ValueError("Missing " + field)
        for path in row["references"]:
            p = (root / path).resolve()
            if not p.is_relative_to(root.resolve()) or not p.is_file():
                raise ValueError("Invalid reference: " + path)
    return data


def with_evaluation(data, evaluation, root=ROOT):
    spec = importlib.util.spec_from_file_location("readiness_evaluate", root / "ops/readiness/evaluate.py")
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    registry = load(root / "ops/readiness/requirements.json")
    if (evaluation.get("sourceIdentity") != module.source_identity(root) or
            evaluation.get("registrySha256") != module.registry_identity(registry)):
        raise ValueError("Evaluation source or registry identity mismatch")
    results = {g["id"]: g for g in evaluation["gates"]}
    if len(results) != len(evaluation["gates"]) or set(results) != {g["id"] for g in registry["gates"]}:
        raise ValueError("Incomplete or duplicate evaluation gates")
    rows = []
    for row in data["blockers"]:
        result = results[row["id"]]
        if result["kind"] != row["kind"] or result["status"] not in module.STATES:
            raise ValueError("Invalid evaluator result")
        rows.append(dict(row, evaluatorStatus=result["status"], evaluatorDependencies=result["dependencies"]))
    return dict(data, blockers=rows, sourceIdentity=evaluation["sourceIdentity"],
                registrySha256=evaluation["registrySha256"], evaluatedAt=evaluation["evaluatedAt"])


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--output", type=Path)
    parser.add_argument("--evaluation", type=Path)
    args = parser.parse_args()
    data = inventory()
    if args.evaluation:
        data = with_evaluation(data, load(args.evaluation))
    text = json.dumps(data, indent=2) + "\n"
    if args.output:
        with args.output.open("x", encoding="utf-8") as stream:
            stream.write(text)
    else:
        print(text, end="")
