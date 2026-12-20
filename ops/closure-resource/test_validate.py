import hashlib
import importlib.util
import json
import tempfile
import unittest
from pathlib import Path

spec = importlib.util.spec_from_file_location("resource", Path(__file__).with_name("validate.py"))
resource = importlib.util.module_from_spec(spec)
spec.loader.exec_module(resource)


class ValidationTests(unittest.TestCase):
    def test_rejects_incomplete_and_accepts_structural_fixture(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            manifest = root / "manifest.json"
            artifact = root / "artifact"
            artifact.write_bytes(b"x")
            entry = {"file": artifact.name, "sha256": hashlib.sha256(artifact.read_bytes()).hexdigest()}
            runs = []
            for fmt, concurrency in ((fmt, c) for fmt in ("CSV", "PDF") for c in (1, 2) for _ in range(2)):
                run = dict.fromkeys(("durationMs", "cpuMs", "jvmRssBytes", "heapBytes", "nonHeapBytes",
                                     "containerLimitBytes", "containerPeakBytes", "cgroupPeakBytes", "artifactBytes"), 1)
                run.update(runId=str(len(runs)), format=fmt, placements=2000, concurrency=concurrency,
                           exitCode=0, cleanupVerified=True, correctnessVerified=True,
                           output=entry, measurement=entry, correctness=entry)
                measurement = root / ('measurement-' + run['runId'] + '.json')
                measurement.write_text(json.dumps(dict(run, samplingIntervalMs=10, timeoutSeconds=60)))
                correctness = root / ('correctness-' + run['runId'] + '.json')
                correctness.write_text(json.dumps(dict(verified=True, artifactSha256=entry['sha256'],
                                                        revisionFingerprint='a'*64, catalogueFingerprint='b'*64)))
                def reference(path):
                    return dict(file=path.name, sha256=hashlib.sha256(path.read_bytes()).hexdigest())
                run.update(measurement=reference(measurement), correctness=reference(correctness))
                runs.append(run)
            data = dict(schemaVersion=1, environmentKind="target-equivalent", environmentId="synthetic",
                        observedAt="test", reviewer="test", configurationReference="test",
                        workloadReference="test", memoryAccountingMethod="test", runs=runs)
            manifest.write_text(json.dumps(data))
            self.assertEqual(resource.validate(manifest), {"CSV-1": 2, "CSV-2": 2, "PDF-1": 2, "PDF-2": 2})
            runs[0]["cpuMs"] = float("nan")
            manifest.write_text(json.dumps(data))
            with self.assertRaises(ValueError):
                resource.validate(manifest)
            runs[0]["cpuMs"] = 1
            runs[0]["output"] = {"file": "../outside", "sha256": "0" * 64}
            manifest.write_text(json.dumps(data))
            with self.assertRaises(ValueError):
                resource.validate(manifest)
            data["environmentKind"] = "local"
            manifest.write_text(json.dumps(data))
            with self.assertRaises(ValueError):
                resource.validate(manifest)
