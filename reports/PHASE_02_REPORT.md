# Phase 2 report

## Outcome

The database and backend foundation is ready for Phase 3 identity work. Authentication workflows and feature endpoints remain unimplemented. The status endpoint, security boundary, OpenAPI and frontend integration remain operational.

## Files created and modified

Created under `backend/src/main/java/com/skillswap/`

- `entity/` contains `User`, `Role`, `Category`, `Skill`, `UserSkill`, `UserSkillId`, `ExchangeRequest`, `LearningSession`, `Review`, `Notification`, `RefreshToken`, `AuditedEntity`, `IdentifiedEntity` and the role, skill and status enums.
- `repository/` contains one Spring Data repository per domain entity.
- `dto/` contains validated request records, response records and pagination types. `mapping/DomainMapper.java` maps entities to safe responses.
- `config/AuditingConfig.java` provides UTC auditing. `security/ProblemSecurityHandler.java` produces problem responses for security failures.

Created `backend/src/main/resources/db/migration/V2__domain_foundation.sql`, `db/dev-seed/R__development_seed.sql`, `backend/src/test/resources/application-test.yml`, `DomainPersistenceTest.java` and `FlywayUpgradeTest.java`. Added `scripts/verify-mysql.ps1`, `docs/DATABASE.md`, `docs/MYSQL_WINDOWS.md` and this report.

Modified the application and local configuration, `compose.yaml`, `SecurityConfig.java`, `ApiExceptionHandler.java`, `FoundationTest.java`, `README.md`, `PROJECT_PLAN.md`, `docs/API.md` and `docs/SCHEMA.md`. Replaced the Phase 1 `UserAccount` and `UserAccountRepository` with `User` and `UserRepository`. V1 remains unchanged.

### Java file inventory

The following Java files were created in addition to the resources listed above.

- `backend/src/main/java/com/skillswap/config/` — `AuditingConfig.java`.
- `backend/src/main/java/com/skillswap/dto/` — `CategoryRequest.java`, `CategoryResponse.java`, `ExchangeRequestCreate.java`, `ExchangeRequestResponse.java`, `NotificationResponse.java`, `PageParameters.java`, `PageResponse.java`, `RefreshTokenMetadata.java`, `ReviewRequest.java`, `ReviewResponse.java`, `RoleResponse.java`, `SessionRequest.java`, `SessionResponse.java`, `SkillRequest.java`, `SkillResponse.java`, `UserProfileRequest.java`, `UserProfileResponse.java`, `UserResponse.java`, `UserSkillRequest.java`, `UserSkillResponse.java`.
- `backend/src/main/java/com/skillswap/entity/` — `AuditedEntity.java`, `Category.java`, `ExchangeRequest.java`, `ExchangeStatus.java`, `IdentifiedEntity.java`, `LearningSession.java`, `Notification.java`, `RefreshToken.java`, `Review.java`, `Role.java`, `SessionStatus.java`, `Skill.java`, `SkillType.java`, `User.java`, `UserSkill.java`, `UserSkillId.java`.
- `backend/src/main/java/com/skillswap/mapping/` — `DomainMapper.java`.
- `backend/src/main/java/com/skillswap/repository/` — `CategoryRepository.java`, `ExchangeRequestRepository.java`, `LearningSessionRepository.java`, `NotificationRepository.java`, `RefreshTokenRepository.java`, `ReviewRepository.java`, `RoleRepository.java`, `SkillRepository.java`, `UserRepository.java`, `UserSkillRepository.java`.
- `backend/src/main/java/com/skillswap/security/` — `ProblemSecurityHandler.java`.

The existing `config/SecurityConfig.java` and `exception/ApiExceptionHandler.java` were modified.

## Database and migrations

The ten domain tables are `users`, `roles`, `categories`, `skills`, `user_skills`, `exchange_requests`, `learning_sessions`, `reviews`, `notifications` and `refresh_tokens`. The schema uses foreign keys, unique and check constraints, indexed lookups and UTC audit timestamps. Exchange requests have an optimistic-lock version. See [Database reference](../docs/DATABASE.md) for columns and relationships.

V2 adds roles, categories, refresh-token storage and audit columns. It converts legacy SCHEDULED sessions to CONFIRMED and assigns existing skills to an Uncategorized category. The separate local-only repeatable migration adds fictional users and skills. Seed users have an unusable password marker.

## Verification

| Check | Result |
|---|---|
| Java 17 clean Maven package | Passed |
| H2 test suite | 8 passed, 0 failed |
| MySQL 8.4.13 integration | Passed with real MySQL-backed Spring tests |
| MySQL Flyway | V1 and V2 applied successfully; local seed applied with 2 fictional users |
| H2 Flyway | Fresh migration, V1-to-V2 upgrade and local seed passed |
| Backend startup | HTTP status UP on H2 and MySQL |
| Frontend production build | Passed |
| Frontend proxy and OpenAPI | HTTP 200 in local H2 smoke test |
| Docker Compose | Not verified, Docker unavailable |

The eight-test suite includes three persistence and validation tests, one isolated H2 upgrade test, two Phase 1 HTTP tests and two unit tests. When run with MySQL, the Spring integration tests use MySQL; the isolated upgrade test still uses H2. The MySQL test uncovered a constraint error translation difference, which is handled for MySQL error 3819 and SQL state class 23.

The Windows service `MySQL267` is running and port 3306 is listening. Its installed server version is 26.7, outside the MySQL 8 target. No administrator credentials were supplied for that service, so it was left unchanged. A portable MySQL 8.4.13 ZIP was used for a loopback-only temporary instance. The script generated credentials, provisioned `skillswap` using environment variables, and removed the temporary instance afterward. No Windows service or persistent database was changed.

## Run commands

From the repository root with Java 17 and Maven on PATH

```powershell
mvn -f backend\pom.xml clean package
mvn -f backend\pom.xml spring-boot:run '-Dspring-boot.run.profiles=local'
```

In a second terminal

```powershell
Set-Location frontend
npm ci
npm run dev
npm run build
```

For MySQL, configure `DB_URL`, `DB_USERNAME` and `DB_PASSWORD` in the backend process environment as described in the [Windows guide](../docs/MYSQL_WINDOWS.md). Run `mvn -f backend\pom.xml spring-boot:run` from the repository root. Set `JWT_SECRET` to a random value of at least 32 bytes when enabling bearer verification.

To repeat the isolated MySQL check after packaging

```powershell
.\scripts\verify-mysql.ps1 -MySqlHome <mysql-8.4-directory> -RunTests
```

PowerShell 7.2 or later is required for the verification script. Workspace-local Java, Maven and MySQL binaries are under the ignored `.tools/` directory. See [README](../README.md) for the Java and Maven setup.

## Remaining work

Phase 3 should implement registration, login, JWT issuance, refresh-token rotation and profile authorization. Docker Compose and deployment-specific TLS, secrets management and persistent MySQL setup still need verification before deployment. The temporary MySQL check does not configure a persistent Windows service.
