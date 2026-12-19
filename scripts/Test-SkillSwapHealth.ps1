#Requires -Version 7.0
param(
    [ValidateRange(1024,65535)][int]$BackendPort = 18089,
    [ValidateRange(1024,65535)][int]$FrontendPort = 5178,
    [switch]$BackendOnly
)
$ErrorActionPreference = 'Stop'
$ready = Invoke-RestMethod -Uri "http://127.0.0.1:$BackendPort/actuator/health/readiness" -NoProxy -TimeoutSec 10
if ($ready.status -ne 'UP') { throw 'Backend readiness is not UP.' }
Write-Output 'Backend readiness is UP.'
if (-not $BackendOnly) {
    $page = Invoke-WebRequest -Uri "http://127.0.0.1:$FrontendPort/" -NoProxy -TimeoutSec 10
    $proxy = Invoke-RestMethod -Uri "http://127.0.0.1:$FrontendPort/api/v1/system/status" -NoProxy -TimeoutSec 10
    if ($page.StatusCode -ne 200 -or $proxy.status -ne 'UP') { throw 'Frontend or API proxy is unhealthy.' }
    Write-Output 'Frontend and API proxy are UP.'
}
