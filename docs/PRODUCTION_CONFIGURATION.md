# Production configuration

The image defaults to the production profile. The web application validates its HTTPS origin, verified database TLS, restricted runtime identity, pool bounds and mail settings. Automatic Flyway execution is disabled. The disposable profile is forbidden alongside production.

## Runtime reference

| Setting | Requirement |
| --- | --- |
| `PORT` | Listening port, default 8080. |
| `MAKERVERSE_DATABASE_URL` | JDBC PostgreSQL URL with `sslmode=verify-full`. Supply a trusted CA using `sslrootcert` where needed. Credentials in the URL are rejected. |
| `MAKERVERSE_DATABASE_USER` | Restricted runtime identity `makerverse_app`. |
| `MAKERVERSE_DATABASE_PASSWORD` | Secret-manager reference for the runtime password. |
| `MAKERVERSE_APP_ORIGIN`, `MAKERVERSE_PUBLIC_ORIGIN` | Identical HTTPS origin without a path or trailing slash. |
| `MAKERVERSE_CSRF_KEY_ID`, `MAKERVERSE_CSRF_KEY` | Active identifier and independent base64 32-byte key. |
| `MAKERVERSE_CSRF_DECRYPTION_KEYS` | Previous keys in `id=base64;id=base64` form during rotation. |
| `MAKERVERSE_EMAIL_OUTBOX_KEY_ID`, `MAKERVERSE_EMAIL_OUTBOX_KEY` | Active outbox identifier and independent base64 32-byte key. |
| `MAKERVERSE_EMAIL_OUTBOX_DECRYPTION_KEYS` | Previous outbox keys during rotation. |
| `MAKERVERSE_RATE_LIMIT_HMAC_KEY` | Independent base64 rate-limit key. |
| `MAKERVERSE_EMAIL_DISPATCH_ENABLED` | True only for approved production mail delivery. |
| `MAKERVERSE_SMTP_HOST`, `MAKERVERSE_SMTP_PORT`, `MAKERVERSE_SMTP_STARTTLS` | Approved SMTP endpoint and port, with STARTTLS true. |
| `MAKERVERSE_SMTP_USERNAME`, `MAKERVERSE_SMTP_PASSWORD`, `MAKERVERSE_EMAIL_FROM` | Approved mail authentication and verified sender. |
| `MAKERVERSE_TRUSTED_PROXY_ENABLED`, `MAKERVERSE_TRUSTED_PROXY_CIDRS` | Enable only after verifying proxy identity and header replacement. |
| `MAKERVERSE_RATE_LIMIT_SOURCE_PER_MINUTE`, `MAKERVERSE_RATE_LIMIT_IDENTITY_PER_MINUTE` | Default 30 and 6. Review against observed traffic. |

The production pool defaults to 10 maximum connections, 2 minimum idle and a five-second acquisition timeout. The validator permits at most 20 connections. Graceful shutdown has a 30-second phase timeout. Allow sufficient termination grace in the host.

Use separate secret-manager references for runtime and migration credentials. Restrict `makerverse_migrator` to the one-off job. Never commit secrets, use build arguments for them, edit environment files directly or print environment dumps. Check effective database grants independently of the configured username.

## Origin and session controls

The application accepts the configured origin for unsafe requests and grants no cross-origin access. Verify secure cookie attributes and CSRF behavior through the approved HTTPS ingress. Spring forwarded-header processing is disabled. Enable trusted proxy handling only after verifying immediate proxy CIDRs, stripping inbound identity headers and preventing direct access.

Studio and project flags default to false. Enable only separately approved scope. Paper and shared workflows retain their independent gates. Cursor activation requires its key, trusted clock lineage and authority epoch under the approved recovery procedure.

## Rotation

Create a new secret version in the secret manager, test it in isolation and update the approved service reference. For CSRF and outbox keys, retain old decrypt-only keys until retained data and backups no longer require them. Coordinate rate-limit key changes because bucket identities change. Rehearse restoration with historical keys. Rotate a compromised credential immediately and review access logs.

## Health and diagnostics

Use `/api/v1/health/live` for process liveness and `/api/v1/health/ready` for database readiness. Neither proves mail delivery, migration compatibility or studio acceptance. JSON console logs carry request IDs and safe route templates. Restrict log access and retention, redact edge query strings and headers, and monitor errors, latency, pool saturation, outbox failures and backup age.
