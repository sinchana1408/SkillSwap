param(
    [Parameter(Mandatory)][string]$MySqlExe,
    [Parameter(Mandatory)][int]$Port,
    [Parameter(Mandatory)][string]$OutputFile
)
$ErrorActionPreference = 'Stop'
# Called by verify-mysql.ps1 with MYSQL_PWD set for its disposable server.
if (-not $env:MYSQL_PWD) { throw 'The isolated MySQL password is missing.' }
$arguments = @('--no-defaults','--protocol=TCP','--host=127.0.0.1', "--port=$Port",
    '--user=root','--database=skillswap','--batch','--raw','--skip-column-names')
function Invoke-SkillSwapMetadataQuery([string]$Query) {
    $result = & $MySqlExe @arguments --execute=$Query
    if ($LASTEXITCODE -ne 0) { throw 'An isolated schema metadata query failed.' }
    return $result
}
function ConvertFrom-SkillSwapMetadataRows([string]$Query) {
    $rows = @(Invoke-SkillSwapMetadataQuery $Query)
    foreach ($row in $rows) { if ($row) { $row | ConvertFrom-Json -AsHashtable } }
}
function ConvertTo-SkillSwapSqlIdentifier([string]$Name) {
    if ($Name -notmatch '^[A-Za-z0-9_]+$') { throw 'Unexpected database identifier.' }
    return ('`' + $Name + '`')
}
$server = @(ConvertFrom-SkillSwapMetadataRows @'
SELECT JSON_OBJECT('version',VERSION(),'sessionTimeZone',@@session.time_zone,
  'globalTimeZone',@@global.time_zone,'systemTimeZone',@@system_time_zone)
'@)[0]
$tables = @(ConvertFrom-SkillSwapMetadataRows @'
SELECT JSON_OBJECT('name',TABLE_NAME,'engine',ENGINE,'collation',TABLE_COLLATION)
FROM information_schema.TABLES WHERE TABLE_SCHEMA=DATABASE() AND TABLE_TYPE='BASE TABLE' ORDER BY TABLE_NAME
'@)
$columns = @(ConvertFrom-SkillSwapMetadataRows @'
SELECT JSON_OBJECT('table',TABLE_NAME,'name',COLUMN_NAME,'type',COLUMN_TYPE,
  'nullable',IS_NULLABLE,'key',COLUMN_KEY,'extra',EXTRA)
FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() ORDER BY TABLE_NAME,ORDINAL_POSITION
'@)
$indexes = @(ConvertFrom-SkillSwapMetadataRows @'
SELECT JSON_OBJECT('table',TABLE_NAME,'name',INDEX_NAME,'column',COLUMN_NAME,
  'position',SEQ_IN_INDEX,'nonUnique',NON_UNIQUE)
FROM information_schema.STATISTICS WHERE TABLE_SCHEMA=DATABASE() ORDER BY TABLE_NAME,INDEX_NAME,SEQ_IN_INDEX
'@)
$foreignKeys = @(ConvertFrom-SkillSwapMetadataRows @'
SELECT JSON_OBJECT('table',TABLE_NAME,'name',CONSTRAINT_NAME,'column',COLUMN_NAME,
  'position',ORDINAL_POSITION,'referencedTable',REFERENCED_TABLE_NAME,'referencedColumn',REFERENCED_COLUMN_NAME)
FROM information_schema.KEY_COLUMN_USAGE WHERE TABLE_SCHEMA=DATABASE() AND REFERENCED_TABLE_NAME IS NOT NULL
ORDER BY TABLE_NAME,CONSTRAINT_NAME,ORDINAL_POSITION
'@)
$checks = @()
foreach ($group in ($foreignKeys | Group-Object { $_.table + '.' + $_.name })) {
    $parts = @($group.Group)
    $first = $parts[0]
    $child = ConvertTo-SkillSwapSqlIdentifier $first.table
    $parent = ConvertTo-SkillSwapSqlIdentifier $first.referencedTable
    $joins = foreach ($part in $parts) {
        'c.' + (ConvertTo-SkillSwapSqlIdentifier $part.column) + '=p.' + (ConvertTo-SkillSwapSqlIdentifier $part.referencedColumn)
    }
    $present = foreach ($part in $parts) { 'c.' + (ConvertTo-SkillSwapSqlIdentifier $part.column) + ' IS NOT NULL' }
    $missing = 'p.' + (ConvertTo-SkillSwapSqlIdentifier $first.referencedColumn) + ' IS NULL'
    $count = Invoke-SkillSwapMetadataQuery ("SELECT COUNT(*) FROM $child c LEFT JOIN $parent p ON " +
        ($joins -join ' AND ') + ' WHERE ' + ((@($present) + @($missing)) -join ' AND '))
    $checks += @{ constraint=$group.Name; orphanCount=[long]$count }
}
$history = @(ConvertFrom-SkillSwapMetadataRows @'
SELECT JSON_OBJECT('version',version,'description',description,'type',type,'success',success)
FROM flyway_schema_history ORDER BY installed_rank
'@)
$document = @{ checkedAtUtc=[DateTime]::UtcNow.ToString('o'); scope='Disposable MySQL instance, metadata and read-only foreign-key checks'
    server=$server; tables=$tables; columns=$columns; indexes=$indexes; foreignKeys=$foreignKeys; foreignKeyChecks=$checks; flyway=$history }
$directory = Split-Path -Parent $OutputFile
New-Item -ItemType Directory -Force -Path $directory | Out-Null
[IO.File]::WriteAllText($OutputFile, ($document | ConvertTo-Json -Depth 12), [Text.UTF8Encoding]::new($false))
if (@($checks | Where-Object { $_.orphanCount -ne 0 }).Count -gt 0) { throw 'Foreign-key orphan rows were found.' }
Write-Output "MySQL schema audit passed for $($tables.Count) tables and $($checks.Count) foreign keys."
