# Local Docker deployment

Docker Desktop with Linux containers and Compose v2 is required. Docker was unavailable during Phase 12, so image builds and container execution remain unverified. The native MySQL and browser results are recorded in the [Phase 12 report](../reports/PHASE_12_REPORT.md).

Before building on a Windows machine with limited C: space, review Docker Desktop's disk image location. Configure storage on E: where supported and retain existing volumes. See the [Docker Desktop WSL guide](https://docs.docker.com/desktop/features/wsl/) for the settings location.

## Start

Run from the repository root in PowerShell 7. Keep the generated file private and outside Git.

```powershell
./scripts/New-LocalEnvironment.ps1
docker compose config --quiet
docker compose build
docker compose up -d --wait --wait-timeout 240
docker compose ps
```

Open http://localhost:3000. Register a fictional account. Swagger is available at http://localhost:3000/swagger-ui/index.html when the local documentation flags are enabled. The browser uses the same origin for API requests. MySQL is reachable only on the internal Docker network, and no host database port is published. The frontend listens on loopback.

For a new local demonstration database, opt in to the fictional seed data and example skill catalog.

```powershell
docker compose -f compose.yaml -f compose.demo.yaml up -d --build --wait
```

The seed accounts have disabled login markers. Register your own fictional accounts. The repeatable development seed can update existing catalog entries, so review and back up an existing database before enabling this overlay. Keep the overlay in subsequent commands for a seeded volume. Flyway needs the same migration locations to validate its history.

The Compose project uses the named `mysql-data` volume. MySQL initializes the dedicated application account and grants on first creation only. Existing volumes retain their data and permissions. Back up an existing volume before changing configuration and inspect the grants before relying on least privilege. Environment changes do not reset existing MySQL passwords.

## Operate

```powershell
docker compose logs --tail 100
docker compose restart
docker compose ps
docker compose down
```

`down` preserves the named volume. Removing a volume deletes its stored database records. Do not use volume-removal commands on a database containing data you need.

For explicit local administrator provisioning, first register a fictional account and follow [admin authorization](ADMIN_AUTHORIZATION.md). The opt-in overlay enables the bootstrap only during the requested startup. For a seeded volume use the commands below.

```powershell
$env:SKILLSWAP_BOOTSTRAP_ADMIN_USERNAME = '<registered-username>'
docker compose -f compose.yaml -f compose.demo.yaml -f compose.admin.yaml up -d --wait
Remove-Item Env:SKILLSWAP_BOOTSTRAP_ADMIN_USERNAME
docker compose -f compose.yaml -f compose.demo.yaml up -d --wait
```

The last command returns to the normal profile. The overlay and its environment variable are for local use only.

## Images and boundaries

| Purpose | Image tag |
|---|---|
| Backend build | `maven:3.9.11-eclipse-temurin-17` |
| Backend runtime | `eclipse-temurin:17.0.21.1_2-jre-jammy` |
| Frontend build | `node:24.21.0-alpine3.24` |
| Frontend runtime | `nginx/nginx-unprivileged:1.30-alpine3.24` |
| Database | `mysql:8.4.13` |

All base images are pinned by digest in the Dockerfiles and Compose file. The backend and Nginx run as non-root users. Their filesystems are read-only with temporary storage mounted for runtime needs.

The local configuration uses HTTP and disables Secure cookies for loopback. Review [environment settings](ENVIRONMENT_CONFIGURATION.md) and [deployment readiness](DEPLOYMENT_READINESS.md) before considering any other environment.
