"""Governance changes must preserve custody and narrowly scope exclusions."""
import copy
import json
from pathlib import Path
import tempfile
import unittest

from governance import validate_governance, validate_execution, validate_release_grant
from evaluate import ROOT, evaluate, source_identity


class GovernanceTests(unittest.TestCase):
    def setUp(self):
        self.registry = json.loads((ROOT / 'ops/readiness/requirements.json').read_text(encoding='utf-8'))

    def test_owner_decision_includes_all_capabilities(self):
        policy = validate_governance(ROOT, self.registry)
        self.assertEqual(policy['exclusions'], [])
        self.assertEqual(policy['acceptanceTargets']['concurrentActiveUsers'], 25)
        self.assertEqual(len(policy['includedCapabilities']), 5)
        self.assertEqual(policy['paperRebaseline']['historicalCustody'], 'NOT_ESTABLISHED')

    def test_evaluator_preserves_paper_uncertainty_and_blocks_release(self):
        import datetime as dt
        rows = evaluate(ROOT, self.registry, {'schemaVersion': 1, 'records': []},
                        source_identity(), dt.datetime.now(dt.timezone.utc))
        statuses = {row['id']: row['status'] for row in rows}
        self.assertEqual(statuses['paper-history'], 'PASS_REBASELINED')
        self.assertEqual(statuses['shared-assistance'], 'PASS_OWNER_APPROVED')
        self.assertEqual(statuses['shared-workflow'], 'PASS_OWNER_APPROVED')
        self.assertNotEqual(statuses['shared-assistance-implementation'], 'NOT_APPLICABLE')
        self.assertNotEqual(statuses['shared-workflow-implementation'], 'NOT_APPLICABLE')
        self.assertNotEqual(statuses['paper-runtime'], 'NOT_APPLICABLE')
        self.assertNotIn(statuses['paper-activation'], ('PASS_DELEGATED', 'PASS_OWNER_APPROVED'))
        self.assertNotIn(statuses['release'], ('PASS_DELEGATED', 'PASS_OWNER_APPROVED'))

    def test_report_preserves_all_historical_gate_ids(self):
        import datetime as dt
        from evaluate import registry_identity
        from governance_report import compare
        identity = source_identity()
        rows = evaluate(ROOT, self.registry, {'schemaVersion': 1, 'records': []},
                        identity, dt.datetime.now(dt.timezone.utc))
        report = compare(dict(sourceIdentity=identity, registrySha256=registry_identity(self.registry),
                              release='BLOCKED', gates=rows))
        self.assertEqual(len(report['gates']), 43)
        self.assertEqual(next(g for g in report['gates'] if g['id'] == 'paper-history')['current'],
                         'PASS_REBASELINED')

    def test_governed_package_emits_work_items_without_unsigned_approvals(self):
        import datetime as dt
        import subprocess
        import sys
        from evaluate import registry_identity
        identity = source_identity()
        rows = evaluate(ROOT, self.registry, {'schemaVersion': 1, 'records': []},
                        identity, dt.datetime.now(dt.timezone.utc))
        with tempfile.TemporaryDirectory() as directory:
            evaluation, output = Path(directory) / 'evaluation.json', Path(directory) / 'work.json'
            evaluation.write_text(json.dumps(dict(sourceIdentity=identity,
                registrySha256=registry_identity(self.registry), gates=rows)), encoding='utf-8')
            subprocess.run([sys.executable, '-B', str(ROOT / 'ops/readiness/decision_package.py'),
                '--evaluation', str(evaluation), '--output', str(output)], check=True)
            package = json.loads(output.read_text(encoding='utf-8'))
            self.assertNotIn('requests', package)
            items = {item['gate']: item for item in package['workItems']}
            self.assertEqual(items['paper-activation']['classification'], 'AI_EXECUTION')
            self.assertEqual(items['release']['classification'], 'OWNER_RELEASE_GRANT')
            self.assertNotIn('shared-assistance', items)

    def test_policy_cannot_exclude_other_gates_or_replace_original_hash(self):
        for mutate in (
            lambda r: r['governance']['exclusions'].append('security-target'),
            lambda r: r['governance']['exclusions'].append('shared-assistance'),
            lambda r: r['governance']['includedCapabilities'].remove('Paper'),
            lambda r: r['governance']['acceptanceTargets'].update(concurrentActiveUsers=1),
            lambda r: next(g for g in r['gates'] if g['id']=='shared-workflow-implementation').update(kind='applicability'),
            lambda r: r['governance']['paperRebaseline'].update(originalSha256='0' * 64),
            lambda r: r['governance']['paperRebaseline'].update(historicalCustody='ESTABLISHED'),
            lambda r: r['governance']['ownerDecision'].update(sha256='0' * 64),
        ):
            registry = copy.deepcopy(self.registry)
            mutate(registry)
            with self.assertRaises(ValueError):
                validate_governance(ROOT, registry)

    def test_baseline_tampering_fails(self):
        registry = copy.deepcopy(self.registry)
        registry['governance']['paperRebaseline']['baseline']['sha256'] = '0' * 64
        with self.assertRaises(ValueError):
            validate_governance(ROOT, registry)

    def test_execution_is_attributed_and_cannot_authorize_release(self):
        policy = validate_governance(ROOT, self.registry)
        record = dict(kind='owner', gate='od07-owner', authorityIdentity='test-ai',
                      ownerDecision=policy['ownerDecision'],
                      execution=dict(type='AI', executorId='test-ai', tool='test-tool',
                                     runId='test-run', command='test-command'))
        validate_execution(record, policy)
        for change in (dict(gate='release'), dict(ownerDecision={}),
                       dict(execution=dict(record['execution'], executorId='another')),
                       dict(execution=dict(record['execution'], type='human'))):
            with self.assertRaises(ValueError):
                validate_execution(dict(record, **change), policy)

    def test_release_grant_requires_exact_owner_instruction_and_candidate(self):
        import hashlib
        commit, digest, service = 'a' * 40, 'sha256:' + 'b' * 64, 'srv-test123'
        instruction = f'APPROVE_PRODUCTION_RELEASE {commit} {digest} {service}'
        grant = dict(schemaVersion=1, decision='APPROVE_PRODUCTION_RELEASE', ownerInstruction=instruction,
                     instructionSha256=hashlib.sha256(instruction.encode()).hexdigest(),
                     sourceCommit=commit, imageDigest=digest, serviceId=service)
        validate_release_grant(grant, commit, digest, service)
        for changed in (dict(grant, instructionSha256='0' * 64), dict(grant, ownerInstruction='approved')):
            with self.assertRaises(ValueError):
                validate_release_grant(changed, commit, digest, service)
        with self.assertRaises(ValueError):
            validate_release_grant(grant, 'c' * 40, digest, service)

    def test_visual_review_rejects_local_only_or_unbound_evidence(self):
        import hashlib
        from visual_review import validate_review
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            report = root / 'review.json'
            for scope in ('local-disposable', 'candidate-build'):
                report.write_text(json.dumps(dict(schemaVersion=1, sourceIdentity='source',
                    sourceCommit='a' * 40, imageDigest='sha256:' + 'b' * 64, scope=scope,
                    decision='APPROVED', captureReport={}, regressionRecord={}, buildEvidence={},
                    findings=['Reviewed layout'])), encoding='utf-8')
                ref = dict(path='review.json', sha256=hashlib.sha256(report.read_bytes()).hexdigest())
                with self.assertRaises(ValueError):
                    validate_review(root, [ref], 'source')

    def test_visual_review_binds_candidate_and_capture_inventory(self):
        import hashlib
        from unittest.mock import patch
        from visual_review import validate_review
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            def write(name, value):
                path = root / name
                path.write_text(json.dumps(value), encoding='utf-8')
                return dict(path=name, sha256=hashlib.sha256(path.read_bytes()).hexdigest())
            identity, commit, digest = 'source', 'a' * 40, 'sha256:' + 'b' * 64
            run = write('run.json', dict(exitCode=0, sourceIdentityBeforeRun=identity,
                sourceIdentityAfterRun=identity, logSha256='c' * 64))
            capture = write('capture.json', dict(scope='candidate-build', sourceIdentity=identity,
                sourceCommit=commit, imageDigest=digest, regressionLogSha256='c' * 64))
            build = write('build.json', dict(sourceIdentity=identity, sourceCommit=commit, imageDigest=digest))
            review = dict(schemaVersion=1, sourceIdentity=identity, sourceCommit=commit, imageDigest=digest,
                scope='candidate-build', decision='APPROVED', captureReport=capture,
                regressionRecord=run, buildEvidence=build, findings=['Reviewed indexed states'])
            ref = write('review.json', review)
            with patch('collect_visual.verify_report') as check:
                self.assertEqual(validate_review(root, [ref, capture, run, build], identity), review)
                check.assert_called_once()
                with self.assertRaises(ValueError):
                    validate_review(root, [ref, capture, run], identity)


if __name__ == '__main__':
    unittest.main()
