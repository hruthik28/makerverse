"""Require GitHub-signed provenance for the exact candidate before deployment."""
import re
import subprocess
import sys


def command(repository, commit, digest):
    if (not re.fullmatch(r'[a-z0-9_.-]+/[a-z0-9_.-]+', repository)
            or not re.fullmatch(r'[0-9a-f]{40}', commit)
            or not re.fullmatch(r'sha256:[0-9a-f]{64}', digest)):
        raise ValueError('Invalid candidate identity')
    image = f'ghcr.io/{repository}@{digest}'
    return ['gh', 'attestation', 'verify', 'oci://' + image, '--repo', repository,
            '--signer-workflow', repository + '/.github/workflows/candidate.yml',
            '--source-digest', commit, '--source-ref', 'refs/heads/main',
            '--deny-self-hosted-runners']


def verify(repository, commit, digest):
    args = command(repository, commit, digest)
    try:
        subprocess.run(args, check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL,
                       timeout=180)
    except (OSError, subprocess.SubprocessError) as error:
        raise ValueError('Candidate provenance verification failed') from error


if __name__ == '__main__':
    try:
        if len(sys.argv) != 4:
            raise ValueError('Repository, commit and digest required')
        verify(*sys.argv[1:])
    except ValueError as error:
        raise SystemExit(str(error)) from None
    print('Candidate GitHub build provenance verified.')
