import copy
import importlib.util
import os
from pathlib import Path
import unittest

spec = importlib.util.spec_from_file_location('assess', Path(__file__).with_name('assess.py'))
assess = importlib.util.module_from_spec(spec)
spec.loader.exec_module(assess)


class AssessmentTests(unittest.TestCase):
    def setUp(self):
        self.policy = assess.load(assess.HERE / 'policy.json')
        manifest = os.environ.get('AI_ONLY_TEST_MANIFEST')
        if manifest:
            campaign = assess.safe(manifest).parent
        else:
            pointer = assess.load(assess.ROOT / 'docs/closure/v1-current-baseline.json')
            campaign = assess.ROOT / pointer['campaign']
        self.evaluation = assess.load(campaign / 'evaluation/evaluation.json')

    def test_only_visual_criterion_changes(self):
        rows = assess.derive(self.evaluation, self.policy, ['Verified current visual evidence'])
        self.assertEqual({r['id']: r['after'] for r in rows if r['before'] != r['after']},
                         {'visual-owner': 'PASS_LOCAL', 'paper-owner': 'BLOCKED_EXTERNAL_EVIDENCE'})
        self.assertEqual(next(r for r in rows if r['id'] == 'release')['after'], 'NOT_AUTHORIZED')

    def test_missing_visual_evidence_fails_closed(self):
        with self.assertRaises(ValueError):
            assess.derive(self.evaluation, self.policy, [])

    def test_unclassified_or_failed_gates_are_rejected(self):
        policy = copy.deepcopy(self.policy)
        del policy['rules']['security-target']
        with self.assertRaises(ValueError):
            assess.derive(self.evaluation, policy, ['verified'])
        evaluation = copy.deepcopy(self.evaluation)
        evaluation['gates'][0]['status'] = 'FAILED'
        with self.assertRaises(ValueError):
            assess.derive(evaluation, self.policy, ['verified'])

    def test_visual_dependency_is_required(self):
        evaluation = copy.deepcopy(self.evaluation)
        next(g for g in evaluation['gates'] if g['id'] == 'responsive-and-accessible-workflows')['status'] = 'FAILED'
        with self.assertRaises(ValueError):
            assess.derive(evaluation, self.policy, ['verified'])

    def test_paper_readiness_needs_private_and_environment_evidence(self):
        rows = {r['id']: r for r in assess.derive(self.evaluation, self.policy, ['verified'])}
        self.assertEqual(rows['paper-owner']['after'], 'BLOCKED_EXTERNAL_EVIDENCE')
        self.assertEqual(rows['paper-activation']['after'], 'NOT_AUTHORIZED')
        evaluation = copy.deepcopy(self.evaluation)
        next(g for g in evaluation['gates'] if g['id'] == 'paper-pdf-and-svg-zip')['status'] = 'IMPLEMENTED_UNVERIFIED'
        with self.assertRaises(ValueError):
            assess.derive(evaluation, self.policy, ['verified'])

    def test_manifest_pin_required(self):
        with self.assertRaises(ValueError):
            assess.assess('docs/closure/v1-current-baseline.json', '0' * 64)


if __name__ == '__main__':
    unittest.main()
