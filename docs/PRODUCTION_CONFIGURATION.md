# Production configuration

The root Docker image defaults to the `production` Spring profile. The profile disables automatic Flyway migration and enables JSON console logging. The application validates the production origin, verified PostgreSQL TLS, mail configuration and existing encryption key rings at startup. Feature flags retain their default disabled state.

## Runtime settings

| Variable | Requirement |
| --- | --- |
| `PORT` | Optional listening port, default 8080. |
| `MAKERVERSE_DATABASE_URL` | JDBC PostgreSQL URL with `sslmode=verify-full`. Supply the trusted CA using `sslrootcert` where needed. Keep credentials out of the URL. |
| `MAKERVERSE_DATABASE_USER`, `MAKERVERSE_DATABASE_PASSWORD` | Restricted runtime role and secret. The role has no DDL privileges. |
| `MAKERVERSE_APP_ORIGIN`, `MAKERVERSE_PUBLIC_ORIGIN` | Identical exact HTTPS origin without a path or trailing slash. |
| `MAKERVERSE_CSRF_KEY_ID`, `MAKERVERSE_CSRF_KEY` | Active CSRF encryption key identifier and independent base64-encoded 32-byte key. |
| `MAKERVERSE_CSRF_DECRYPTION_KEYS` | Optional previous keys in `id=base64;id=base64` form. |
| `MAKERVERSE_EMAIL_OUTBOX_KEY_ID`, `MAKERVERSE_EMAIL_OUTBOX_KEY` | Active outbox key identifier and independent base64-encoded 32-byte key. |
| `MAKERVERSE_EMAIL_OUTBOX_DECRYPTION_KEYS` | Optional previous outbox keys in the same form. |
| `MAKERVERSE_RATE_LIMIT_HMAC_KEY` | Independent base64-encoded rate-limit key. |
| `MAKERVERSE_EMAIL_DISPATCH_ENABLED` | Set true for approved production email delivery. |
| `MAKERVERSE_SMTP_HOST`, `MAKERVERSE_SMTP_PORT`, `MAKERVERSE_SMTP_STARTTLS` | Approved SMTP endpoint and port, with STARTTLS true. |
| `MAKERVERSE_SMTP_USERNAME`, `MAKERVERSE_SMTP_PASSWORD`, `MAKERVERSE_EMAIL_FROM` | Mail credentials and verified sender. |

Use the hosting secret manager for passwords, keys and any credential-bearing settings. Never commit values, edit environment files directly, pass secrets as build arguments, or print environment dumps. Public frontend variables are compiled into browser assets. Keep secrets on the server.

## Access and rotation

Use separate secrets and database identities for each environment. Restrict the migration identity to the one-off migration job. Configure backup encryption and tightly controlled access to historical encryption keys. Rotate active key identifiers and retain decrypt-only keys until all retained ciphertext and applicable backups no longer require them. Rate-limit key rotation changes bucket identities and needs a coordinated plan. Test rotation and restore in isolation.

## Ingress and features

The application accepts no cross-origin grant. Cookies and CSRF rely on the exact origin. Spring forwarded-header processing is disabled. Enable `MAKERVERSE_TRUSTED_PROXY_ENABLED` only after verifying the immediate proxy CIDRs in `MAKERVERSE_TRUSTED_PROXY_CIDRS`, removal of inbound `X-Makerverse-Client-IP`, a single trusted replacement value, and denial of direct access. Otherwise source rate limits may group users behind the proxy. Verify the provider topology before opening traffic.

The Book, Brick, Paper, project and cursor flags in `backend/src/main/resources/application.yml` default to false. Enable only the separately approved scope after acceptance evidence. The Vite disposable UI switches cannot enable production workflows. Cursor activation also requires its key, trusted clock lineage and authority epoch under the approved recovery procedure.

## Health and logs

Use `/api/v1/health/live` for process liveness and `/api/v1/health/ready` for database readiness. `/api/v1/health` also checks the database. These endpoints do not prove migration compatibility, mail delivery, authentication or studio acceptance. Monitor readiness, HTTP errors and latency, database saturation, outbox failures and backup age.

JSON console logs include request IDs and safe route templates, method, status and elapsed time. Restrict access and configure retention. Redact query strings, cookies, authorization headers and request bodies at the edge. Verify log samples before enabling log export. API errors use problem responses with a trace ID and generic internal details.
