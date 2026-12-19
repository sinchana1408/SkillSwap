# Database backup and restoration

The PowerShell 7 scripts use MySQL client tools and work with a native isolated instance or, when available, the Compose MySQL service. Backups contain sensitive records, including password and token hashes. Store them on protected storage outside Git.

## Compose

```powershell
$backup = ./scripts/backup-database.ps1 -Compose
./scripts/test-database-restore.ps1 -Compose -BackupFile $backup -RemoveAfterVerification
```

The Compose path uses the MySQL container's root credential internally. This path has been statically reviewed and awaits container verification.

## Native MySQL

Set `SKILLSWAP_DB_TOOL_PASSWORD` in the process environment using a protected prompt or secret manager. Supply the directory containing `mysql.exe` and `mysqldump.exe` and the isolated instance's port.

```powershell
$password = Read-Host 'Isolated MySQL password' -AsSecureString
$env:SKILLSWAP_DB_TOOL_PASSWORD = [System.Net.NetworkCredential]::new('', $password).Password
Remove-Variable password
$backup = ./scripts/backup-database.ps1 -MySqlBin '<mysql-bin-directory>' -Port 13306 -Username root
./scripts/test-database-restore.ps1 -BackupFile $backup -MySqlBin '<mysql-bin-directory>' -Port 13306 -Username root -RemoveAfterVerification
Remove-Item Env:SKILLSWAP_DB_TOOL_PASSWORD
```

The default output is the ignored `.local/backups/` directory. Each dump has a UTC timestamp, a random suffix and a SHA-256 sidecar. Restore verifies the checksum first, creates a fresh randomly named database and uses a temporary account limited to that database. The account is removed after the attempt. The optional removal flag drops only the newly created database after successful verification. Failures leave the new database for inspection. Existing application databases are never overwritten.

The checksum detects accidental changes and does not authenticate the source. Accept backups only from trusted storage. Encrypt dumps at rest and in transit, restrict access, set retention and deletion policies, and periodically test recovery on an isolated instance. Avoid copying production data into local environments. The Phase 12 verification used fictional records.
