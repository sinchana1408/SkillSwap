# SkillSwap implementation plan

## Phase 1 — Application foundation

- [x] Initialize Spring Boot and Vite, the status endpoint and container configuration.
- [x] Verify Java 17, H2 startup, frontend build, API proxy and OpenAPI.

## Phase 2 — Database design and backend foundation

- [x] Add domain entities, repositories, UTC auditing and DTO mapping.
- [x] Add Flyway migrations, local fixtures and H2 tests.
- [x] Verify H2, isolated MySQL 8.4, migration upgrades and startup.

## Phase 3 — Authentication and authorization

- [x] Implement registration, BCrypt login, JWT validation and role authorization.
- [x] Add transactional refresh rotation, reuse detection, logout and password change.
- [x] Add CSRF, CORS, rate limiting and security configuration.
- [x] Add profile endpoints and the minimal React authentication interface.
- [x] Complete final verification and record results in [Phase 3 report](reports/PHASE_03_REPORT.md).

## Phase 4 — Profiles and skill management

- [x] Extend profiles, catalog discovery and owner-scoped skill assignments.
- [x] Add structured weekly availability and privacy-limited user discovery.
- [x] Connect responsive React screens and document the V4 schema.
- [x] Verify H2, isolated MySQL and the frontend build. See [Phase 4 report](reports/PHASE_04_REPORT.md).

## Phase 5 — Intelligent skill matching

- [x] Add deterministic weighted scoring and explainable directional compatibility.
- [x] Evaluate timezone-aware weekly overlap and real reputation statistics.
- [x] Implement batched candidate selection, global ranking and authenticated APIs.
- [x] Connect the recommendations page and dashboard preview.
- [x] Verify scoring, security, pagination, H2, isolated MySQL and frontend build.
- [x] Run isolated synthetic benchmarks. See [Phase 5 report](reports/PHASE_05_REPORT.md).

## Phase 6 — Exchange requests

- [x] Implement mutual request validation, participant authorization and lifecycle transitions.
- [x] Add canonical duplicate protection, transaction locks, event notifications and live statistics.
- [x] Connect recommendation actions, request management views and the dashboard.
- [x] Add V6 migration and document security, privacy and concurrency decisions.
- [x] Record final H2, MySQL and Chrome verification in the [Phase 6 report](reports/PHASE_06_REPORT.md).

## Phase 7 — Learning sessions

- [x] Extend session persistence with V7 and V8, participant metadata, rescheduling history and proposal deduplication.
- [x] Add timezone-aware shared slots, transactional conflict checks and lifecycle authorization.
- [x] Add independent session and exchange completion, notifications and cancellation cascades.
- [x] Connect session lists, calendars, exchange details and dashboard to the APIs.
- [x] Verify H2, isolated MySQL, concurrency and Chrome flows. See the [Phase 7 report](reports/PHASE_07_REPORT.md).

## Phase 8 — Reviews, notifications and safety

- [x] Add session-scoped structured reviews, eligibility, audit history and rating aggregates.
- [x] Integrate eligible reputation into matching and profile summaries.
- [x] Add notification preferences, inbox actions, system announcements and scheduled reminders.
- [x] Add blocking and confidential reporting with ownership and rate limits.
- [x] Connect review, notification and safety screens to the APIs.
- [x] Complete H2, isolated MySQL and Chrome verification. Results are recorded in the [Phase 8 report](reports/PHASE_08_REPORT.md).

## Phase 9 — Visual refinement

- [x] Add shared design tokens, reusable controls and light, dark and system appearance.
- [x] Redesign the public landing page, authentication and responsive application shell.
- [x] Refresh the dashboard, profiles, skills, discovery, recommendations and settings.
- [x] Refine exchange, session, calendar, review and notification screens.
- [x] Add keyboard and focus handling, reduced-motion support and targeted contrast tests.
- [x] Verify builds, database regressions and browser workflows. See the [Phase 9 report](reports/PHASE_09_REPORT.md).
- [ ] Complete a comprehensive assistive-technology and WCAG 2.2 AA audit before public deployment.

## Architecture

Controllers delegate to services that enforce authorization and transactions. Spring Data JPA uses Flyway-managed MySQL tables. The implemented schema is in [DATABASE.md](docs/DATABASE.md) and routes are in [API.md](docs/API.md). Authentication decisions are in [AUTHENTICATION.md](docs/AUTHENTICATION.md).




## Phase 10 — Administration, analytics and moderation

- [x] Implement server-authorized administrative queries and mutations with local-only provisioning.
- [x] Add V10 administrative audit, report workflow and announcement schema.
- [x] Implement account suspension, catalog management and read-only monitoring with audited exceptional cancellation.
- [x] Connect confidential reporting, review moderation, announcements and aggregate analytics.
- [x] Add the responsive administration workspace, accessible chart tables and theme support.
- [x] Verify H2, isolated MySQL and Chrome workflows. See the [Phase 10 report](reports/PHASE_10_REPORT.md).

## Phase 11 — Security, testing and performance

- [x] Audit local security, dependencies, privacy and operational readiness.
- [x] Optimize matching and dashboard queries with deterministic MySQL comparisons.
- [x] Correct recipient-scoped notification deduplication with V11.
- [x] Add security headers, read limits, correlation IDs and sanitized logging.
- [x] Add regression tests, JaCoCo reporting and production Chrome workflow checks.
- [x] Audit accessibility in both themes and document remaining manual checks.
- [x] Record measured results and deployment blockers in the [Phase 11 report](reports/PHASE_11_REPORT.md).
- [ ] Resolve remaining Spring dependency advisories and complete privacy safeguards before public use.

## Phase 12 — Docker, CI and local deployment

- [x] Inspect Windows tools, storage, existing ports and deployment configuration.
- [x] Prepare pinned multi-stage images, local Compose networking and health checks.
- [x] Add environment templates, secret generation and production configuration guards.
- [x] Prepare GitHub Actions tests, audits and container smoke checks.
- [x] Verify native H2 and isolated MySQL regression, backup restoration and readiness recovery.
- [x] Verify frontend installation, tests, build and Chrome workflows.
- [x] Document deployment, architecture, security findings and release gates in the [Phase 12 report](reports/PHASE_12_REPORT.md).
- [ ] Execute Docker builds, Compose lifecycle and container workflows when Docker is available.
- [ ] Run the prepared workflow on GitHub Actions.

## Phase 13 — Final project audit

- [x] Review security, privacy, accessibility and operational findings and document release gates.
- [x] Audit original requirements and record implementation, test and browser evidence.
- [x] Verify H2, isolated MySQL, frontend, local recovery and representative Chrome workflows.
- [x] Repeat the isolated matching benchmark and review dependency advisories.
- [x] Prepare portfolio screenshots, interview and résumé material, local scripts and publishing guidance.
- [x] Record separate readiness decisions in the [final readiness report](reports/FINAL_DEPLOYMENT_READINESS.md).

Phase 13 closes the local audit. Docker execution and remote CI remain unverified. Public deployment remains blocked. See the [Phase 13 report](reports/PHASE_13_REPORT.md).

Public deployment remains blocked pending the safeguards in the [privacy and deployment guide](docs/PRIVACY_AND_DEPLOYMENT_REQUIREMENTS.md).

