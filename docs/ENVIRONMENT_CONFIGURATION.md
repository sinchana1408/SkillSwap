# Environment configuration

The committed templates contain placeholders. Generate a private local Compose file with `./scripts/New-LocalEnvironment.ps1` using PowerShell 7. The script uses the operating system random number generator and refuses to overwrite an existing file. Keep `.env` private and out of Git.

| Setting | Purpose |
|---|---|
| `DB_URL` | Native MySQL JDBC URL, including UTC connection settings |
| `DB_NAME` | Local Compose database name, alphanumeric |
| `DB_USERNAME`, `DB_PASSWORD` | Dedicated application account |
| `MYSQL_ROOT_PASSWORD` | Compose database initialization and maintenance only |
| `JWT_SECRET` | Stable random signing material, at least 32 UTF-8 bytes |
| `JWT_ACCESS_SECONDS`, `JWT_REFRESH_SECONDS` | Access and absolute refresh-family lifetimes |
| `COOKIE_SECURE` | Secure cookie flag, required for production |
| `CORS_ALLOWED_ORIGINS` | Comma-separated exact browser origins |
| `FRONTEND_PORT`, `SERVER_PORT` | Local published frontend port and native backend port |
| `LOG_LEVEL`, `SKILLSWAP_LOG_FORMAT` | Logging configuration |
| `SPRING_PROFILES_ACTIVE` | Spring environment selection |
| `SPRINGDOC_API_DOCS_ENABLED`, `SPRINGDOC_SWAGGER_UI_ENABLED` | Local documentation visibility |
| `SKILLSWAP_BOOTSTRAP_ADMIN_USERNAME` | Explicit local administrator provisioning |

## Precedence and profiles

Compose reads shell variables before values in its project `.env` file. Values passed into a container become process environment variables. Spring command-line properties take precedence over process environment variables, which take precedence over profile and base configuration files. Spring does not automatically import the Compose `.env` file for native runs.

The `local` profile uses H2 and fictional seed data. Automated tests use their test configuration or an explicitly supplied isolated MySQL connection. The `docker-local` profile uses MySQL and disables development seed migrations by default. The optional `compose.demo.yaml` overlay enables fictional seed migrations. The `prod` profile requires explicit MySQL credentials and a strong JWT secret, secure cookies and disabled API documentation. Its startup guard rejects combinations with development and admin profiles. The [production template](../.env.production.example) is a configuration reference and does not authorize a public launch.

If changing the frontend port, update the allowed origins to match. Administrator bootstrap is opt-in and must be removed after provisioning. Never place signing keys, passwords or tokens in frontend variables, source files, logs or screenshots.
