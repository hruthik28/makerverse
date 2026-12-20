# Troubleshooting

## The project room says the service is unavailable

The frontend can display samples without the backend. Check `docker compose ps` and the health endpoint. If you started only the frontend, start the local stack or continue with the prototype.

## Compose reports a missing variable

Set the required process variables in [Environment configuration](ENVIRONMENT.md). Keep credentials consistent with an existing database volume. Review migration and role reconciliation logs before retrying.

## Account status is unavailable

Check the backend and database. The local editors require an authenticated session and explicitly enabled disposable features. Use the sanctioned integration runner for the configured test environment. Mailpit captures messages only when a local sender is configured.

## A save or export is unavailable

The prototype cannot save or download files. In a local Book or Brick editor, calculate first and save the current revision. Check the fit or connection findings. A blocked design cannot export.

If a Book save outcome is unknown, use **Check save outcome** when available. Reopen the current revision after a conflict. Do not assume a failed response means the save did not commit.

## A printout has the wrong size

Check the printer scale and duplex settings. Use actual size and test one sheet. The digital output does not validate the printer, stock, or physical assembly.

## A Brick part appears connected but the design is blocked

Check the coordinates and rotation. The digital rule requires matching connection classes and a shared face with positive area. An edge or corner does not connect parts. Check for overlapping bounds as well.

## A local test cannot start

Check Docker access and the runner prerequisites. Do not point the disposable runner at a production database. Preserve sanitized error output and follow the [local recovery runbook](LOCAL_RECOVERY_RUNBOOK.md) for recovery tests.
