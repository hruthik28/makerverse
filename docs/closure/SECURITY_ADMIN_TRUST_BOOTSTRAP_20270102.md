# Security administrator trust bootstrap â€” Paper V1

**Status: provisioning required.** This is an operator package. It contains no approved key, fingerprint, identity or signed decision. No installation has been performed. Paper remains disabled and production remains NO_GO.

## Independent responsibility

The host security administrator owns the protected verifier, managed pin, policy approval and receipt journal. The evidence submitter and application developer must have no administrative, write, permission-change or ownership rights over those assets. An independently designated time authority signs fresh challenges. Each gate authority signs only its assigned scope. An administrator must verify identities and permissions through a trusted channel before installation. The repository cannot establish those facts.

Run the verifier from a separately reviewed, administrator-controlled checkout and Python environment. Protect the interpreter, imported modules, configuration, executable search path and working directory from submitter writes. Disable user-site imports and remove untrusted Python path overrides in the managed runner. Verify the reviewed commit and file hashes independently. If a developer can alter the verifier or its execution environment, stop. The pin alone cannot protect a modified verifier.

## Policy and signer requirements

The public policy follows [trust-policy.schema.json](../../ops/readiness/trust-policy.schema.json), version 2. Each key has a unique keyId, authorityIdentity, roles, kinds, gates, RSA modulusHex and exponent 65537. The modulus is lowercase hexadecimal, 512â€“2048 hex characters, odd and at least 2048 bits. Signatures use Base64 RSASSA-PKCS1-v1_5 with SHA-256 over the canonical signing bytes. Keep private signing material with the authority.

The records array contains repository-relative paths and lowercase SHA-256 hashes of actual signed records. Intake requires at least one genuine record. A keys-only policy or an unsigned template cannot bootstrap an accepted receipt. The policy also needs the independently scoped time-authority key. Do not manufacture a first record. Review the exact policy bytes and every referenced record before the administrator pins a batch. A later batch changes the policy hash and requires a separately reviewed and installed pin.

The role and gate inventory below comes from the [authority contracts](../../ops/readiness/authority-contracts.json). Assign only the specific gates and kinds actually authorized. Keep target verification independent of execution authorization. The time authority must be independent of all submitted record signers.

| Gate | Kind and permitted roles |
| --- | --- |
| `acceptance-persistence` | authorization = acceptance-owner; target = acceptance-verifier |
| `acceptance-session-affinity` | authorization = database-custodian; target = independent-database-verifier |
| `acceptance-ssl` | authorization = database-custodian; target = independent-database-verifier |
| `clock-lineage-authorization` | authorization = clock-authority |
| `clock-provisioning-authorization` | authorization = database-custodian |
| `clock-target` | authorization = database-custodian; target = clock-authority |
| `cursor-target` | authorization = deployment-security-owner; target = key-custodian |
| `deployment-configuration` | authorization = deployment-owner; target = deployment-owner |
| `intake-time-authority` | authorization = time-authority |
| `mailjet-delivery` | authorization = sender-custodian; target = delivery-verifier |
| `mailjet-recipient-authorization` | authorization = controlled-recipient |
| `migration-target` | authorization = database-custodian; target = database-custodian |
| `od07-owner` | owner = product-owner |
| `paper-activation` | authorization = deployment-owner |
| `paper-history` | owner = evidence-custodian, product-owner |
| `paper-owner` | owner = product-owner |
| `proxy-target` | authorization = deployment-security-owner; target = deployment-security-owner |
| `recovery-target` | authorization = database-custodian; target = database-custodian |
| `release` | authorization = release-authority |
| `resource-target` | authorization = deployment-security-owner; target = environment-operator |
| `rollback-target` | authorization = deployment-owner; target = environment-operator |
| `security-target` | authorization = deployment-security-owner; target = deployment-security-owner |
| `shared-assistance` | authorization = product-owner |
| `shared-workflow` | authorization = product-owner |
| `visual-owner` | owner = product-owner |

## Independent verification and installation

1. Obtain the public policy and actual signed receipts through the approved authority channel. Verify identity, permitted role, gate, kind, candidate, registry, environment, execution window and artifact hashes against the authority contracts. Review the policy's public keys with each authority through an independent channel.
2. Have a second trusted channel confirm the SHA-256 of the exact policy bytes. Compute the digest locally and compare it with that independently received value. A digest supplied by the submitter is insufficient. Stop on any discrepancy.
3. The host administrator installs only that approved digest in the protected system location. On Windows use the system common application data directory, MAKERVERSE, and trust-policy.sha256. Require SYSTEM or Administrators ownership of the file and directory, with write, delete, ownership and permission changes limited to those principals. Reject reparse points. On Unix use /etc/makerverse/trust-policy.sha256 with root ownership and no group or other write permission on the file and directory. Verify ancestor permissions and reject symlinks. Apply the host's controlled configuration process.
4. Independently inspect effective access using a non-administrator submitter identity. Attempted replacement must be denied by the operating system. Record administrator approval, file ownership, ACLs, policy digest, reviewed verifier commit and the independent comparison reference. Keep that record outside the submitter's control.
5. Verify the policy and managed pin with the reviewed runner. A mismatch or unavailable pin must fail closed. The validator checks the protected pin and hashes the policy before checking signatures. It cannot prove that the host administrator or verifier environment is trustworthy.

For Windows, inspect the system-selected location with these read-only commands on the managed host. Compare the policy hash against the independently received fingerprint.

    $pin = Join-Path ([Environment]::GetFolderPath('CommonApplicationData')) 'MAKERVERSE\trust-policy.sha256'
    Get-Acl (Split-Path $pin) | Format-List Owner,AccessToString
    Get-Acl $pin | Format-List Owner,AccessToString
    $policy = Read-Host 'Absolute path to independently reviewed public policy'
    Get-FileHash -Algorithm SHA256 -LiteralPath $policy

For Linux, inspect ownership, modes and the policy digest. The expected owner is root and no group or other write bits may be set.

    namei -l /etc/makerverse/trust-policy.sha256
    stat -c '%U %G %a %n' /etc/makerverse /etc/makerverse/trust-policy.sha256
    read -r policy
    sha256sum -- "$policy"

Use the [administrator execution checklist](PAPER_TRUST_ADMIN_EXECUTION_CHECKLIST_20270102.md) for the challenge-bound intake and journal-bound export commands. The expected result for a complete, independently approved batch is VERIFIED_FOR_INTAKE with a new journal head. It grants no hosted execution authority. Missing pin, wrong fingerprint, stale proof, invalid signature or wrong scope must yield rejection. Retain the journal head independently.

## Public signer rotation and revocation

The security administrator obtains a separately approved change for the public trust policy. Verify the replacement public key and roles with the authority through an independent channel. Remove revoked key IDs and affected records from the new policy, retain the old policy and receipts in the protected audit history, and reassess dependent gate dispositions. Do not treat previously accepted records as current approvals after revocation. Independently compare the new policy fingerprint, install it through the same protected process, and verify rejection of the retired key. Preserve the receipt journal and its checkpoint. Stop intake during an uncertain or inconsistent transition. No private key or credential rotation is performed by this package.

## Acceptance evidence

An administrator must provide the installation and access-control record, independent fingerprint comparison, signer-role approval and time-authority designation. The time authority signs the fresh challenge with the candidate binding and a UTC uncertainty interval of at most two seconds. Intake must complete within 120 seconds. No local-clock fallback is permitted. Use a new journal only when independently established as new. Never reset an existing journal to retry.
