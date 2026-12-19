#Requires -Version 7.0
param(
    [ValidateSet('All','Backend','Frontend')][string]$Component = 'All',
    [ValidateRange(1024,65535)][int]$BackendPort = 18089,
    [ValidateRange(1024,65535)][int]$FrontendPort = 5178
)
$ErrorActionPreference = 'Stop'
$root = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$session = [guid]::NewGuid().ToString('N')
$runDir = Join-Path $root '.local/run'
$logDir = Join-Path $root ('.local/logs/' + $session)
New-Item -ItemType Directory -Force -Path $runDir,$logDir | Out-Null
$stateFile = Join-Path $runDir ($session + '.json')
$owned = [System.Collections.Generic.List[object]]::new()
$saved = @{}
foreach ($key in @('SERVER_ADDRESS','SERVER_PORT','SPRING_DATASOURCE_URL','SPRING_PROFILES_ACTIVE',
        'CORS_ALLOWED_ORIGINS','JWT_SECRET','API_PROXY_TARGET','TEMP','TMP','JAVA_TOOL_OPTIONS')) {
    $saved[$key] = [Environment]::GetEnvironmentVariable($key,'Process')
}
function Assert-SkillSwapPortAvailable([int]$Port) {
    $listener = [Net.Sockets.TcpListener]::new([Net.IPAddress]::Loopback,$Port)
    try { $listener.Start() } catch { throw "Port $Port is occupied. Choose another port." }
    finally { $listener.Stop() }
}
function Save-SkillSwapProcess($Process,[string]$Marker,[string]$Kind,[string]$Executable) {
    $owned.Add(@{ pid=$Process.Id; started=$Process.StartTime.ToUniversalTime().Ticks.ToString()
        executable=[IO.Path]::GetFullPath($Executable); marker=$Marker; component=$Kind })
    [IO.File]::WriteAllText($stateFile, (@{ session=$session; processes=@($owned.ToArray()) } | ConvertTo-Json -Depth 6))
}
function Wait-SkillSwapEndpoint($Process,[string]$Url) {
    for ($attempt=0; $attempt -lt 90; $attempt++) {
        if ($Process.HasExited) { throw "A SkillSwap process exited during startup. Inspect $logDir." }
        try {
            $response = Invoke-WebRequest -Uri $Url -NoProxy -TimeoutSec 2
            if ($response.StatusCode -eq 200) { return }
        } catch {}
        Start-Sleep -Seconds 1
    }
    throw "Startup timed out for $Url. Inspect $logDir."
}
try {
    if ($Component -ne 'Frontend') { Assert-SkillSwapPortAvailable $BackendPort }
    if ($Component -ne 'Backend') { Assert-SkillSwapPortAvailable $FrontendPort }
    $temp = Join-Path $root '.tools/temp'
    New-Item -ItemType Directory -Force -Path $temp | Out-Null
    $env:TEMP=$temp; $env:TMP=$temp
    if ($Component -ne 'Frontend') {
        $jar = Join-Path $root 'backend/target/skillswap-backend-0.1.0.jar'
        if (-not (Test-Path -LiteralPath $jar)) { throw 'Build the backend JAR with mvn -f backend/pom.xml package first.' }
        $java = Get-Command java -ErrorAction SilentlyContinue
        $portable = Get-ChildItem (Join-Path $root '.tools') -Directory -Filter 'jdk-17*' -ErrorAction SilentlyContinue | Select-Object -First 1
        $javaExe = if ($portable) { Join-Path $portable.FullName 'bin/java.exe' } elseif ($java) { $java.Source } else { throw 'Java 17 is required.' }
        $env:SERVER_ADDRESS='127.0.0.1'; $env:SERVER_PORT="$BackendPort"
        $env:SPRING_PROFILES_ACTIVE='local'
        $env:SPRING_DATASOURCE_URL="jdbc:h2:mem:skillswap_$session;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE"
        $env:CORS_ALLOWED_ORIGINS="http://127.0.0.1:$FrontendPort,http://localhost:$FrontendPort"
        $env:JWT_SECRET=[Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(48))
        $env:JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$temp -Xmx384m"
        $options = @{ FilePath=$javaExe; ArgumentList=@('-jar', ('"' + $jar + '"'), '--spring.profiles.active=local')
            WorkingDirectory=$root; WindowStyle='Hidden'; PassThru=$true
            RedirectStandardOutput=(Join-Path $logDir 'backend.out.log'); RedirectStandardError=(Join-Path $logDir 'backend.err.log') }
        $backend = Start-Process @options
        Save-SkillSwapProcess $backend $jar 'Backend' $javaExe
        Wait-SkillSwapEndpoint $backend "http://127.0.0.1:$BackendPort/actuator/health/readiness"
    }
    if ($Component -ne 'Backend') {
        $vite = Join-Path $root 'frontend/node_modules/vite/bin/vite.js'
        if (-not (Test-Path -LiteralPath $vite)) { throw 'Install frontend dependencies with npm --prefix frontend ci first.' }
        $node = (Get-Command node -ErrorAction Stop).Source
        $env:API_PROXY_TARGET="http://127.0.0.1:$BackendPort"
        $options = @{ FilePath=$node; ArgumentList=@(('"' + $vite + '"'), '--host','127.0.0.1','--port',"$FrontendPort",'--strictPort')
            WorkingDirectory=(Join-Path $root 'frontend'); WindowStyle='Hidden'; PassThru=$true
            RedirectStandardOutput=(Join-Path $logDir 'frontend.out.log'); RedirectStandardError=(Join-Path $logDir 'frontend.err.log') }
        $frontend = Start-Process @options
        Save-SkillSwapProcess $frontend $vite 'Frontend' $node
        Wait-SkillSwapEndpoint $frontend "http://127.0.0.1:$FrontendPort/"
        Write-Output "Frontend http://127.0.0.1:$FrontendPort"
    }
    Write-Output "SkillSwap session $session started. Logs are in $logDir."
    Write-Output "Stop with ./scripts/Stop-SkillSwap.ps1 -SessionId $session"
} catch {
    if (Test-Path -LiteralPath $stateFile) { & (Join-Path $PSScriptRoot 'Stop-SkillSwap.ps1') -SessionId $session }
    throw
} finally {
    foreach ($key in $saved.Keys) { [Environment]::SetEnvironmentVariable($key,$saved[$key],'Process') }
}
