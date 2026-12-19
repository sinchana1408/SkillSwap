# Phase 11 report

## Outcome

Phase 11 covers local security, quality, accessibility and performance work. SkillSwap remains a fictional-account portfolio prototype. It is ready for Phase 12 local deployment preparation after the verification below. Public deployment remains blocked by the dependency, privacy and operational requirements listed here. No Docker deployment or public deployment was performed.

## Implemented

- Preserved the matching formula, eligibility, ranking and pagination. Batched candidate projections and bounded request-local caches reduce repeated work. Full ordered response fingerprints matched the baseline at 100, 1,000, 5,000 and 10,000 candidates.
- Consolidated administrative dashboard counts into one SQL query. Reviewed existing MySQL indexes with read-only EXPLAIN ANALYZE.
- Added V11 to scope exchange notification uniqueness by recipient. A regression test exposed administrative cancellation failing when both participants were notified. The migration preserves existing records and replaces the earlier unique key.
- Added bounded expensive-read rate limiting, retry information, generated request correlation IDs, sanitized logging and security headers. OpenAPI is disabled by default and explicitly enabled for local and test profiles.
- Split chart code into an on-demand chunk, reduced unnecessary notification polling and cancelled superseded requests. Corrected accessible control names and definition-list markup.
- Updated compatible dependencies and added JaCoCo, security and administrative regression tests, frontend tests, local benchmark tooling and dependency and source audits.

## Verification

| Check | Result |
|---|---|
| H2 Maven clean verify with coverage | 96 passed, 0 failures, errors or skips |
| MySQL 8.4.13 Maven tests | 96 passed, 0 failures, errors or skips |
| Flyway | V1–V11 applied on isolated MySQL and H2. Hibernate validation and packaged MySQL startup passed. |
| Frontend tests | 23 passed |
| Vite production build | Passed |
| Browser | Production-preview user and admin workflows passed on isolated MySQL. 468 user and 190 admin API responses, zero runtime exceptions or console errors. |
| Accessibility | 20 axe scans across light and dark themes reported zero violations. Two dashboard checks were incomplete. |
| Coverage | Backend 92.31% lines, 72.95% branches, 94.59% classes |
| Dependency audit | npm reported zero vulnerabilities. OSV matched three advisories across two Spring coordinates. |

The browser harness exercises fictional user and administrator workflows against real APIs and isolated MySQL. It checked 69 user and 24 admin page/width combinations, keyboard behavior, logout, authorization, restart persistence and local OpenAPI operations. The backend used the test classpath for the test-only clock. Packaged backend startup was checked separately. Results and 31 screenshots are stored in [Phase 11 artifacts](benchmarks/phase11/). See [coverage](TEST_COVERAGE_REPORT.md) for instrumentation limits.

## Measured performance

At 10,000 candidates, matching mean latency fell from 1,434.58 ms to 322.23 ms and SQL statements per request fell from approximately 406 to 40. The 100-candidate case increased from 43.66 ms to 72.14 ms. Admin dashboard SQL statements fell from 29 to 12. The maximum mixed-load concurrency was 25, with zero HTTP errors in the short test.

Total JavaScript grew from 548,246 to 571,471 raw bytes. Chart code now loads separately. The browser paint baseline was unavailable. The [benchmark report](PERFORMANCE_BENCHMARK.md) includes endpoint regressions, startup, load, resource and browser measurements, along with the measurement limitations.

## Audit and remaining risks

The initial [technical audit](../docs/TECHNICAL_AUDIT.md), [security audit](../docs/SECURITY_AUDIT.md) and [security findings](SECURITY_FINDINGS.md) record evidence, severity and remediation. The final Spring Web MVC version matches two critical advisories and Spring Web matches one moderate advisory. The application does not use the affected XSLT or SSE fragment features or render Spring error views. A supported patch path is still required before public use.

Age-appropriate access controls, staffed moderation, retention and deletion policies, verified TLS, independent security and accessibility reviews, and distributed abuse controls remain outstanding. Docker Compose remains unverified. The local limiter is process-local. Git history could not be assessed because the checkout has zero commits. The source pattern scan found no matches in 792 files, including the frontend bundle. Two local browser backend logs also had no matches for the scanned patterns. These checks cannot establish the absence of secrets. Browser screenshots were captured with fictional accounts.

## Files and schema

- Backend changes include `SecurityConfig`, `AuthRateLimitFilter`, `RequestCorrelationFilter`, `ProblemSecurityHandler`, `ApiExceptionHandler`, `SkillMatchingService` and `AdminQueryService`, plus application configuration and `backend/pom.xml`.
- V11 is `backend/src/main/resources/db/migration/V11__notification_recipient_deduplication.sql`. Existing migrations are unchanged.
- Backend tests include `Phase11Benchmark`, `Phase11SecurityTest`, `AdminIntegrationTest`, `AuthenticationIntegrationTest`, `ExchangeRateLimitTest` and `FlywayUpgradeTest`.
- Frontend changes include the shell, admin area and charts, authentication context, notification and reputation views, workflow tests, package lock, Vite and nginx security configuration.
- Verification scripts include `scripts/phase11-*.mjs`, the Phase 9 and 10 browser harnesses, and `scripts/verify-mysql.ps1`.
- New audit, optimization, testing, accessibility, load and privacy guides are under `docs/`. Updated references include API, database, security and matching documentation, README and the project plan.

## Environment and commands

The Windows host had 12 logical processors and 7.74 GiB of physical RAM. Final free space was approximately 4.10 GiB on C: and 137.65 GiB on E:. Workspace-local Maven, npm and temporary directories were used on E:. No existing MySQL service was modified. The load test stopped at 25 workers due to memory headroom.

Use the PowerShell setup in the [README](../README.md#phase-11-security-and-performance) for test, build, isolated MySQL, browser and benchmark commands. The MySQL script creates a disposable loopback instance and removes its own data.
