# Final project audit

## Executive summary

SkillSwap is a locally verified peer-to-peer skill-exchange prototype. It implements the original registration, profiles, skills, discovery, matching, exchanges, scheduling, reviews, notifications and administrative modules. The final audit verified the native application with fictional data and identified release gates. Public deployment remains **NO-GO**.

The [requirements matrix](REQUIREMENTS_TRACEABILITY_MATRIX.md) maps the original modules to code, endpoints, pages, tests and browser evidence. The [verification report](FINAL_VERIFICATION_REPORT.md) records measurements and exceptions. The [readiness decisions](FINAL_DEPLOYMENT_READINESS.md) separate local readiness from infrastructure and public-release readiness.

## Architecture and implementation

Java 17 and Spring Boot 3 provide REST controllers, validated DTOs, transactional services, Spring Security and Spring Data JPA repositories. Hibernate validates the Flyway-managed MySQL schema. H2 supports isolated tests and ephemeral local development. React, Vite, Tailwind and Axios provide responsive authenticated workspaces. OpenAPI documents the HTTP contract. Nginx, Docker Compose and GitHub Actions configurations are prepared and statically checked.

The matching system is an explainable, rule-based weighted recommender. Forward and reverse skill compatibility each contribute 35%, with availability, proficiency and rating/reliability each contributing 10%. Mutual matches sort before one-way matches. The service returns component explanations and excludes blocked and inactive accounts. Missing availability and reputation use documented neutral priors. The algorithm scans eligible candidates in batches and retains a bounded ranked result. See [matching](../docs/MATCHING_ALGORITHM.md).

The database has 18 JPA entities and 21 tables including Flyway history and relationship tables. Versioned migrations 1–11 and three development seed migrations initialized the isolated MySQL instance. Foreign keys, indexes and constraints were inspected. Read-only orphan checks found zero violations across 36 foreign keys. UTC application timestamp handling is covered by a regression test. See the [actual ER diagram](../docs/DATABASE_ER.md) and [metadata](phase13-evidence/mysql-schema.json).

## Measured inventory

| Item | Count |
|---|---:|
| OpenAPI paths | 94 |
| HTTP operations | 108 |
| Secured operations in OpenAPI | 103 |
| OpenAPI schemas | 69 |
| Routed React page components | 37 |
| Frontend route templates | 47 |
| JPA entities | 18 |
| MySQL tables including Flyway history | 21 |
| Backend main Java files and physical lines | 198 / 6,043 |
| Backend test Java files and physical lines | 31 / 2,927 |
| Frontend source files and physical lines | 39 / 2,873 |
| Frontend test files and physical lines | 3 / 203 |
| Migration files and physical lines | 13 / 437 |
| Final user and admin screenshots | 21 / 15 |

Page components include shared components such as the login and registration form. Route templates include scoped views and parameterized detail routes. The counts come from the [live OpenAPI contract](phase13-evidence/openapi-summary.json), [source inventory](phase13-evidence/project-statistics.json) and [schema audit](phase13-evidence/mysql-schema.json). The source inventory script also counts automation files and nonblank lines.

## Documentation inventory

The workspace contains 66 Markdown files across the root, docs and reports directories. The [source inventory](phase13-evidence/project-statistics.json) lists each file. Start with the [README](../README.md), [architecture diagrams](../docs/PROJECT_ARCHITECTURE.md), [database reference](../docs/DATABASE.md), [API guide](../docs/API.md), [security review](../docs/PHASE_13_SECURITY_REVIEW.md) and [demo guide](../docs/DEMO_GUIDE.md). Portfolio material includes résumé bullets, 72 interview questions, a project explanation and GitHub publishing guidance.

## Verification and defects

- H2 clean Maven verify passed 103 tests. The isolated MySQL 8.4.13 run passed the same 103 tests. Each run had zero failures, errors or skips.
- Frontend tests passed 23 of 23 and the Vite production build passed. The Windows test runner also passed in offline mode.
- Native Chrome user and administrator workflows passed against the isolated MySQL server. The runs covered responsive layouts, authorization, themes, persistence, reports, notifications and scheduling. No console errors or runtime exceptions appeared in the final runs.
- Backup checksum verification and restoration into a new isolated database passed. Readiness changed from UP to 503 during the isolated database outage and returned to UP after restart.
- The new startup script initially captured a missing process path on Windows. It now records the expected executable path and verifies process identity before stopping it. Combined and individual start, health and stop checks passed.
- The administrator announcement browser assertion initially raced publication. It now waits for the specific publication and notification. A prior intermittent refresh 403 was not reproduced in later user runs. Its cause remains unconfirmed.
- OpenAPI descriptions were checked against the live application, including protected admin operations and CSRF documentation.

H2 JaCoCo measured 92.43% line and 72.96% branch coverage. Automated axe scans found zero violations in 20 selected page/theme combinations. Two gradient contrast checks were incomplete. A targeted CSS calculation supported the affected token contrast, and comprehensive manual accessibility review remains open.

## Performance

The Phase 11 synthetic MySQL benchmark at 10,000 candidates measured 1,434.58 ms before optimization and 322.23 ms afterward, approximately 77.54% lower latency and 4.45 times faster. SQL statements per request fell from about 406 to 40, approximately 90.15%. A Phase 13 repeat measured 362.18 ms and 40 statements per request. Hardware and workload variation limit comparison. See the [original benchmark](PERFORMANCE_BENCHMARK.md) and [repeat](phase13-evidence/repeat.json).

## Security, privacy and remaining limitations

The application validates JWTs, rotates and revokes refresh tokens, uses BCrypt, checks resource ownership and participants, restricts administrative access, protects mutations with CSRF, and uses explicit CORS origins and process-local rate limits. Suspensions invalidate access, hidden reviews are excluded from aggregates, and report DTOs omit reporter identity. Administrative actions are audited.

The fresh OSV scan matched three Spring advisories across two runtime coordinates. Feature-specific exposure and compatible patch options are recorded in the [security review](../docs/PHASE_13_SECURITY_REVIEW.md). The scan is intentionally unsuppressed. Public biographies and display names lack human premoderation. Pattern screening has limited coverage. Audit storage needs operational protections. Age safeguards, staffed moderation, data retention and erasure, verified TLS, distributed abuse controls, incident response and independent reviews remain release gates.

Docker execution and remote GitHub Actions execution were unavailable. Static configuration checks passed. No remote was created or pushed, and no public deployment was performed. The Git checkout had no commits or tracked files, so candidate files require review before staging. The local pattern scan found no high-confidence secrets or forbidden candidates. Binary screenshots require visual review.

## Environment

C: had approximately 4.36 GiB free and E: approximately 137.64 GiB free at the final check. Workspace-local caches, temporary files, build outputs and isolated database files were used where supported. The existing Windows MySQL service was untouched. No system software was installed.
