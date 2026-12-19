param(
    [switch]$Compose,
    [string]$MySqlBin,
    [int]$Port = 13306,
    [string]$Username = 'root',
    [string]$Database = 'skillswap',
    [string]$OutputDirectory = (Join-Path (Split-Path $PSScriptRoot -Parent) '.local/backups')
)
$ErrorActionPreference = 'Stop'
Import-Module (Join-Path $PSScriptRoot 'SkillSwapDatabaseTools.psm1') -Force
Assert-SkillSwapDatabaseName $Database
New-Item -ItemType Directory -Path $OutputDirectory -Force | Out-Null
$directory = (Resolve-Path -LiteralPath $OutputDirectory).Path
$name = '{0}_{1}_{2}.sql' -f $Database,[DateTime]::UtcNow.ToString('yyyyMMddTHHmmssZ'),[guid]::NewGuid().ToString('N')
$file = Join-Path $directory $name
$options = @{ Compose=$Compose; MySqlBin=$MySqlBin; Port=$Port; Username=$Username; Database=$Database }
try {
    Invoke-SkillSwapMysql @options -Operation Dump -OutputFile $file
    if ((Get-Item -LiteralPath $file).Length -eq 0) { throw 'The backup is empty.' }
    $hash = (Get-FileHash -LiteralPath $file -Algorithm SHA256).Hash.ToLowerInvariant()
    [IO.File]::WriteAllText($file + '.sha256', $hash + [Environment]::NewLine, [Text.UTF8Encoding]::new($false))
    Write-Output $file
} catch {
    # Remove only this script's newly created, uniquely named partial dump.
    if (Test-Path -LiteralPath $file -PathType Leaf) { Remove-Item -LiteralPath $file -Force }
    throw
}
