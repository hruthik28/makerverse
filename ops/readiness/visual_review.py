"""Validate a source- and image-bound AI review of candidate captures."""
import re

from evaluate import load, verify_artifact


def validate_review(root, refs, identity):
    if not refs:
        raise ValueError('Candidate visual review required')
    review = load(verify_artifact(root, refs[0]))
    fields = {'schemaVersion', 'sourceIdentity', 'sourceCommit', 'imageDigest', 'scope',
              'decision', 'captureReport', 'regressionRecord', 'buildEvidence', 'findings'}
    if (not isinstance(review, dict) or set(review) != fields or review['schemaVersion'] != 1
            or review['sourceIdentity'] != identity or review['scope'] != 'candidate-build'
            or review['decision'] != 'APPROVED' or not re.fullmatch('[0-9a-f]{40}', str(review['sourceCommit']))
            or not re.fullmatch('sha256:[0-9a-f]{64}', str(review['imageDigest']))
            or not isinstance(review['findings'], list) or not review['findings']
            or any(not isinstance(f, str) or not f.strip() for f in review['findings'])):
        raise ValueError('Invalid candidate visual disposition')
    for key in ('captureReport', 'regressionRecord', 'buildEvidence'):
        if review[key] not in refs:
            raise ValueError('Visual evidence must be bound to the attestation')
    capture_path = verify_artifact(root, review['captureReport'])
    capture = load(capture_path)
    run = load(verify_artifact(root, review['regressionRecord']))
    build = load(verify_artifact(root, review['buildEvidence']))
    if (capture.get('scope') != 'candidate-build' or capture.get('sourceIdentity') != identity
            or capture.get('imageDigest') != review['imageDigest']
            or capture.get('sourceCommit') != review['sourceCommit']
            or run.get('exitCode') != 0 or run.get('sourceIdentityBeforeRun') != identity
            or run.get('sourceIdentityAfterRun') != identity
            or capture.get('regressionLogSha256') != run.get('logSha256')
            or build != {'sourceCommit': review['sourceCommit'], 'imageDigest': review['imageDigest'],
                         'sourceIdentity': identity}):
        raise ValueError('Visual build or regression identity mismatch')
    from collect_visual import verify_report
    verify_report(capture, capture_path.parent, run)
    return review
