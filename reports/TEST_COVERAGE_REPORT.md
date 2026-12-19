# Phase 11 test coverage

The H2 `mvn -Pcoverage clean verify` run passed 96 tests with zero failures, errors or skips. JaCoCo 0.8.13 produced HTML, XML and CSV reports. Counts below come from that historical run. Generated HTML is excluded from source publication. Run `mvn -f backend/pom.xml -Pcoverage clean verify` to generate a current report under `backend/target/site/jacoco/`. The [Phase 13 inventory](phase13-evidence/project-statistics.json) records the latest measured coverage.

| Scope | Lines | Branches | Classes |
|---|---:|---:|---:|
| Backend | 2,269/2,458 · 92.31% | 1,381/1,893 · 72.95% | 210/222 · 94.59% |
| Service package | 94.86% | 72.14% | See package report |

## Selected service classes

| Class | Lines | Branches |
|---|---:|---:|
| AccountService | 82.61% | 75.00% |
| TokenSessionService | 96.97% | 60.71% |
| SkillMatchingService | 99.12% | 85.37% |
| ExchangeService | 99.03% | 80.58% |
| SessionService | 96.53% | 76.92% |
| ReviewService | 94.17% | 63.64% |
| SafetyService | 97.14% | 61.36% |
| NotificationPublisher | 100.00% | 100.00% |
| NotificationPreferencesService | 100.00% | 100.00% |
| AdminCommandService | 94.17% | 62.16% |
| AdminQueryService | 96.38% | 77.99% |
| AdminAuditService | 100.00% | 75.00% |

Line coverage does not establish correctness or complete branch coverage. The local administrator bootstrap and provisioning paths have low coverage. Security tests exercise authorization, CSRF, token rotation, ownership and state transitions. Additional tests cover concurrent transitions, administrative filters and analytics, cancellation and notification deduplication. The opt-in performance benchmark runs separately.

## Frontend

The Node test runner passed 23 tests. Its [coverage output](benchmarks/phase11/frontend-coverage.txt) reports 100% line and 86.67% branch coverage for the JavaScript files it instrumented. It does not instrument the Vite-transformed JSX application. Server-rendered component tests and real Chrome workflows provide additional checks. Browser coverage percentages were not collected.

## Database and browser

The same backend suite runs against isolated MySQL 8.4.13. See the [phase report](PHASE_11_REPORT.md) for final results. Flyway V1–V11 and restart persistence were checked on MySQL. Browser checks use fictional accounts and real APIs.
