"""Reporting tests. Synthetic records cannot establish acceptance."""
import copy
import hashlib
import json
from pathlib import Path
import tempfile
import unittest

from build_final_readiness import build, verify_snapshot


def fixture():
    definitions = [dict(id='gate-' + str(i), kind='local', requirement='Requirement ' + str(i))
                   for i in range(43)]
    rows = [dict(gateId=d['id'], kind=d['kind'], requirement=d['requirement'],
                 originalDisposition='PASS_LOCAL', supplementalDisposition='PASS_LOCAL',
                 authorityType='CI custodian', checks=['verified'], procedureReference='docs/example.md',
                 externalAction='Refresh', requiredInput='Receipt', expectedEvidence='Receipt',
                 safetyPreconditions='Local only', validationCommand='validate') for d in definitions]
    control = dict(sourceCommit='a' * 40, sourceIdentity='identity', evaluatedAt='2026-01-01T00:00:00Z',
                   productionDecision='NO_GO', supplemental=dict(status='VALID'), gates=rows)
    binding = dict(sourceCommit='a' * 40, sourceIdentity='identity', scope='github-authenticated-main-ci-and-review',
                   conclusion='success', runId='1', reviewRunId='2', toolIdentity='tools',
                   bindingToolIdentity='binding', artifacts={})
    return control, binding, dict(gates=definitions)


class ReportTests(unittest.TestCase):
    def test_reporting_snapshot_rejects_tampering_and_missing_files(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            def put(name, value):
                (root / name).write_text(json.dumps(value), encoding='utf-8')
            def digest(name):
                return hashlib.sha256((root / name).read_bytes()).hexdigest()
            put('audit.json', {})
            put('ci-regression.json', dict(sourceCommit='a'))
            put('focused.json', dict(sourceCommit='a', historicalAuditSha256=digest('audit.json')))
            put('verification.json', dict(sourceCommit='a', sourceIdentity='i',
                                          receiptSha256=digest('ci-regression.json')))
            put('control.json', dict(sourceCommit='a', sourceIdentity='i'))
            put('evidence.json', {})
            core = ['audit.json', 'ci-regression.json', 'focused.json', 'verification.json', 'evidence.json']
            put('manifest.json', dict(scope='current-local-verification',
                                      files={n: digest(n) for n in core}))
            put('snapshot-manifest.json', dict(schemaVersion=1, scope='retained-readiness-report',
                sourceCommit='a', files={n: digest(n) for n in core + ['control.json', 'manifest.json']}))
            verify_snapshot(root)
            (root / 'audit.json').write_text('{} ', encoding='utf-8')
            with self.assertRaises(ValueError):
                verify_snapshot(root)
            (root / 'audit.json').unlink()
            with self.assertRaises(ValueError):
                verify_snapshot(root)

    def test_preserves_all_authoritative_dispositions(self):
        control, binding, registry = fixture()
        control['gates'][0].update(originalDisposition='PASS_LOCAL')
        result = build(control, control, binding, registry, {}, 'b' * 64, 'c' * 64, 86400)
        self.assertEqual(len(result['gates']), 43)
        self.assertEqual(result['counts'], {'PASS_LOCAL': 43})
        self.assertEqual(result['productionDecision'], 'NO_GO')

    def test_rejects_mismatched_or_incomplete_inputs(self):
        for mutate in (lambda c, b, r: c['gates'].pop(),
                       lambda c, b, r: c['gates'].append(c['gates'][0]),
                       lambda c, b, r: b.update(sourceCommit='b' * 40),
                       lambda c, b, r: c['supplemental'].update(status='INVALID_OR_STALE'),
                       lambda c, b, r: c['gates'][0].update(originalDisposition='PASS'),
                       lambda c, b, r: c['gates'][0].update(requirement='changed')):
            with self.subTest(mutate=mutate):
                c, b, r = fixture()
                after = copy.deepcopy(c)
                mutate(after, b, r)
                with self.assertRaises(ValueError):
                    build(c, after, b, r, {}, 'b' * 64, 'c' * 64, 86400)

    def test_unverified_local_gate_is_not_promoted(self):
        c, b, r = fixture()
        c['gates'][0].update(gateId='evidence-and-release', originalDisposition='IMPLEMENTED_UNVERIFIED')
        r['gates'][0]['id'] = 'evidence-and-release'
        result = build(c, c, b, r, {}, 'b' * 64, 'c' * 64, 86400)
        row = next(x for x in result['gates'] if x['id'] == 'evidence-and-release')
        self.assertEqual(row['disposition'], 'IMPLEMENTED_UNVERIFIED')
        self.assertEqual(row['classification'], 'local-supplemental-only')

    def test_resource_comparison_requires_external_inputs(self):
        c, b, r = fixture()
        c['gates'][0].update(kind='resource-policy', originalDisposition='BLOCKED_EXTERNAL_EVIDENCE')
        r['gates'][0]['kind'] = 'resource-policy'
        row = next(x for x in build(c, c, b, r, {}, 'b' * 64, 'c' * 64, 86400)['gates'] if x['id'] == 'gate-0')
        self.assertEqual(row['classification'], 'authenticated-target-and-owner-comparison')
        self.assertFalse(row['locallyClosable'])


if __name__ == '__main__':
    unittest.main()
