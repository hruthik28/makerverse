import copy
import hashlib
import json
import unittest
from pathlib import Path
from governance_v2 import project, POLICY, POLICY_SHA256, policy_identity

class GovernanceTests(unittest.TestCase):
    def report(self):
        from evaluate import load, ROOT, registry_identity
        # This projection is historical. Its policy pins the sealed v2 registry.
        registry=load(ROOT/'docs/governance/registry-pre-governance-v2.json')
        return dict(registrySha256=registry_identity(registry), sourceIdentity='source-set-sha256:test',
                    release='BLOCKED', gates=[dict(id=g['id'],status=(
                        'NOT_AUTHORIZED' if g['id'] in ('shared-assistance','shared-workflow') else
                        'NOT_SATISFIED' if g['id'] in ('shared-assistance-implementation','shared-workflow-implementation') else
                        'NOT_AUTHORIZED' if g['id']=='release' else 'NOT_SATISFIED')) for g in registry['gates']])

    def test_only_shared_scope_changes(self):
        report=self.report()
        original=copy.deepcopy(report)
        result=project(report)
        self.assertEqual(report,original)
        changed={g['id'] for g in result['gates'] if g['status']!=g['originalStatus']}
        self.assertEqual(changed,{'shared-assistance','shared-workflow','shared-assistance-implementation','shared-workflow-implementation'})
        self.assertEqual(result['release'],'BLOCKED')

    def test_wrong_registry_rejected(self):
        report=self.report()
        report['registrySha256']='0'*64
        with self.assertRaises(ValueError): project(report)

    def test_duplicate_or_missing_gate_rejected(self):
        report=self.report()
        report['gates'].append(report['gates'][0])
        with self.assertRaises(ValueError): project(report)
        report=self.report()
        report['gates'].pop()
        with self.assertRaises(ValueError): project(report)

    def test_release_requires_verified_authorization_and_all_effective_dependencies(self):
        report=self.report()
        release=next(g for g in report['gates'] if g['id']=='release')
        release.update(status='NOT_SATISFIED',checks=['pinned authority attestation verified'],
                       dependencies=[dict(id='shared-assistance')])
        self.assertEqual(next(g['status'] for g in project(report)['gates'] if g['id']=='release'),
                         'PASS_OWNER_APPROVED')
        release['checks']=[]
        self.assertEqual(next(g['status'] for g in project(report)['gates'] if g['id']=='release'),
                         'NOT_SATISFIED')
        release['checks']=['pinned authority attestation verified']
        release['dependencies'].append(dict(id='paper-history'))
        self.assertEqual(next(g['status'] for g in project(report)['gates'] if g['id']=='release'),
                         'NOT_SATISFIED')


    def test_policy_is_pinned(self):
        self.assertEqual(policy_identity(json.loads(POLICY.read_text(encoding="utf-8-sig"))),POLICY_SHA256)

    def test_failed_shared_evidence_not_waived(self):
        report=self.report()
        next(g for g in report['gates'] if g['id']=='shared-assistance')['status']='FAILED'
        with self.assertRaises(ValueError): project(report)

if __name__=='__main__': unittest.main()
