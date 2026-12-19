# Phase 5 report

## Implemented

Authenticated recommendation endpoints, deterministic weighted scoring, directional skill intersections, date-aware availability overlap, proficiency progression and review/session-based quality. Recommendations are classified and globally ranked with stable tie-breaking. The React page and dashboard preview use the real API, with filters, explanations, score breakdowns and profile navigation. No exchange, scheduling or review-submission workflow was added.

See [MATCHING_ALGORITHM.md](../docs/MATCHING_ALGORITHM.md) for formulas, privacy, window semantics, complexity and limitations.

## Files created and modified

Created backend files under `backend/src/main/java/com/skillswap/`

- `config/MatchingConfig.java`, `controller/MatchingController.java`, `service/SkillMatchingService.java`
- `dto/CommonAvailabilityDTO.java`, `dto/MatchedSkillDTO.java`, `dto/MatchRecommendationDTO.java`, `dto/MatchScoreBreakdownDTO.java`, `dto/MatchWeightDTO.java`
- `matching/AvailabilityCompatibilityCalculator.java`, `matching/AvailabilityRow.java`, `matching/MatchMetrics.java`, `matching/MatchScoreCalculator.java`, `matching/MatchType.java`, `matching/MatchUser.java`, `matching/MatchWeights.java`, `matching/ProficiencyCompatibilityCalculator.java`, `matching/ReliabilityScoreCalculator.java`, `matching/SkillCompatibilityCalculator.java`, `matching/SkillFact.java`, `matching/SkillRow.java`, `matching/WeeklyInterval.java`

Other created files

- `backend/src/main/java/db/migration/V5__local_availability_times.java`
- `backend/src/main/resources/db/dev-seed/R__phase5_demo_catalog.sql`
- Under `backend/src/test/java/com/skillswap/` the new files are `MatchingCalculatorsTest.java`, `MatchingServiceTest.java`, `MatchingIntegrationTest.java`, `AvailabilityStorageIntegrationTest.java` and `MatchingBenchmark.java`.
- `frontend/src/features/matches.jsx`, `scripts/phase5-e2e.mjs`, `docs/MATCHING_ALGORITHM.md`, `reports/PHASE_05_REPORT.md`

Modified files

- Backend `entity/Availability.java`, `repository/UserRepository.java`, `repository/UserSkillRepository.java`, `repository/AvailabilityRepository.java`, `backend/src/main/resources/application.yml`, `backend/src/test/java/com/skillswap/FlywayUpgradeTest.java`
- Frontend `frontend/src/main.jsx`
- `README.md`, `PROJECT_PLAN.md`, `docs/API.md`, `docs/DATABASE.md`, `docs/USER_DISCOVERY.md`
V5 fixes legacy UTC-calendar TIME encoding and switches new writes to timezone-independent JDBC 4.2 mapping. It preserves availability IDs and audit timestamps. See [DATABASE.md](../docs/DATABASE.md#availability-storage-upgrade) for the required legacy-zone decision before upgrading an existing database.

## Verification

- H2 Maven verify passed 33 tests with zero failures, errors or skips, including a populated Flyway upgrade.
- The isolated MySQL 8.4.13 script passed the Maven suite and verified backend status UP after migrations and local seeds. The Windows MySQL service was untouched.
- The Vite 7.1.12 production build passed.
- Chrome passed the four-account workflow, including B mutual, C one-way, D and self excluded, score arithmetic, filters, profile navigation, privacy, changed skills and availability, and identical recommendations after restart. No runtime exceptions or console errors were observed. The test harness uses an allowed loopback origin and synchronous H2 writes for its forced restart.

## Synthetic benchmark

The opt-in `MatchingBenchmark` used a dedicated in-memory H2 2.3.232 database on Windows with Java 17.0.21.1. Synthetic disabled-login accounts had two skills and one weekly interval each. The owner had one teaching and one learning skill. Roughly five sixths of candidates had a relevant skill. One warm-up preceded three sequential measured MockMvc requests per size. Times below are medians in milliseconds. SQL counts are Hibernate prepared statements per request. API time includes the local MockMvc request and JSON serialization, without network latency.

| Synthetic candidates | Selection ms | Scoring ms | API ms | SQL statements |
|---:|---:|---:|---:|---:|
| 100 | 4.36 | 10.46 | 45.05 | 9 |
| 1,000 | 24.45 | 17.65 | 122.75 | 45 |
| 10,000 | 2119.17 | 50.68 | 2434.90 | 399 |

Observed process heap deltas ranged from 100 users 3,145,720 to 3,162,104 bytes, 1,000 users 23,068,672 to 25,165,824 bytes, 10,000 users -205,520,896 to 175,707,752 bytes. Garbage collection makes these deltas noisy. They are not peak-memory measurements. The 10,000-user selection latency is a significant local limitation. These measurements do not establish production scalability.

## Storage

Initial free space was approximately 8.6 GB on C: and 148.5 GB on E:. Builds, temporary databases, browser profiles and logs used workspace-local storage. Existing Maven and npm dependencies were reused. No storage blocker occurred.

## Commands

With Java 17, Maven and Node installed, from the workspace root

```powershell
$env:TEMP = (Resolve-Path '.tools/temp').Path
$env:TMP = $env:TEMP
$env:JAVA_TOOL_OPTIONS = "-Djava.io.tmpdir=$env:TEMP"
mvn -o -B -f backend/pom.xml verify
npm --prefix frontend run build
mvn -o -B -f backend/pom.xml '-Dtest=MatchingBenchmark' '-Dskillswap.benchmark=true' test
./scripts/verify-mysql.ps1 -MySqlHome (Resolve-Path '.tools/mysql-8.4.13.1-winx64').Path -Maven (Resolve-Path '.tools/apache-maven-3.9.11/bin/mvn.cmd').Path -Java "$env:JAVA_HOME/bin/java.exe" -RunTests
node scripts/phase5-e2e.mjs
```

The browser script requires Chrome and free ports 5175, 18083 and 19225. It retains its isolated H2 database under `.tools/temp` and keeps generated passwords in memory only.

## Limitations and Phase 6 readiness

Existing installations with availability rows must set `SKILLSWAP_LEGACY_AVAILABILITY_ZONE` to the original writer JVM timezone before V5. Mixed-zone historical data requires an audited correction. The migration stops when the setting is missing for nonempty data.

The algorithm scans every eligible candidate for exact global ranking and limits page offsets to 1,000. Availability is evaluated over a four-week UTC window and may include past times. Missing availability and reputation use neutral priors. The score is descriptive. Phase 6 can build authorized exchange requests using the verified recommendation IDs. Production capacity requires representative MySQL load tests and query-plan tuning.

