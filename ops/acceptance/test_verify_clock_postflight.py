import json
import unittest

from verify_clock_postflight import assess, clock_sql


class ClockPostflightTests(unittest.TestCase):
    def rows(self):
        return [dict(roleMatches=True, primary=True, backendPid=10, postgresTls=True,
                     clock=dict(state='ACTIVE', lineageMatches=True, epochMatches=True,
                                watermark=i + 1, primaryTime=i + 2, initialized=True),
                     directUpdate=False, canAdvance=True) for i in range(3)]

    def assess(self, rows):
        return assess('\n'.join(json.dumps(row) for row in rows))['status']

    def test_requires_all_observations(self):
        self.assertEqual(self.assess(self.rows()), 'PASS')
        for field, value in [('postgresTls', False), ('directUpdate', True), ('canAdvance', False),
                             ('backendPid', 11), ('roleMatches', False), ('clock', None)]:
            rows = self.rows()
            rows[2][field] = value
            self.assertEqual(self.assess(rows), 'BLOCKED')

    def test_clock_identity_and_order(self):
        for field, value in [('state', 'FENCED'), ('lineageMatches', False), ('epochMatches', False),
                             ('initialized', False), ('watermark', 0), ('primaryTime', 0)]:
            rows = self.rows()
            rows[2]['clock'][field] = value
            self.assertEqual(self.assess(rows), 'BLOCKED')
        with self.assertRaises(ValueError):
            self.assess(self.rows()[:2])

    def test_sql_is_readonly_and_rejects_injection(self):
        id = '11111111-1111-4111-8111-111111111111'
        sql = clock_sql(id, id, 'runtime')
        self.assertEqual(sql.count('BEGIN READ ONLY'), 3)
        self.assertNotIn('advance_database_clock_watermark(', sql.replace("'public.advance_database_clock_watermark(uuid,uuid)'", ''))
        with self.assertRaises(ValueError):
            clock_sql(id, id, "runtime' OR true")
        with self.assertRaises(ValueError):
            clock_sql('bad', id, 'runtime')


if __name__ == '__main__':
    unittest.main()
