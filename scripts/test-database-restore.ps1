param(
    [Parameter(Mandatory)][string]$BackupFile,
    [switch]$Compose,
    [string]$MySqlBin,
    [int]$Port = 13306,
    [string]$Username = 'root',
    [switch]$RemoveAfterVerification
)
$ErrorActionPreference = 'Stop'
Import-Module (Join-Path $PSScriptRoot 'SkillSwapDatabaseTools.psm1') -Force
$file = (Resolve-Path -LiteralPath $BackupFile).Path
$expected = (Get-Content -Raw -LiteralPath ($file + '.sha256')).Trim()
if ($expected -notmatch '^[a-fA-F0-9]{64}$' -or (Get-FileHash -LiteralPath $file -Algorithm SHA256).Hash -ne $expected) {
    throw 'Backup checksum validation failed. No database was created.'
}
# A fresh database and a temporary restricted account isolate all SQL in the dump.
$database = 'skillswaprestore' + [guid]::NewGuid().ToString('N')
$user = 'ssrestore' + [guid]::NewGuid().ToString('N').Substring(0,16)
$password = [Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
$options = @{ Compose=$Compose; MySqlBin=$MySqlBin; Port=$Port; Username=$Username }
$createdUser = $false
$success = $false
try {
    Assert-SkillSwapDatabaseName $database
    Invoke-SkillSwapMysql @options -Operation Execute -InputText "CREATE DATABASE $database CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;" | Out-Null
    Invoke-SkillSwapMysql @options -Operation Execute -InputText "CREATE USER '$user'@'%' IDENTIFIED BY '$password';" | Out-Null
    $createdUser = $true
    $grant = "GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, DROP, INDEX, REFERENCES, CREATE TEMPORARY TABLES, LOCK TABLES, CREATE VIEW, SHOW VIEW, TRIGGER, EVENT, CREATE ROUTINE, ALTER ROUTINE, EXECUTE ON $database.* TO '$user'@'%';"
    Invoke-SkillSwapMysql @options -Operation Execute -InputText $grant | Out-Null
    $restricted = @{ Compose=$Compose; MySqlBin=$MySqlBin; Port=$Port; Username=$user; Password=$password; RestrictedComposeAccount=$true }
    Invoke-SkillSwapMysql @restricted -Operation Restore -Database $database -InputFile $file | Out-Null
    $result = Invoke-SkillSwapMysql @restricted -Operation Execute -InputText "SELECT COUNT(*) FROM $database.flyway_schema_history WHERE success=1 AND version IS NOT NULL; SELECT COUNT(*) FROM $database.users;"
    $lines = @($result -split '\r?\n')
    if ($lines.Count -ne 2 -or [long]$lines[0] -lt 1 -or [long]$lines[1] -lt 0) { throw 'Restored schema verification failed.' }
    $success = $true
    Write-Output "Verified $database. Applied migrations: $($lines[0]); users: $($lines[1])."
} finally {
    if ($createdUser) { Invoke-SkillSwapMysql @options -Operation Execute -InputText "DROP USER IF EXISTS '$user'@'%';" | Out-Null }
    if ($success -and $RemoveAfterVerification -and $database -match '^skillswaprestore[a-f0-9]{32}$') {
        Invoke-SkillSwapMysql @options -Operation Execute -InputText "DROP DATABASE $database;" | Out-Null
    }
}
