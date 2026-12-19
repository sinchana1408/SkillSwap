# Phase 11 technical audit

The review covered the existing phase reports, application configuration, controllers, services, repositories, migrations, frontend, dependencies and regression suites. Findings were checked in the local application with fictional records. Severity describes the observed issue or advisory exposure. No external application was scanned.

| Area | Severity | Evidence and affected files | Impact and action |
|---|---|---|---|
| Dependencies | Critical, open | OSV matched two Spring Web MVC advisories in the final Maven tree. See [security findings](../reports/SECURITY_FINDINGS.md). | No XSLT views or SSE fragment rendering were found. Resolve the advisories through a supported patch path before public use. |
| Dependencies | High, resolved | Initial npm audit flagged Axios and PostCSS. Initial Maven audit also matched multiple advisories. | Compatible patches reduced the findings. Final npm audit reported zero vulnerabilities. |
| Database and backend performance | Medium, resolved | `SkillMatchingService` repeatedly queried small candidate batches. The baseline used about 406 SQL statements per 10,000-candidate request. | Increase batch size, reuse request-local calculations and retain all eligible candidates. The measured result used 40 statements. |
| Database and admin performance | Medium, resolved | `AdminQueryService` issued separate dashboard counts. | Consolidate counts in one query. Measured statements fell from 29 to 12 per request. |
| Reliability | Medium, resolved | Administrative cancellation collided with exchange notification uniqueness. An integration test reproduced the conflict. | V11 adds recipient scope to the unique key and retains historical records. |
| Security | Medium, resolved | Expensive reads lacked dedicated limits, frontend responses lacked complete security headers and unexpected exceptions could log full details. | Add bounded read limits, browser policies and sanitized correlated logs. See [security audit](SECURITY_AUDIT.md). |
| Accessibility | Medium, resolved | Automated scans found mismatched account and pending-report control names and invalid definition-list structure. | Correct accessible names and markup. Repeat scans and record results in [accessibility audit](ACCESSIBILITY_AUDIT.md). |
| Frontend performance | Low, resolved | The admin page loaded Chart.js with its route. | Load chart code on demand. Total JavaScript size grew after dependency updates and splitting. |
| Test quality | Low, improved | Service branch coverage and transformed JSX coverage have gaps. | Add administrative filter, analytics and cancellation tests, configure JaCoCo, and retain browser verification. See [coverage report](../reports/TEST_COVERAGE_REPORT.md). |
| Privacy and deployment | High, open for public use | Age controls, staffed moderation, retention and deletion processes, and verified TLS remain incomplete. | Keep the application local with fictional accounts. Define safeguards before any public release. |
| Architecture and code quality | Informational | Controllers delegate to services, persistence uses Flyway and DTOs, and the admin query service uses parameterized SQL with allowlisted sorts. | Preserve existing layering. Consolidate only measured query and calculation duplication. |
| Operations | Informational | Rate limiting is process-local and Docker Compose has not been verified. | Plan shared controls for multiple instances. Verify local deployment in Phase 12. |

The audit is a point-in-time review. Dependency matches require feature-specific triage and the local tests do not replace independent security or accessibility assessment.
