# Administrative authorization

## Local provisioning

Register a fictional account through the normal registration flow. Stop the local backend. Set `SKILLSWAP_BOOTSTRAP_ADMIN_USERNAME` to the account's username and start with the profiles `local,local-admin`. The bootstrap requires an existing active account, grants ADMIN, increments its token version and revokes its refresh tokens. Sign in again and remove the bootstrap variable and profile after provisioning.

The bootstrap only exists when both local profiles are active and neither `prod` nor `production` is active. Public registration always assigns USER. There is no HTTP role assignment or impersonation endpoint. Restrict access to the local process environment and database. Never store credentials in source control.

## Authorization matrix

| Resource | Access |
|---|---|
| Public registration | USER role assigned by server |
| Administrative lists, dashboard and analytics | Active ADMIN |
| Catalog changes and account status | Active ADMIN with CSRF |
| Report assignment, notes and decisions | Active ADMIN with CSRF, assigned administrator for investigation and closure |
| Review moderation and exceptional cancellation | Active ADMIN with CSRF and a reason |
| Announcement changes | Active ADMIN with CSRF |
| Audit log | Active ADMIN, read only |
| Ordinary user profiles and reports | Existing user authorization and confidentiality rules |

Administrative mutations require the existing CSRF cookie and matching header even with a bearer token. CORS remains restricted to configured origins. Administrative mutations share the bounded safety rate-limit bucket. Access tokens are checked against current account status, role and token version. The role lock serializes account-status changes and local administrator provisioning.

