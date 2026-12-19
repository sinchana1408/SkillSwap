# SkillSwap – Peer-to-Peer Skill Exchange Platform

SkillSwap is a local portfolio prototype for exchanging skills between peers. People can teach what they know and learn from others without payments. The completed development phases support a local demonstration. Public deployment remains blocked.

The source is prepared for public portfolio review. Local verification covers H2, isolated MySQL, frontend builds and Chrome workflows. Docker execution and remote GitHub Actions remain unverified. The Maven security job currently reports three Spring advisories. See the [security review](docs/PHASE_13_SECURITY_REVIEW.md) and [publication audit](reports/PUBLIC_SOURCE_AUDIT.md).

## The problem

Finding a learning partner with complementary skills and compatible availability takes coordination. SkillSwap helps participants discover each other, explain their compatibility and organize a reciprocal exchange.

## Features

- Registration, login, JWT access tokens and rotating refresh tokens
- Profiles, teaching and learning skills, weekly availability and discovery
- Explainable mutual recommendations and exchange requests
- Online session proposals, scheduling, rescheduling and completion
- Session reviews, reputation summaries, notifications and reminders
- Blocking, confidential reporting and administrative moderation
- Administrative analytics, catalog management, announcements and audit history
- Responsive user and admin workspaces with light, dark and system themes

## Stack

| Layer | Technologies |
|---|---|
| Backend | Java 17, Spring Boot 3, Spring Security, Spring Data JPA, Hibernate, Maven |
| Database | MySQL 8.4, Flyway, H2 for tests and local development |
| Frontend | React, Vite, Tailwind CSS, Axios, Chart.js |
| Operations | Docker Compose, Nginx, Actuator, GitHub Actions, JaCoCo |
| API | REST and OpenAPI |

## Architecture

```mermaid
flowchart LR
  B[Browser] --> F[React application]
  F --> A[Spring Boot API]
  A --> S[Service layer]
  S --> R[JPA repositories]
  R --> D[(MySQL)]
  A --> M[Flyway]
  M --> D
```

Controllers validate DTOs, services enforce authorization and transactions, and repositories handle persistence. Flyway manages the schema and Hibernate validates it. See [architecture diagrams](docs/PROJECT_ARCHITECTURE.md) and the [database reference](docs/DATABASE.md).

### Matching

Recommendations combine forward and reverse skill compatibility at 35% each, availability at 10%, proficiency at 10% and reputation at 10%. The service ranks candidates globally and returns component explanations. Mutual matches rank before one-way matches. The [matching guide](docs/MATCHING_ALGORITHM.md) describes the formulas and cold-start behavior.

### Authentication and administration

Access tokens stay in browser memory. An HttpOnly cookie carries the rotating refresh token, whose hash is stored server-side. CSRF protection covers mutations. The server checks account status and roles on authenticated requests. Administrators use a separate workspace for moderation, analytics, catalog changes and audit history. Local provisioning is opt-in. See [authentication](docs/AUTHENTICATION.md), [administration](docs/ADMIN_DASHBOARD.md) and [security](docs/SECURITY.md).

## Screenshots

Actual Chrome captures using fictional accounts and the native isolated MySQL setup. Confidential administrative fields are masked.

| User dashboard | Recommendations |
|---|---|
| ![User dashboard](docs/screenshots/final/user/04-dashboard.png) | ![Recommendations](docs/screenshots/final/user/08-recommended-matches.png) |

| Admin dashboard | Mobile dashboard |
|---|---|
| ![Admin dashboard](docs/screenshots/final/admin/01-dashboard.png) | ![Mobile dashboard](docs/screenshots/final/user/16-mobile-dashboard.png) |

Browse [user captures](docs/screenshots/final/user/) and [admin captures](docs/screenshots/final/admin/).

## Prerequisites

Use Java 17, Maven 3.9+, Node 24 and npm 11. Native MySQL development requires MySQL 8.4. Docker Compose v2 is an optional local deployment path and awaits container verification.

## Local development

For a managed Windows demonstration, build and start the applications from the repository root.

    mvn -f backend/pom.xml package
    npm --prefix frontend ci
    npm --prefix frontend run build
    ./scripts/Start-SkillSwap.ps1
    ./scripts/Test-SkillSwapHealth.ps1

The start script prints the session ID and frontend URL. Stop that session with Stop-SkillSwap.ps1 and the printed ID. Use the Component option for individual processes. The default ports are 18089 and 5178. See [local deployment](docs/LOCAL_DEPLOYMENT.md) for options.

From the repository root, start the backend with the in-memory local profile.

```powershell
mvn -f backend/pom.xml spring-boot:run '-Dspring-boot.run.profiles=local'
```

In another terminal

```powershell
npm --prefix frontend ci
npm --prefix frontend run dev
```

Open http://localhost:5173 and register a fictional account. The local profile loads fictional seed data and uses an ephemeral signing key when none is supplied. H2 data is lost on restart. For persistent MySQL setup, see [native local development](docs/LOCAL_DEPLOYMENT.md) and the [Windows MySQL guide](docs/MYSQL_WINDOWS.md).

### Workspace-local tools

When the portable tools already exist under `.tools`, keep caches and temporary files on E:.

```powershell
$env:JAVA_HOME = (Get-ChildItem .tools -Directory -Filter 'jdk-17*' | Select-Object -First 1).FullName
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
$env:TEMP = (Resolve-Path .tools/temp).Path
$env:TMP = $env:TEMP
$env:JAVA_TOOL_OPTIONS = "-Djava.io.tmpdir=$env:TEMP -Xmx448m"
$env:MAVEN_OPTS = '-Xmx160m -Dmaven.repo.local=E:/Skillswap/.tools/m2'
$env:NPM_CONFIG_CACHE = 'E:\Skillswap\.tools\npm-cache'
$mvn = (Get-ChildItem .tools -Directory -Filter 'apache-maven*' | Select-Object -First 1).FullName + '\bin\mvn.cmd'
& $mvn -o -f backend/pom.xml spring-boot:run '-Dspring-boot.run.profiles=local'
```

## Docker setup

With Docker and Compose v2 installed, generate a private local environment file and validate the configuration.

```powershell
./scripts/New-LocalEnvironment.ps1
docker compose config --quiet
docker compose -f compose.yaml -f compose.demo.yaml up -d --build --wait
docker compose -f compose.yaml -f compose.demo.yaml ps
```

Open http://localhost:3000. The demo overlay loads fictional catalog fixtures. Container builds and execution remain unverified. See [Docker deployment](docs/DOCKER_DEPLOYMENT.md) for operations and persistent-volume guidance.

## Configuration

The [environment guide](docs/ENVIRONMENT_CONFIGURATION.md) covers database credentials, JWT settings, cookie security, origins, ports and explicit administrator provisioning. Templates contain placeholders. Keep real credentials in private environment variables or a secret manager.

## Tests

```powershell
mvn -f backend/pom.xml -Pcoverage clean verify
npm --prefix frontend test
npm --prefix frontend run build
node scripts/validate-deployment.mjs
```

For Windows verification, run Invoke-SkillSwapTests.ps1. Add the MySql and Browser options for isolated MySQL and Chrome checks. See the [final verification report](reports/FINAL_VERIFICATION_REPORT.md). The [CI guide](docs/CI_CD_PIPELINE.md) describes the prepared workflow and its pending remote execution.

## API

The local Swagger UI is available at http://localhost:8080/swagger-ui/index.html for native development and http://localhost:3000/swagger-ui/index.html for Docker-local deployment. API routes, authentication and pagination are documented in the [API contract](docs/API.md).

## Performance

The Phase 11 local MySQL benchmark measured a 10,000-candidate matching mean of 1,434.58 ms before optimization and 322.23 ms afterward. That is approximately 77.54% lower latency and a 4.45× speedup. SQL statements per request fell from about 406 to 40, approximately 90.15%. The Phase 13 repeat measured 362.18 ms and 40 statements per request. The short synthetic runs and one slower 100-candidate result limit generalization. See [benchmark methodology and results](reports/PERFORMANCE_BENCHMARK.md).

## Security and limitations

Use fictional data locally. The prototype includes ownership checks, secure password hashing, refresh rotation, CSRF protection and process-local rate limits. Public deployment remains blocked by Spring advisories, privacy and age safeguards, operational controls and independent review. Container and remote CI execution remain unverified. See [final readiness decisions](reports/FINAL_DEPLOYMENT_READINESS.md) and [privacy requirements](docs/PRIVACY_AND_DEPLOYMENT_REQUIREMENTS.md).

## Future work

Verify the container workflow and remote CI, resolve supported dependency patches, complete privacy and age-appropriate controls, and conduct independent security and accessibility reviews. Phase 13 records the final local audit and remaining release gates.

## Portfolio and audit

See the [demo guide](docs/DEMO_GUIDE.md), [résumé material](docs/RESUME_PROJECT.md), [interview questions](docs/INTERVIEW_PREPARATION.md), [project explanation](docs/PROJECT_EXPLANATION.md) and [GitHub preparation guide](docs/GITHUB_PUBLISHING_GUIDE.md). The [final audit](reports/FINAL_PROJECT_AUDIT.md), [traceability matrix](reports/REQUIREMENTS_TRACEABILITY_MATRIX.md) and [readiness decisions](reports/FINAL_DEPLOYMENT_READINESS.md) distinguish verified local workflows from open release requirements.

## License

The project is licensed under [Apache License 2.0](LICENSE). Third-party dependency licenses remain applicable. The [dependency license inventory](reports/phase12-evidence/dependency-licenses.json) requires legal review before distribution.
