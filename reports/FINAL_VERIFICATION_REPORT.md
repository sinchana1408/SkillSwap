# Final verification report

## Scope

Verification used the Windows workspace, Java 17, Maven 3.9.11, Node 24 and an isolated MySQL 8.4.13 server. The existing Windows MySQL service was untouched. Temporary files and caches were kept under the workspace where supported.

| Check | Result |
|---|---|
| Maven clean verify with H2 and JaCoCo | 103 passed, 0 failed, 0 errors, 0 skipped. Maven elapsed 47.964 seconds. |
| Same suite on isolated MySQL | 103 passed, 0 failed, 0 errors, 0 skipped. Surefire suite times sum to 37.737 seconds. |
| Frontend Node tests | 23 passed, 0 failed, 0 skipped. Test runner elapsed 2,412 ms. |
| Vite production build | Passed in 2.58 seconds. |
| Flyway and Hibernate | Versions 1–11 applied and schema validation passed on H2 and MySQL. MySQL also applied three development seed migrations. |
| MySQL metadata | 21 tables including Flyway history, 221 columns and 36 foreign keys. Read-only orphan checks found zero violations. |
| UTC | The new persistence test checks UTC audit timestamps and the MySQL application session time zone. Direct SQL clients must explicitly use UTC when relying on timestamp defaults. |
| Backup and restore | SHA-256 validation and restoration into a new isolated database passed. Restored migration and user counts matched the source. |
| Readiness | UP with the database available, 503 while the isolated server was stopped, and UP after restart. |
| Deployment configuration | Static YAML and configuration checks passed. Docker execution remains unverified. |
| Dependency audits | npm reported zero vulnerabilities. The Maven OSV scan checked 94 runtime coordinates and reported three open Spring advisory matches. See the [scan](phase13-evidence/maven-audit.json). |
| Windows scripts | Combined and individual start, health and stop checks passed after correcting process identity capture. The offline test runner passed. |

The two backend runs exercise the same 103 tests. Their counts are independent executions. See [MySQL suite details](phase13-evidence/mysql-test-summary.json), [coverage and statistics](phase13-evidence/project-statistics.json) and [schema metadata](phase13-evidence/mysql-schema.json).

## Coverage

The H2 JaCoCo run measured 2,345 of 2,537 lines, 92.43%, and 1,454 of 1,993 branches, 72.96%. Instruction coverage was 89.95%. The frontend suite has no full transformed-JSX coverage measurement in this run. Browser workflow checks provide separate behavioral evidence.

## Browser and accessibility

Chrome used the production frontend preview and the isolated MySQL backend. The user flow covered registration, login, profile and skills, availability, discovery, matching explanations, requests, session conflict rejection and rescheduling, completion, reviews, notification preferences, blocking, confidential reporting, themes, mobile navigation, password change, logout, restoration and restart persistence. The administrator flow covered role denial, provisioning, analytics, accounts, catalog history, moderation, announcements, notification delivery and audit history.

The first browser attempt encountered a refresh 403 during direct navigation and timed out. Later user runs passed. The cause was not established. A separate administrator assertion initially raced publication and was changed to wait for the specific announcement and its delivery.

Automated axe checks found zero violations in 12 user and 8 admin page/theme scans. Two incomplete dashboard checks concerned gradient contrast. The [token calculation](phase13-evidence/hero-contrast.json) supports the affected text contrast in both themes. Manual screen-reader testing and a comprehensive WCAG assessment remain open. Responsive checks cover 69 user page/width combinations and 24 admin combinations.

## Performance

The historical Phase 11 benchmark measured 1,434.58 ms before optimization and 322.23 ms afterward for 10,000 fictional candidates, with SQL statements per request falling from about 406 to 40. The Phase 13 repeat measured 362.18 ms and 40 statements per request across seven timed requests after three warm-ups. The repeat is about 12.4% slower than the prior optimized run. No baseline implementation was rerun in Phase 13.

See [repeat results](phase13-evidence/repeat.json) and the [original comparison](PERFORMANCE_BENCHMARK.md). Synthetic local measurements do not establish production capacity.

## Reproduction

From the repository root, build the backend JAR and frontend before the browser checks.

    mvn -f backend/pom.xml -Pcoverage clean verify
    npm --prefix frontend test
    npm --prefix frontend run build
    node scripts/validate-deployment.mjs

With the portable MySQL distribution and Java tools already available, run the isolated checks. The script creates and stops its own loopback server.

    $mysql = (Get-ChildItem .tools -Directory -Filter 'mysql-8.4.13*' | Select-Object -First 1).FullName
    ./scripts/verify-mysql.ps1 -MySqlHome $mysql -RunTests -RunPhase13Audit -RunPhase13Backup -RunPhase12Health -RunPhase13Browser

The browser check requires Chrome and Node with built-in WebSocket support. See [local deployment](../docs/LOCAL_DEPLOYMENT.md) for workspace-local tool paths.
