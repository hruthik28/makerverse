# AI-only security and recovery review

This is an internal source and evidence review. It provides no independent certification, penetration-test result or production authorization. The current blocker register and owner decisions govern scope.

| Control | Source and verification | Disposition |
|---|---|---|
| Proxy trust | `ClientAddressResolver` ignores forwarding headers from untrusted peers and rejects missing, multiple or malformed canonical values from trusted peers. `ClientAddressResolverTest` covers direct, trusted, spoofed and IPv6 paths. | Review found that a zero-length CIDR prefix trusted every peer in that address family. Startup now rejects IPv4 and IPv6 `/0`, matching the redacted configuration validator. The new negative test covers both families and mixed lists. Target network and ingress evidence remain open. |
| Cursor cryptography | `CursorTokenCipher`, `CursorClaimsCodec`, `CursorTokenVerifier`, `ConfiguredCursorKeyProvider`, `PostgresCursorNonceProvider`; cursor unit and PostgreSQL tests cover tampering, binding, expiry, nonce allocation and closed-provider rejection. | Local verification required in final regression. Custody, rotation and clock authority remain target gates. Replay of a valid cursor within its permitted lifetime is not single-use protection. |
| Authentication and authorization | `SecurityConfiguration`, `CsrfOriginFilter`, `SameOriginPolicy`, `JdbcOpaqueSessionSecurityContextRepository`; authentication HTTP, CSRF and owner-scoped studio tests. | Local evidence covers session lifecycle, CSRF/Origin and ownership. Deployment configuration remains unverified. |
| Clock and concurrency | `DatabaseClockWatermark` holds the session fence through transaction settlement and rejects unavailable trust. PostgreSQL watermark and persistence tests cover fencing and reconciliation. | Production authority remains fenced. Failures require recovery evidence under the approved clock contract. |
| Recovery | `verify-disposable-backup.sh`, cross-cluster scripts and failure harnesses compare restored schema, data and privileges and check cleanup. | Disposable verification only. Target RPO/RTO, isolation and authorized recovery exercise remain open. SQL normalization is limited to the documented current schema. |
| Secrets and abuse | `PersistentRateLimiter`, safe API errors, redacted configuration validator and signature scanner. | Local negative tests and signature triage provide limited coverage. Review target configuration and logs under authorized custody. Signature scans cannot prove absence of secrets. |

## Offline evidence collection

For already redacted, authorized operator observations, run

```powershell
pwsh -NoProfile -File ops/closure/Collect-RedactedSecurityEvidence.ps1 -InputDirectory <redacted-input> -OutputDirectory <new-output-directory> -ExpectedEnvironmentId <approved-id>
```

The input contains `manifest.json`, `redacted-config.json` and referenced sibling text or JSON files. The collector validates the expected environment, rejects common secret signatures, copies the referenced files to a new directory and records hashes. It makes no network connections and cannot establish the truth of observations. Review redaction before running it. See [target handoff](closure/SECURITY_TARGET_HANDOFF.md) for collection procedures and [recovery procedure](CROSS_CLUSTER_RECOVERY_PROCEDURE.md) for authorized isolated recovery. The collector rejects PDFs because it cannot inspect their text safely.

Run `pwsh -NoProfile -File ops/closure/Test-SecurityHandoff.Tests.ps1` for synthetic offline checks. Actual target evidence and applicable owner disposition remain required.

## Final verification

The full regression passed with the proxy fix included. The [focused checks](evidence/ai-only-20261219/focused-checks.json) passed the redaction, target security, recovery, WP14 and handoff validators. The [npm advisory report](evidence/ai-only-20261219/npm-audit.json) returned zero reported vulnerabilities. The [Maven dependency tree](evidence/ai-only-20261219/maven-dependency-tree.txt) is an inventory; a JVM vulnerability scanner was unavailable locally. Dependency inventory does not establish absence of vulnerabilities. Target evidence remains open.
