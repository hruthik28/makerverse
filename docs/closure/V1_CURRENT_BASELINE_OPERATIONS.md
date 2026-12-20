# Current-source V1 evidence operations

The [current baseline pointer](v1-current-baseline.json) identifies the sealed canonical campaign by path, SHA-256 and source identity. The historical canonical manifest and preparation packages retain their original pins. The pointer grants no approval and does not change a gate definition.

Before changing the pointer, independently verify the new canonical package with `ops/readiness/verify_evidence.py --manifest <manifest-path>`. Record its digest and source identity from the verified manifest. Keep the previous package and all submitted bytes intact. A changed source requires a fresh sanctioned regression before its local evidence can be used.

Before replacing the pointer, retain its entry in `v1-baseline-history.json` so older closure watches can still be verified. Retain the original watch manifest digest independently. The watch also seals the intake tool snapshots and their combined identity.

## Offline operations

```powershell
python -B ops/external-intake/closure_watch.py
python -B ops/external-intake/followup.py report
python -B ops/external-intake/followup.py overdue
python -B ops/external-intake/followup.py generate-escalations --output .local/new-escalation-drafts
python -B ops/external-intake/prepare_decisions.py --output docs/closure/new-unsigned-decisions
```

Use a fresh output directory for each draft operation. The watch verifies the registered canonical package and replays its gates. For submissions, follow the [intake handoff](V1_CLOSURE_WATCH_HANDOFF.md) with independently supplied policy and trust pins. Staged evidence remains unauthenticated until the authority evaluator verifies it. A provenance submission follows the separate historical byte and custody checks.

The current intake register is [v1-current-intake-register.json](v1-current-intake-register.json). The earlier tracker and event journal remain the administrative baseline. Follow-up dates require an actual recorded send. Escalation drafts are created only for candidates supported by recorded sends and are never sent by the tool. Record a decision only through the controlled authority process.
