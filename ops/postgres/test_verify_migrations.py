"""Exercise the history predicate offline against synthetic SQLite rows.

PostgreSQL execution and Flyway checksum validation remain covered by the
disposable Compose migration-check workflow.
"""
from pathlib import Path
import re
import sqlite3
import unittest

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
SQL = (HERE / 'verify-migrations.sql').read_text(encoding='utf-8')


class MigrationHistoryTest(unittest.TestCase):
    def setUp(self):
        self.db = sqlite3.connect(':memory:')
        self.addCleanup(self.db.close)
        self.db.create_function('regexp', 2, lambda pattern, value: bool(value and re.search(pattern, value)))
        self.db.create_function('split_part', 3, lambda value, delimiter, index:
                                value.split(delimiter)[index - 1] if len(value.split(delimiter)) >= index else '')
        self.db.execute('CREATE TABLE flyway_schema_history (installed_rank INTEGER, version TEXT, '
                        'type TEXT, script TEXT, checksum INTEGER, success BOOLEAN)')
        files = sorted((ROOT / 'backend/src/main/resources/db/migration').glob('V*__*.sql'),
                       key=lambda p: int(p.name.split('__')[0][1:]))
        self.assertEqual(len(files), 19, 'Update reviewed history count when adding migrations')
        self.db.executemany('INSERT INTO flyway_schema_history VALUES (?, ?, ?, ?, ?, ?)',
                            [(i, str(i), 'SQL', p.name, 123, True) for i, p in enumerate(files, 1)])
        self.query = re.search(r'IF EXISTS \(\s*(SELECT.*?\n    )\) THEN', SQL, re.S).group(1)
        self.query = self.query.replace('public.flyway_schema_history', 'flyway_schema_history').replace('!~', 'NOT REGEXP')
        self.count = int(re.search(r'count\(\*\) FROM public.flyway_schema_history\) <> (\d+)', SQL).group(1))

    def invalid(self):
        count = self.db.execute('SELECT count(*) FROM flyway_schema_history').fetchone()[0]
        return count != self.count or bool(self.db.execute(self.query).fetchall())

    def test_valid_history(self):
        self.assertFalse(self.invalid())

    def test_rejects_corrupt_history(self):
        changes = ["DELETE FROM flyway_schema_history WHERE version = '2'",
                   "UPDATE flyway_schema_history SET success = 0 WHERE version = '2'",
                   "UPDATE flyway_schema_history SET checksum = NULL WHERE version = '2'",
                   "UPDATE flyway_schema_history SET type = 'BASELINE' WHERE version = '2'",
                   "UPDATE flyway_schema_history SET script = 'V1__wrong.sql' WHERE version = '2'",
                   "UPDATE flyway_schema_history SET version = '20' WHERE version = '2'",
                   "UPDATE flyway_schema_history SET installed_rank = 100 WHERE version = '2'",
                   "INSERT INTO flyway_schema_history VALUES (20, '20', 'SQL', 'V20__extra.sql', 123, 1)"]
        for change in changes:
            with self.subTest(change=change):
                self.db.execute('SAVEPOINT scenario')
                self.db.execute(change)
                self.assertTrue(self.invalid())
                self.db.execute('ROLLBACK TO scenario')
                self.db.execute('RELEASE scenario')


if __name__ == '__main__':
    unittest.main()
