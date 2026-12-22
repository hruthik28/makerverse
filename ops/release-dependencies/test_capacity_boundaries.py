import unittest

import capacity_boundaries as boundaries


class BoundaryInventoryTests(unittest.TestCase):
    def test_inventory_is_deterministic_and_never_authorizes_execution(self):
        inventory = boundaries.inventory()
        self.assertEqual(inventory, boundaries.inventory())
        self.assertFalse(inventory['targetExecutionAuthorized'])
        self.assertFalse(inventory['limitsApproved'])
        self.assertEqual(inventory['existingVariantCases'], 42)
        ids = [case['id'] for case in inventory['cases']]
        self.assertEqual(len(ids), len(set(ids)))
        for case in inventory['cases']:
            self.assertTrue((boundaries.ROOT / case['source']).is_file())
            self.assertTrue(case['observations'])

    def test_boundary_values_and_lifecycle_are_explicit(self):
        cases = boundaries.inventory()['cases']
        for area, size in (('json-body', 2 * 1024 * 1024),
                           ('studio-configuration', 1024 * 1024)):
            self.assertEqual({c['parameters']['bytes'] for c in cases if c['area'] == area},
                             {size - 1, size, size + 1})
        self.assertEqual({c['parameters']['placements'] for c in cases if c['area'] == 'brick-boundary'},
                         {1999, 2000, 2001})
        exports = [c for c in cases if c['area'] == 'export-lifecycle']
        for fmt in ('CSV', 'PDF', 'SVG'):
            self.assertEqual({c['parameters']['action'] for c in exports if c['parameters']['format'] == fmt},
                             {'size-boundary', 'deadline', 'cancellation', 'occupied-slots', 'recovery'})
