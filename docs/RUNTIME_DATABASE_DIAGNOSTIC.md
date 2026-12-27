# Runtime database diagnostic

The diagnostic is disabled unless an operator supplies a separate
`MAKERVERSE_DIAGNOSTIC_TOKEN` of 32–256 characters through the hosting secret
manager. Generate a high-entropy random value. Never commit it, put it in a
URL, paste it into logs, or enable request-header logging. No default exists.
Provisioning or changing the runtime environment requires the normal approved
deployment process.

An operator with an authenticated application session sends a GET to
`/api/v1/ops/database-identity` with the secret in the
`X-Makerverse-Diagnostic-Token` header. Use a trusted client that keeps both
the session and token out of command history and logs. Missing or incorrect
tokens return 404 and do not query the database. Anonymous requests are
rejected by the application security chain. Responses use `Cache-Control:
no-store`. Restrict access to the response and retain only the metadata
required for release evidence. Rotate or remove the token after inspection.

The endpoint queries the application's own connection pool for the database
name, current role, role flags, effective public table privileges and
database/schema CREATE privileges. Counts describe grants, and do not prove
row-level access or business authorization. The host comes from the JDBC
metadata URL with credentials and query parameters omitted. A pooler host
alone does not establish the Supabase project identity. Match it and the
database role against the approved provider configuration using a secure
channel.

`serverTls` reports the PostgreSQL backend connection's TLS status when
available. With a pooler it describes the server leg and cannot establish
whether the client-to-pooler leg is encrypted or certificate-verified.
Independently inspect the configured JDBC URL and trust configuration for
`sslmode=verify-full` without recording the URL or credentials. A missing
host or TLS value is inconclusive. The endpoint does not return connection
strings, passwords, user records or project contents.
