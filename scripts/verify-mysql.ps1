param(
    [Parameter(Mandatory = $true)][string]$MySqlHome,
    [string]$Maven = "mvn",
    [string]$Java = "java",
    [int]$Port = 13306,
    [int]$ApiPort = 18081,
    [switch]$RunTests,
    [switch]$RunBrowser,
    [switch]$RunPhase11Browser,
    [switch]$RunPhase11Benchmark,
    [switch]$RunPhase12Backup,
    [switch]$RunPhase12Health,
    [switch]$RunPhase12Browser,
    [switch]$RunPhase12Grants,
    [switch]$RunPhase13Audit,
    [switch]$RunPhase13Backup,
    [switch]$RunPhase13Browser,
    [ValidateSet('baseline','optimized','repeat')][string]$BenchmarkLabel = 'baseline'
)

$ErrorActionPreference = 'Stop'
$root = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$tools = Join-Path $root '.tools'
New-Item -ItemType Directory -Force -Path $tools | Out-Null
$tools = (Resolve-Path $tools).Path
$instance = Join-Path $tools ('mysql-verify-' + [guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Path $instance | Out-Null
$data = Join-Path $instance 'data'
$mysql = Join-Path $MySqlHome 'bin\mysql.exe'
$mysqld = Join-Path $MySqlHome 'bin\mysqld.exe'
$admin = Join-Path $MySqlHome 'bin\mysqladmin.exe'
$server = $null
$api = $null
$saved = @{}
foreach ($key in @('MYSQL_PWD','SPRING_DATASOURCE_URL','SPRING_DATASOURCE_USERNAME','SPRING_DATASOURCE_PASSWORD','SERVER_PORT',
        'SPRING_DATASOURCE_HIKARI_CONNECTION_TIMEOUT','SKILLSWAP_DB_TOOL_PASSWORD')) {
    $saved[$key] = [Environment]::GetEnvironmentVariable($key, 'Process')
}
try {
    $portProbe = [Net.Sockets.TcpListener]::new([Net.IPAddress]::Loopback, $Port)
    try { $portProbe.Start() } finally { $portProbe.Stop() }
    $initialization = & $mysqld --no-defaults --initialize --console "--basedir=$MySqlHome" "--datadir=$data" 2>&1 | Out-String
    if ($LASTEXITCODE -ne 0 -or $initialization -notmatch 'temporary password is generated for root@localhost:\s*(\S+)') {
        throw 'MySQL initialization failed or the temporary password could not be read.'
    }
    $env:MYSQL_PWD = $Matches[1]
    $initialization = $null
    $rootPassword = 'Aa1!' + [Convert]::ToHexString([System.Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
    $appPassword = 'Aa1!' + [Convert]::ToHexString([System.Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
    $args = @('--no-defaults','--console', "--basedir=`"$MySqlHome`"", "--datadir=`"$data`"",
        '--bind-address=127.0.0.1', "--port=$Port", '--mysqlx=0', '--skip-log-bin', '--secure-file-priv=NULL')
    $server = Start-Process -FilePath $mysqld -ArgumentList $args -WindowStyle Hidden -PassThru `
        -RedirectStandardOutput (Join-Path $instance 'server-out.log') -RedirectStandardError (Join-Path $instance 'server-error.log')
    $listening = $false
    for ($i = 0; $i -lt 90; $i++) {
        if ($server.HasExited) { break }
        $client = [System.Net.Sockets.TcpClient]::new()
        try { $client.Connect('127.0.0.1', $Port); $listening = $true; break } catch { Start-Sleep -Seconds 1 }
        finally { $client.Dispose() }
    }
    if (-not $listening) { throw 'The isolated MySQL server did not start.' }
    $clientArgs = @('--no-defaults','--protocol=TCP','--host=127.0.0.1',"--port=$Port",'--user=root','--connect-expired-password','--batch','--skip-column-names')
    $result = "ALTER USER 'root'@'localhost' IDENTIFIED BY '$rootPassword';" | & $mysql @clientArgs 2>&1 | Out-String
    if ($LASTEXITCODE -ne 0) { throw 'Could not secure the isolated root account.' }
    $env:MYSQL_PWD = $rootPassword
    $sql = "CREATE DATABASE skillswap CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci; CREATE USER 'skillswap_verify'@'127.0.0.1' IDENTIFIED BY '$appPassword'; GRANT ALL PRIVILEGES ON skillswap.* TO 'skillswap_verify'@'127.0.0.1';"
    $result = $sql | & $mysql @clientArgs 2>&1 | Out-String
    if ($LASTEXITCODE -ne 0) { throw 'Could not provision the isolated SkillSwap database.' }
    $sql = $null
    $env:SPRING_DATASOURCE_URL = "jdbc:mysql://127.0.0.1:$Port/skillswap?useSSL=false&allowPublicKeyRetrieval=true&connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true"
    $env:SPRING_DATASOURCE_USERNAME = 'skillswap_verify'
    $env:SPRING_DATASOURCE_PASSWORD = $appPassword
    if ($RunPhase12Grants) {
        # Exercise the container initialization SQL against this disposable server.
        $bash = Join-Path $env:ProgramFiles 'Git/bin/bash.exe'
        if (-not (Test-Path -LiteralPath $bash)) { throw 'Git Bash is required for the grant-script check.' }
        $grantUser = 'ssgrants' + [guid]::NewGuid().ToString('N').Substring(0,12)
        $grantPassword = 'Aa1!' + [Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
        $grantEnv = @{}
        foreach ($key in @('MYSQL_USER','MYSQL_DATABASE','MYSQL_ROOT_PASSWORD')) {
            $grantEnv[$key] = [Environment]::GetEnvironmentVariable($key,'Process')
        }
        $created = $false
        try {
            "CREATE USER '$grantUser'@'%' IDENTIFIED BY '$grantPassword'; GRANT ALL PRIVILEGES ON skillswap.* TO '$grantUser'@'%';" |
                & $mysql @clientArgs *> $null
            if ($LASTEXITCODE -ne 0) { throw 'Could not create the isolated grant-test account.' }
            $created = $true
            $env:MYSQL_USER = $grantUser
            $env:MYSQL_DATABASE = 'skillswap'
            $env:MYSQL_ROOT_PASSWORD = $rootPassword
            Push-Location $root
            try { $grantSql = & $bash -c 'mysql() { cat; }; . ./docker/mysql/10-app-grants.sh' | Out-String }
            finally { Pop-Location }
            if ($LASTEXITCODE -ne 0 -or $grantSql -notmatch 'GRANT SELECT') { throw 'Grant script generation failed.' }
            $grantSql | & $mysql @clientArgs *> $null
            if ($LASTEXITCODE -ne 0) { throw 'Grant script SQL failed.' }
            # Apply the same generated privileges to the isolated application account.
            $appGrantSql = $grantSql.Replace("'$grantUser'@'%'", "'skillswap_verify'@'127.0.0.1'")
            if ($appGrantSql -eq $grantSql) { throw 'Grant account substitution failed.' }
            $appGrantSql | & $mysql @clientArgs *> $null
            if ($LASTEXITCODE -ne 0) { throw 'Application grant SQL failed.' }
            $env:MYSQL_PWD = $grantPassword
            $grantArgs = @('--no-defaults','--protocol=TCP','--host=127.0.0.1',"--port=$Port","--user=$grantUser",'--batch')
            'CREATE TABLE skillswap.phase12_grants_probe (id INT PRIMARY KEY); DROP TABLE skillswap.phase12_grants_probe;' |
                & $mysql @grantArgs *> $null
            if ($LASTEXITCODE -ne 0) { throw 'Schema-scoped DDL failed.' }
            'SELECT COUNT(*) FROM mysql.user;' | & $mysql @grantArgs *> $null
            if ($LASTEXITCODE -eq 0) { throw 'The application grant allowed access to mysql.user.' }
            Write-Output 'Initialization grant SQL passed scoped DDL and denied system-table access on isolated MySQL.'
        } finally {
            $env:MYSQL_PWD = $rootPassword
            if ($created) { "DROP USER IF EXISTS '$grantUser'@'%';" | & $mysql @clientArgs *> $null }
            foreach ($key in $grantEnv.Keys) {
                if ($null -eq $grantEnv[$key]) { Remove-Item "Env:$key" -ErrorAction SilentlyContinue }
                else { [Environment]::SetEnvironmentVariable($key,$grantEnv[$key],'Process') }
            }
        }
    }
    if ($RunPhase11Benchmark) {
        # Grant read-only instrumentation access to this disposable instance only.
        "GRANT SELECT ON performance_schema.events_statements_summary_by_digest TO 'skillswap_verify'@'127.0.0.1';" |
            & $mysql @clientArgs --database=skillswap *> $null
        if ($LASTEXITCODE -ne 0) { throw 'Could not enable isolated query instrumentation.' }
        $previousGuard = $env:SKILLSWAP_PHASE11_ISOLATED
        $previousLabel = $env:SKILLSWAP_PHASE11_LABEL
        try {
            $env:SKILLSWAP_PHASE11_ISOLATED = '1'
            $env:SKILLSWAP_PHASE11_LABEL = $BenchmarkLabel
            & $Maven -o -B -f (Join-Path $root 'backend\pom.xml') '-Dtest=Phase11Benchmark' '-Dskillswap.phase11=true' test *> (Join-Path $instance 'benchmark.log')
            if ($LASTEXITCODE -ne 0) {
                $logDir = Join-Path $tools 'verification'
                New-Item -ItemType Directory -Force -Path $logDir | Out-Null
                Copy-Item -LiteralPath (Join-Path $instance 'benchmark.log') -Destination (Join-Path $logDir 'phase11-benchmark-error.log')
                throw 'Phase 11 benchmark failed. See .tools/verification/phase11-benchmark-error.log.'
            }
            Write-Output "Phase 11 $BenchmarkLabel benchmark passed."
            return
        } finally {
            foreach ($pair in @(@('SKILLSWAP_PHASE11_ISOLATED',$previousGuard),@('SKILLSWAP_PHASE11_LABEL',$previousLabel))) {
                if ($null -eq $pair[1]) { Remove-Item "Env:$($pair[0])" -ErrorAction SilentlyContinue }
                else { [Environment]::SetEnvironmentVariable($pair[0],$pair[1],'Process') }
            }
        }
    }
    if ($RunTests) {
        $testArgs = @('-o','-B','-f',(Join-Path $root 'backend\pom.xml'))
        if ($RunPhase11Browser -or $RunPhase12Browser -or $RunPhase13Browser) { $testArgs += '-Dspring.test.context.cache.maxSize=2' }
        $testArgs += 'test'
        & $Maven @testArgs *> (Join-Path $instance 'tests.log')
        if ($LASTEXITCODE -ne 0) {
            $logDir = Join-Path $tools 'verification'
            New-Item -ItemType Directory -Force -Path $logDir | Out-Null
            Copy-Item -LiteralPath (Join-Path $instance 'tests.log') -Destination (Join-Path $logDir 'mysql-tests.log')
            throw 'MySQL-backed Maven tests failed. See .tools/verification/mysql-tests.log.'
        }
        Get-Content (Join-Path $instance 'tests.log') | Select-String 'Tests run: [0-9]+, Failures: [0-9]+, Errors: [0-9]+, Skipped: [0-9]+' |
            Select-Object -Last 1 | ForEach-Object { Write-Output $_.Line }
        Write-Output 'MySQL-backed Maven tests passed.'
    }
    $env:SERVER_PORT = "$ApiPort"
    if ($RunPhase12Health) { $env:SPRING_DATASOURCE_HIKARI_CONNECTION_TIMEOUT = '5000' }
    $jar = Join-Path $root 'backend\target\skillswap-backend-0.1.0.jar'
    $api = Start-Process -FilePath $Java -ArgumentList @('-jar', "`"$jar`"", '--spring.profiles.active=local') `
        -WindowStyle Hidden -PassThru -RedirectStandardOutput (Join-Path $instance 'api-out.log') `
        -RedirectStandardError (Join-Path $instance 'api-error.log')
    $status = $null
    for ($i = 0; $i -lt 90; $i++) {
        if ($api.HasExited) { break }
        try { $status = Invoke-RestMethod "http://127.0.0.1:$ApiPort/api/v1/system/status" -NoProxy -TimeoutSec 2; break }
        catch { Start-Sleep -Seconds 2 }
    }
    if ($null -eq $status -or $status.status -ne 'UP') { throw 'MySQL-backed API startup failed.' }
    $query = "SELECT VERSION(); SELECT version, success FROM flyway_schema_history ORDER BY installed_rank; SELECT COUNT(*) FROM users WHERE email IN ('alex@example.test','sam@example.test');"
    $result = $query | & $mysql @clientArgs --database=skillswap 2>&1 | Out-String
    if ($LASTEXITCODE -ne 0) { throw 'Could not verify the migration history.' }
    # Version 5 is the Java availability migration; the remaining versions are SQL.
    $versions = 1..11
    $missingVersions = @($versions | Where-Object { $result -notmatch "(?m)^$_\s+1\s*$" })
    if ($result -notmatch '(?m)^8\.4\.' -or $missingVersions.Count -gt 0 -or
            $result.Trim().Split("`n")[-1].Trim() -ne '2') {
        throw 'MySQL version, migration history or development seed verification failed.'
    }
    Write-Output "MySQL version, migrations and development seed count:`n$result"
    Write-Output "Backend status on MySQL $($status.status)."
    if ($RunPhase13Audit) {
        $auditArgs = @{ MySqlExe=$mysql; Port=$Port; OutputFile=(Join-Path $root 'reports/phase13-evidence/mysql-schema.json') }
        & (Join-Path $PSScriptRoot 'audit-mysql-schema.ps1') @auditArgs
    }
    if ($RunPhase13Backup) {
        $env:SKILLSWAP_DB_TOOL_PASSWORD = $rootPassword
        $backup = & (Join-Path $PSScriptRoot 'backup-database.ps1') -MySqlBin (Join-Path $MySqlHome 'bin') -Port $Port -Username root -Database skillswap -OutputDirectory (Join-Path $tools 'verification/phase13-backups')
        # Keep the newly named restore database until the disposable server is stopped.
        $restored = & (Join-Path $PSScriptRoot 'test-database-restore.ps1') -BackupFile $backup -MySqlBin (Join-Path $MySqlHome 'bin') -Port $Port -Username root
        $sourceUsers = 'SELECT COUNT(*) FROM users;' | & $mysql @clientArgs --database=skillswap
        if ($LASTEXITCODE -ne 0 -or ($restored -join [Environment]::NewLine) -notmatch "users: $sourceUsers[.]") {
            throw 'Restored user count did not match the isolated source.'
        }
        Remove-Item Env:SKILLSWAP_DB_TOOL_PASSWORD -ErrorAction SilentlyContinue
        Write-Output "Phase 13 backup checksum and isolated restoration passed. $restored"
    }
    if ($RunPhase12Backup) {
        $env:SKILLSWAP_DB_TOOL_PASSWORD = $rootPassword
        $backup = & (Join-Path $PSScriptRoot 'backup-database.ps1') -MySqlBin (Join-Path $MySqlHome 'bin') -Port $Port -Username root -Database skillswap -OutputDirectory (Join-Path $tools 'verification/phase12-backups')
        $restored = & (Join-Path $PSScriptRoot 'test-database-restore.ps1') -BackupFile $backup -MySqlBin (Join-Path $MySqlHome 'bin') -Port $Port -Username root -RemoveAfterVerification
        $sourceUsers = 'SELECT COUNT(*) FROM users;' | & $mysql @clientArgs --database=skillswap
        if ($LASTEXITCODE -ne 0 -or ($restored -join "`n") -notmatch "users: $sourceUsers[.]") {
            throw 'Restored user count did not match the isolated source.'
        }
        Write-Output "Backup checksum and isolated restoration passed. $restored"
    }
    if ($RunPhase12Health) {
        $healthUrl = "http://127.0.0.1:$ApiPort/actuator/health/readiness"
        $healthy = Invoke-WebRequest $healthUrl -NoProxy -TimeoutSec 15
        if ($healthy.StatusCode -ne 200) { throw 'Readiness was not healthy.' }
        $env:MYSQL_PWD = $rootPassword
        & $admin --no-defaults --protocol=TCP --host=127.0.0.1 "--port=$Port" --user=root shutdown *> $null
        if ($LASTEXITCODE -ne 0 -or -not $server.WaitForExit(15000)) { throw 'Isolated MySQL shutdown failed.' }
        $down = Invoke-WebRequest $healthUrl -NoProxy -TimeoutSec 45 -SkipHttpErrorCheck
        if ($down.StatusCode -ne 503) { throw 'Readiness did not fail when the isolated database stopped.' }
        $server = Start-Process -FilePath $mysqld -ArgumentList $args -WindowStyle Hidden -PassThru -RedirectStandardOutput (Join-Path $instance 'restart-out.log') -RedirectStandardError (Join-Path $instance 'restart-error.log')
        $recovered = $false
        for ($i = 0; $i -lt 60; $i++) {
            if ($server.HasExited) { break }
            try {
                $response = Invoke-WebRequest $healthUrl -NoProxy -TimeoutSec 10 -SkipHttpErrorCheck
                if ($response.StatusCode -eq 200) { $recovered = $true; break }
            } catch {}
            Start-Sleep -Seconds 2
        }
        if (-not $recovered) { throw 'Readiness did not recover after isolated MySQL restart.' }
        Write-Output 'Readiness UP, database unavailable 503, and database restart recovery UP verified.'
    }
    if ($RunPhase11Browser -or $RunPhase12Browser -or $RunPhase13Browser) {
        if ($api -and -not $api.HasExited) { Stop-Process -Id $api.Id; $api.WaitForExit(10000) | Out-Null }
        $api = $null
        $previous = @{}
        foreach ($key in @('MYSQL_PWD','SKILLSWAP_ISOLATED_E2E','SKILLSWAP_PHASE11_MYSQL','SKILLSWAP_SCREENSHOT_DIR','SKILLSWAP_EVIDENCE_DIR','SKILLSWAP_PHASE12_BROWSER','SKILLSWAP_PHASE13_BROWSER')) {
            $previous[$key] = [Environment]::GetEnvironmentVariable($key,'Process')
        }
        try {
            Remove-Item Env:MYSQL_PWD -ErrorAction SilentlyContinue
            $env:SKILLSWAP_ISOLATED_E2E = '1'
            $env:SKILLSWAP_PHASE11_MYSQL = '1'
            if ($RunPhase12Browser -or $RunPhase13Browser) {
                $env:SKILLSWAP_PHASE12_BROWSER = '1'
                if ($RunPhase13Browser) { $env:SKILLSWAP_PHASE13_BROWSER = '1' }
                $env:SKILLSWAP_EVIDENCE_DIR = if ($RunPhase13Browser) { Join-Path $root 'reports/phase13-evidence/browser' } else { Join-Path $tools 'verification/phase12-browser' }
            }
            foreach ($phase in @('phase9','phase10')) {
                if ($RunPhase12Browser -or $RunPhase13Browser) {
                    $section = if ($phase -eq 'phase9') { 'user' } else { 'admin' }
                    $phaseDirectory = if ($RunPhase13Browser) { 'final' } else { 'phase12' }
                    $env:SKILLSWAP_SCREENSHOT_DIR = Join-Path $root "docs/screenshots/$phaseDirectory/$section"
                } else {
                    $env:SKILLSWAP_SCREENSHOT_DIR = Join-Path $root "reports/benchmarks/phase11/browser-$phase"
                }
                & node (Join-Path $root "scripts/$phase-e2e.mjs")
                if ($LASTEXITCODE -ne 0) { throw "$phase browser verification failed." }
            }
        } finally {
            foreach ($key in $previous.Keys) {
                if ($null -eq $previous[$key]) { Remove-Item "Env:$key" -ErrorAction SilentlyContinue }
                else { [Environment]::SetEnvironmentVariable($key,$previous[$key],'Process') }
            }
        }
    }
    if ($RunBrowser -and -not $RunPhase11Browser -and -not $RunPhase12Browser -and -not $RunPhase13Browser) {
        if ($api -and -not $api.HasExited) { Stop-Process -Id $api.Id; $api.WaitForExit(10000) | Out-Null }
        $api = $null
        Remove-Item Env:MYSQL_PWD -ErrorAction SilentlyContinue
        $previousBrowserGuard = $env:SKILLSWAP_ISOLATED_E2E
        try {
            $env:SKILLSWAP_ISOLATED_E2E = '1'
            & node (Join-Path $root 'scripts/phase10-e2e.mjs')
            if ($LASTEXITCODE -ne 0) { throw 'Phase 10 browser verification failed.' }
        } finally {
            if ($null -eq $previousBrowserGuard) { Remove-Item Env:SKILLSWAP_ISOLATED_E2E -ErrorAction SilentlyContinue }
            else { $env:SKILLSWAP_ISOLATED_E2E = $previousBrowserGuard }
        }
    }
}
finally {
    if ($api -and -not $api.HasExited) { Stop-Process -Id $api.Id; $api.WaitForExit(10000) | Out-Null }
    if ($server -and -not $server.HasExited) {
        if ($rootPassword) {
            $env:MYSQL_PWD = $rootPassword
            & $admin --no-defaults --protocol=TCP --host=127.0.0.1 "--port=$Port" --user=root shutdown *> $null
            $server.WaitForExit(10000) | Out-Null
        }
        if (-not $server.HasExited) { Stop-Process -Id $server.Id; $server.WaitForExit(10000) | Out-Null }
    }
    foreach ($key in $saved.Keys) {
        if ($null -eq $saved[$key]) { Remove-Item "Env:$key" -ErrorAction SilentlyContinue }
        else { [Environment]::SetEnvironmentVariable($key, $saved[$key], 'Process') }
    }
    $resolved = (Resolve-Path -LiteralPath $instance).Path
    if ((Split-Path -Parent $resolved) -eq $tools -and (Split-Path -Leaf $resolved) -match '^mysql-verify-[a-f0-9]{32}$' -and
            (-not $server -or $server.HasExited)) {
        Remove-Item -LiteralPath $resolved -Recurse -Force
    }
}
