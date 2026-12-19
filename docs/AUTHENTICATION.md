# Authentication

SkillSwap uses Spring Security's Nimbus JOSE JWT encoder and resource-server bearer filter. The application issues HS256 access tokens and validates their signature, expiration, issuer, audience and current account state on every authenticated request. The token subject is the user ID. A token version and the current role are checked against the database.

## Registration and login

```mermaid
sequenceDiagram
    participant B as Browser
    participant A as API
    participant D as MySQL
    B->>A: GET /api/auth/csrf
    A-->>B: XSRF-TOKEN cookie
    B->>A: POST /api/auth/register with CSRF header
    A->>A: Validate and BCrypt hash password
    A->>D: Insert USER account
    A-->>B: 201 public account profile
    B->>A: POST /api/auth/login with CSRF header
    A->>D: Load account and validate password
    A->>D: Store refresh hash and family
    A-->>B: Access JWT and HttpOnly refresh cookie
```

Registration accepts full name, username, email, password and confirmation. Emails and usernames are normalized to lowercase. Usernames contain 3–32 ASCII letters, digits or underscores. Passwords require at least 12 characters, a letter, a digit and a symbol, and must fit BCrypt's 72-byte limit. Public registration always assigns USER and rejects unknown fields.

## Token lifecycle

Access tokens default to 15 minutes and are held in frontend memory. Refresh tokens are random 256-bit values, stored as SHA-256 hashes and delivered through an HttpOnly cookie. A new login starts a token family with a seven-day absolute expiry. Refresh rotates the token without extending that expiry.

```mermaid
sequenceDiagram
    participant B as Browser
    participant A as API
    participant D as MySQL
    B->>A: POST /api/auth/refresh with cookie and CSRF header
    A->>D: Lock user and refresh row
    A->>D: Revoke old token and insert replacement
    A-->>B: New access token and refresh cookie
    B->>A: Reuse old refresh cookie
    A->>D: Revoke entire family
    A-->>B: 401
```

Rotation and reuse handling are transactional. Concurrent refreshes are serialized per account on MySQL. The frontend shares a single refresh promise and uses Web Locks when available to coordinate tabs. Browsers without Web Locks can still race across tabs and may require signing in again.

Logout requires a bearer token and CSRF protection, revokes the cookie's family and clears the cookie. An already-issued access token can remain valid until expiration after logout. Password changes verify the current password, revoke all refresh tokens and increment the token version, immediately invalidating existing access tokens. Deactivating an account also invalidates its tokens.

## Authorization

The resource-server filter extracts the bearer token. The role claim is checked against the current database role. `ROLE_USER` and `ROLE_ADMIN` are supported. Profile operations derive the owner ID from the validated token and accept no target user ID. The admin status endpoint requires ADMIN at both URL and method levels. The admin dashboard remains planned.

## API

See [API.md](API.md) for request shapes and status codes. Swagger UI is available at `/swagger-ui.html`.

## Configuration

| Variable | Default | Purpose |
|---|---|---|
| `JWT_SECRET` | Required outside local/test | At least 32 UTF-8 bytes of random signing material |
| `JWT_ISSUER` | `skillswap` | Expected issuer |
| `JWT_AUDIENCE` | `skillswap-api` | Expected audience |
| `JWT_ACCESS_SECONDS` | 900 | Access token lifetime |
| `JWT_REFRESH_SECONDS` | 604800 | Absolute refresh family lifetime |
| `COOKIE_SECURE` | true | Secure attribute for authentication and CSRF cookies |
| `CORS_ALLOWED_ORIGINS` | Empty | Comma-separated exact origins |
| `AUTH_REQUESTS_PER_MINUTE` | 30 | Per-address, per-endpoint fixed-window limit |

The local profile defaults to non-Secure cookies for HTTP loopback and allows local Vite origins. Local and test profiles generate an ephemeral signing key when none is supplied. Production must supply a stable secret through its secret manager and use HTTPS. Cross-origin deployments must remain same-site for Strict cookies, or use an independently reviewed cookie and CSRF policy.

