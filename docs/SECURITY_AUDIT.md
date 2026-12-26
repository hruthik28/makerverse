# V1 local security audit

## Residual verification — 2026-12-20

The [sealed residual evidence](evidence/residual-evidence-b33df94f49364a00b7a16ba677a2a758/manifest.json) records source `source-set-sha256:f7f7f432ffd478993f35c51dfdb8e200b9e98223c0e4bf80e4d36979f574f697` and automation `automation-sha256:01bf55deda9b401dbefbddc0de65e6844e68ada867076b12eca12d9296cfc196`. The manifest SHA-256 is `a49cef14f273c2e91a661789f8ea8f2f9fffd75e6640a37ecfa8feca0da7c0a7`.

The original build contained Plexus Utils 3.6.0 through Maven Resources 3.5.0 and 3.5.1 through Spring Boot Maven Plugin 4.2.0 → Maven Shade 3.6.0. Maven core already supplied 3.6.1. Plugin dependency overrides select 3.6.1 in both realms. The offline build and filesystem inspection found only 3.6.1 and 4.0.3. The fresh build scan found no CVE-2025-67030. [Resolved realms](evidence/residual-evidence-b33df94f49364a00b7a16ba677a2a758/raw/residual-maven-final-20261220.json) and [prior realms](evidence/residual-evidence-b33df94f49364a00b7a16ba677a2a758/raw/residual-maven-before-20261220.json) preserve the paths.

The advisory concerns `Expand.extractFile`. A direct class-reference scan of 68 locally cached resolved plugin artifacts found no references to `Expand` outside Plexus Utils itself. This cannot rule out reflection or indirect calls. The local build used controlled source and dependencies. Exploitability with hostile build inputs remains unproven. [Reachability inspection](evidence/residual-evidence-b33df94f49364a00b7a16ba677a2a758/raw/residual-plexus-before-reachability-20261220.json) records its limits. The [upstream advisory](https://github.com/advisories/GHSA-6fmv-xxpf-w3cw) identifies the patched versions.

The runtime scan reports 30 findings. The [per-finding inventory](evidence/residual-evidence-b33df94f49364a00b7a16ba677a2a758/raw/residual-runtime-inventory-final-20261220.json) records installed binary versions, scanner locations, distributor links, advisory descriptions, fix availability and exposure review. The previous 38 medium and 7 low findings fell after pinned Jammy updates to curl, wget, perl-base and dpkg. Remaining native-library reachability and target exposure are unproven. CVE-2026-95209 is a rejected candidate retained in the raw scanner count. Monitor distributor updates and reassess native consumers. The build scan remains separate from the runtime scan.

The final [runtime scan](evidence/residual-evidence-b33df94f49364a00b7a16ba677a2a758/raw/engineering-images-66250dede3db4b858eead03c43a3bb81/runtime-scan/scout.sarif.json) reports 26 medium and 4 low findings. The [build scan](evidence/residual-evidence-b33df94f49364a00b7a16ba677a2a758/raw/engineering-images-66250dede3db4b858eead03c43a3bb81/build-scan/scout.sarif.json) reports 49 medium and 7 low findings with no high findings.


## Large-scene campaign security review

The [final image scans and per-finding triage](evidence/engineering-evidence-095fcdce33f44897b631f7cc812e48f3/manifest.json) use Docker Scout SARIF from local images. The runtime scan reported 45 findings, 38 medium and 7 low. The build stage reported 58 findings, 49 medium, 7 low and 2 high. These are scanner findings, and application exploitability requires separate assessment.

The previous Noble base included an unused Pebble helper with four high Go standard library findings. Removing it in a later layer still produced scanner findings. The Dockerfile now pins patched Temurin 21.0.13.1+2 Jammy images. The final runtime scan contains no high findings. The original scan and alternative base scans remain in the sealed package.

Maven's donor contained Guava 33.6.0-jre, affected by [CVE-2026-102554](https://github.com/advisories/GHSA-xxph-c9ww-hj94). The tooling stage now replaces it with checksum-pinned 33.7.2-jre. The build checks confirmed the replacement, and the final build scan no longer reports that finding. The donor JVM is never executed or copied into the application image.

Two build-cache versions of Plexus Utils, 3.5.1 and 3.6.0, remain flagged for [CVE-2025-67030](https://github.com/advisories/GHSA-6fmv-xxpf-w3cw). The advisory identifies 3.6.1 and 4.0.3 as fixed versions. These jars occur under the build stage Maven cache and are absent from the runtime image. Exploitability requires a relevant archive extraction path and attacker-controlled input. No such path was demonstrated in the application. The owning plugin and its inputs need verification before a compatible plugin dependency update. The scan does not establish that every build-time path is safe.

The [per-finding inventory](evidence/engineering-evidence-095fcdce33f44897b631f7cc812e48f3/engineering-final-triage-v2-20261219.json) records package, affected range, fixed version where supplied, location and conservative exposure and remediation notes. OS package reachability remains unverified for the medium and low findings. Scout data can change. The host JDK remains an external toolchain upgrade item. The pinned build and runtime Java versions were verified in network-isolated read-only containers.

The application dependency set is unchanged from the [previous OSV and npm assessment](evidence/technical-evidence-feee71d838dd44a383ba54f08751b7bc/manifest.json). That assessment queried 59 Maven runtime packages and audited the npm lockfile. The new image scans cover the changed build and operating-system layers. Nested dependency coverage depends on the scanner.

For the host toolchain, obtain the Windows x64 Temurin 21.0.13.1+2 JDK archive from [Adoptium](https://adoptium.net/temurin/releases/?version=21), verify its published SHA-256, and extract it to an approved local directory. Point the development shell's `JAVA_HOME` and the first Java entry in `PATH` at that JDK. Verify `java -version` and `mvn -version` in a fresh shell. The campaign left the host installation unchanged.

## Previous campaign record

## Technical evidence follow-up — 2026-12-19

The [technical package](evidence/technical-evidence-feee71d838dd44a383ba54f08751b7bc/manifest.json) records a fresh OSV.dev query for 59 resolved Maven runtime packages, including Spring Boot 4.2.0 and direct and transitive dependencies. No matching advisories were returned. The online npm audit reported zero advisories across 95 dependencies. The [OSV results](evidence/technical-evidence-feee71d838dd44a383ba54f08751b7bc/osv.json) include package versions and retrieval time. The [npm results](evidence/technical-evidence-feee71d838dd44a383ba54f08751b7bc/npm-audit.json) cover the checked lockfile. Advisory databases can have incomplete coverage and change over time.

**MV-TECH-001 · Low · API correctness.** An incompatible export `Accept` header previously produced a generic HTTP 500. `ApiExceptionHandler` now returns 406 without a response body and varies on `Accept`. The focused regression failed before the correction and passed afterward. The live disposable probe verified 406.

**MV-TECH-002 · High · Build toolchain.** The previous Maven build image contained Temurin 21.0.9, affected by CVE-2026-114938 on CPUs with AVX-512 VBMI. The [vendor advisory](https://adoptium.net/news/2026/11/temurin-november-2026-cspu-java4shell) identifies the fixed Java 21 release. The [Dockerfile](../backend/Dockerfile) now pins Temurin 21.0.13.1+2 for both compilation and runtime. Only Maven files are copied from the pinned Maven tooling image. Its own Java 21.0.12.1 runtime is never executed or copied into the build or final image. Version checks ran in network-isolated read-only containers and the canonical local build succeeded. An image scanner may still flag the tooling donor. Prefer a patched donor when available. The host developer JDK 21.0.8 remains outdated and requires a separate system upgrade. See [toolchain observations](evidence/technical-evidence-feee71d838dd44a383ba54f08751b7bc/jdk-profiles.json).

The source review covers session and owner predicates, CSRF and origin checks, bound SQL, escaped UI text, controlled export filenames, rate limiting, safe error logging and local configuration. The backend image declares a non-root user. Base image tags and image vulnerability coverage still need deployment-specific verification. Local source review cannot establish actual key custody, proxy controls or deployed log access. No independent penetration test or target assessment was performed.

## Historical scope and evidence

Reviewed the application source, database migrations, local operational configuration, security design and the [local control crosswalk](LOCAL_SECURITY_CONTROL_CROSSWALK.md). The current-source regression and its manifest are identified in the [final unblocking report](V1_FINAL_UNBLOCKING_REPORT.md). This is a source and local test review. Independent OR-05 review, OR-08 observations and deployment controls remain outstanding.

## Controls reviewed

| Area | Source and observation |
| --- | --- |
| Authentication and sessions | `AuthLifecycleController`, `JdbcOpaqueSessionSecurityContextRepository` and `AccountLifecycleController` use opaque token hashes, expiry and credential version checks. Password changes revoke sessions. Verify email delivery, key custody and operational settings independently in the intended environment. |
| Authorization and isolation | Project listing and detail queries constrain owner identifiers in SQL. Saved Brick exports resolve the owned revision and verify catalogue identity. The canonical backend integration suite provides local isolation evidence. |
| SQL injection | JDBC values are bound. `ProjectListingPersistence` selects SQL identifiers and direction from fixed values. Review any future dynamic SQL against the same boundary. |
| XSS | React renders text through normal JSX escaping. The frontend source search found no `dangerouslySetInnerHTML`, `innerHTML`, `document.write` or `eval` use. SVG and PDF generation still require format-specific validation. |
| CSRF and origin | `CsrfOriginFilter` checks the configured exact origin and a database-backed token on unsafe requests. The frontend now shares a pending bootstrap and fences invalidated responses. The focused regression reproduces the previous overlapping-bootstrap race. |
| Cookies, CORS and headers | The security configuration uses a stateless security context and same-origin checks. Inspect response headers and the approved proxy configuration in the target environment under OR-08. Local tests cannot establish deployed header or CORS behavior. |
| Input and exports | Studio validators constrain inputs. Brick export derives attachment names from UUID and revision values, checks catalogue digest and bounds workers, time and completed artifact size. Paper exporters remain private. Book print generation and Paper ZIP entry names are generated from controlled values. |
| CSV and SVG | CSV quoting handles delimiters and line breaks. Catalogue text is server-controlled in the current workflow. Spreadsheet formula interpretation remains a risk if future catalogue values become untrusted. Keep SVG text escaping and bounded generation under test. |
| Secrets and operations | Configuration and key providers use external references. No secrets were added. Database role grants, proxy trust, secret rotation, image provenance and network isolation need independent target evidence. Local container settings do not establish production controls. |
| Rate limiting and exhaustion | `PersistentRateLimiter` gates authentication actions. Export workers reject saturation and support cancellation. Cancellation is cooperative and target memory, CPU, latency and rate-limit policy still need measurement and approval. |
| Errors and logs | Public problem responses use bounded messages and server-generated trace IDs. Preserve redaction in operational logs and outbox handling. Independent review of actual log sinks and access is pending. |

## Historical disposition

The current follow-up records a corrected High build-toolchain finding. Earlier local review found no confirmed Critical or High application vulnerability. The CSRF race was corrected and has focused regression coverage. No external certification or penetration test is claimed. Remaining security actions include the authorized OR-05 review, cursor and clock authority evidence, OR-08 proxy and access-control observations, and environment-bound configuration verification. See the [completion matrix](V1_FINAL_COMPLETION_MATRIX.md) for dependencies and owners.

The local `npm audit --offline --json` returned zero advisories for 95 dependencies. This uses cached advisory information. A current Java advisory database was unavailable locally, so Java dependency vulnerability coverage remains incomplete. The prior [dependency audit](evidence/readiness-dependency-audit-f989f3eb99fc4ae1bb8f5ec321fb2c7b/manifest.json) remains historical evidence.

## Candidate security verification � 2026-12-26

Trivy 0.77.0 scanned the candidate image `sha256:7676b6c34f7e9fbfc2f68992cdd4e8e0b2ba07c0f4a16b14905096fb1e22aba8`. The result contained 39 medium and 20 low findings, no high or critical findings, and no listed fixed versions for the remaining findings. See the [sanitized inventory](evidence/security-audit-20261226.json). These are scanner results and do not establish exploitability or overall security.

The earlier local image contained Tomcat 11.0.27, flagged for [CVE-2026-118028](https://tomcat.apache.org/security-11). The application does not configure RewriteValve in the reviewed source. The candidate pins Tomcat 11.0.30 and checks the runtime version in `EmbeddedTomcatVersionTest`. The Dockerfile also pins available Ubuntu updates for glibc, Expat, and Kerberos.

An online npm audit reported zero advisories. Network-isolated Trivy secret scans of backend and frontend source reported no matches. The broad workspace scan was stopped during traversal. Git history and external secret stores were not scanned. Independent review and target controls remain outstanding.

## Candidate security verification — 2026-12-26

Trivy 0.77.0 scanned the candidate image `sha256:7676b6c34f7e9fbfc2f68992cdd4e8e0b2ba07c0f4a16b14905096fb1e22aba8`. The result contained 39 medium and 20 low findings, no high or critical findings, and no listed fixed versions for the remaining findings. See the [sanitized inventory](evidence/security-audit-20261226.json). These results do not establish exploitability or overall security.

An earlier local image contained Tomcat 11.0.27, flagged for [CVE-2026-118028](https://tomcat.apache.org/security-11). The application does not configure RewriteValve in the reviewed source. The candidate pins Tomcat 11.0.30 and checks the runtime version in `EmbeddedTomcatVersionTest`. The Dockerfile also pins available Ubuntu updates for glibc, Expat, and Kerberos.

An online npm audit reported zero advisories. Network-isolated Trivy secret scans of backend and frontend source reported no matches. The broad workspace scan was stopped during traversal. Git history and external secret stores were not scanned. Independent review and target controls remain outstanding.

The isolated candidate passed `python -B ops/ci/verify-database.py --local-desktop` with exit code 0. The PostgreSQL runs reported 289, 10, and 15 passing tests respectively with no skips or failures. Packaged smoke passed 2 browser tests and the authenticated browser suite passed 29. Backup, restore, and disposable cleanup completed. Frontend units passed 21/21 and the build passed.
