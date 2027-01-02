# Paper trust administrator execution checklist

This procedure is for an independent security administrator on a protected review host. It performs local intake and journal writes only. It grants no hosted execution or release authority. No pin, key, signature or approval is provided by this repository.

## Preconditions and independent verification

1. Establish a reviewer-controlled checkout and Python installation. Verify the reviewed commit, interpreter, imports and executable search path independently. Remove untrusted Python path and user-site overrides in the managed runner. Restrict write and administrative access to the verifier, checkout, policy, evidence, journal, output directory and their ancestors. A submitter or application developer must not control them. Stop if this cannot be established.
2. Verify the intended candidate's actual source commit, image digest, environment and source-set identity through the deployment authority. The source commit must exist in this checkout and match the application source files. Verify the registry identity and the current protected baseline. A source commit alone does not prove a running image.
3. Obtain the public policy, actual signed records, their scopes and artifacts through the authorities. Independently verify the signers, roles, gate and kind, signature and scope. Use the [role inventory](SECURITY_ADMIN_TRUST_BOOTSTRAP_20270102.md) and [authority contracts](../../ops/readiness/authority-contracts.json). The time signer must be independent of all record signers. Do not accept a self-asserted identity or unsigned record.
4. The policy must follow [the schema](../../ops/readiness/trust-policy.schema.json), contain at least one actual signed record and include the independently scoped time key. Include all records required by the current baseline and any supporting target authorizations. For a target result, the supporting same-gate authorization belongs in the pinned policy, but not as a second gate record in the submitted evidence bundle. The signed target record references that authorization. Submit at most one regular record per gate. Supplemental receipts are tracked separately and do not close gates. All policy records are revalidated at intake time. If a supporting record has expired, obtain a replacement from its authority. Never edit or redate a signed record.
5. Obtain the policy fingerprint via a second trusted channel. Compare SHA-256 of the exact policy bytes with that independently received fingerprint. Stop on mismatch. The administrator installs only the approved fingerprint using the protected host configuration process. Windows requires the system common application data MAKERVERSE directory and trust-policy.sha256, owned by SYSTEM or Administrators, with write, delete, ownership and permission changes restricted to those principals. Unix requires root-owned /etc/makerverse and /etc/makerverse/trust-policy.sha256 without group or other write access. Reject reparse points and symlinks. Independently verify effective access and ancestor permissions. Do not install a pin supplied solely by a submitter.
6. Retain the administrator's identity, approval, reviewed verifier commit and hashes, policy digest comparison reference, access-control evidence and time-authority designation in the protected audit system. The repository cannot attest host isolation. On uncertainty stop.

## Prepare the protected inputs

The following PowerShell commands run from the protected checkout root. Use the independently approved Python executable. Paths entered for bundle and baseline are repository-relative with forward slashes. Their files and all artifact references must resolve inside the checkout. Policy, time proof, journal and report paths may be absolute and must be protected. Choose new output paths with existing protected parent directories. Do not put private keys or credentials in any input.

    Remove-Item Env:PYTHONPATH, Env:PYTHONHOME, Env:PYTHONSTARTUP -ErrorAction SilentlyContinue
    $python = Read-Host 'Absolute path to approved Python executable'
    $policy = Read-Host 'Absolute path to reviewed public policy'
    $pin = Read-Host 'Independently received lowercase SHA-256 fingerprint'
    $bundle = Read-Host 'Repository-relative submitted evidence JSON'
    $baseline = Read-Host 'Repository-relative current protected baseline JSON'
    $proof = Read-Host 'Absolute path for fresh signed time proof'
    $journal = Read-Host 'Absolute path to protected receipt database'
    $report = Read-Host 'New absolute path for successful intake report'
    $reject = Read-Host 'New absolute path for rejection audit'
    $environment = Read-Host 'Independently verified environment ID'
    $commit = Read-Host 'Independently verified 40-character source commit'
    $image = Read-Host 'Independently verified sha256 image digest'
    $head = Read-Host 'Independently retained journal head'
    if ($pin -cnotmatch '^[0-9a-f]{64}$' -or $head -cnotmatch '^[0-9a-f]{64}$') { throw 'Invalid fingerprint or checkpoint' }
    if ((Get-FileHash -Algorithm SHA256 -LiteralPath $policy).Hash.ToLowerInvariant() -cne $pin) { throw 'Policy fingerprint mismatch' }
    if ((Test-Path -LiteralPath $report) -or (Test-Path -LiteralPath $reject)) { throw 'Output already exists' }
    & $python -s -B -c "import sys; sys.path.insert(0,'ops/readiness'); from evaluate import read_managed_trust_pin; sys.exit(0 if read_managed_trust_pin() == sys.argv[1] else 1)" $pin
    if ($LASTEXITCODE -ne 0) { throw 'Managed pin unavailable or mismatched' }
    & $python -s -B ops/readiness/authority_contracts.py
    if ($LASTEXITCODE -ne 0) { throw 'Contract audit failed' }

The contract audit should report 43 reachable gates. If the journal already exists, run the following read-only check and independently compare headSha256 with the retained checkpoint. Its output is protected audit data.

    & $python -s -B ops/readiness/receipt_journal.py --database $journal
    if ($LASTEXITCODE -ne 0) { throw 'Journal verification failed' }

For a genuinely new journal only, the independently recorded initial head is 64 zeroes and the database file must not exist. Never reset, truncate or recreate an existing journal to retry. Stop if its ownership, history or checkpoint is uncertain.

## Run challenge-bound intake

The command below writes the protected local journal on success and creates a new report. It does not change hosted systems. Start the independent time-authority channel before running it. The command prints a random challenge and waits for Enter. The time authority must independently sign the exact challenge, source, registry, environment, commit, image and UTC interval in the time-proof schema at the designated path. Press Enter only after that proof is available. The challenge expires after 120 seconds, and uncertainty must be at most two seconds. The validator uses a conservative upper bound of proof latest UTC plus 120 seconds. Abort and restart with a fresh challenge if the window is missed.

    & $python -s -B ops/readiness/intake_authority.py --trust-policy $policy --trust-sha256 $pin --evidence $bundle --baseline-evidence $baseline --time-proof $proof --environment-id $environment --source-commit $commit --image-digest $image --receipt-db $journal --journal-head $head --output $report --rejection-report $reject
    if ($LASTEXITCODE -ne 0) { throw 'Intake failed. Inspect protected rejection and journal before any retry.' }

Expected success is VERIFIED_FOR_INTAKE and exit 0. The report contains the validated record summaries, transitions, journal head, preview and candidateEvidenceForReview. A failure exits nonzero. Invalid signatures, roles, scope, expiry, replay, journal mismatch, stale time or missing artifacts must stop intake. Rejection reports contain hashes and a reason category, not an approval. If output fails after the journal commit, inspect the journal and escalate for controlled recovery. Do not retry or reset it blindly.

## Export and reevaluate

1. Inspect the successful report and the journal with receipt_journal.py. Verify the new journal head and its previous head against the independently retained prior checkpoint. Retain the new head independently. If these disagree, stop.
2. Enter the independently retained new head and a new repository-relative output path under the protected checkout. The export verifies the journal chain, report records and transitions, and the candidate hash committed to the journal. Older journal entries without this hash cannot be exported by this tool. Stop and request independent reconciliation in that case.

    $newHead = Read-Host 'Independently retained new journal head'
    $candidate = Read-Host 'New repository-relative candidate evidence JSON path'
    & $python -s -B ops/readiness/export_intake_candidate.py --report $report --database $journal --journal-head $newHead --output $candidate
    if ($LASTEXITCODE -ne 0) { throw 'Candidate export rejected' }

3. Review the exported file and signed records. Run the evaluator using the same protected policy and pin. The output directory must be new. The evaluator uses the host wall clock for its preview; independently compare it with trusted time. A preview is not a substitute for the challenge-bound intake or an execution authorization.

    $evaluation = Read-Host 'New protected evaluation directory'
    & $python -s -B ops/readiness/evaluate.py --evidence $candidate --trust-policy $policy --trust-sha256 $pin --output $evaluation
    $evaluationExit = $LASTEXITCODE
    if ($evaluationExit -eq 1) { throw 'Evaluation failed' }
    if ($evaluationExit -notin @(0,2)) { throw 'Unexpected evaluator exit' }

Exit 2 means BLOCKED and is expected while prerequisites remain. Exit 0 means READY_FOR_AUTHORIZED_RELEASE in the evaluator only. Inspect evaluation.json and evaluation.md, all dependencies and the journal transitions. No operation is authorized by this output. Supplemental evidence never directly advances a gate.

## Return to the authority owner

Return the protected administrator approval and ACL record, independent fingerprint comparison reference, verifier commit and hashes, signed policy and receipt references, signed time-proof hash, successful intake report or rejection audit, independently retained journal head and previous head, exported evidence hash and evaluation output hashes through the approved channel. Preserve original signed artifacts and the journal under controlled retention. Do not return private keys, credentials or personal mailbox content. Reevaluate after each accepted batch and record direct and dependency transitions separately. Keep all unresolved gates blocked.
