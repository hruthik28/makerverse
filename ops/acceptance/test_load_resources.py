import json
import unittest
from unittest.mock import patch

from load_resources import ResourceError, Sampler, memory_bytes

PROJECT = 'makerverse-e2e-' + 'a' * 32
APP = 'a' * 64
DB = 'b' * 64


class ResourceTests(unittest.TestCase):
    def test_memory_units(self):
        self.assertEqual(memory_bytes('1.5GiB'), 1610612736)
        self.assertEqual(memory_bytes('1MB'), 1000000)
        with self.assertRaises(ResourceError):
            memory_bytes('unknown')

    def test_invalid_project_never_calls_docker(self):
        with patch.object(Sampler, 'command') as command:
            with self.assertRaises(ResourceError):
                Sampler('production')
            command.assert_not_called()

    def test_nonlocal_context_is_rejected_before_container_access(self):
        with patch.object(Sampler, 'command', return_value='remote'):
            with self.assertRaisesRegex(ResourceError, 'nonlocal_context'):
                Sampler(PROJECT)

    def test_samples_verified_ids_and_readonly_database_query(self):
        calls = []
        def command(instance, *args):
            calls.append(args)
            if args == ('context', 'show'): return 'desktop-linux'
            if args[:2] == ('context', 'inspect'): return 'npipe:////./pipe/dockerDesktopLinuxEngine'
            if args[2] == 'ps': return APP[:12] + '\n' + DB[:12]
            if args[2] == 'inspect':
                ident = args[-1]
                service = 'app' if APP.startswith(ident) else 'database'
                full = APP if service == 'app' else DB
                return f'{full}|/{PROJECT}-{service}-1|{PROJECT}|{service}|true'
            if args[2] == 'stats':
                return '\n'.join(json.dumps(dict(ID=i[:12], CPUPerc='2.50%', MemUsage='1MiB / 2GiB'))
                                 for i in (APP, DB))
            if args[2] == 'exec':
                return json.dumps(dict(connections=4, active=2, idleInTransaction=0,
                                       lockWaits=0, ioWaits=0, serverConnections=6, maxConnections=100))
            raise AssertionError('unexpected command')
        with patch.object(Sampler, 'command', command):
            sampler = Sampler(PROJECT)
            for phase in ('before', 'load', 'after'):
                sampler.sample(phase)
        self.assertEqual(sampler.report()['scope'], 'PASS_LOCAL')
        self.assertEqual(sampler.samples[0]['containers']['app']['memoryBytes'], 1048576)
        sql_call = next(c for c in calls if len(c) > 2 and c[2] == 'exec')
        self.assertIn('PGOPTIONS=-c default_transaction_read_only=on', sql_call)
        self.assertIn(DB, sql_call)
        self.assertNotIn('password', ' '.join(sql_call).lower())

    def test_wrong_container_label_is_rejected(self):
        def command(instance, *args):
            if args == ('context', 'show'): return 'desktop-linux'
            if args[:2] == ('context', 'inspect'): return 'npipe:////./pipe/dockerDesktopLinuxEngine'
            if args[2] == 'ps': return APP[:12]
            if args[2] == 'inspect': return f'{APP}|/{PROJECT}-app-1|other-project|app|true'
            raise AssertionError('unexpected command')
        with patch.object(Sampler, 'command', command):
            with self.assertRaisesRegex(ResourceError, 'container_identity_mismatch'):
                Sampler(PROJECT)


if __name__ == '__main__':
    unittest.main()
