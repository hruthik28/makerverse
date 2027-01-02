"""Exercise the Windows ACL rejection path without installing a trust pin."""
import ast
import inspect
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import textwrap
import unittest

from evaluate import read_managed_trust_pin


class ManagedPinAclTests(unittest.TestCase):
    @unittest.skipUnless(os.name == 'nt' and shutil.which('powershell.exe'), 'Windows PowerShell required')
    def test_ordinary_user_owned_pin_is_rejected(self):
        tree = ast.parse(textwrap.dedent(inspect.getsource(read_managed_trust_pin)))
        script = next(node.value.value for node in ast.walk(tree) if isinstance(node, ast.Assign) and
                      any(isinstance(t, ast.Name) and t.id == 'script' for t in node.targets))
        with tempfile.TemporaryDirectory() as directory:
            pin = Path(directory) / 'pin'
            pin.write_text('0' * 64)
            result = subprocess.run([shutil.which('powershell.exe'), '-NoProfile', '-NonInteractive',
                                     '-Command', script], capture_output=True, text=True, timeout=20,
                                    env={**os.environ, 'MAKERVERSE_PIN_CHECK_PATH': str(pin)})
            self.assertEqual(result.returncode, 1)
            self.assertEqual(result.stderr.strip(), '')
