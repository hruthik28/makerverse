"""Validate sanitized, source-bound security observations in a signed target submission.

The caller must authenticate the enclosing submission through the pinned target
attestation. This module checks consistency only and never contacts a target.
"""
import importlib.util
import ipaddress
from pathlib import Path
import re

from evaluate import load, sha, timestamp, verify_artifact

CURSOR_OUTCOMES = {
    'active-encrypt': 'ACTIVE', 'decrypt-only': 'DECRYPT_ONLY', 'revoked': 'REJECTED',
    'unavailable': 'REJECTED', 'stale-response': 'REJECTED', 'replayed-response': 'REJECTED',
    'rotation-recovery': 'PASS', 'nonce-uniqueness': 'UNIQUE', 'clock-fenced': 'FENCED',
}
DOCUMENTATION_NETWORKS = tuple(map(ipaddress.ip_network, (
    '192.0.2.0/24', '198.51.100.0/24', '203.0.113.0/24', '2001:db8::/32')))


def exact(value, fields):
    if not isinstance(value, dict) or set(value) != set(fields):
        raise ValueError('Invalid sanitized security document fields')


def check_time(value, observed, now, max_age):
    stamp = timestamp(value)
    if stamp > observed or stamp > now or (max_age is not None and (now - stamp).total_seconds() > max_age):
        raise ValueError('Security observation is future or stale')


def validate_security_observations(root, attachments, gate, identity, environment, authorization,
                                   observed, now, max_age):
    if 'target-identity' not in attachments:
        raise ValueError('Target identity attachment required')
    target = load(attachments['target-identity'])
    fields = {'schemaVersion', 'environmentId', 'sourceIdentity', 'sourceCommit', 'imageDigest',
              'authorizationReference', 'observedAt'}
    if gate == 'proxy-target':
        fields.update(('addressMappingVerified', 'sourcePolicySha256', 'sourceObservationsSha256'))
    exact(target, fields)
    if (type(target['schemaVersion']) is not int or target['schemaVersion'] != 1 or target['environmentId'] != environment or
            target['sourceIdentity'] != identity or target['authorizationReference'] != authorization or
            not isinstance(target['sourceCommit'], str) or not re.fullmatch('[0-9a-f]{40}', target['sourceCommit']) or
            not isinstance(target['imageDigest'], str) or not re.fullmatch('sha256:[0-9a-f]{64}', target['imageDigest'])):
        raise ValueError('Target identity binding mismatch')
    check_time(target['observedAt'], observed, now, max_age)
    if gate == 'proxy-target':
        if any(not isinstance(target[k], str) or not re.fullmatch('[0-9a-f]{64}', target[k])
               for k in ('sourcePolicySha256', 'sourceObservationsSha256')):
            raise ValueError('Custodian original ingress evidence hashes required')
        if target['addressMappingVerified'] is not True or not {'ingress-policy', 'ingress-observations'} <= set(attachments):
            raise ValueError('Custodian-verified sanitized ingress mapping required')
        spec = importlib.util.spec_from_file_location('ingress_validator', Path(__file__).resolve().parents[1] / 'security/verify_ingress_observations.py')
        module = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(module)
        raw, policy = module.read_document(attachments['ingress-policy'])
        _, observations = module.read_document(attachments['ingress-observations'])
        if any(policy.get(k) != target[k] for k in ('environmentId', 'sourceCommit', 'imageDigest')):
            raise ValueError('Ingress target identity mismatch')
        # Only documentation addresses may be included in the sanitized package.
        networks = [ipaddress.ip_network(v, strict=True) for v in policy['trustedPeerCidrs']]
        if any(not any(n.version == d.version and n.subnet_of(d) for d in DOCUMENTATION_NETWORKS) for n in networks):
            raise ValueError('Ingress addresses must be sanitized')
        addresses = list(policy['expectedClients'].values())
        for case in observations['cases']:
            addresses.extend(case[k] for k in ('peerIp', 'canonicalClientIp') if case[k] is not None)
            check_time(case['observedAt'], observed, now, max_age)
        if any(not any(ipaddress.ip_address(a) in d for d in DOCUMENTATION_NETWORKS) for a in addresses):
            raise ValueError('Ingress addresses must be sanitized')
        # The signed submission binds the policy hash. The signer must verify the
        # private mapping and original telemetry before signing.
        module.validate(raw, policy, observations, sha(attachments['ingress-policy']))
        return
    if gate != 'cursor-target' or 'cursor-observations' not in attachments:
        raise ValueError('Cursor observations required')
    data = load(attachments['cursor-observations'])
    exact(data, {'schemaVersion', 'environmentId', 'sourceIdentity', 'sourceCommit', 'imageDigest',
                 'authorizationReference', 'observedAt', 'cases'})
    if type(data['schemaVersion']) is not int or data['schemaVersion'] != 1 or any(data[k] != target[k] for k in (
            'environmentId', 'sourceIdentity', 'sourceCommit', 'imageDigest', 'authorizationReference')):
        raise ValueError('Cursor target identity mismatch')
    check_time(data['observedAt'], observed, now, max_age)
    if not isinstance(data['cases'], list) or len(data['cases']) != len(CURSOR_OUTCOMES):
        raise ValueError('Incomplete cursor observations')
    seen = set()
    for case in data['cases']:
        exact(case, {'id', 'outcome', 'observedAt', 'evidence'})
        cid = case['id']
        if not isinstance(cid, str) or cid not in CURSOR_OUTCOMES or cid in seen or case['outcome'] != CURSOR_OUTCOMES[cid]:
            raise ValueError('Cursor observation mismatch')
        seen.add(cid)
        check_time(case['observedAt'], timestamp(data['observedAt']), now, max_age)
        exact(case['evidence'], {'path', 'sha256'})
        detail = load(verify_artifact(root, case['evidence']))
        exact(detail, {'schemaVersion', 'caseId', 'environmentId', 'sourceIdentity', 'sourceCommit',
                       'imageDigest', 'authorizationReference', 'observedAt', 'outcome',
                       'keyReference', 'sourceEvidenceSha256'})
        if (type(detail['schemaVersion']) is not int or detail['schemaVersion'] != 1 or detail['caseId'] != cid or
                detail['observedAt'] != case['observedAt'] or detail['outcome'] != case['outcome'] or
                any(detail[k] != target[k] for k in ('environmentId', 'sourceIdentity', 'sourceCommit',
                                                    'imageDigest', 'authorizationReference')) or
                not isinstance(detail['keyReference'], str) or
                not re.fullmatch(r'key-[a-z0-9_-]{1,48}', detail['keyReference']) or
                not isinstance(detail['sourceEvidenceSha256'], str) or
                not re.fullmatch(r'[0-9a-f]{64}', detail['sourceEvidenceSha256'])):
            raise ValueError('Cursor evidence binding mismatch')
    if seen != set(CURSOR_OUTCOMES):
        raise ValueError('Incomplete cursor observations')
