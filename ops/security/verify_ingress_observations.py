"""Check redacted ingress observations offline. Does not authenticate telemetry."""
import argparse
import datetime as dt
import hashlib
import ipaddress
import json
from pathlib import Path
import re

CASES = {"baseline", "spoofed-header", "duplicate-header", "direct-access"}


def unique(pairs):
    result = {}
    for key, value in pairs:
        if key in result:
            raise ValueError("Duplicate field")
        result[key] = value
    return result


def read_document(path):
    with Path(path).open("rb") as stream:
        data = stream.read(65537)
    if len(data) > 65536:
        raise ValueError("Document too large")
    return data, json.loads(data.decode("utf-8"), object_pairs_hook=unique,
                            parse_constant=lambda _: (_ for _ in ()).throw(ValueError("Invalid number")))


def exact(obj, fields):
    if not isinstance(obj, dict) or set(obj) != set(fields):
        raise ValueError("Unexpected fields")


def validate(policy_bytes, policy, observations, policy_pin):
    if not re.fullmatch(r"[0-9a-f]{64}", policy_pin) or hashlib.sha256(policy_bytes).hexdigest() != policy_pin:
        raise ValueError("Policy pin mismatch")
    exact(policy, ("schemaVersion", "environmentId", "sourceCommit", "imageDigest", "trustedPeerCidrs", "expectedClients"))
    exact(observations, ("schemaVersion", "environmentId", "sourceCommit", "imageDigest", "cases"))
    if (type(policy["schemaVersion"]) is not int or policy["schemaVersion"] != 1
            or type(observations["schemaVersion"]) is not int or observations["schemaVersion"] != 1):
        raise ValueError("Unsupported schema")
    for key in ("environmentId", "sourceCommit", "imageDigest"):
        if not isinstance(policy[key], str) or observations[key] != policy[key]:
            raise ValueError("Target identity mismatch")
    if (not re.fullmatch(r"[A-Za-z0-9][A-Za-z0-9._/-]{0,127}", policy["environmentId"])
            or not re.fullmatch(r"[0-9a-f]{40}", policy["sourceCommit"])
            or not re.fullmatch(r"sha256:[0-9a-f]{64}", policy["imageDigest"])):
        raise ValueError("Invalid target identity")
    if not isinstance(policy["trustedPeerCidrs"], list) or not policy["trustedPeerCidrs"]:
        raise ValueError("Trusted peers required")
    if not all(isinstance(value, str) for value in policy["trustedPeerCidrs"]):
        raise ValueError("Invalid peer network")
    networks = [ipaddress.ip_network(value, strict=True) for value in policy["trustedPeerCidrs"]]
    if any(network.prefixlen == 0 for network in networks):
        raise ValueError("Unrestricted trusted peers prohibited")
    exact(policy["expectedClients"], CASES - {"direct-access"})
    if not all(isinstance(value, str) for value in policy["expectedClients"].values()):
        raise ValueError("Invalid expected client")
    clients = {key: ipaddress.ip_address(value) for key, value in policy["expectedClients"].items()}
    if not isinstance(observations["cases"], list) or len(observations["cases"]) != len(CASES):
        raise ValueError("Incomplete cases")
    seen, correlations = set(), set()
    for case in observations["cases"]:
        exact(case, ("id", "correlationId", "edgeRequestId", "appRequestId", "observedAt", "appObserved", "outcome",
                     "peerIp", "canonicalHeaderCount", "canonicalClientIp"))
        name, correlation = case["id"], case["correlationId"]
        if name not in CASES or name in seen or not isinstance(correlation, str) or not re.fullmatch(
                r"[A-Za-z0-9_-]{8,128}", correlation) or correlation in correlations:
            raise ValueError("Invalid or duplicate case")
        seen.add(name)
        correlations.add(correlation)
        if not isinstance(case["observedAt"], str):
            raise ValueError("Invalid observation time")
        stamp = dt.datetime.fromisoformat(case["observedAt"].replace("Z", "+00:00"))
        if stamp.tzinfo is None or stamp > dt.datetime.now(dt.timezone.utc):
            raise ValueError("Invalid observation time")
        if name == "direct-access":
            if (case["appObserved"] is not False or case["outcome"] not in ("denied", "unreachable")
                    or case["appRequestId"] is not None or case["edgeRequestId"] not in (None, correlation)
                    or any(case[k] is not None for k in ("peerIp", "canonicalHeaderCount", "canonicalClientIp"))):
                raise ValueError("Direct access was not denied")
        else:
            if not isinstance(case["peerIp"], str) or not isinstance(case["canonicalClientIp"], str):
                raise ValueError("Invalid observed address")
            peer = ipaddress.ip_address(case["peerIp"])
            if (case["appObserved"] is not True or case["outcome"] != "accepted"
                    or case["edgeRequestId"] != correlation or case["appRequestId"] != correlation
                    or not any(peer in network for network in networks)
                    or type(case["canonicalHeaderCount"]) is not int or case["canonicalHeaderCount"] != 1
                    or ipaddress.ip_address(case["canonicalClientIp"]) != clients[name]):
                raise ValueError("Ingress observation mismatch")
    if seen != CASES:
        raise ValueError("Incomplete cases")
    return {"status": "STRUCTURALLY_VALID", "telemetryAuthenticated": False, "gateClosed": False}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--policy", type=Path, required=True)
    parser.add_argument("--policy-sha256", required=True)
    parser.add_argument("--observations", type=Path, required=True)
    args = parser.parse_args()
    try:
        raw, policy = read_document(args.policy)
        _, observations = read_document(args.observations)
        print(json.dumps(validate(raw, policy, observations, args.policy_sha256), sort_keys=True))
        return 0
    except (ValueError, TypeError, KeyError, AttributeError, OSError):
        print('{"status":"FAILED","gateClosed":false}')
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
