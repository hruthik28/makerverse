"""Versioned owner decisions and bounded AI execution evidence."""
import hashlib
import re
from pathlib import Path

OWNER_PATH = 'docs/governance/OWNER-AI-GOVERNANCE-2.md'
OWNER_SHA256 = 'b9fc70c8596a1407b4bdca9a3977b6925b21c15d8d96a9fdd80403f53116c377'
SHARED = frozenset({'shared-assistance', 'shared-assistance-implementation',
                    'shared-workflow', 'shared-workflow-implementation'})
ORIGINAL_PAPER = '3075b2afc8a33a025a6129580f00b79d461bfebf1d2c153e6825dc5d863f65'
BASELINE_SHA256 = '3ea286d269388dca487c4ba22e465ebf9cc4f7d93dc600830108db1991cda4bd'
BASELINE_BLOB = '6b3a1edf618f9c26a2b779591526e365bb674849'
SEARCH_SHA256 = '47f4484358c760f8c6cc88417efdaddf91c658c408834ba5c0166637de79ce15'
PAPER_PATH = 'backend/src/test/java/com/makerverse/platform/projects/PaperProjectPersistencePostgresIntegrationTest.java'
DELEGATED = frozenset({'od07-owner', 'visual-owner', 'paper-owner', 'paper-activation'})
OWNER3_PATH = 'docs/governance/OWNER-AI-GOVERNANCE-3.md'
OWNER3_SHA256 = 'bbf65ffbea0e38d4a75c10983012b5a9b68ac2ec9f72d50866e85e5c21dd7d93'
SCOPE_APPROVALS = frozenset({'shared-assistance', 'shared-workflow'})
CAPABILITIES = ['Book', 'Brick', 'Paper', 'Shared Assistance', 'Shared Workflow']


def checked_ref(root, ref):
    if not isinstance(ref, dict) or set(ref) != {'path', 'sha256'}:
        raise ValueError('Invalid governance reference')
    name = ref['path']
    if not isinstance(name, str) or '\\' in name or Path(name).is_absolute() or '..' in Path(name).parts:
        raise ValueError('Invalid governance path')
    path = (root / name).resolve()
    if not path.is_relative_to(root.resolve()) or not path.is_file():
        raise ValueError('Missing governance artifact')
    if not re.fullmatch('[0-9a-f]{64}', str(ref['sha256'])) or hashlib.sha256(path.read_bytes()).hexdigest() != ref['sha256']:
        raise ValueError('Governance artifact hash mismatch: ' + name)
    return path


def validate_governance(root, registry):
    if registry.get('schemaVersion') == 3:
        policy = registry.get('governance')
        if (not isinstance(policy, dict) or set(policy) != {'policyId', 'ownerDecision', 'executor',
                'exclusions', 'delegatedGates', 'paperRebaseline', 'releaseAuthorization', 'includedCapabilities',
                'acceptanceTargets'}
                or policy['policyId'] != 'MAKERVERSE-AI-GOVERNANCE-3'
                or policy['ownerDecision'] != {'path': OWNER3_PATH, 'sha256': OWNER3_SHA256}
                or policy['exclusions'] != [] or policy['includedCapabilities'] != CAPABILITIES
                or policy['acceptanceTargets'] != {'concurrentActiveUsers': 25}):
            raise ValueError('Version 3 owner scope cannot be narrowed')
        checked_ref(root, policy['ownerDecision'])
        # Reuse the sealed historical baseline checks without applying version 2 scope.
        historical = dict(registry, schemaVersion=2, governance=dict(policy))
        historical['governance'].pop('includedCapabilities')
        historical['governance'].pop('acceptanceTargets')
        historical['governance'].update(policyId='MAKERVERSE-AI-GOVERNANCE-2',
            ownerDecision={'path': OWNER_PATH, 'sha256': OWNER_SHA256}, exclusions=list(SHARED))
        validate_governance(root, historical)
        gates = {g['id']: g for g in registry['gates']}
        if (not SHARED <= gates.keys() or any(gates[g].get('kind') == 'applicability' for g in SHARED)
                or any(gates[g].get('implemented') is False for g in SHARED & {
                    'shared-assistance', 'shared-workflow'})):
            raise ValueError('Included shared gates must remain applicable')
        if (gates.get('paper-runtime', {}).get('kind') != 'local'
                or gates.get('paper-activation', {}).get('kind') != 'authorization'
                or any(g['kind'] == 'applicability' and g['id'] != 'legacy-data' for g in gates.values())):
            raise ValueError('Included capabilities cannot be excluded')
        required_tests = {'shared-assistance-implementation': (
                              {'ProjectCollaborationPostgresIntegrationTest', 'ProjectCollaborationTransitionTest'},
                              {'shared-project.spec.ts'}),
                          'shared-workflow-implementation': (
                              {'ProjectCollaborationPostgresIntegrationTest', 'ProjectCollaborationTransitionTest'},
                              {'shared-project.spec.ts'}),
                          'paper-runtime': ({'PaperCalculationServiceTest', 'PaperMultiCopyExportTest',
                                             'PaperProjectHttpPostgresIntegrationTest'}, {'paper-calculation.spec.ts'})}
        for gid, (tests, browser) in required_tests.items():
            gate = gates.get(gid, {})
            if (gate.get('kind') != 'local' or not tests <= set(gate.get('tests', []))
                    or not browser <= set(gate.get('browserTests', []))):
                raise ValueError('Included capability acceptance coverage missing: ' + gid)
        return policy
    policy = registry.get('governance')
    if registry.get('schemaVersion') != 2 or not isinstance(policy, dict):
        raise ValueError('Version 2 governance required')
    if set(policy) != {'policyId', 'ownerDecision', 'executor', 'exclusions', 'delegatedGates',
                       'paperRebaseline', 'releaseAuthorization'} or policy['policyId'] != 'MAKERVERSE-AI-GOVERNANCE-2':
        raise ValueError('Invalid governance policy')
    if policy['ownerDecision'] != {'path': OWNER_PATH, 'sha256': OWNER_SHA256}:
        raise ValueError('Owner decision must be the recorded instruction')
    checked_ref(root, policy['ownerDecision'])
    if (policy['executor'] != 'AI' or not isinstance(policy['exclusions'], list)
            or len(policy['exclusions']) != len(SHARED) or set(policy['exclusions']) != SHARED
            or not isinstance(policy['delegatedGates'], list) or len(policy['delegatedGates']) != len(DELEGATED)
            or set(policy['delegatedGates']) != DELEGATED):
        raise ValueError('Governance scope mismatch')
    gates = {g['id']: g for g in registry['gates']}
    paper = policy['paperRebaseline']
    if (set(paper) != {'gate', 'originalSha256', 'historicalCustody', 'baseline', 'custodyReport', 'source'}
            or paper['gate'] != 'paper-history' or paper['historicalCustody'] != 'NOT_ESTABLISHED'
            or paper['originalSha256'] != ORIGINAL_PAPER
            or gates['paper-history'].get('historicalSha256') != ORIGINAL_PAPER
            or paper['baseline']['path'] != 'docs/governance/baselines/paper-persistence-governance-2.snapshot'
            or paper['baseline']['sha256'] != BASELINE_SHA256
            or paper['custodyReport']['path'] != 'docs/governance/PAPER-HISTORY-SEARCH-1.md'
            or paper['custodyReport']['sha256'] != SEARCH_SHA256
            or not SHARED <= gates.keys()):
        raise ValueError('Invalid historical rebaseline')
    baseline = checked_ref(root, paper['baseline']).read_bytes()
    source = paper['source']
    blob = hashlib.sha1(b'blob ' + str(len(baseline)).encode() + b'\0' + baseline).hexdigest()
    if (set(source) != {'commit', 'path', 'gitBlob'} or source['path'] != PAPER_PATH
            or source['commit'] != '839508b50ec25b72b2a6c9731ce8e4c8a5498020'
            or source['gitBlob'] != blob or blob != BASELINE_BLOB):
        raise ValueError('Baseline Git identity mismatch')
    checked_ref(root, paper['custodyReport'])
    # The actual grant is supplied out of band in protected release evidence.
    if policy['releaseAuthorization'] != 'EXPLICIT_PROTECTED_OWNER_GRANT':
        raise ValueError('Explicit production release authorization policy required')
    return policy


def validate_release_grant(grant, commit=None, digest=None, service=None):
    fields = {'schemaVersion', 'decision', 'ownerInstruction', 'instructionSha256',
              'sourceCommit', 'imageDigest', 'serviceId'}
    if (not isinstance(grant, dict) or set(grant) != fields or grant['schemaVersion'] != 1
            or grant['decision'] != 'APPROVE_PRODUCTION_RELEASE'
            or not isinstance(grant['ownerInstruction'], str)
            or hashlib.sha256(grant['ownerInstruction'].encode('utf-8')).hexdigest() != grant['instructionSha256']
            or not re.fullmatch('[0-9a-f]{40}', str(grant['sourceCommit']))
            or not re.fullmatch('sha256:[0-9a-f]{64}', str(grant['imageDigest']))
            or not re.fullmatch('srv-[a-z0-9]+', str(grant['serviceId']))
            or any(str(grant[k]) not in grant['ownerInstruction'] for k in
                   ('decision', 'sourceCommit', 'imageDigest', 'serviceId'))
            or any(expected is not None and grant[k] != expected for k, expected in
                   (('sourceCommit', commit), ('imageDigest', digest), ('serviceId', service)))):
        raise ValueError('Explicit source-bound owner release grant required')


def validate_execution(record, policy):
    """Check attribution after the enclosing attestation signature has been verified."""
    execution = record.get('execution')
    if (not isinstance(execution, dict) or set(execution) != {'type', 'executorId', 'tool', 'runId', 'command'}
            or execution['type'] != 'AI'
            or execution['executorId'] != record.get('authorityIdentity')
            or any(not isinstance(execution[k], str) or not execution[k].strip()
                   for k in ('executorId', 'tool', 'runId', 'command'))
            or record.get('ownerDecision') != policy['ownerDecision']):
        raise ValueError('Bound AI execution and owner decision required')
    if record['kind'] in ('owner', 'authorization') and record['gate'] not in policy['delegatedGates']:
        if record['gate'] != 'release':
            raise ValueError('Owner has not delegated this approval')
        validate_release_grant(record.get('releaseGrant'))
