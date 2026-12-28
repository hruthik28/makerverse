# AI governance version 2

The owner is the sole accountable human authority. The exact instruction is
recorded in [OWNER-AI-GOVERNANCE-2.md](OWNER-AI-GOVERNANCE-2.md). The registry pins
its bytes. This record documents the instruction received in the project
conversation. It does not represent a cryptographic owner signature.

AI performs engineering, verification and ordinary delegated decisions. An
execution attestation identifies the actual AI executor, tool, run and command.
The protected trust policy pins the signed attestation and scopes the public
key. A signature authenticates the configured executor, not an independent human.
No production signing keys or trust pins are created by this policy.

## Scope and history

The four shared assistance/workflow gates are excluded for the solo Book/Brick
scope. Their original requirements remain in the registry. The evaluator accepts
only the four named exclusions and rejects competing evidence for them.

The historical Paper hash remains pinned. Original custody was not established.
The separately named snapshot is a future baseline from Git commit
839508b50ec25b72b2a6c9731ce8e4c8a5498020. Its SHA-256 and Git blob identity are
verified against the registry. [The search report](PAPER-HISTORY-SEARCH-1.md)
records the negative search. The result is PASS_REBASELINED, which does not claim
recovery of the original artifact. Changes to the application test do not
silently replace the sealed snapshot.

## Decisions and technical evidence

PASS_DELEGATED requires a scoped, signed AI execution record, the owner decision
reference, verified evidence and satisfied dependencies. OD-07 still requires
measured target limits. Visual acceptance still requires build-bound review.
Paper readiness and activation remain separate. Paper activation requires the
readiness, cursor and security gates. The policy does not switch on Paper.

Visual review requires an approved candidate-build review as the first signed
evidence artifact. It identifies the source commit and image digest and binds
the capture report, regression record and build evidence. The capture inventory
and image hashes are verified. The release verifier checks the reviewed commit
and digest against the release candidate. A local-only capture cannot establish
this gate.

Target evidence still requires the target submission validators, source and
environment binding, freshness, cleanup and a signed, pinned execution record.
The executor cannot declare a target pass by writing a local status. The
protected trust-policy pin must come from the authorized configuration.

## Production boundary

Production requires a separate explicit owner grant for the exact commit,
published image digest and service ID. The grant is supplied in protected
release evidence and must contain the actual owner instruction and its hash.
The instruction must include the decision token and those three identities.
No such grant is present in this version.

The signed release and migration execution records may use the same scoped
executor. The verifier still checks signatures, expiry, the complete gate map,
backup and rollback evidence, source and digest binding, and GitHub build
provenance. Environment access remains main-only and workflow authorization
variables remain required. No production configuration is changed here.

Version 1 evidence and sealed reports remain historical. Historical report
verification uses the evaluator and registry from the recorded Git commit.
Current acceptance uses version 2 and fresh source-bound evidence.
The comparison tool reads the sealed previous evaluation and a fresh evaluator
output. It records all 43 dispositions, dependency states and artifact hashes.
