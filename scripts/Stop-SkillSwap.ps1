#Requires -Version 7.0
param([Parameter(Mandatory)][ValidatePattern('^[a-f0-9]{32}$')][string]$SessionId)
$ErrorActionPreference = 'Stop'
$root = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$stateFile = Join-Path $root ".local/run/$SessionId.json"
if (-not (Test-Path -LiteralPath $stateFile)) { throw 'SkillSwap session state was not found.' }
$state = Get-Content -Raw -LiteralPath $stateFile | ConvertFrom-Json
if ($state.session -ne $SessionId) { throw 'Session state does not match the requested session.' }
$processes = @($state.processes)
[array]::Reverse($processes)
foreach ($entry in $processes) {
    $process = Get-Process -Id $entry.pid -ErrorAction SilentlyContinue
    if (-not $process) { continue }
    $expected = switch ($entry.component) {
        'Backend' { Join-Path $root 'backend/target/skillswap-backend-0.1.0.jar' }
        'Frontend' { Join-Path $root 'frontend/node_modules/vite/bin/vite.js' }
        default { throw 'Unknown session component. No process was stopped.' }
    }
    $details = Get-CimInstance Win32_Process -Filter "ProcessId = $($entry.pid)"
    if ($entry.marker -ne $expected -or $process.StartTime.ToUniversalTime().Ticks.ToString() -ne $entry.started -or
        $process.Path -ne $entry.executable -or -not $details.CommandLine -or
        -not $details.CommandLine.Contains($expected, [StringComparison]::OrdinalIgnoreCase)) {
        throw "Process $($entry.pid) could not be identified as this session. It was left running."
    }
    Stop-Process -Id $process.Id
    $process.WaitForExit(10000) | Out-Null
    Write-Output "Stopped SkillSwap $($entry.component) process $($entry.pid)."
}
Remove-Item -LiteralPath $stateFile
