"""Validate submitted resource evidence structure and hashes. Never approves limits."""
import hashlib
import json
import math
import re
import sys
from pathlib import Path


def unique(pairs):
    result = {}
    for key, value in pairs:
        if key in result:
            raise ValueError("duplicate field")
        result[key] = value
    return result


def validate_target_binding(data, source_identity, authorization):
    """Bind the retained measurements to the signed target submission."""
    if (not isinstance(source_identity, str) or
            not re.fullmatch(r'source-set-sha256:[0-9a-f]{64}', source_identity) or
            not isinstance(authorization, str) or not authorization.strip() or
            data.get('sourceIdentity') != source_identity or
            data.get('authorizationReference') != authorization):
        raise ValueError('Resource source or authorization mismatch')
    for key in ('artifactSha256', 'configurationSha256'):
        if not isinstance(data.get(key), str) or not re.fullmatch(r'[0-9a-f]{64}', data[key]):
            raise ValueError('Resource identity required: ' + key)


def validate(path):
    path = Path(path).resolve()
    data = json.loads(path.read_text(encoding="utf-8-sig"), object_pairs_hook=unique)
    if data["schemaVersion"] != 1 or data["environmentKind"] != "target-equivalent":
        raise ValueError("target-equivalent submission required")
    for key in ("environmentId", "observedAt", "reviewer", "configurationReference",
                "workloadReference", "memoryAccountingMethod"):
        if not isinstance(data[key], str) or not data[key].strip() or "<" in data[key]:
            raise ValueError("missing target metadata: " + key)
    runs = data["runs"]
    if not isinstance(runs, list) or len(runs) < 8:
        raise ValueError("two independent runs per format and concurrency required")
    seen = set()
    measurements = set()
    counts = {(fmt, concurrency): 0 for fmt in ("CSV", "PDF") for concurrency in (1, 2)}
    for run in runs:
        identity = run["runId"]
        if not isinstance(identity, str) or not identity or identity in seen:
            raise ValueError("duplicate or missing run identity")
        seen.add(identity)
        fmt = run["format"]
        if fmt not in ("CSV", "PDF"):
            raise ValueError("invalid format")
        if type(run["concurrency"]) is not int or run["concurrency"] not in (1, 2):
            raise ValueError("invalid concurrency")
        counts[(fmt, run["concurrency"])] += 1
        for key in ("placements", "concurrency", "durationMs", "cpuMs", "jvmRssBytes",
                    "heapBytes", "nonHeapBytes", "containerLimitBytes",
                    "containerPeakBytes", "cgroupPeakBytes", "artifactBytes"):
            if type(run[key]) not in (int, float) or not math.isfinite(run[key]) or run[key] <= 0:
                raise ValueError("missing or invalid metric: " + key)
        if run["placements"] != 2000:
            raise ValueError("candidate workload mismatch")
        if run["exitCode"] != 0 or run["cleanupVerified"] is not True or run["correctnessVerified"] is not True:
            raise ValueError("failed workload, cleanup or correctness")
        files = {}
        for artifact in ("output", "measurement", "correctness"):
            entry = run[artifact]
            file = (path.parent / entry["file"]).resolve()
            if not file.is_relative_to(path.parent) or not file.is_file():
                raise ValueError("invalid artifact path")
            if hashlib.sha256(file.read_bytes()).hexdigest() != entry["sha256"].lower():
                raise ValueError("artifact hash mismatch")
            files[artifact] = file
        if files['measurement'] in measurements:
            raise ValueError('Each run requires a distinct measurement record')
        measurements.add(files['measurement'])
        if files['output'].stat().st_size != run['artifactBytes']:
            raise ValueError('Output length mismatch')
        measurement = json.loads(files['measurement'].read_text(encoding='utf-8-sig'), object_pairs_hook=unique)
        for key in ('runId', 'format', 'placements', 'concurrency', 'durationMs', 'cpuMs', 'jvmRssBytes',
                    'heapBytes', 'nonHeapBytes', 'containerLimitBytes', 'containerPeakBytes',
                    'cgroupPeakBytes', 'exitCode', 'cleanupVerified'):
            if measurement.get(key) != run[key]:
                raise ValueError('Measurement does not substantiate run: ' + key)
        for key in ('samplingIntervalMs', 'timeoutSeconds'):
            if type(measurement.get(key)) is not int or measurement[key] <= 0:
                raise ValueError('Incomplete measurement: ' + key)
        correctness = json.loads(files['correctness'].read_text(encoding='utf-8-sig'), object_pairs_hook=unique)
        if correctness.get('verified') is not True or correctness.get('artifactSha256') != run['output']['sha256'].lower():
            raise ValueError('Correctness evidence mismatch')
        for key in ('revisionFingerprint', 'catalogueFingerprint'):
            if not re.fullmatch('[0-9a-f]{64}', correctness.get(key, '')):
                raise ValueError('Missing fingerprint: ' + key)
    if min(counts.values()) < 2:
        raise ValueError("each format and concurrency needs independent repetitions")
    return {f"{fmt}-{concurrency}": count for (fmt, concurrency), count in counts.items()}


if __name__ == "__main__":
    try:
        print("Structurally verified:", validate(sys.argv[1]))
    except (IndexError, KeyError, ValueError, OSError, TypeError) as error:
        print("Rejected:", error, file=sys.stderr)
        sys.exit(1)
