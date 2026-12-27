"""Offline validation of a candidate's GitHub run and published scan manifest.

This does not authenticate release or migration approval. No such approval
verifier is currently configured, so deployment must remain blocked.
"""
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess

from candidate_evidence import validate as validate_scan


def validate(run, jobs, manifest, scan_bytes, repository, commit, digest):
    if not re.fullmatch(r'[0-9a-f]{40}', commit) or not re.fullmatch(r'sha256:[0-9a-f]{64}', digest):
        raise ValueError('Invalid candidate identity')
    if not re.fullmatch(r'[a-z0-9_.-]+/[a-z0-9_.-]+', repository.lower()):
        raise ValueError('Invalid repository')
    if (run.get('head_sha') != commit or run.get('head_branch') != 'main'
            or run.get('event') != 'workflow_dispatch' or run.get('conclusion') != 'success'
            or run.get('path') != '.github/workflows/candidate.yml'):
        raise ValueError('Candidate workflow did not succeed on main')
    # Reject truncated job listings, including reruns with ambiguous publish jobs.
    entries = jobs.get('jobs', [])
    if jobs.get('total_count') != len(entries):
        raise ValueError('Incomplete job listing')
    publish = [job for job in entries if job.get('name') == 'publish']
    if len(publish) != 1 or publish[0].get('conclusion') != 'success':
        raise ValueError('Candidate publication was not successful')
    expected = f'ghcr.io/{repository.lower()}@{digest}'
    if (manifest.get('sourceCommit') != commit or manifest.get('publishedImage') != expected
            or not re.fullmatch(r'sha256:[0-9a-f]{64}', manifest.get('localImageId', ''))
            or not re.fullmatch(r'[0-9a-f]{64}', manifest.get('sbomSha256', ''))
            or not re.fullmatch(r'[0-9a-f]{64}', manifest.get('scanEvidenceSha256', ''))):
        raise ValueError('Candidate manifest does not match')
    if hashlib.sha256(scan_bytes).hexdigest() != manifest['scanEvidenceSha256']:
        raise ValueError('Candidate scan evidence hash does not match')
    scan = json.loads(scan_bytes)
    validate_scan(scan, manifest['localImageId'], commit, commit)
    if scan['sbomSha256'] != manifest['sbomSha256']:
        raise ValueError('Candidate SBOM identity does not match')


def verify_release_authorization(reference, commit, digest):
    from release_authorization import decode, verify, ROOT, source_identity, parse
    from evaluate import evaluate, trusted_records
    from current_release_evidence import renew
    import datetime as dt
    import tempfile
    import subprocess
    required = ('MAKERVERSE_RELEASE_SERVICE_ID', 'MAKERVERSE_RELEASE_TRUST_POLICY_B64',
                'MAKERVERSE_RELEASE_TRUST_SHA256', 'MAKERVERSE_RELEASE_EVIDENCE_B64',
                'MAKERVERSE_V1_TRUST_POLICY_B64', 'MAKERVERSE_V1_TRUST_SHA256')
    if not all(os.environ.get(name) for name in required):
        raise ValueError('Protected release trust configuration is not configured')
    checkout = subprocess.check_output(['git', 'rev-parse', 'HEAD'], cwd=ROOT, text=True).strip()
    dirty = subprocess.check_output(['git', 'status', '--porcelain', '--untracked-files=all'], cwd=ROOT)
    if checkout != commit or dirty:
        raise ValueError('Verifier checkout differs from candidate')
    service, policy, pin, evidence, v1_policy, v1_pin = (os.environ[name] for name in required)
    registry = parse((ROOT / 'ops/readiness/requirements.json').read_bytes())
    identity = source_identity(ROOT)
    # The independent pin is supplied by the protected environment, never the bundle.
    local = ROOT / '.local'
    if local.is_symlink():
        raise ValueError('Unsafe local evidence directory')
    local.mkdir(exist_ok=True)
    with tempfile.TemporaryDirectory() as directory, tempfile.TemporaryDirectory(
            prefix='release-verification-', dir=local) as evidence_directory:
        policy_path = Path(directory) / 'policy.json'
        policy_path.write_bytes(decode(v1_policy))
        trusted = trusted_records(ROOT, policy_path, v1_pin)
        current_path = renew(ROOT, commit, Path(evidence_directory) / 'index')
        current = parse(current_path.read_bytes())
        evaluated = evaluate(ROOT, registry, current, identity, dt.datetime.now(dt.timezone.utc), trusted)
        if parse(decode(policy)).get('schemaVersion') == 2:
            from governance_v2 import project
            from evaluate import registry_identity
            projected = project(dict(gates=evaluated, registrySha256=registry_identity(registry),
                                     sourceIdentity=identity, release='BLOCKED'))
            evaluated = projected['gates']
        return verify(reference, commit, digest, service, decode(policy), pin, decode(evidence),
                      identity, registry, evaluated)


def main():
    parser = argparse.ArgumentParser()
    for name in ('run', 'jobs', 'manifest', 'scan'):
        parser.add_argument('--' + name, required=True, type=Path)
    for name in ('repository', 'commit', 'digest'):
        parser.add_argument('--' + name, required=True)
    args = parser.parse_args()
    try:
        documents = [json.loads(path.read_text(encoding='utf-8')) for path in
                     (args.run, args.jobs, args.manifest)]
        validate(*documents, args.scan.read_bytes(), args.repository, args.commit, args.digest)
        verify_release_authorization(os.environ.get('EVIDENCE_REFERENCE', ''), args.commit, args.digest)
    except (OSError, ValueError, TypeError, AttributeError, KeyError, subprocess.CalledProcessError):
        raise SystemExit('Deployment evidence verification failed; deployment remains blocked.') from None
    print('Candidate and scoped release authorization verified.')


if __name__ == '__main__':
    main()
