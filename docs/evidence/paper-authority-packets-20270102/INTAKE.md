# Independent authority intake

These are unsigned requests. A request grants no execution, release or
activation permission. Each role packet lists separate decisions. For target
results, obtain the separately signed same-gate authorization first. The
authorization and observation signers must have distinct identities and keys,
even when their role names match. The security administrator independently
controls the verifier, policy pin, journal and trusted time channel.

## Return artifacts

Use the [authority contracts](../../../ops/readiness/authority-contracts.json),
[attestation schema](../../../ops/readiness/attestation.schema.json),
[intake scope schema](../../../ops/readiness/intake-scope.schema.json) and
[target submission schema](../../../ops/readiness/target-submission.schema.json).
Supply the signed record, its hash-bound scope, and original redacted evidence
attachments. Bind the actual source identity, registry, environment, source
commit, image digest, authorized UTC window and unique nonce. Target evidence
must include its candidate identity, authorization reference, checks and
cleanup. Use the specialized contracts in the role packet and
[operations runbook](../../closure/PAPER_AUTHORITY_OPERATIONS_20270102.md).
The protected policy must contain the genuine records and independently
authorized public keys. The administrator verifies identities, role scopes,
fingerprint and access controls through independent channels. Never include
private keys or credentials. An unsigned request or local test is not a receipt.

## Protected journal intake

Follow the [administrator checklist](../../closure/PAPER_TRUST_ADMIN_EXECUTION_CHECKLIST_20270102.md)
for protected paths, independent pin installation and checkpoint verification.
From the protected checkout, the administrator enters approved values locally.
The submitted bundle contains at most one regular record per gate; supporting
authorizations are in the pinned policy. Use the reviewed current evidence
baseline, or the last journal-bound exported candidate for subsequent intake.
The time authority signs the fresh challenge in
[the time-proof schema](../../../ops/readiness/intake-time-proof.schema.json).
The commands write a local protected journal only after validation.

    $python = Read-Host 'Approved Python executable'
    $policy = Read-Host 'Protected public policy path'
    $pin = Read-Host 'Independently verified policy SHA-256'
    $bundle = Read-Host 'Repository-relative submitted bundle'
    $baseline = Read-Host 'Repository-relative reviewed baseline evidence'
    $proof = Read-Host 'Protected fresh time proof path'
    $environment = Read-Host 'Verified environment ID'
    $commit = Read-Host 'Verified source commit'
    $image = Read-Host 'Verified sha256 image digest'
    $journal = Read-Host 'Protected receipt journal path'
    $head = Read-Host 'Independently retained journal head'
    $report = Read-Host 'New protected intake report path'
    $reject = Read-Host 'New protected rejection report path'
    Remove-Item Env:PYTHONPATH, Env:PYTHONHOME, Env:PYTHONSTARTUP -ErrorAction SilentlyContinue
    & $python -s -B ops/readiness/intake_authority.py --trust-policy $policy --trust-sha256 $pin --evidence $bundle --baseline-evidence $baseline --time-proof $proof --environment-id $environment --source-commit $commit --image-digest $image --receipt-db $journal --journal-head $head --output $report --rejection-report $reject
    if ($LASTEXITCODE -ne 0) { throw 'Intake rejected; inspect protected audit before retry' }
    & $python -s -B ops/readiness/receipt_journal.py --database $journal
    if ($LASTEXITCODE -ne 0) { throw 'Journal verification failed' }

Independently retain and compare the new journal head. The time proof must be
fresh and challenge-bound during the interactive intake. If the journal is new,
the independently recorded initial head is 64 zeroes and the file must not
exist. Never reset a journal. On output failure after a commit, stop and
reconcile the journal independently.

    $newHead = Read-Host 'Independently retained new journal head'
    $candidate = Read-Host 'New repository-relative candidate evidence path'
    & $python -s -B ops/readiness/export_intake_candidate.py --report $report --database $journal --journal-head $newHead --output $candidate
    if ($LASTEXITCODE -ne 0) { throw 'Candidate export rejected' }
    $evaluation = Read-Host 'New protected evaluation directory'
    & $python -s -B ops/readiness/evaluate.py --evidence $candidate --trust-policy $policy --trust-sha256 $pin --output $evaluation
    $evaluationExit = $LASTEXITCODE
    if ($evaluationExit -notin @(0,2)) { throw 'Evaluation failed' }

Exit 2 means blocked. Review direct and dependency transitions, preserve
original signed artifacts, journal checkpoints and output hashes. The evaluator
preview uses host time, which must be checked against trusted time. No result
authorizes a hosted operation. Return only redacted evidence via the approved
channel. Supplemental records do not directly advance gates.
