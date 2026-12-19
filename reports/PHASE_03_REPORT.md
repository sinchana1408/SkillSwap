# Phase 3 report

## Outcome

Phase 3 authentication and authorization are implemented and verified. SkillSwap is ready for Phase 4. Feature workflows remain planned.

## Changes

- Added Flyway V3 for usernames, account state, token versions and refresh families. V1 and V2 remain unchanged.
- Added BCrypt registration and login, Nimbus JWT validation, transactional refresh rotation and reuse detection, logout, profile editing and password changes.
- Added CSRF protection, exact-origin CORS, secure cookie settings, role-based authorization and a bounded per-process rate limiter.
- Added React registration, login, protected dashboard, profile and password forms, in-memory access tokens and coordinated refresh.
- Added authentication integration and password-policy tests, browser verification tooling and the [authentication](../docs/AUTHENTICATION.md) and [security](../docs/SECURITY.md) guides.

## Verification results

| Check | Result |
|---|---|
| Java 17 clean Maven package | Passed |
| H2 suite | 14 passed, 0 failures |
| MySQL 8.4.13 integration | 14 passed, 0 failures |
| Flyway V1–V3 and local seed | Passed on H2 and MySQL |
| Frontend production build | Passed |
| Chrome browser flow | Passed on local H2 |
| Docker Compose | Unverified |

The MySQL run used a temporary loopback-only instance. Spring integration tests used MySQL; the isolated Flyway upgrade test used H2. The existing Windows MySQL service was unchanged.

The Chrome run registered a fictional account, logged in, retrieved the profile, refreshed, reloaded and restored the session, updated the profile, changed the password, logged in again, logged out and confirmed refresh was rejected. It observed HTTP 403 for the user accessing the admin probe. The backend integration tests also replayed a rotated refresh token and checked family revocation, expired tokens, invalid signatures, issuer and audience, inactive accounts, CSRF and CORS.

## Commands

From the repository root with Java 17 and Maven on PATH

```powershell
mvn -f backend/pom.xml clean package
Set-Location frontend
npm ci
npm run build
```

After packaging, run the isolated MySQL verification from the repository root

```powershell
.\scripts\verify-mysql.ps1 -MySqlHome <mysql-8.4-directory> -RunTests
```

For the browser check, start the backend with the local profile and Vite on port 5174 with `API_PROXY_TARGET` pointing to the backend. Run `node scripts/auth-e2e.mjs` from the root with Chrome installed. Set `CHROME_EXE` if needed. The script uses a temporary browser profile.

## Limitations

Docker Compose remains unverified. The rate limiter is per process and needs a trusted distributed edge limiter for multi-instance deployment. Logout revokes refresh tokens, while issued access tokens can remain valid until expiration. Browsers without Web Locks may race refreshes across tabs.

The system drive ran out of space during verification. Temporary files and npm caches were redirected to the workspace drive for the successful build. No unrelated files or Windows services were changed.
