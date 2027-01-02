# Acceptance TLS and trust finalization

Production remains NO_GO. Paper protected runtime remains disabled.
No hosted setting, database, clock or deployment was changed.

## Connection legs

Supabase documents that, with SSL enforcement disabled, the shared pooler
can connect to PostgreSQL without TLS even when the client uses verify-full.
Its [pooler explanation](https://supabase.com/kb/troubleshooting/pg_stat_ssl-shows-ssl-false-when-connecting-via-the-connection-pooler-59edc3)
and [enforcement guide](https://supabase.com/docs/guides/platform/ssl-enforcement)
explain the earlier ten plaintext PostgreSQL-facing sessions. The observation
was attributed to the acceptance runtime role. It does not identify each
client or prove the client-to-pooler handshake. Confirm the actual endpoint
and mode with the custodian before attributing every session to this service.

The fresh read-only snapshot found zero runtime-role sessions, so neither
leg is newly verified. V21, primary and the pristine FENCED clock were
observed. The Render service has database URL, user and password keys; names
alone do not verify their values. The application configuration validator
requires verify-full for production profiles. A JDBC setting alone is
insufficient evidence of the pooler-to-database leg.

The application owner controls the JDBC hostname, trusted CA and verify-full.
The database custodian controls project SSL enforcement. Supabase states
that changing enforcement disconnects all shared-pooler connections and
closes non-TLS direct connections. Existing TLS direct connections remain.
This is a project-wide operation, even for an acceptance project.

## Read-only verification

1. Independently identify the project, service, runtime role and session
   pooler endpoint. Confirm the protected recovery point, restore rehearsal,
   reconnection window and authorized operator. Verify the deployed
   certificate chain and hostname policy without reading secret values.
2. Run `ops/acceptance/closure-observation-readonly.sql` through the approved
   custodian connection. Record counts, visibility limitations and UTC time.
   Capture the Render readiness result and current session counts.
3. In an approved read-only connection window, configure a libpq service
   and password file outside the repository. Run the following with actual
   independently verified inputs. The root certificate must be an absolute
   path to the approved CA file. Do not put credentials on the command line.

   ```text
   python -B ops/acceptance/verify_runtime_tls.py --service <runtime-service> --host <verified-pooler-host> --database <database> --root-cert <absolute-ca-path> --runtime-role makerverse_acceptance_app --authorization-reference <approved-window> --execute-readonly
   ```

   A successful verify-full connection verifies the client certificate chain
   and hostname for this probe. The query separately observes PostgreSQL TLS
   for the authenticated runtime role. Three transaction PID samples are
   limited observations, not proof of session routing. For stronger affinity
   evidence run the existing `session_affinity.py` only with its own
   authorized window because it uses temporary advisory locks. Confirm the
   provider's session-mode configuration and actual application reconnection.
   The probe does not attest the deployed JDBC configuration.
4. Capture actual application-side TLS evidence from an approved diagnostic
   on the running candidate, including effective hostname verification and
   CA identity. Do not emit JDBC URLs or credentials. The local native test
   independently checks trusted TLS, wrong CA and wrong hostname rejection;
   it does not establish hosted TLS.

## Minimum change after authorization

The database custodian must approve the exact project, disconnect window,
protected recovery evidence, rollback conditions and reconnection owner.
Verify all clients before enabling project SSL enforcement in Supabase
Database Settings. No application credential rotation is required.
Immediately check Render readiness, runtime-role TLS counts and the
independent client probe. Zero sessions is inconclusive. Stop if readiness
fails or any observed runtime backend is plaintext. The custodian investigates
and may restore the prior setting only under the approved rollback decision;
that change also disconnects shared-pooler clients. Verify reconnection and
record the resulting security state. Never weaken TLS in the application.

## Managed trust installation

The security owner independently establishes signer identities, public RSA
keys, allowed gates and kinds, policy version and the SHA-256 of the exact
policy bytes. Verify the fingerprint via a trusted channel independent of
the evidence submitter. The repository cannot supply this fingerprint.
The evaluator verifies the policy and record bytes against their digests,
then verifies signatures, scope, source and registry binding. Target
authorization additionally binds environment, candidate, image and window.

An authorized host administrator installs only after this independent
review. On Unix, verify the existing /etc ownership and permissions, create
root-owned /etc/makerverse with mode 0755, and install the independently
approved digest file as root:root mode 0644 at
/etc/makerverse/trust-policy.sha256. Reject symlinks and writable ancestors.
On Windows, use the system common application data directory and create
MAKERVERSE with an administrator-protected ACL. Both directory and
trust-policy.sha256 must be owned by SYSTEM or Administrators. Only those
principals may have write, delete, ownership or permission-change rights.
Read access may be granted to the evaluator account. Reject reparse points
and pre-existing untrusted directories. Use the host's approved privileged
configuration process and independently inspect effective ACLs before use.
Do not let the evidence submitter administer the evaluator host.

Run the evaluator with the public policy path and independently obtained
digest using `--trust-policy` and `--trust-sha256`. Missing pins, mismatched
bytes and untrusted signers fail closed. The administrator must record
installation, policy provenance and independent approval outside the
submitter's control. No managed pin was installed in this work.

## Clock, OR-05, OR-08 and Paper

Clock initialization requires actual clock-authority lineage/epoch/transition
approval and a separate database-custodian decision. The guarded SQL and
preflight in ops/acceptance are single-use. Verify primary, V21, pristine
FENCED state, session affinity, protected recovery and the exact target
before execution. A committed initialization is not undone by transaction
rollback. Stop on any mismatch and follow the custodian recovery procedure.

OR-05 requires authenticated key-status, revocation, rotation and custody
observations for the exact candidate. OR-08 requires approved ingress and
bounded candidate-bound measurements against all ten OD-07 values. The
signed schemas and execution-scope templates in the readiness tooling and
prior evidence package remain applicable. Unsigned templates confer no
authority. No target measurement window was authorized or executed here.

The Paper snapshot bytes remain pinned. Matching bytes do not establish
original execution custody or resolve the registry discrepancy. Obtain
custodian reconciliation or an explicit permitted owner exception, then
the OD-PAPER-05 disposition, target security and resource evidence, and
separate scoped activation authorization. See the
[Paper review](PAPER_PROVENANCE_REVIEW_20270101.md) and
[activation matrix](FIVE_TRACK_PAPER_ACTIVATION_READINESS_20270102.md).
