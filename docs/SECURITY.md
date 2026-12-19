# Security

## Local deployment controls

The Docker-local setup uses a loopback frontend, an internal database network, non-root application containers and schema-scoped database grants on first initialization. Container execution remains unverified. The production profile rejects development profiles and requires explicit MySQL credentials, a strong JWT secret, Secure cookies and disabled API documentation.

The current runtime audit still reports three Spring advisories. The affected view-rendering features are absent from the REST application, and public deployment remains blocked pending a supported patch. See [deployment readiness](DEPLOYMENT_READINESS.md) and [environment configuration](ENVIRONMENT_CONFIGURATION.md).

Phase 11 findings, endpoint authorization and remaining dependency advisories are documented in the [security audit](SECURITY_AUDIT.md) and [security findings](../reports/SECURITY_FINDINGS.md). Public deployment remains blocked by the requirements in [Privacy and deployment](PRIVACY_AND_DEPLOYMENT_REQUIREMENTS.md).

The frontend adds CSP, no-sniff, frame, referrer and permissions policies. API responses include a generated `X-Correlation-ID`. Structured logs use ECS by default and can be configured with `SKILLSWAP_LOG_FORMAT`. The first rate-limit rejection per bucket window is logged without request contents. Expensive reads use `READ_REQUESTS_PER_MINUTE`, which defaults to 300.

## Controls

- BCrypt uses strength 12 by default and rejects passwords exceeding its 72-byte input limit. Test fixtures use a lower work factor.
- The access token is an HS256 JWT with issuer, audience, expiration, subject, role and account version. Account status and role are checked in the database on each request.
- Refresh tokens use cryptographically secure randomness. Only SHA-256 hashes are persisted. Rotation and family revocation use database transactions and row locks.
- Refresh cookies are HttpOnly, SameSite=Strict and scoped to `/api/auth`. Secure is enabled by default. The local profile permits HTTP cookies for loopback development.
- Unsafe requests require a CSRF token in the `X-XSRF-TOKEN` header matching the `XSRF-TOKEN` cookie. The CSRF cookie is intentionally readable by JavaScript. The bootstrap endpoint is `GET /api/auth/csrf`.
- CORS permits only configured exact origins and credentials. Browser clients use the same-origin Vite or Nginx proxy by default.
- Authentication endpoints are rate limited per remote address and endpoint. The bounded in-memory limiter is per process. Use a trusted edge limiter for multi-instance deployments and configure proxy address handling carefully.
- Authentication errors are generic. Responses contain explicit DTOs and exclude password hashes and refresh tokens. Tokens and passwords must never be included in logs.
- Exchange and session mutations share a bounded per-address rate limit. Review, safety, preference and notification mutations use a separate bounded per-address bucket with the same configured limit. Session resources and notifications are restricted to participants and recipients respectively. Common contact and location patterns are screened from coordination text.

## Deployment

Set a strong random `JWT_SECRET` through a secret manager. Configure HTTPS, restrict CORS origins and keep `COOKIE_SECURE=true` outside loopback development. Keep the database and migration credentials separate from source control. The current application uses one database account for migrations and runtime, which should be separated before production deployment.

Logout revokes the current refresh family. Existing access tokens may remain valid until their short expiration. Password changes invalidate all prior access and refresh tokens. Database unavailability causes access-token validation to fail closed.

This application is a local portfolio prototype using fictional accounts. Phase 8 adds blocking and confidential structured reports. Moderation procedures, age-appropriate access controls and further privacy safeguards still require verification before public deployment. Free-text screening cannot reliably identify all contact details or locations. There is no private messaging or meeting coordination feature. See [Safety and moderation](SAFETY_AND_MODERATION.md).

For production, also configure trusted reverse proxies, TLS termination, centralized monitoring and a distributed rate limiter. Docker Compose startup remains unverified in this environment.


## Phase 10 administration

Administrative routes require an active ADMIN on the server. Administrative mutations require a matching CSRF cookie and header, including bearer-authenticated requests. The existing bounded limiter covers administrative mutations. The local bootstrap is opt-in and excluded by production profiles. See [Administrative authorization](ADMIN_AUTHORIZATION.md).

Suspension revokes refresh tokens and increments the account token version in one transaction. Each access token is checked against the current account and role. Existing pending and upcoming records are retained under the policy in [Administration](ADMIN_DASHBOARD.md). No impersonation or role assignment API is provided.

Administrative logs omit authentication data and redact common sensitive patterns. Database-level immutability, independent retention, distributed rate limiting, TLS, age-appropriate access controls, trained moderation staffing and privacy review remain public-deployment requirements.

