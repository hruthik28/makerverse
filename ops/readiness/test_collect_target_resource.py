import json
from pathlib import Path
import tempfile
import unittest

from collect_target_resource import FIELDS, sample_from_log, sha, verify_export


class TargetSampleTests(unittest.TestCase):
    def test_rejects_missing_changed_and_wrong_workloads(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            output = root / 'export.csv'
            candidate = (b'# MAKERVERSE BRICK SAVED REVISION EXPORT v1\r\n'
                         b'partId,description,color,requiredQuantity,availableQuantity,missingQuantity\r\n'
                         b'unit,Unit,red,2000,,\r\n')
            output.write_bytes(candidate)
            sample = {key: 1 for key in FIELDS}
            sample.update(format='CSV', concurrency=1, artifactBytes=output.stat().st_size,
                          artifactSha256=sha(output), revisionFingerprint='a' * 64,
                          catalogueFingerprint='b' * 64)
            log = root / 'workload.log'
            def write(data):
                log.write_text('TargetExportSample ' + json.dumps(data) + '\n', encoding='utf-8')
            write(sample)
            self.assertEqual(sample_from_log(log, output, 'CSV', 1), sample)
            with self.assertRaises(ValueError):
                sample_from_log(log, output, 'PDF', 1)
            with self.assertRaises(ValueError):
                sample_from_log(log, output, 'CSV', 2)
            output.write_bytes(b'changed')
            with self.assertRaises(ValueError):
                sample_from_log(log, output, 'CSV', 1)
            output.write_bytes(candidate)
            write(dict(sample, cpuMs=float('nan')))
            with self.assertRaises(ValueError):
                sample_from_log(log, output, 'CSV', 1)
            log.write_text(log.read_text(encoding='utf-8') * 2, encoding='utf-8')
            with self.assertRaises(ValueError):
                sample_from_log(log, output, 'CSV', 1)

    def test_rejects_incomplete_exports(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / 'export'
            path.write_bytes(b'%PDF-1.4\nstartxref\n0\n%%EOF\n')
            with self.assertRaises(ValueError):
                verify_export(path, 'PDF')
            path.write_bytes(b'# MAKERVERSE BRICK SAVED REVISION EXPORT v1\nrequiredQuantity\n1\n')
            with self.assertRaises(ValueError):
                verify_export(path, 'CSV')


if __name__ == '__main__':
    unittest.main()
