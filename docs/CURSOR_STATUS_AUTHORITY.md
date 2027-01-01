# Cursor status authority adapter

The opt-in adapter queries a separately operated HTTPS authority on every key use. It stores no key bytes or cached status. This is a deployment contract for custodian review, and no provider or endpoint is provisioned by this change.

Configure `makerverse.security.cursor.status-authority-url` and `makerverse.security.cursor.status-authority-token` through the approved deployment secret mechanism only after custody approval. Their environment names are `MAKERVERSE_SECURITY_CURSOR_STATUS_AUTHORITY_URL` and `MAKERVERSE_SECURITY_CURSOR_STATUS_AUTHORITY_TOKEN`. Cursor activation remains separately gated.

The endpoint must authenticate the bearer credential, authorize the caller for the requested key, and return HTTP 200 with exactly one `X-Makerverse-Key-Id` matching the request, one `X-Makerverse-Key-Status` of ACTIVE, DECRYPT_ONLY or REVOKED, and `Cache-Control: no-store`. The request is a GET with the key ID header. TLS uses the JVM trust store and hostname validation. Redirects, malformed responses, unavailable authority and exhausted concurrency fail closed. The adapter uses a three-second request timeout and at most 16 concurrent requests. Status must reflect current custodian policy across instances.

The existing revocation-checked key ring enforces active-only encryption and permits decryption only for active or decrypt-only keys within the configured lifetime. The database clock and nonce allocator remain required. Custodian evidence must establish endpoint identity, access control, propagation, key IDs and revocation behavior. Local adapter tests do not establish custody or authorize activation.
