# Disposable workflow load probe

Run only against the repository's isolated Compose acceptance stack. The probe
uses fixed loopback ports 8080 and 8025, disables proxies and redirects, and
requires explicit disposable confirmation. It creates 25 test accounts and
projects, sends verification email to local Mailpit, and exercises calculations,
saved revisions, actual exports, sharing, workflow transitions and revocation.
The scoped Compose teardown removes the disposable database and mail volume.
Never point these ports at a production service or forwarded connection.

While the disposable app and Mailpit are running with Paper and shared features
enabled, run

```powershell
python -B ops/acceptance/load_workflows.py --confirm-disposable --duration 30 --output .local/load-25.json
```

The normal `frontend/scripts/test-e2e.ps1` tears down its stack on exit. Run the
probe inside that script's scoped lifecycle after the email-enabled app restart
and before cleanup, or use an equivalent isolated stack. The application must
allow the disposable origin `http://127.0.0.1:5173` and use the local Mailpit
verification link origin `https://mailpit-test.makerverse.invalid`.

The report contains source snapshots, raw operation durations, nearest-rank
percentiles, phase throughput, errors and a post-load readiness check. It also
samples CPU and memory for the verified disposable app and database containers,
and read-only PostgreSQL connection, wait and limit counts. Samples are taken
before, during and after load. A missing sample or unverified container prevents
a local pass. Docker access must use a supported local context. PostgreSQL
metrics use a read-only session inside the verified disposable database container.
No credentials or SQL output containing application data are collected.

The output is local evidence only and cannot establish production capacity.
The command exits nonzero if setup, a workflow, revocation, recovery or source
identity verification fails. Existing output files are never overwritten.
