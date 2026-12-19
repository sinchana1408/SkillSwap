# Phase 7 report

## Result

Learning-session scheduling is implemented for the local portfolio prototype. Phase 8 can begin after the verification below. Public deployment remains blocked by moderation, blocking and reporting, age-appropriate access controls and additional privacy safeguards.

## Implemented

- Online proposals for accepted exchanges, participant authorization, shared availability and UTC timestamps.
- Configurable duration, slot spacing and horizon, IANA timezone and daylight saving handling.
- Transactional conflict checks and consistent row locking across exchanges, with optimistic session versions.
- Confirmation, decline, cancellation, rescheduling history and independent completion confirmations.
- Exchange completion after both directions have completed and both participants confirm, with no unresolved sessions. Exchange cancellation preserves completed history and cancels unfinished sessions.
- Persistent, recipient-scoped notifications, live dashboard statistics, session lists, details and weekly and monthly calendars.
- Durable proposal idempotency, including concurrent retries and a conflict response for key reuse with different content.
- Common contact and location screening for coordination text. Recognized patterns in older exchange text are omitted from API responses.

## Database

V7 adds session metadata, foreign keys, conflict indexes and versioning, the `session_reschedules` history table, exchange completion timestamps and notification event keys. V8 adds durable proposal idempotency keys and fingerprints. Existing session metadata remains nullable for legacy records. The migrations do not infer attendance. See [database reference](../docs/DATABASE.md).

## API

Session proposal, listing, upcoming, history, statistics, detail, confirmation, decline, cancellation, rescheduling and completion are available under `/api/sessions`. Exchange routes provide session lists, shared slots and exchange completion. The complete route and DTO reference is in [API](../docs/API.md). The [scheduling guide](../docs/SESSION_SCHEDULING.md) documents the authorization matrix, state transitions and concurrency policy.

## Files

Paths below are relative to the repository root.

### Created

- `backend/src/main/java/com/skillswap/controller/SessionController.java`
- `backend/src/main/java/com/skillswap/entity/{RescheduleStatus,SessionReschedule}.java`
- `backend/src/main/java/com/skillswap/dto/{AvailableSlots,RescheduleView,SessionDecisionRequest,SessionProposalRequest,SessionStatistics,SessionTimeRequest,SessionView}.java`
- `backend/src/main/java/com/skillswap/repository/SessionRescheduleRepository.java`
- `backend/src/main/java/com/skillswap/scheduling/{SchedulingAvailability,SchedulingSettings,SessionTransitionPolicy}.java`
- `backend/src/main/java/com/skillswap/service/SessionService.java`
- `backend/src/main/java/com/skillswap/util/CoordinationText.java`
- `backend/src/main/resources/db/migration/{V7__session_scheduling,V8__session_proposal_idempotency}.sql`
- `backend/src/test/java/com/skillswap/{CoordinationTextTest,MutableSchedulingClock,SchedulingClockTestConfig,SchedulingE2eClockConfig,SchedulingE2eClockController,SchedulingAvailabilityTest,SessionIntegrationTest}.java`
- `frontend/src/api/sessions.js`, `frontend/src/features/sessions.jsx`
- `scripts/phase7-e2e.mjs`, `docs/SESSION_SCHEDULING.md`, `reports/PHASE_07_REPORT.md`

### Modified

- Backend entities `ExchangeRequest`, `LearningSession`, `Notification`; DTOs `ExchangeRequestResponse`, `NotificationResponse`; repositories `LearningSessionRepository`, `NotificationRepository`; `DomainMapper`, `ExchangeService`, `AuthRateLimitFilter`, `SecurityConfig` and `application.yml`.
- Backend `FlywayUpgradeTest`.
- `frontend/src/main.jsx`, `frontend/src/features/exchanges.jsx`, `scripts/verify-mysql.ps1`.
- `README.md`, `PROJECT_PLAN.md`, `docs/API.md`, `docs/DATABASE.md`, `docs/EXCHANGE_MANAGEMENT.md`, `docs/SECURITY.md`.

## Verification

- Java 17 Maven clean verify passed with 59 tests on H2, zero failures, errors or skips. The full suite includes prior phases, timezone and lifecycle cases, access control, migration upgrades, rollback, concurrent confirmations and proposal retries.
- The isolated MySQL 8.4.13 run passed 59 tests, zero failures, errors or skips. Flyway versions 1–8 were present and successful. The packaged backend started against MySQL and returned UP.
- The Vite production build passed.
- The generated OpenAPI document included the session and exchange scheduling operations and the proposal idempotency header.
- Chrome passed the mutual exchange, shared slots, proposal and confirmation, both calendars, conflict rejection, rescheduling approval, cancellation, independent completion, exchange completion, notifications and restart persistence. A third fictional account was denied private session access. The run recorded 210 API responses, zero runtime exceptions and zero console errors. Both browser proposals carried idempotency keys.
- A read-only query of the isolated H2 browser database confirmed two completed sessions, one cancelled session, two keyed proposals, one accepted replacement and a completed exchange, with corresponding persistent notifications.
- The cross-exchange concurrency test starts two confirmations together for a shared participant. Exactly one succeeds and one returns a conflict on both databases.
- Security tests cover participant isolation, CSRF, authorization, text screening and rate limits. The packaged jar was inspected and contains no test clock classes.

## Storage and limitations

C: had approximately 7.96 GiB free and E: approximately 138.16 GiB free after final verification. Build outputs, browser profiles and test databases used workspace storage on E:. No system MySQL service or system software was changed. Temporary browser profiles and isolated MySQL instances are cleaned up by their scripts. Browser H2 data and logs remain under the ignored `.tools/temp` directory for inspection.

Legacy sessions without participant metadata require audited backfilling before editing. Free-text screening has limitations. Single-instance rate limiting, matching performance at scale and unverified Docker Compose remain outstanding. No reviews, full notification center, video conferencing or admin dashboard were added.

## Run locally

From PowerShell in the repository root, with Java 17 and the workspace tools available

```powershell
$env:JAVA_HOME = (Get-ChildItem .tools -Directory -Filter 'jdk-*' | Select-Object -First 1).FullName
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
$env:TEMP = (Resolve-Path .tools/temp).Path
$env:TMP = $env:TEMP
$env:JAVA_TOOL_OPTIONS = "-Djava.io.tmpdir=$env:TEMP"
$env:npm_config_cache = (Resolve-Path .tools/npm-cache).Path
$maven = (Resolve-Path .tools/apache-maven-3.9.11/bin/mvn.cmd).Path
& $maven -o -B -f backend/pom.xml verify
npm --prefix frontend run build
& ./scripts/verify-mysql.ps1 -MySqlHome (Resolve-Path .tools/mysql-8.4.13.1-winx64).Path -Maven $maven -Java "$env:JAVA_HOME\bin\java.exe" -RunTests
node scripts/phase7-e2e.mjs
```

The MySQL script creates a separate temporary loopback instance. The browser script requires Chrome and Node with built-in WebSocket support. Its clock endpoint exists only on the test classpath and is protected by a random per-run key.

For interactive local use, run `& $maven -f backend/pom.xml spring-boot:run '-Dspring-boot.run.profiles=local'` and `npm --prefix frontend run dev` in separate terminals. MySQL configuration and the legacy availability migration setting are documented in the [README](../README.md).
