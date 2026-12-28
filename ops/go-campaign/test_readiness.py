"""Focused tests for the informational report."""
import importlib.util
from pathlib import Path
import unittest
from unittest.mock import patch

SPEC = importlib.util.spec_from_file_location('go_readiness', Path(__file__).with_name('readiness.py'))
MODULE = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(MODULE)


class ReadinessTests(unittest.TestCase):
    def test_complete_register_and_no_release_authority(self):
        report = MODULE.inventory()
        registry = MODULE.load(MODULE.ROOT / 'ops/readiness/requirements.json')
        self.assertEqual({g['id'] for g in report['gates']}, {g['id'] for g in registry['gates']})
        self.assertEqual(report['productionDecision'], 'NO_GO')
        self.assertTrue(all(g['closureTest'] and g['environment'] for g in report['gates']))

    def test_checkout_rejects_uncommitted_changes(self):
        with patch.object(MODULE.subprocess, 'check_output', return_value=b' M source'):
            with self.assertRaisesRegex(ValueError, 'clean checkout'):
                MODULE.verify_checkout(MODULE.ROOT)


        report = MODULE.inventory()
        for gate in report['gates']:
            if gate['kind'] in ('target', 'owner', 'authorization', 'resource-policy'):
                if gate['id'] in ('shared-assistance', 'shared-workflow'):
                    self.assertEqual(gate['status'], 'PASS_OWNER_APPROVED')
                else:
                    self.assertNotIn(gate['status'], ('PASS_LOCAL', 'PASS_TARGET', 'PASS_OWNER_APPROVED'))


if __name__ == '__main__':
    unittest.main()
