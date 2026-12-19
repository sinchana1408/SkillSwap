# Phase 12 report

## Outcome

Local deployment configuration, CI, operational scripts and documentation are prepared. Native verification passed. Docker and remote GitHub Actions execution remain unverified. SkillSwap is ready for a Phase 13 audit of the recorded results and open issues. Public deployment remains blocked.

## Environment

| Check | Observed result |
|---|---|
| C: free | 4.09 GiB |
| E: free | 137.65 GiB at inspection, 137.43 GiB at the final check |
| RAM | 7.74 GiB total, approximately 1.3 GiB free at the final check |
| Java | Temurin 17.0.21.1 |
| Maven | 3.9.11 |
| Node and npm | 24.21.0 and 11.19.0 |
| npm cache | `E:/Skillswap/.tools/npm-cache` |
| Docker, daemon and Compose | Not available for execution |
| WSL | The launcher reports WSL is not installed |
| Existing listeners | Windows MySQL on 3306 and Vite on 5173 |

Build caches, temporary files and isolated database data stayed on E: where supported. The Windows MySQL service was left unchanged. A clean npm installation encountered locked generated files held by an existing Vite process. The incomplete generated dependencies were moved aside and the lockfile-pinned installation was rebuilt successfully. The existing process was left running. A workspace-local copy of the old generated dependencies remains under `.tools/temp/phase12-old-node-modules-*` until the process releases its files. No system software was installed.

## Implementation

- Multi-stage, digest-pinned Java and frontend Dockerfiles with non-root runtime users
- Local Compose services for MySQL, backend and Nginx frontend, internal database networking, persistent storage, health checks, resource limits and graceful stop settings
- Same-origin API proxy, SPA fallback, security headers and configurable local Swagger
- Schema-scoped MySQL grants on initial volume creation, environment templates and random local secret generation
- Production profile guard, minimal readiness and liveness endpoints, explicit local administrator provisioning
- OpenAPI success statuses, problem response schemas and CSRF header documentation
- Optional Compose demo and administrator overlays
- Backup and isolated restore scripts with SHA-256 validation and a temporary restricted restore account
- GitHub Actions jobs for H2, MySQL, frontend, dependency audits and container smoke testing
- Apache License 2.0 added with the user's selection

### Files

Deployment files created or updated include `compose.yaml`, `compose.admin.yaml`, `compose.demo.yaml`, `backend/Dockerfile`, `frontend/Dockerfile`, both application `.dockerignore` files, `frontend/nginx.conf`, `frontend/nginx-security-headers.conf`, `docker/mysql/10-app-grants.sh`, `.github/workflows/ci.yml`, `.env.example`, `.env.production.example`, `backend/.env.example`, `.gitignore`, `.gitattributes` and `LICENSE`.

Backend changes include `backend/pom.xml`, the application configuration files, `ProductionConfigurationGuard`, `SecurityConfig`, `LocalAdminBootstrap`, `SkillSwapOpenApiCustomizer`, their new tests and `AuthenticationIntegrationTest`. Frontend changes include the package manifest and lockfile and the test-only Vite HMR settings.

Operational scripts include `New-LocalEnvironment.ps1`, `SkillSwapDatabaseTools.psm1`, `backup-database.ps1`, `test-database-restore.ps1`, `ci-maven-audit.mjs`, `ci-test-summary.mjs`, `collect-dependency-licenses.mjs`, `validate-deployment.mjs` and `phase12-evidence.mjs`. The MySQL verifier and browser evidence scripts were extended.

New guides cover [Docker](../docs/DOCKER_DEPLOYMENT.md), [native development](../docs/LOCAL_DEPLOYMENT.md), [CI](../docs/CI_CD_PIPELINE.md), [environment settings](../docs/ENVIRONMENT_CONFIGURATION.md), [backup and restore](../docs/DATABASE_BACKUP_RESTORE.md), [readiness](../docs/DEPLOYMENT_READINESS.md) and [architecture](../docs/PROJECT_ARCHITECTURE.md). The README, project plan, API, database, security and privacy guides were updated.

No Flyway migration was added or edited. The native MySQL run applied or validated versions 1–11, including Java migration V5, and the local repeatable seed migrations.

## Verification

| Check | Result |
|---|---|
| Maven clean verify with H2 and JaCoCo | 102 passed, 0 failures, 0 errors, 0 skipped |
| Isolated MySQL 8.4.13 suite | 102 passed, 0 failures, 0 errors, 0 skipped |
| H2 coverage | 2,345/2,537 lines and 1,454/1,993 branches |
| Frontend tests | 23 passed, 0 failures |
| Frontend install and production build | Passed after rebuilding generated dependencies |
| Native packaged backend startup | UP on MySQL |
| Native readiness | 200 while healthy, 503 with isolated MySQL stopped, 200 after restart |
| Native backup and restore | Checksum verified, 11 migrations and 150 fictional test users restored into a fresh database |
| Initialization grants | Generated SQL allowed schema DDL and denied access to `mysql.user`. The full MySQL suite and migrations also passed with those schema-scoped grants. |
| OpenAPI | 94 paths, 108 operations, 69 schemas, 103 secured operations, no unsecured admin operations |
| Chrome workflows | User and admin flows passed, 0 runtime exceptions and 0 console errors |
| Responsive checks | 69 user page and width combinations, 24 admin combinations |
| Accessibility | 20 automated scans, 0 violations, 2 incomplete checks |
| Deployment configuration | YAML parsing, local structural assertions and PowerShell and shell syntax checks passed |
| Local environment generation | Random secret lengths and overwrite protection passed |
| Backup integrity failure | An invalid checksum was rejected before database access |
| npm audit | 0 vulnerabilities |
| Maven OSV audit | 94 runtime coordinates, 2 affected coordinates, 3 advisories |
| Dependency license inventory | Metadata found for 94 Maven runtime coordinates and 205 npm lockfile entries |

See the [sanitized verification results](phase12-evidence/) and [actual screenshots](../docs/screenshots/phase12/). The browser used Vite production preview, a test-only clock and isolated native MySQL. The Swagger and readiness captures used the native H2 local profile. Admin report captures mask confidential fields. No Docker or CI screenshots were created.

The [license inventory](phase12-evidence/dependency-licenses.json) includes Apache, MIT and other licenses. Review obligations for the MySQL Connector/J GPL exception, Logback's listed EPL/LGPL alternatives, H2's MPL/EPL terms and other third-party components before redistribution. The inventory reads local metadata and does not replace legal review. Container image licenses also require review before distribution.

### Dependency findings

Spring Framework 6.2.19 remains affected by CVE-2026-47890, CVE-2026-47884 and CVE-2026-59281. The relevant view features are absent from this REST application. GitHub labels the first two critical and the third moderate. Spring's advisory ratings are low, medium and medium. Spring lists 6.2.20 as an enterprise fix and 7.0.9 as the open-source fix. The latter requires a major migration. Spring Boot 3.5.16 and Java 17 were preserved. The CI audit gate fails on these findings. See [advisories and release gates](../docs/DEPLOYMENT_READINESS.md).

### Unverified work

Docker was absent, so image builds, actual Compose validation, container health and restart, proxy authentication and CSRF, container workflows, Compose backup and restore, graceful container shutdown and image scanning remain pending. Static YAML checks do not establish container behavior. The GitHub Actions workflow has not run remotely. No image was published and no repository push or public deployment was performed.

The checkout had no tracked files or commits at inspection. Git history scanning was unavailable. A limited scan of 411 candidate text files found no matching private keys, common cloud or GitHub token patterns, or JWTs. This scan cannot establish that all secrets are absent. Review the intended initial commit before publishing any files. The local ignore rules exclude credentials, caches, build output and backups.

Public release also requires supported dependency patches, TLS and managed secrets, distributed abuse controls, staffed moderation, age-appropriate safeguards, retention and deletion, encrypted backups, monitoring, incident response and independent reviews.

## Reproduce

With Java 17, Maven, Node and npm available, run from the repository root.

```powershell
mvn -f backend/pom.xml -Pcoverage clean verify
npm --prefix frontend ci
npm --prefix frontend test
npm --prefix frontend run build
node scripts/validate-deployment.mjs
```

For workspace-local tools, configure the cache and temporary paths as shown in the [README](../README.md). The isolated MySQL script requires PowerShell 7, the packaged backend, Chrome and the installed MySQL binaries. The grant-script check also uses Git Bash.

```powershell
$mysql = (Get-ChildItem .tools -Directory -Filter 'mysql-8.4.13*' | Select-Object -First 1).FullName
$mvn = (Get-ChildItem .tools -Directory -Filter 'apache-maven*' | Select-Object -First 1).FullName + '\bin\mvn.cmd'
./scripts/verify-mysql.ps1 -MySqlHome $mysql -Maven $mvn -Java "$env:JAVA_HOME\bin\java.exe" -RunTests -RunPhase12Grants -RunPhase12Backup -RunPhase12Health -RunPhase12Browser
node scripts/phase12-evidence.mjs
```

The browser verifier writes screenshots under `docs/screenshots/phase12`. The MySQL verifier creates and removes its own isolated server directory. The backup test keeps its uniquely named fictional dump and checksum under ignored `.tools/verification/phase12-backups`. For Docker commands, see the [local deployment guide](../docs/DOCKER_DEPLOYMENT.md).
