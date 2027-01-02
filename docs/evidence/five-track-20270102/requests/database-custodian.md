# database-custodian

Unsigned request. No action or approval is implied.

**Responsible authority** Database custodian

**Requested decision** Separately authorize one guarded acceptance clock initialization and, if needed, an SSL enforcement window.

**Scope** Two separate decisions. Never authorize production or credential rotation.

## Prerequisites
- Protected recovery and verified client and PostgreSQL-facing TLS
- Session affinity and clock authority decision before initialization
- SSL change requires its own approved disconnect/reconnect window

## Evidence fields
- databaseIdentityReference
- operation
- scopeReference
- clockAuthorityDecisionReference
- recoveryReference
- tlsEvidenceSha256
- affinityEvidenceSha256
- preflightSha256
- lineage
- epoch
- transition
- decision
- windowStart
- windowEnd
- authorityReference

## Acceptance criteria
- For initialization verify pristine FENCED row and V21, then one guarded transaction
- Verify monotonic advancement, fencing and restart; reconcile uncertain commit before retry
- For SSL verify reconnect and pg_stat_ssl, with documented stop/recovery procedure

**Stop conditions** Stop on identity drift, failed TLS, non-pristine row or uncertain commit; custodian reconciles before retry.

Bind the response to candidate-binding.json. Return a genuine independently verifiable attestation through the trusted authority channel. Keep secrets, personal addresses and original private telemetry outside the repository.
