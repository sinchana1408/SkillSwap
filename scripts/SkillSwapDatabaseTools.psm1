Set-StrictMode -Version Latest

function Assert-SkillSwapDatabaseName([string]$Name) {
    if ($Name -notmatch '^[A-Za-z][A-Za-z0-9]{0,63}$') {
        throw 'Database names must start with a letter and contain only letters and digits.'
    }
}

function Invoke-SkillSwapMysql {
    [CmdletBinding()]
    param(
        [Parameter(Mandatory)][ValidateSet('Dump','Execute','Restore')][string]$Operation,
        [switch]$Compose,
        [string]$MySqlBin,
        [int]$Port = 13306,
        [string]$Username = 'root',
        [string]$Password = $env:SKILLSWAP_DB_TOOL_PASSWORD,
        [string]$Database,
        [string]$InputText,
        [string]$InputFile,
        [string]$OutputFile,
        [switch]$RestrictedComposeAccount
    )
    $ErrorActionPreference = 'Stop'
    if ($Database) { Assert-SkillSwapDatabaseName $Database }
    if ($Username -notmatch '^[A-Za-z0-9_]{1,32}$') { throw 'Invalid database user name.' }
    if ($Port -lt 1 -or $Port -gt 65535) { throw 'Invalid database port.' }
    if ($Operation -ne 'Execute' -and -not $Database) { throw 'A database name is required.' }
    $tool = if ($Operation -eq 'Dump') { 'mysqldump' } else { 'mysql' }
    $toolArgs = @('--no-defaults', '--default-character-set=utf8mb4')
    if ($Compose) {
        $exe = 'docker'
        $root = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
        $arguments = @('compose','--project-directory',$root,'exec','-T')
        if ($RestrictedComposeAccount) {
            if (-not $Password) { throw 'A restricted account password is required.' }
            $arguments += @('-e','MYSQL_PWD','mysql',$tool)
        } else {
            $arguments += @('mysql','sh','-c','export MYSQL_PWD="$MYSQL_ROOT_PASSWORD"; exec "$@"','sh',$tool)
        }
        $toolArgs += @('--protocol=socket', "--user=$Username")
    } else {
        if (-not $MySqlBin -or -not $Password) { throw 'MySqlBin and SKILLSWAP_DB_TOOL_PASSWORD are required.' }
        $exe = Join-Path (Resolve-Path -LiteralPath $MySqlBin).Path ($tool + '.exe')
        if (-not (Test-Path -LiteralPath $exe -PathType Leaf)) { throw 'The MySQL client tool was not found.' }
        $arguments = @()
        $toolArgs += @('--protocol=TCP','--host=127.0.0.1',"--port=$Port","--user=$Username")
    }
    if ($Operation -eq 'Dump') {
        $toolArgs += @('--single-transaction','--routines','--events','--triggers','--skip-add-locks',
            '--no-tablespaces','--set-gtid-purged=OFF',$Database)
    } else {
        $toolArgs += @('--batch','--skip-column-names','--raw')
        if ($Operation -eq 'Restore') { $toolArgs += $Database }
    }
    $arguments += $toolArgs
    $start = [Diagnostics.ProcessStartInfo]::new()
    $start.FileName = $exe
    $start.UseShellExecute = $false
    $start.CreateNoWindow = $true
    $start.RedirectStandardInput = $true
    $start.RedirectStandardOutput = $true
    $start.RedirectStandardError = $true
    foreach ($argument in $arguments) { $start.ArgumentList.Add([string]$argument) }
    if (-not $Compose -or $RestrictedComposeAccount) { $start.Environment['MYSQL_PWD'] = $Password }
    $process = [Diagnostics.Process]::Start($start)
    try {
        $errors = $process.StandardError.ReadToEndAsync()
        $outputTask = $null
        if (-not $OutputFile) { $outputTask = $process.StandardOutput.ReadToEndAsync() }
        if ($InputFile) {
            $inputStream = [IO.File]::OpenRead($InputFile)
            try { $inputStream.CopyTo($process.StandardInput.BaseStream) } finally { $inputStream.Dispose() }
        } elseif ($InputText) {
            $bytes = [Text.UTF8Encoding]::new($false).GetBytes($InputText)
            $process.StandardInput.BaseStream.Write($bytes,0,$bytes.Length)
        }
        $process.StandardInput.Close()
        if ($OutputFile) {
            $outputStream = [IO.File]::Open($OutputFile,[IO.FileMode]::CreateNew,[IO.FileAccess]::Write,[IO.FileShare]::None)
            try { $process.StandardOutput.BaseStream.CopyTo($outputStream) } finally { $outputStream.Dispose() }
        }
        $process.WaitForExit()
        $null = $errors.GetAwaiter().GetResult()
        if ($process.ExitCode -ne 0) { throw "MySQL $Operation failed with exit code $($process.ExitCode). Check access and configuration." }
        if ($outputTask) { return $outputTask.GetAwaiter().GetResult().Trim() }
    } finally { $process.Dispose() }
}

Export-ModuleMember -Function Assert-SkillSwapDatabaseName,Invoke-SkillSwapMysql
