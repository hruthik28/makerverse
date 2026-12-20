"""Exercise visual evidence validation with synthetic PNGs and metadata."""
import datetime as dt
from pathlib import Path
import struct
import tempfile
import unittest
from unittest.mock import patch
import zlib

import collect_visual as visual
from evaluate import sha


def png(width, height):
    def chunk(kind, data):
        return struct.pack('>I', len(data)) + kind + data + struct.pack('>I', zlib.crc32(kind + data))
    header = struct.pack('>IIBBBBB', width, height, 8, 2, 0, 0, 0)
    pixels = (b'\x00' + b'\xff\xff\xff' * width) * height
    return b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', header) + chunk(b'IDAT', zlib.compress(pixels)) + chunk(b'IEND', b'')


class VisualEvidenceTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.directory = Path(self.temp.name)
        self.image = self.directory / 'dashboard-2.png'
        self.image.write_bytes(png(2, 3))
        self.when = dt.datetime(2026, 12, 20, tzinfo=dt.timezone.utc)
        self.metadata = dict(schemaVersion=1, name='dashboard-2', viewport=dict(width=2, height=3),
                             browserVersion='159.0.8154.6', capturedAt=self.when.isoformat(),
                             fullPage=True, sha256=sha(self.image))

    def test_metadata_binds_image_viewport_and_run_time(self):
        start = self.when.timestamp()
        visual.validate_metadata(self.metadata, 'dashboard-2', 2, 3, self.image, start, start)
        for changed in (dict(sha256='0' * 64), dict(viewport=dict(width=3, height=3)),
                        dict(browserVersion='unknown'), dict(fullPage=False),
                        dict(capturedAt='2020-01-01T00:00:00Z')):
            with self.subTest(changed=changed), self.assertRaises(ValueError):
                visual.validate_metadata({**self.metadata, **changed}, 'dashboard-2', 2, 3, self.image, start, start)
        self.image.write_bytes(png(2, 2))
        with self.assertRaises(ValueError):
            visual.validate_metadata({**self.metadata, 'sha256': sha(self.image)}, 'dashboard-2',
                                     2, 3, self.image, start, start)

    def test_report_requires_complete_unique_matrix_and_state_inventory(self):
        state = self.directory / 'project-detail.png'
        state.write_bytes(png(2, 3))
        matrix = dict(file=self.image.name, screen='dashboard', viewport='2x3', bytes=self.image.stat().st_size,
                      sha256=sha(self.image), metadata=self.metadata)
        state_capture = dict(file=state.name, state='project-detail', scope='project', test='project.spec.ts', viewport='2x3',
                             bytes=state.stat().st_size, sha256=sha(state),
                             metadata={**self.metadata, 'name': 'project-detail'})
        report = dict(captures=[matrix], stateCaptures=[state_capture])
        run = dict(startUtc=self.when.isoformat(), endUtc=self.when.isoformat())
        with patch.multiple(visual, SCREENS={'dashboard'}, WIDTHS={2: 3},
                            STATE_CAPTURES={'project-detail': (2, 'project', 'project.spec.ts')}):
            visual.verify_report(report, self.directory, run)
            for invalid in (dict(captures=[], stateCaptures=[state_capture]),
                            dict(captures=[matrix, matrix], stateCaptures=[state_capture]),
                            dict(captures=[matrix], stateCaptures=[]),
                            dict(captures=[matrix], stateCaptures=[{**state_capture, 'test': 'other'}])):
                with self.subTest(invalid=invalid), self.assertRaises(ValueError):
                    visual.verify_report(invalid, self.directory, run)


if __name__ == '__main__':
    unittest.main()
