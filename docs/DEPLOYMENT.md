# Local deployment

## Start the stack

Install Docker with Compose. Use the local Linux AMD64 images pinned in `compose.yaml`. For a frontend-only session, use [Quick start](QUICK_START.md).

Set the required values in your local process environment as described in [Environment configuration](ENVIRONMENT.md). From the repository root, run

```powershell
docker compose up --build
```

Compose starts PostgreSQL, reconciles the local roles, and runs migrations before starting the application. Open `http://localhost:5173`. The health endpoint is at `http://localhost:8080/api/v1/health`.

Use `docker compose ps` to inspect service state. Use `docker compose logs app migrate` for local startup errors. Logs may contain operational details. Review them before sharing.

Stop services with `docker compose down`. The named database volume remains. The `-v` option deletes the volume and its data. Use it only for disposable data.

## Capture local email

The optional Mailpit profile runs a local message capture interface.

```powershell
docker compose --profile local-mail up -d mailpit
```

Open `http://127.0.0.1:8025`. Compose clients can reach SMTP at `mailpit:1025`. The SMTP port is not published to the host. The default application does not dispatch email. Local authentication tests configure the required keys, origin, and dispatch settings through the sanctioned runner.

## Run verification

From `frontend`, run `npm run test:unit` and `npm run build`. The full local integration runner is `frontend/scripts/test-e2e.ps1`. It requires access to the allowlisted local Docker engine and manages uniquely named disposable resources. Read the script and [test strategy](TEST_STRATEGY.md) before running it.

From `backend`, run `mvn test` for available host tests. Some integration tests require the disposable PostgreSQL environment.

## Deployment boundary

This Compose stack is for local development. Public deployment, Paper activation, and release remain unauthorized. A production deployment needs the open gates in [project status](PROJECT_STATUS.md), target evidence, and explicit owner approval. See [launch readiness](LAUNCH_READINESS.md).
