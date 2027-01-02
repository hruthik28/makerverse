"""Offline Paper decision validation. Does not enable runtime or execute operations."""
from evaluate import load_verified, safe, timestamp

OWNER_GATES = {
    "paper-four-families-dimensions-and-topology", "paper-cuts-folds-labels-and-instructions",
    "paper-sheet-fit-and-estimates", "paper-pdf-and-svg-zip", "paper-save-and-canonical-identity",
    "paper-persistence-and-security", "paper-history", "cursor-target", "security-target",
    "proxy-target", "clock-target", "recovery-target", "resource-policy-comparison",
}
ROUTES = {
    "/api/v1/projects", "/api/v1/projects/{projectId}/configuration",
    "/api/v1/paper/workspace", "/api/v1/paper/workspace/assess", "/api/v1/paper/workspace/derive",
    "/api/v1/paper/workspace/projects/{projectId}",
    "/api/v1/paper/workspace/projects/{projectId}/export/{format}",
    "/api/v1/paper/workspace/projects/{projectId}/canvas-v2/revisions",
    "/api/v1/paper/workspace/projects/{projectId}/canvas-v2/revisions/{version}",
    "/api/v1/paper/workspace/projects/{projectId}/canvas-v2/revisions/{version}/export/{format}",
}


def validate_owner(root, attestation, records):
    if len(attestation["evidence"]) != 1:
        raise ValueError("One Paper readiness disposition required")
    ref = attestation["evidence"][0]
    doc = load_verified(safe(root, ref["path"]), ref["sha256"])
    if (set(doc) != {"schemaVersion", "kind", "disposition", "authorityReference", "sourceIdentity",
                     "registrySha256", "criteria", "unresolvedConditions"}
            or type(doc["schemaVersion"]) is not int or doc["schemaVersion"] != 1
            or doc["kind"] != "paper-readiness-disposition" or doc["disposition"] != "SATISFIED"
            or doc["authorityReference"] != attestation["authorityReference"]
            or doc["sourceIdentity"] != attestation["sourceIdentity"]
            or doc["registrySha256"] != attestation["registrySha256"]
            or doc["unresolvedConditions"] != []):
        raise ValueError("Paper readiness disposition mismatch")
    criteria = doc["criteria"]
    if not isinstance(criteria, list) or len(criteria) != len(OWNER_GATES) or {c["gate"] for c in criteria} != OWNER_GATES:
        raise ValueError("Complete Paper criterion review required")
    for criterion in criteria:
        if set(criterion) != {"gate", "recordId", "artifactSha256", "disposition"} or criterion["disposition"] != "SATISFIED":
            raise ValueError("Invalid Paper criterion disposition")
        record = records.get(criterion["recordId"])
        if (not record or record["gate"] != criterion["gate"] or
                criterion["artifactSha256"] not in {a["sha256"] for a in record["artifacts"]}):
            raise ValueError("Paper criterion evidence not bound to gate record")


def validate_activation(root, attestation, trusted):
    if len(attestation["evidence"]) != 1 or "intakeScope" not in attestation:
        raise ValueError("Scoped Paper activation authorization required")
    ref = attestation["evidence"][0]
    doc = load_verified(safe(root, ref["path"]), ref["sha256"])
    scope_ref = attestation["intakeScope"]
    scope = load_verified(safe(root, scope_ref["path"]), scope_ref["sha256"])
    fields = {"schemaVersion", "kind", "environmentId", "sourceIdentity", "registrySha256",
              "sourceCommit", "imageDigest", "windowStart", "windowEnd", "projectType", "routes", "limitsReference",
              "rollbackReference", "ownerDispositionReference", "stopConditions"}
    if (set(doc) != fields or type(doc["schemaVersion"]) is not int or doc["schemaVersion"] != 1
            or doc["kind"] != "paper-activation-scope" or doc["projectType"] != "PAPER" or
            any(doc[k] != scope[k] for k in ("environmentId", "sourceIdentity", "registrySha256",
                                             "sourceCommit", "imageDigest"))
            or any(timestamp(doc[k]) != timestamp(scope[k]) for k in ("windowStart", "windowEnd"))
            or not isinstance(doc["routes"], list) or not doc["routes"]
            or len(set(doc["routes"])) != len(doc["routes"]) or not set(doc["routes"]) <= ROUTES
            or not isinstance(doc["stopConditions"], str) or not doc["stopConditions"].strip()):
        raise ValueError("Paper activation scope mismatch")
    for field, gate in (("limitsReference", "od07-owner"), ("rollbackReference", "rollback-target"),
                        ("ownerDispositionReference", "paper-owner")):
        entry = doc[field]
        if not isinstance(entry, dict) or set(entry) != {"recordId", "recordSha256"} or entry["recordId"] not in trusted:
            raise ValueError("Paper activation dependency receipt required")
        record, metadata = trusted[entry["recordId"]]
        if (record["gate"] != gate or metadata["sha256"] != entry["recordSha256"]
                or record["sourceIdentity"] != attestation["sourceIdentity"]
                or record["registrySha256"] != attestation["registrySha256"]):
            raise ValueError("Paper activation dependency mismatch")
