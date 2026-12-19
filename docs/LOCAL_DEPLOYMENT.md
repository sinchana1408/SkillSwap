# Native local development

## Managed Windows demonstration

With Java 17, Maven, Node and npm installed, build the backend and install frontend dependencies from the repository root.

    mvn -f backend/pom.xml package
    npm --prefix frontend ci
    npm --prefix frontend run build
    ./scripts/Start-SkillSwap.ps1
    ./scripts/Test-SkillSwapHealth.ps1

The start script uses loopback-only, in-memory H2 and an ephemeral JWT key. It prints a session ID and log directory under .local. Stop only that session with the printed ID.

    ./scripts/Stop-SkillSwap.ps1 -SessionId SESSION_ID

Choose the Component option with Backend or Frontend to start one component. Override BackendPort and FrontendPort when necessary and pass matching ports to the health script. The defaults are 18089 and 5178. Use BackendOnly for a backend-only health check. The stop script checks the process start time, executable and command line.

The test runner supports portable tools under .tools and keeps caches and temporary files there.

    ./scripts/Invoke-SkillSwapTests.ps1
    ./scripts/Invoke-SkillSwapTests.ps1 -Offline
    ./scripts/Invoke-SkillSwapTests.ps1 -MySql
    ./scripts/Invoke-SkillSwapTests.ps1 -MySql -Browser

The Offline option uses the existing Maven cache. The MySQL option requires portable MySQL 8.4.13 under .tools. It creates a separate loopback instance. Browser checks additionally require Chrome and a production frontend build. The Windows MySQL service is left unchanged.

Use Java 17, Maven 3.9+, Node 24 and npm 11. Docker is optional for native development. Run commands from the repository root.

## In-memory development

```powershell
mvn -f backend/pom.xml spring-boot:run '-Dspring-boot.run.profiles=local'
```

In a second terminal

```powershell
npm --prefix frontend ci
npm --prefix frontend run dev
```

Open http://localhost:5173. Vite proxies API requests to port 8080. The local profile loads fictional seed records into H2 and generates an ephemeral signing key when one is absent. Data disappears on restart. Register a fictional account to explore the workflows.

## Native MySQL

Use a separately provisioned MySQL 8.4 database and a dedicated application account. The application runs Flyway migrations and validates the resulting schema. The [Windows MySQL guide](MYSQL_WINDOWS.md) covers isolated setup. Set the following variables in the backend process before starting it. Supply credentials and a cryptographically random signing secret through your local secret store or a protected prompt.

```powershell
$env:DB_URL = 'jdbc:mysql://127.0.0.1:13306/skillswap?useSSL=false&allowPublicKeyRetrieval=true&connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true'
$env:DB_USERNAME = Read-Host 'Dedicated local database username'
$password = Read-Host 'Database password' -AsSecureString
$env:DB_PASSWORD = [System.Net.NetworkCredential]::new('', $password).Password
$env:JWT_SECRET = [Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(48))
Remove-Variable password
$env:COOKIE_SECURE = 'false'
$env:CORS_ALLOWED_ORIGINS = 'http://localhost:5173'
$env:SPRINGDOC_API_DOCS_ENABLED = 'true'
$env:SPRINGDOC_SWAGGER_UI_ENABLED = 'true'
mvn -f backend/pom.xml spring-boot:run
```

Use a port assigned to the isolated database. The loopback-only example disables TLS for local development. The generated signing key changes each time this command runs. Use a protected secret store to preserve it across restarts when needed. The base profile does not load development seed data. See [environment configuration](ENVIRONMENT_CONFIGURATION.md) for precedence and production restrictions.

## Workspace-local tools

If the portable tools already exist in `.tools`, keep builds and caches on E: with the commands in the [README](../README.md). Use PowerShell 7 and the isolated verification script for MySQL tests. The script initializes and cleans up its own instance and does not change the Windows MySQL service.

```powershell
$mysql = (Get-ChildItem .tools -Directory -Filter 'mysql-8.4.13*' | Select-Object -First 1).FullName
./scripts/verify-mysql.ps1 -MySqlHome $mysql -RunTests
```

The script expects a freshly packaged backend JAR for its startup check. Browser verification also needs Chrome, Node with built-in WebSocket support, frontend dependencies and a production build. See the [final verification report](../reports/FINAL_VERIFICATION_REPORT.md) for the full verification command.
