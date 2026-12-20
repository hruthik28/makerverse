# Invalid current-source regression attempt

This package records a failed local attempt. It supplies no accepted regression or release authorization.

The canonical campaign and complete regression log remain in docs/evidence/operational-readiness-9f56a9c1137e4c9b85efe2687f3754ea. The canonical manifest passed byte-inventory checks, but the repository campaign verifier rejected its failed stages. The source and automation identities matched before and after.

The gate comparison uses the prior registered preflight and the default evaluator after the failed run. The failed regression was never registered as passing evidence. The report identifies the remaining failures and limitations.

Verify this diagnostic package using the separately retained manifest digest.

    python -B ops/verification/verify-qa-accessibility.py <package> --expected-sha256 <digest>
    pwsh -NoProfile -File ops/verification/Test-QaAccessibilityPackage.ps1 -Directory <package> -ExpectedManifestSha256 <digest>