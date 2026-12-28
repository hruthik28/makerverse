import hashlib
import json
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest
import shutil
from types import SimpleNamespace

import control_center as center
import hosting_cost
import health_probe as health
import datetime as dt
from unittest.mock import patch
import manual_package as manual
import target_intake
import evaluate_current_supplemental as supplemental


class RegisterTests(unittest.TestCase):
    def test_current_report_uses_v3_without_excluding_shared_gates(self):
        with patch.object(center, 'verify_import', return_value=True):
            report = center.report()
        self.assertEqual(report['governanceVersion'], 3)
        gates = {row['gateId']: row['governanceV3Disposition'] for row in report['gates']}
        for gate in ('shared-assistance', 'shared-workflow', 'shared-assistance-implementation',
                     'shared-workflow-implementation', 'paper-runtime'):
            self.assertNotEqual(gates[gate], 'NOT_APPLICABLE')
        self.assertEqual(report['productionDecision'], 'NO_GO')

    def test_expired_snapshot_still_validates_focused_inventory(self):
        source = center.ROOT / 'docs/go-current-evidence/run-51052350250'
        receipt = center.load(source / 'ci-regression.json')
        end = supplemental.timestamp(receipt['endUtc'])
        max_age = center.load(center.ROOT / 'ops/readiness/requirements.json')['localAnchor']['runMaxAgeSeconds']

        class FrozenDatetime(dt.datetime):
            @classmethod
            def now(cls, tz=None):
                return end + dt.timedelta(seconds=max_age + 1)

        with tempfile.TemporaryDirectory(dir=center.ROOT) as temporary:
            directory = Path(temporary) / 'snapshot'
            shutil.copytree(source, directory)
            clock = SimpleNamespace(datetime=FrozenDatetime, timezone=dt.timezone)
            # Exercise the historical snapshot as its own source identity.
            # Production validation still checks the actual checkout identity.
            with patch.object(supplemental, 'dt', clock), patch.object(
                    supplemental, 'source_identity', return_value=receipt['sourceIdentity']), patch(
                    'ci_regression.working_tool_identity', return_value=receipt['toolIdentity']), patch(
                    'ci_regression.required_specs', return_value=supplemental.validate_ci.__globals__['SPECS']):
                with self.assertRaisesRegex(ValueError, 'CI receipt expired'):
                    supplemental.evaluate_current(directory)
                focused = directory / 'focused.json'
                report = center.load(focused)
                report['checks'] = []
                focused.write_text(json.dumps(report, indent=2) + '\n', encoding='utf-8')
                manifest_path = directory / 'manifest.json'
                manifest = center.load(manifest_path)
                manifest['files']['focused.json'] = hashlib.sha256(focused.read_bytes()).hexdigest()
                manifest_path.write_text(json.dumps(manifest, indent=2) + '\n', encoding='utf-8')
                with self.assertRaisesRegex(ValueError, 'Incomplete focused check inventory'):
                    supplemental.evaluate_current(directory)

    def test_snapshot_rejects_a_different_source_identity(self):
        directory = center.ROOT / 'docs/go-current-evidence/run-51052350250'
        with patch.object(supplemental, 'source_identity', return_value='source-set-sha256:' + '0' * 64):
            with self.assertRaisesRegex(ValueError, 'CI source or tooling identity mismatch'):
                supplemental.evaluate_current(directory)

    def test_all_governing_gates_have_unique_recipes_and_valid_routes(self):
        registry = center.load(center.ROOT / 'ops/readiness/requirements.json')
        recipes = center.validate_recipes(registry, center.load(center.RECIPES))
        self.assertEqual(len(registry['gates']), 43)
        for row in recipes.values():
            self.assertTrue((center.ROOT / row['route']).is_file(), row['route'])
        damaged = center.load(center.RECIPES)
        damaged['gates'].pop('resource-target')
        with self.assertRaises(ValueError):
            center.validate_recipes(registry, damaged)

    def test_no_disposition_is_promoted_by_classification(self):
        self.assertEqual(center.category('visual-owner', 'BLOCKED_OWNER_DECISION'), 'manual_acceptance')
        self.assertEqual(center.category('resource-target', 'BLOCKED_EXTERNAL_EVIDENCE'), 'target_evidence')
        self.assertEqual(center.category('release', 'NOT_AUTHORIZED'), 'authorization')
        self.assertEqual(center.category('paper-runtime', 'NOT_SATISFIED'), 'unsatisfied')
        self.assertEqual(center.category('resource-target', 'FAILED'), 'unsatisfied')

    def test_collector_refuses_before_any_execution(self):
        result = subprocess.run([sys.executable, '-B', str(center.ROOT / 'ops/readiness/collect_target_resource.py'),
                                 '--target-equivalent', '--output', 'unused'], capture_output=True, text=True)
        self.assertEqual(result.returncode, 2)
        self.assertIn('DISABLED', result.stderr)

    def test_target_intake_requires_pinned_authority(self):
        with self.assertRaises(ValueError):
            target_intake.inspect('unused', None, None, 'cursor-target', 'isolated', 'auth')
        with self.assertRaises(ValueError):
            target_intake.inspect('unused', 'policy', 'pin', 'unknown', 'isolated', 'auth')

    def test_hosting_arithmetic_and_invalid_inputs(self):
        model = json.loads(hosting_cost.MODEL.read_text(encoding='utf8'))
        estimate = hosting_cost.estimate(model, 2, '0')
        self.assertEqual(estimate['DigitalOcean']['monthlyUsd'], '226.50')
        self.assertEqual(estimate['Render']['annualUsd'], '2100.00')
        with self.assertRaises(ValueError):
            hosting_cost.estimate(model, 2, 'NaN')
        with self.assertRaises(ValueError):
            hosting_cost.estimate(model, 0, 0)


class ProbeTests(unittest.TestCase):
    def test_scope_rejects_wrong_authority_environment_and_destinations(self):
        now = dt.datetime(2026, 1, 1, 12, tzinfo=dt.timezone.utc)
        record = dict(kind='authorization', gate='deployment-configuration', authorizedAction='read-only-health-probe',
                      decision='APPROVED', sourceIdentity='source', registrySha256='registry',
                      environmentKind='target', environmentId='isolated', verifiedAt='2026-01-01T11:00:00Z',
                      expiresAt='2026-01-01T13:00:00Z')
        scope = dict(schemaVersion=1, environmentId='isolated', sourceIdentity='source',
                     origin='https://isolated.example.org', addresses=['10.1.1.1'],
                     paths=['/api/v1/health/ready'], windowStart='2026-01-01T11:30:00Z',
                     windowEnd='2026-01-01T12:30:00Z', egressPolicyReference='egress-review',
                     reviewReference='security-review')
        self.assertEqual(health.validate_scope(record, scope, 'isolated', 'source', 'registry', now),
                         'isolated.example.org')
        for change in (dict(origin='http://isolated.example.org'), dict(addresses=['127.0.0.1']),
                       dict(paths=['/api/v1/projects']), dict(environmentId='other'),
                       dict(windowEnd='2026-01-01T14:00:00Z')):
            with self.assertRaises(ValueError):
                health.validate_scope(record, dict(scope, **change), 'isolated', 'source', 'registry', now)
        with self.assertRaises(ValueError):
            health.validate_scope(dict(record, authorizedAction='other'), scope, 'isolated', 'source', 'registry', now)

    def test_expired_probe_never_opens_connection(self):
        with patch.object(health, 'PinnedHTTPS') as connection:
            with self.assertRaises(ValueError):
                health.probe('example.org', '10.1.1.1', ['/api/v1/health/live'],
                             dt.datetime(2000, 1, 1, tzinfo=dt.timezone.utc))
            connection.assert_not_called()


class ManualTests(unittest.TestCase):
    def test_build_digest_required(self):
        with self.assertRaises(ValueError):
            manual.build_digest('latest')
        self.assertEqual(manual.build_digest('sha256:' + 'a' * 64), 'sha256:' + 'a' * 64)

    def test_visual_draft_requires_exact_inventory_and_bytes(self):
        with tempfile.TemporaryDirectory() as tmp:
            folder = Path(tmp).resolve()
            entries = []
            for name, (route, width, height) in manual.STATES.items():
                raw = b'\x89PNG\r\n\x1a\n' + name.encode()
                (folder / (name + '.png')).write_bytes(raw)
                entries.append(dict(id=name, route=route, width=width, height=height,
                                    sha256=hashlib.sha256(raw).hexdigest()))
            data = dict(schemaVersion=1, scope='synthetic-prototype', ownerDisposition='PENDING',
                        identity=dict(commit='commit', frontendSourceSha256='frontend', browser='123'), entries=entries)
            manifest = folder / 'manifest.json'
            def write():
                manifest.write_text(json.dumps(data), encoding='utf8')
                return hashlib.sha256(manifest.read_bytes()).hexdigest()
            pin = write()
            result = manual.visual_draft(folder, pin, 'sha256:' + 'a' * 64, 'commit', 'frontend', 'identity')
            self.assertIsNone(result['ownerDecision'])
            (folder / 'dashboard-desktop.png').write_bytes(b'changed')
            with self.assertRaises(ValueError):
                manual.visual_draft(folder, pin, 'sha256:' + 'a' * 64, 'commit', 'frontend', 'identity')
            data['entries'].pop()
            with self.assertRaises(ValueError):
                manual.visual_draft(folder, write(), 'sha256:' + 'a' * 64, 'commit', 'frontend', 'identity')


if __name__ == '__main__':
    unittest.main()
