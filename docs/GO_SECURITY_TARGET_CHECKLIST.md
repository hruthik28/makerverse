# OR-05 and OR-08 security verification checklist

This checklist supports the [security handoff](closure/SECURITY_TARGET_HANDOFF.md).
The gates remain open until the authorized owner supplies independently
validated target evidence. Local tests establish application behavior only.

| Control | Local source and test | Target evidence required |
| --- | --- | --- |
| Cursor integrity and binding | CursorTokenCipher, CursorClaimsCodec, CursorTokenVerifier and their tests | Authorized isolated tamper, expiry, cross-owner and binding checks |
| Key lifecycle | ConfiguredCursorKeyProvider and encryption rotation tests | Secret-store access policy, active and retained key IDs, rotation and revocation results |
| Nonce and clock | PostgresCursorNonceProvider, DatabaseCursorTrustedClock and PostgreSQL integration tests | Durable nonce uniqueness, clock lineage and epoch, restart and fencing checks |
| Client address | ClientAddressResolver and ClientAddressResolverTest | Approved immediate peer CIDRs, edge replacement of inbound canonical headers, direct-path denial |
| Authentication and CSRF | SecurityConfiguration, CsrfOriginFilter, CsrfHttpFlowTest and SecurityBoundaryTest | Correlated synthetic requests through the approved TLS ingress, session and CSRF checks |
| Production configuration | ProductionConfigurationValidator and its tests | Reviewed effective settings, restricted database grants, verified TLS and secret references |

## Collection and validation

1. Obtain the approved isolated environment identity, authorized operator,
   reviewer and controlled evidence location before sending any requests.
2. Compare the ingress network policy with the application peer allowlist.
   Verify that the edge removes incoming canonical address headers and supplies
   exactly one value. Confirm direct access is denied from an untrusted client.
3. Verify HTTPS, cookie attributes, same-origin and CSRF rejection, owner
   isolation, rate limits and redacted error responses using synthetic accounts.
4. Record secret-store policy references and key identifiers only. Exercise
   approved rotation, retained decryption, revocation and unavailable-key
   failure in isolation. Validate database nonce and clock fencing evidence.
5. Submit redacted, timestamped, source-bound evidence through the existing
   handoff validator. Keep raw secrets, headers and personal data in the
   authorized evidence system. Record any failed or unperformed check.

No target contact, production secret configuration, cursor activation or
Paper activation is authorized by this checklist.
