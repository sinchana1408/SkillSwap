#Requires -Version 7.0
param([switch]$MySql,[switch]$Browser,[switch]$Offline)
$ErrorActionPreference = 'Stop'
$root = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
Push-Location $root
$saved = @{}
foreach ($key in @('JAVA_HOME','Path','TEMP','TMP','JAVA_TOOL_OPTIONS','MAVEN_OPTS','NPM_CONFIG_CACHE')) {
    $saved[$key] = [Environment]::GetEnvironmentVariable($key,'Process')
}
try {
    $temp = Join-Path $root '.tools/temp'
    New-Item -ItemType Directory -Force -Path $temp | Out-Null
    $env:TEMP=$temp; $env:TMP=$temp
    $jdk = Get-ChildItem .tools -Directory -Filter 'jdk-17*' -ErrorAction SilentlyContinue | Select-Object -First 1
    $maven = Get-ChildItem .tools -Directory -Filter 'apache-maven*' -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($jdk) { $env:JAVA_HOME=$jdk.FullName; $env:Path="$env:JAVA_HOME\bin;$env:Path" }
    $mvn = if ($maven) { Join-Path $maven.FullName 'bin/mvn.cmd' } else { (Get-Command mvn -ErrorAction Stop).Source }
    $env:JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$temp -Xmx448m"
    $env:MAVEN_OPTS="-Xmx160m -Dmaven.repo.local=$root/.tools/m2"
    $env:NPM_CONFIG_CACHE=Join-Path $root '.tools/npm-cache'
    $mavenArguments = @('-B','-f','backend/pom.xml','-Dspring.test.context.cache.maxSize=2','verify')
    if ($Offline) { $mavenArguments = @('-o') + $mavenArguments }
    & $mvn @mavenArguments
    if ($LASTEXITCODE -ne 0) { throw 'Maven verification failed.' }
    & npm --prefix frontend test
    if ($LASTEXITCODE -ne 0) { throw 'Frontend tests failed.' }
    & npm --prefix frontend run build
    if ($LASTEXITCODE -ne 0) { throw 'Frontend build failed.' }
    if ($Browser -and -not $MySql) { throw 'Browser verification requires -MySql and a local Chrome installation.' }
    if ($MySql) {
        $home = Get-ChildItem .tools -Directory -Filter 'mysql-8.4.13*' -ErrorAction SilentlyContinue | Select-Object -First 1
        if (-not $home) { throw 'An isolated portable MySQL 8.4.13 installation is required under .tools.' }
        $options = @{ MySqlHome=$home.FullName; Maven=$mvn; Java=(Get-Command java -ErrorAction Stop).Source; RunTests=$true; RunPhase13Audit=$true }
        if ($Browser) { $options.RunPhase13Browser=$true }
        & (Join-Path $PSScriptRoot 'verify-mysql.ps1') @options
    }
} finally {
    foreach ($key in $saved.Keys) { [Environment]::SetEnvironmentVariable($key,$saved[$key],'Process') }
    Pop-Location
}
