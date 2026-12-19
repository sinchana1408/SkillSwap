# Testing strategy

Run `mvn -f backend/pom.xml -Pcoverage clean verify` for backend tests and JaCoCo line, branch, class and package reports under `backend/target/site/jacoco`. The default test profile uses H2 with Flyway and Hibernate validation. The isolated MySQL script runs the same tests against MySQL 8.4.13 and validates migrations and startup.

Backend tests cover authentication, role and object authorization, state transitions, concurrency, persistence, privacy, matching and database constraints. Phase 11 adds request correlation, security headers, safe errors and expensive-read rate limiting checks.

Run `npm --prefix frontend test` and `npm --prefix frontend run build` for frontend regression checks. Node tests exercise utility logic and server-rendered components. They do not replace interactive browser tests. Run `node --experimental-test-coverage --test` from `frontend` for Node coverage. Vite-transformed JSX is not included in Node's reported file coverage.

Use `scripts/verify-mysql.ps1 -RunTests -RunPhase11Browser` with the required executable paths for isolated MySQL regression and Chrome workflows. Browser tests cover user and administrator flows, responsive layouts, keyboard behavior, themes and restart persistence. Screenshots and timing results are stored under `reports/benchmarks/phase11`.

See [coverage results](../reports/TEST_COVERAGE_REPORT.md) for measured coverage and gaps.
