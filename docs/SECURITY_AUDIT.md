# Phase 11 security audit

## Scope and findings

The assessment covers the local application, source, migrations, API behavior and dependency advisories. Verification uses fictional accounts and disposable loopback databases. No third-party application was scanned. See [security findings](../reports/SECURITY_FINDINGS.md) for disposition.

| Severity | Evidence and impact | Action |
|---|---|---|
| Critical, dependency advisory | Spring Framework 6.2.19 matches GHSA-j9f9-w8pj-32f8 and GHSA-pc63-qcmh-9cmg. The application has no SSE fragment endpoints or XSLT views. | Keep local use only. Resolve through supported Spring 7/Boot 4 migration or an appropriate commercial Spring 6.2 patch before public deployment. |
| High, initial dependency advisories | The original Maven tree and npm lock contained advisories, including critical Vite and high Axios and PostCSS findings. | Updated compatible dependencies and rechecked. The remaining Spring advisories are listed above. |
| Medium, resolved | Expensive discovery and matching reads lacked limits. | Added a separate bounded per-IP read bucket and 429 retry information. |
| Medium, resolved | Frontend lacked browser security policies. | Added CSP, no-sniff, frame, referrer and permissions headers to nginx and Vite preview. |
| Medium, resolved | Unexpected exception logging could include sensitive exception messages. | Log event type, correlation ID and exception class only. |
| Low, resolved | API documentation was enabled by default. | Disable by default and enable explicitly in local and test profiles. |
| Low, open | Registration conflicts reveal whether a username or email exists. | Generic conflict text limits disclosure. A verified-email registration design is needed to remove this signal. |
| Informational | Local rate limits are per process and client IP. | Configure trusted proxy handling and a shared limiter before multi-instance operation. |

## Authorization matrix

All routes below are under `/api` unless shown otherwise. Mutating requests also require CSRF protection. Resource checks occur in services in addition to the security filter chain.

| Classification | Methods and paths | Enforcement |
|---|---|---|
| Public | GET /auth/csrf, POST /auth/register, /auth/login, /auth/refresh | Refresh requires a valid rotating HttpOnly cookie and CSRF token. |
| Public | GET /api/v1/system/status, GET /actuator/health | Minimal status only. Swagger and OpenAPI are public only when explicitly enabled. |
| Authenticated | GET /categories, /categories/{id}, /skills, /skills/{id}, /users/search, /users/{id} | Active records and public profile fields, with blocking checks for users. |
| Authenticated | GET /matches, /matches/{userId}, /users/{id}/reviews, /users/{id}/rating-summary | Active, eligible users and published reviews. |
| Resource owner | POST /auth/logout, GET, PUT /users/me, PUT /users/me/password | Authenticated principal owns the account and refresh family. |
| Resource owner | GET, POST /users/me/skills, PUT, DELETE /users/me/skills/{id} · GET, POST /users/me/availability, PUT, DELETE /users/me/availability/{id} | Principal owns assignments and intervals. |
| Resource owner | GET /users/me/blocked-users, POST, DELETE /users/{id}/block, GET, PUT /users/me/notification-preferences | Principal owns preferences and block relationships. |
| Authenticated | POST /reports | Reporter comes from the authenticated principal. Report identity is withheld from admin views. |
| Exchange participant | POST, GET /exchanges · GET /exchanges/incoming, /outgoing, /active, /history, /statistics, /relationships, /{id} | Creation validates both participants, skill pair and block status. Lists and details are scoped to the principal. |
| Exchange participant | PATCH /exchanges/{id}/accept, /reject, /cancel, /complete | Recipient or participant checks and valid state transitions. |
| Session participant | POST, GET /sessions · GET /sessions/upcoming, /history, /statistics, /{id} · GET /exchanges/{id}/sessions, /available-slots | Participant membership is checked. |
| Session participant | PATCH /sessions/{id}/confirm, /decline, /cancel, /reschedule, /complete | Participant and transition checks, with ordered locks. |
| Resource owner / session participant | POST /reviews, PUT, DELETE /reviews/{id} · GET /reviews/eligible-sessions, /me/submitted, /me/received | Completed session eligibility or review ownership. |
| Resource owner | GET /notifications, /unread-count, /{id} · PATCH /notifications/{id}/read, /read-all · DELETE /notifications/{id} | Recipient ownership. |
| ADMIN only | GET /admin/status, /dashboard, /analytics/{type}, /users, /users/{id}, /categories, /skills, /exchanges, /sessions, /reviews, /reviews/{id}, /reports, /reports/{id}, /announcements, /audit-logs | Filter-chain role restriction plus method checks where present. Confidential reports omit reporter identity. |
| ADMIN only | PATCH /admin/users/{id}/suspend, /reactivate · POST /admin/categories, /skills, /announcements · PUT /admin/categories/{id}, /skills/{id}, /announcements/{id} | Authorized administrative commands with audit records. |
| ADMIN only | PATCH /admin/categories/{id}/status, /skills/{id}/status, /exchanges/{id}/cancel, /sessions/{id}/cancel, /reviews/{id}/approve, /restore, /hide | Authorized moderation and catalog changes. |
| ADMIN only | PATCH /admin/reports/{id}/assign, /start-review, /notes, /resolve, /dismiss · PATCH /admin/announcements/{id}/publish, /archive | State validation and audit records. |

## Authentication and input review

BCrypt protects passwords. JWT validation checks HS256 signature, expiration, issuer, audience, active account, role and token version. Refresh tokens are hashed at rest, rotated under a lock and revoked on reuse, logout or password change. Cookies use HttpOnly, SameSite=Strict and configurable Secure. The CSRF cookie is intentionally readable by the client. CORS accepts configured exact origins. Authentication failures use generic messages. Registration still discloses conflicts as described above.

DTO validation and unknown-property rejection prevent mass assignment. Search values are bound parameters and sort columns are selected from allowlists. React escapes user text. Administrative audit reasons pass through limited redaction. Validation, access denial and unexpected errors return problem details without stack traces.

The application uses REST JSON responses and has no XSLT views or SSE fragment rendering. This reduces exposure to the two reported Spring advisories. It does not establish that the dependency is fully patched. The [Spring support policy discussion](https://github.com/spring-projects/spring-framework/issues/37227) explains the available patch paths.

## Logging and headers

Requests receive a generated `X-Correlation-ID`. Structured console logs include safe event fields and MDC trace IDs. Rate-limit events are logged on the first rejection per bucket window. Slow-request logs use route patterns without query strings. Admin audit records use the same correlation ID.

The frontend CSP restricts scripts and connections to self, disallows framing and permits inline styles for existing styling and charts. Backend security headers include no-sniff, frame denial, no-referrer and restricted permissions. Spring Security emits HSTS on secure requests. HTTP local development remains supported. Verify TLS termination and secure cookies in the eventual deployment environment.

## Transaction review

An administrative cancellation test exposed a notification uniqueness conflict between the two recipients. V11 includes the recipient in the unique key. The regression test checks successful cancellation, retained history and rejection of repeated actions.

Exchange creation and transitions, session scheduling and review submission use transactions, constraints and ordered participant locks. Session conflicts are checked while participant locks are held. Report resolution locks the report. Suspension locks the administrator role and protects the last active administrator. Refresh rotation locks the user and token. Existing integration tests exercise competing exchanges, session confirmations, duplicate reviews and report resolution. Lock behavior and operational recovery still require load testing on the intended production topology.

## Remaining limits

The audit cannot verify Git history because this checkout has no commits. Source and generated artifacts were checked for likely secret patterns without printing values. Dependency findings are advisory matches and require feature-specific triage. Full manual accessibility, independent penetration testing, moderation staffing, age safeguards and retention controls remain outstanding.
