# OD-R1 and OD-R2 runtime verification

Verification date: 2026-12-03 (Asia/Calcutta). Docker Desktop 4.27.1, Engine 25.0.2, Compose 2.24.3-desktop.1, context `desktop-linux`, server platform `linux/amd64`.

## Image sources and pins

| Service | Exact Compose reference | Authoritative source |
|---|---|---|
| PostgreSQL | `docker.io/library/postgres:17.12@sha256:e711be2c7ff64c9eb8883fc87571621be6caa2f943d825a49e5d20ac5b0221d7` | [PostgreSQL release notes](https://www.postgresql.org/docs/17/release-17-12.html), [Docker Official Image](https://hub.docker.com/_/postgres) |
| Mailpit | `docker.io/axllent/mailpit:v1.34.1@sha256:4aaafd88383e0f85a3d7658d41288f790c63bcf69e6aeb3436b5063ba97e8611` | [Mailpit release](https://github.com/axllent/mailpit/releases/tag/v1.34.1), [publisher image](https://hub.docker.com/r/axllent/mailpit) |

`docker buildx imagetools inspect docker.io/library/postgres:17.12` and `docker buildx imagetools inspect docker.io/axllent/mailpit:v1.34.1` resolved the platform manifests on the verification date. Both exact references pulled successfully with `docker --context desktop-linux pull --platform linux/amd64 <reference>`. Both ran their version commands with `docker run --rm --network none` on the local engine and reported the expected versions.

## Existing development database

`docker --context desktop-linux compose -p makerverse --profile local-mail config --quiet` passed with the existing local credentials provided in the process environment. `docker --context desktop-linux compose -p makerverse --profile local-mail up -d --wait --wait-timeout 60 database mailpit` reported both services healthy. The existing database was already running PostgreSQL 17.12 before pinning. Its image ID, named volume `makerverse_makerverse-db`, volume creation timestamp, database cluster identifier and successful Flyway V1 row (checksum `-351743344`) matched before and after. The runtime role retained project read access and lacked public schema CREATE, superuser, CREATEDB and CREATEROLE.

## Scope

The isolated Boot candidate used a disposable source copy and separate named Compose projects with synthetic data. The main workspace adoption and its own verification are recorded below. Clean-checkout acceptance remains open because the local repository has no commit.

## Mailpit isolation and capture

- `docker --context desktop-linux port makerverse-mailpit-1` listed only `8025/tcp -> 127.0.0.1:8025`. The running container had no relay or forwarding arguments or environment configuration. These features require explicit configuration. [Mailpit relay documentation](https://mailpit.axllent.org/docs/configuration/smtp-relay/).
- `Invoke-WebRequest http://127.0.0.1:8025/` returned HTTP 200. TCP probes to loopback and the host's preferred non-link-local addresses found no reachable SMTP on port 1025 and no reachable UI on non-loopback addresses. This records local Windows Docker Desktop behavior. No second LAN host was used. Docker documents a same-L2 caveat for Engine versions before 28. [Docker port publishing documentation](https://docs.docker.com/engine/network/port-publishing/).
- `docker --context desktop-linux exec makerverse-database-1 bash -c <SMTP-probe>` submitted one synthetic message directly to `mailpit:1025` using `smoke@example.invalid` and `capture@example.invalid`. The search assertion initially failed. The message list endpoint `GET /api/v1/messages` verified exactly one original capture by unique subject, expected recipient and message ID. `DELETE /api/v1/messages` removed only that ID and a subsequent list confirmed removal. No second message or real user data was used. [Mailpit API](https://mailpit.axllent.org/docs/api-v1/).

## Spring Boot 4.2.0 compatibility

Reviewed the [4.1 release notes](https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.1-Release-Notes) and [4.2 release notes](https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.2-Release-Notes). The project uses a Dockerfile and a separate Flyway runner. Candidate verification kept Java 21, Maven 3.9.11, source, tests, and migration SQL constant. `jar tf` on the baseline and candidate application artifacts verified these representative managed library changes.

| Library | Baseline | Candidate |
|---|---|---|
| Spring MVC and JDBC | 7.0.1 | 7.1.0 |
| Embedded Tomcat | 11.0.14 | 11.0.27 |
| Hibernate Validator | 9.0.1.Final | 9.1.6.Final |
| Jackson Databind | 3.0.2 plus 2.20.1 | 3.1.8 |
| Flyway | 11.14.1 | 12.11.0 |
| PostgreSQL JDBC | 42.7.8 | 42.7.14 |

Commands were run with randomly generated local credentials for the disposable Compose projects. The existing developer volume was never attached to the candidate.

| Check | Command and result |
|---|---|
| Fresh initialization and Maven build | `docker --context desktop-linux compose -f .local/runtime-r2/compose.yaml -p makerverse-r2-fresh --profile tests run --build --rm backend-tests mvn -B clean verify dependency:tree` returned exit 0. Boot 4.2.0 applied V1 to a new PostgreSQL 17.12 cluster. SQL confirmed V1 success, the expected checksum, runtime project SELECT and no schema CREATE. |
| Existing-volume compatibility | `docker --context desktop-linux compose -p makerverse-r2-existing up -d --wait --wait-timeout 75 database migrate` started the baseline. The first fixture insert ran before migration completion. After `docker wait makerverse-r2-existing-migrate-1` returned 0 and baseline logs showed Boot 4.0.0 and V1 success, the synthetic fixture insert succeeded. `docker --context desktop-linux compose -f .local/runtime-r2/compose.yaml -p makerverse-r2-existing up -d --build --wait --wait-timeout 90 app` started Boot 4.2.0 and validated V1 without another migration. SQL comparison returned identical cluster identity, migration history, synthetic fixture count and runtime grants. |
| Complete backend suite and API contracts | `docker --context desktop-linux compose -f .local/runtime-r2/compose.yaml -p makerverse-r2-existing --profile tests run --build --rm backend-tests mvn -B --no-transfer-progress clean verify` passed. Eight tests, zero failures, errors or skips. Includes the real PostgreSQL integration test, health and safe Problem Details API tests, malformed JSON, validation, unknown studio enum and trace correlation. |
| Frontend | `npm run test:unit` passed 3/3. `npm run build` passed. |
| Live browser | The first `npm run test:e2e` passed live proxy health and four other tests, with one Chromium screenshot capture error. The unchanged full suite passed 6/6 using `node node_modules/@playwright/test/cli.js test --workers=1`, including real proxied candidate health and the existing browser-simulated 503 case. This changed test concurrency only. |

The serial retry used the direct Playwright CLI because this npm version rejected the forwarded `--workers` flag. A final unchanged `npm run test:e2e` run at default concurrency also passed all 6 tests. At the end of the isolated gate the workspace parent was still `4.0.0`.

The candidate app and both disposable databases were stopped after verification. Their volumes were retained. The original PostgreSQL and local Mailpit services remained healthy.

## Main workspace adoption

Adopted Spring Boot `4.2.0` on 2026-12-03. The single authoritative version declaration is the `spring-boot-starter-parent` in `backend/pom.xml`. It manages dependency and plugin versions. The other POM occurrences of `4.0.0` describe the Maven model, so those stay as written. The adopted POM matches the verified candidate apart from trailing whitespace. Java remains 21. Compose image pins and migration V1 match the prior verification baseline.

| Check | Main workspace result |
|---|---|
| Maven and dependency management | `docker --context desktop-linux compose -f compose.yaml -p makerverse-adopt-fresh --profile tests run --build --rm backend-tests mvn -B --no-transfer-progress clean verify dependency:tree` succeeded. **8 passed, 0 failures, 0 errors, 0 skipped.** The suite covers live PostgreSQL, health, safe Problem Details and request correlation. Resolved Boot modules were all 4.2.0 and Spring Framework modules were all 7.1.0. Flyway core and its PostgreSQL module both resolved to 12.11.0, with PostgreSQL JDBC 42.7.14. The remaining representative runtime libraries matched the isolated candidate listed above. |
| Fresh database | Boot 4.2.0 applied V1 on a newly initialized PostgreSQL 17.12 volume. SQL confirmed checksum `-351743344` and expected runtime privileges. |
| Disposable copy of an existing database | A stopped synthetic database volume initialized during the earlier Boot 4.0.0 compatibility run was mounted read-only and copied to `makerverse-adopt-copy_makerverse-db`. `docker --context desktop-linux compose -f compose.yaml -f .local/adopt-copy-volume.yaml -p makerverse-adopt-copy up -d --no-deps --build migrate` rebuilt the workspace migrator. Flyway validated V1 and had no migration to apply. Cluster identifier, V1 row, synthetic fixture count and runtime privileges matched before and after. |
| Original development database | After `docker --context desktop-linux compose -p makerverse config --quiet` passed, `docker --context desktop-linux compose -p makerverse up -d --no-deps --build migrate` validated V1 and exited 0, with no migration needed. `docker --context desktop-linux compose -p makerverse up -d --no-deps --build --wait --wait-timeout 75 app` started the workspace app on Boot 4.2.0. The database container ID, original named volume and creation timestamp, cluster identifier, V1 row and runtime privileges matched before and after. The app role retained project SELECT and lacked schema CREATE, superuser, CREATEDB and CREATEROLE. |
| Frontend and live API | `npm run test:unit` passed **3/3**. `npm run build` passed. `GET /api/v1/health` on the rebuilt workspace app returned status `ok` and database `connected`. `npm run test:e2e` passed **6/6** at default concurrency against that backend, including real proxied health and the browser-simulated 503 rendering check. |

The Maven suite emitted the Mockito dynamic-agent warning on Java 21 and passed. The main-workspace run introduced no test failures. T02 literal clean-checkout evidence still requires an owner-controlled initial commit. OD-R3/OD-R4 contract review and studio implementation gates remain open.
