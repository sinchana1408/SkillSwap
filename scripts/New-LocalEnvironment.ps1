param([string]$Path = (Join-Path (Split-Path $PSScriptRoot -Parent) '.env'))

$ErrorActionPreference = 'Stop'
$target = [IO.Path]::GetFullPath($Path)
if (Test-Path -LiteralPath $target) { throw 'The environment file already exists. It was left unchanged.' }
function New-RandomHexValue([int]$Bytes) {
    return [Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes($Bytes)).ToLowerInvariant()
}
$content = @(
    'DB_NAME=skillswap'
    'DB_USERNAME=skillswap_app'
    ('DB_PASSWORD=' + (New-RandomHexValue 32))
    ('MYSQL_ROOT_PASSWORD=' + (New-RandomHexValue 32))
    ('JWT_SECRET=' + (New-RandomHexValue 48))
    'JWT_ACCESS_SECONDS=900'
    'JWT_REFRESH_SECONDS=604800'
    'COOKIE_SECURE=false'
    'CORS_ALLOWED_ORIGINS=http://localhost:3000,http://127.0.0.1:3000'
    'FRONTEND_PORT=3000'
    'LOG_LEVEL=INFO'
    'SPRINGDOC_API_DOCS_ENABLED=true'
    'SPRINGDOC_SWAGGER_UI_ENABLED=true'
) -join [Environment]::NewLine
$stream = [IO.File]::Open($target, [IO.FileMode]::CreateNew, [IO.FileAccess]::Write, [IO.FileShare]::None)
try {
    $bytes = [Text.UTF8Encoding]::new($false).GetBytes($content + [Environment]::NewLine)
    $stream.Write($bytes, 0, $bytes.Length)
} finally { $stream.Dispose() }
Write-Output "Created local environment file at $target. Keep it private."
