# Environment configuration

## Local Compose values

Compose reads environment variables from the process. Set the following values through your local secret management process before starting.

| Variable | Purpose |
| --- | --- |
| `MAKERVERSE_DB_ADMIN_PASSWORD` | Local PostgreSQL administrator credential |
| `MAKERVERSE_DATABASE_PASSWORD` | Application database role credential |
| `MAKERVERSE_MIGRATION_DATABASE_PASSWORD` | Migration database role credential |
| `MAKERVERSE_RATE_LIMIT_HMAC_KEY` | Base64-encoded key for rate-limit identifiers |

Use independent random values. Keep the database role credentials consistent with the retained database volume. Rotate credentials through the approved database procedure. Do not commit values or edit environment files directly. The checked-in `.env.example` covers only the database placeholders and is incomplete for the current Compose requirements.

For a **new disposable database only**, you can generate values in the current PowerShell process. Keep the database credentials in your local secret manager if you intend to reuse the volume. The following commands replace any values already set in the process.

```powershell
function New-LocalRandomValue {
    [Convert]::ToBase64String([System.Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
}
$env:MAKERVERSE_DB_ADMIN_PASSWORD = New-LocalRandomValue
$env:MAKERVERSE_DATABASE_PASSWORD = New-LocalRandomValue
$env:MAKERVERSE_MIGRATION_DATABASE_PASSWORD = New-LocalRandomValue
$env:MAKERVERSE_RATE_LIMIT_HMAC_KEY = New-LocalRandomValue
```

For an existing volume, load its original credentials from your secret manager instead. These variables last only for the current process and its children.

## Optional settings

| Variable | Default or purpose |
| --- | --- |
| `MAKERVERSE_API_TARGET` | Vite proxy target, normally `http://127.0.0.1:8080` |
| `MAKERVERSE_SPRING_PROFILES_ACTIVE` | No active profile by default |
| `MAKERVERSE_APP_ORIGIN` | Exact allowed application origin for authenticated requests |
| `MAKERVERSE_PUBLIC_ORIGIN` | Public origin used to construct email links |
| `MAKERVERSE_EMAIL_DISPATCH_ENABLED` | False by default |
| `MAKERVERSE_SMTP_HOST`, `MAKERVERSE_SMTP_PORT` | Local Compose defaults to `mailpit` and `1025` |
| `MAKERVERSE_EMAIL_FROM` | Sender address for configured email dispatch |

Authentication integrations also need CSRF and email outbox encryption keys and key identifiers. The disposable test runner provisions isolated settings. Do not copy test credentials into another environment.

Book and Brick calculation, persistence, and export flags default to false. Project listing, detail, rename, cursor, and Paper integration flags also default to false. UI opt-ins have additional disposable-project checks. Setting a flag alone does not authorize production use.

See `compose.yaml` and `backend/src/main/resources/application.yml` for the complete variable names. Use [local deployment](DEPLOYMENT.md) for startup and [troubleshooting](TROUBLESHOOTING.md) for failures.
