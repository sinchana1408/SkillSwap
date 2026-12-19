# MySQL 8.4 on Windows

This workspace has a MySQL 26.7 installation on PATH and a running `MySQL267` service on port 3306. The isolated verification used a portable MySQL 8.4 ZIP under `.tools/`. It did not install a Windows service or modify the existing installation.

## Configure a persistent local server

1. Download the MySQL 8.4 LTS Windows MSI from the [official downloads page](https://dev.mysql.com/downloads/mysql/8.4.html?os=3). Install it only with your administrator approval.
2. Run MySQL Configurator. Select a standalone server, set a strong administrator password, and configure a Windows service. Use an unused port such as 3307 if another server occupies 3306. Bind to the local interface for local development.
3. Open PowerShell and connect with `mysql --host=127.0.0.1 --port=3307 --user=root --password`. Adjust the port to the one selected in Configurator.
4. In the MySQL client, create the database and a dedicated application account. Replace the password placeholder with a unique password before executing the SQL.

```sql
CREATE DATABASE skillswap CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE USER 'skillswap_app'@'127.0.0.1' IDENTIFIED BY '<unique-password>';
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, DROP, INDEX, REFERENCES
  ON skillswap.* TO 'skillswap_app'@'127.0.0.1';
```

5. Set the backend environment in the same PowerShell session. Enter the password at the secure prompt.

```powershell
$env:DB_URL = 'jdbc:mysql://127.0.0.1:3307/skillswap?useSSL=false&allowPublicKeyRetrieval=true&connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true'
$env:DB_USERNAME = 'skillswap_app'
$password = Read-Host 'SkillSwap database password' -AsSecureString
$env:DB_PASSWORD = [System.Net.NetworkCredential]::new('', $password).Password
$env:JWT_SECRET = [Convert]::ToBase64String([System.Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
mvn -f backend\pom.xml spring-boot:run
```

The connection settings above are for loopback development. Use TLS and managed secrets for remote deployments. The application account needs migration privileges for the current startup procedure. Separate migration and runtime accounts when preparing a production deployment.

## Portable verification

Use PowerShell 7.2 or later. Download the Windows ZIP from the same official page, verify its published checksum and extract it. Build the backend with `mvn -f backend\pom.xml package`, then run `scripts\verify-mysql.ps1 -MySqlHome <extracted-directory> -RunTests`. The script initializes its own temporary data directory with a generated administrator password, binds to loopback, provisions a generated application password, verifies migrations and stops the server. See the [MySQL Windows installation guide](https://dev.mysql.com/doc/refman/8.4/en/windows-installation.html) and [data directory initialization guide](https://dev.mysql.com/doc/refman/8.4/en/data-directory-initialization.html).
