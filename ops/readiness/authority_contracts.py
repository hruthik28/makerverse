"""Static authority contracts and release graph audit. No target connections."""
from evaluate import ROOT, load
from target_submission import REQUIRED


def check_role(record, policy, contracts, required_role=None):
    contract = contracts.get(record["gate"])
    if not contract or record["kind"] not in contract["roles"]:
        raise ValueError("No authority contract for record")
    keys = [k for k in policy["keys"] if k["keyId"] == record["keyId"]]
    roles = set(contract["roles"][record["kind"]])
    if required_role:
        if required_role not in roles:
            raise ValueError("Role outside authority contract")
        roles = {required_role}
    if (len(keys) != 1 or not isinstance(keys[0].get("roles"), list)
            or not set(keys[0]["roles"]) & roles):
        raise ValueError("Signer lacks independently approved authority role")


def audit(root=ROOT):
    registry = load(root / "ops/readiness/requirements.json")
    supplemental = load(root / "ops/readiness/supplemental-authorities.json")["operations"]
    contracts = load(root / "ops/readiness/authority-contracts.json")["contracts"]
    gates = {g["id"]: g for g in registry["gates"]}
    if len(gates) != 43 or len(gates) != len(registry["gates"]):
        raise ValueError("Expected 43 distinct gates")
    visited, active = set(), set()
    def visit(gid):
        if gid in active or gid not in gates:
            raise ValueError("Cyclic or missing dependency: " + gid)
        if gid in visited:
            return
        active.add(gid)
        for dependency in gates[gid].get("dependsOn", []):
            visit(dependency)
        active.remove(gid)
        visited.add(gid)
    visit("release")
    if visited != set(gates):
        raise ValueError("Unreachable release gates")
    authority = {k for k, g in gates.items() if g["kind"] in
                 ("owner", "target", "authorization", "provenance")}
    if set(contracts) != authority | set(supplemental) | {"intake-time-authority"}:
        raise ValueError("Authority contract inventory mismatch")
    for gid in authority:
        contract, kind = contracts[gid], gates[gid]["kind"]
        expected = "owner" if kind == "provenance" else kind
        if contract["kind"] != expected:
            raise ValueError("Authority kind mismatch: " + gid)
        if kind == "target" and (set(contract["roles"]) != {"target", "authorization"}
                                 or set(contract["requiredChecks"]) != REQUIRED[gid]):
            raise ValueError("Target contract mismatch: " + gid)
    for gid, op in supplemental.items():
        contract = contracts[gid]
        if (contract["affectedGates"] != op["gates"] or not set(op["gates"]) <= set(gates)
                or set(contract["roles"]) != set(op["kinds"])):
            raise ValueError("Supplemental contract mismatch: " + gid)
    for gid, dependencies in {
        "paper-owner": {"paper-history", "cursor-target", "security-target", "proxy-target",
                        "clock-target", "recovery-target", "resource-policy-comparison"},
        "paper-activation": {"paper-owner", "cursor-target", "security-target", "proxy-target",
                             "clock-target", "recovery-target", "deployment-configuration",
                             "migration-target", "rollback-target", "resource-policy-comparison"},
        "resource-policy-comparison": {"resource-target", "od07-owner"},
    }.items():
        if not dependencies <= set(gates[gid].get("dependsOn", [])):
            raise ValueError("Missing mandatory prerequisite: " + gid)
    return {"gates": len(gates), "reachable": len(visited), "authorityContracts": len(contracts),
            "supplementalOperations": len(supplemental)}


if __name__ == "__main__":
    import json
    print(json.dumps(audit(), sort_keys=True))
