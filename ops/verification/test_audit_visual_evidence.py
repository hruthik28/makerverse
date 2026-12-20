import importlib.util
import struct
import unittest
import zlib
from pathlib import Path

spec = importlib.util.spec_from_file_location("visual", Path(__file__).with_name("audit-visual-evidence.py"))
visual = importlib.util.module_from_spec(spec)
spec.loader.exec_module(visual)


def header(width, height):
    chunk = b"IHDR" + struct.pack(">IIBBBBB", width, height, 8, 2, 0, 0, 0)
    return b"\x89PNG\r\n\x1a\n" + struct.pack(">I", 13) + chunk + struct.pack(">I", zlib.crc32(chunk))


class VisualHeaderTests(unittest.TestCase):
    def test_dimensions(self):
        self.assertEqual(visual.png_dimensions(header(390, 1022)), (390, 1022))

    def test_rejects_invalid_or_empty(self):
        for data in (b"", header(0, 1), header(1, 1)[:-1] + b"\x00"):
            with self.assertRaises(ValueError):
                visual.png_dimensions(data)
