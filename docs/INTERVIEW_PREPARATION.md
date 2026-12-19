# SkillSwap interview preparation

Backend paths below are relative to backend/src/main/java/com/skillswap. Frontend paths are relative to frontend/src. The answers describe the current local prototype.

## Java and Spring

1. **Why Java 17?** It is the project baseline and supports records, modern switch expressions and the selected Spring Boot 3 release. DTO records make immutable API shapes concise.
2. **Why constructor injection?** Services such as service/ProfileService receive their repositories through constructors. Dependencies are explicit and can be replaced with Mockito in unit tests.
3. **What does Spring Boot provide?** The application uses auto-configuration for the embedded server, security, JPA, validation and Actuator. The dependency versions are managed by the Boot parent in backend/pom.xml.
4. **Why separate controllers and services?** Controllers handle HTTP and validation. Services own authorization and transactions, making business rules usable from multiple entry points.
5. **Where is exception handling centralized?** The exception package translates domain failures into problem responses. Security failures are handled separately by security/ProblemSecurityHandler.
6. **How is validation applied?** Request DTOs contain Jakarta validation annotations. Controllers use Valid and validated parameters, with additional cross-field checks in services.
7. **Why use Clock?** Scheduling and time-sensitive rules receive a Clock. Tests can advance a controlled clock without waiting for real sessions to finish.
8. **What does Actuator expose?** The configuration exposes health probes. Readiness includes the database, and health details are hidden.
9. **How are secrets configured?** Environment variables supply database credentials and the JWT key. The local profile can generate an ephemeral signing key. Nonlocal startup requires a sufficiently long key.
10. **What should be improved in the stack?** Spring Boot 3.5 and Framework 6.2 have open support and advisory concerns. Plan a tested migration to a supported Boot 4 release or obtain commercial fixes.

## Security and REST

11. **What claims are checked?** config/SecurityConfig verifies signature, timestamp, issuer and audience. security/JwtAccountValidator also checks the active account, token version and current role.
12. **Where are access tokens stored?** frontend api/client.js keeps the token in module memory. Reloading uses the refresh cookie to restore the session.
13. **How are refresh tokens protected?** service/TokenSessionService generates random tokens, stores SHA-256 hashes and rotates them under locks. The raw value is delivered in an HttpOnly cookie.
14. **What happens when a refresh token is reused?** A revoked token causes the server to revoke its family. The client must authenticate again.
15. **Why BCrypt?** BCrypt adds a configurable work factor to password hashing. Passwords are verified against hashes and are never included in public DTOs.
16. **Why CSRF protection with JWTs?** The browser automatically sends the refresh cookie. Mutating requests require a CSRF cookie and matching header, including administrative mutations.
17. **How is CORS restricted?** SecurityConfig reads an explicit list of allowed origins and rejects wildcard configuration. Credentials are allowed for the configured origins.
18. **How are administrators authorized?** The security filter requires the ADMIN role for administrative routes. Administrative services also use method authorization and check the active actor.
19. **How is ownership enforced?** Services load resources with the authenticated user ID and check membership before mutation. Private resources are generally hidden from unrelated users.
20. **What changes on suspension?** The account is deactivated and its token version changes. JWT validation rejects old access tokens, and refresh sessions are revoked.
21. **How are rate limits applied?** security/AuthRateLimitFilter applies bounded process-local buckets. A multi-instance deployment needs shared controls and trusted proxy handling.
22. **How does the API communicate errors?** It uses problem responses and appropriate status codes. Validation errors, authorization failures and conflicts have separate handling.
23. **Why DTOs instead of entities?** DTOs limit the fields exposed over HTTP and avoid lazy-loading cycles. Public profile DTOs omit email, token and schedule fields.
24. **What is the role of idempotency keys?** Session proposal retries reuse a key. The service returns the existing proposal for the same content and rejects key reuse with different content.

## Persistence and concurrency

25. **Why Spring Data JPA?** Repositories express common queries and support targeted projections. Hibernate maps entities and manages the persistence context.
26. **Why disable open-in-view?** It keeps database access within service transactions and makes query behavior easier to reason about.
27. **Who owns schema changes?** Flyway migrations own DDL. Hibernate validates the schema on startup. Existing migration files remain immutable.
28. **How is the schema normalized?** Users, categories, skills and roles are separate records. User skills link a user and skill with direction and proficiency.
29. **What prevents duplicate assignments?** The user-skill key includes user, skill and direction. The same skill can be taught and learned by the same user.
30. **Why indexes?** Indexes support candidate selection, relationship lookups and status filters. They also add write cost, so plans should be inspected with realistic data.
31. **How are timestamps handled?** The application uses UTC clocks and configures Hibernate JDBC time handling for UTC. MySQL connections use the UTC session setting. Direct SQL clients must set UTC before relying on timestamp defaults.
32. **What is optimistic locking?** Versioned entities detect conflicting updates through a version column. Session and exchange transitions also use explicit locks where necessary.
33. **What is pessimistic locking?** Repository lock queries acquire database locks inside a transaction. Session operations lock participants in a consistent order to serialize competing changes.
34. **Why lock both participants?** Two different exchanges can involve the same person. Locking only one exchange would allow overlapping sessions to be confirmed concurrently.
35. **What rolls back with a transition?** Transactional services persist state changes, history and notifications together. A failed transaction should leave none of those changes committed.
36. **How is historical data preserved?** Catalog deactivation removes items from discovery while existing references remain. Exchange records retain skill name snapshots and completed session history remains.
37. **How is backup restoration tested?** The database scripts check a SHA-256 checksum and restore into a freshly named isolated database using a restricted temporary account.

## Recommendations and workflows

38. **What kind of recommendation system is this?** service/SkillMatchingService implements an explainable rule-based weighted heuristic. It has no trained machine-learning model.
39. **What are the weights?** Forward skills and reverse skills contribute 35% each. Availability, proficiency and reputation contribute 10% each.
40. **How are one-way matches handled?** A candidate with relevant skills in one direction is eligible. Mutual matches rank first, followed by the remaining score and tie-breakers.
41. **What does forward compatibility measure?** It is the fraction of the current user’s learning skills the candidate teaches. Reverse compatibility measures the candidate’s learning skills covered by the current user.
42. **What happens with missing availability?** The calculator assigns a neutral availability value and marks the information unknown. Known nonoverlapping schedules score zero.
43. **How are time zones compared?** matching/AvailabilityCompatibilityCalculator expands weekly local intervals using zone rules and compares instants over a four-week UTC window.
44. **How is proficiency scored?** matching/ProficiencyCompatibilityCalculator compares a teacher’s level with the learner’s current and desired levels for each direction.
45. **How is reputation calculated?** matching/ReliabilityScoreCalculator combines a smoothed published-review average with a completed-session reliability heuristic. New users receive neutral priors.
46. **How is pagination stable?** Candidates are scanned in ascending ID batches. A bounded heap retains the globally best results, with user ID as the final tie-breaker.
47. **Why did batching help?** Projection queries load groups of candidates, skills, schedules and aggregates. The earlier benchmark reduced repeated SQL statements substantially.
48. **What does a score mean?** It summarizes the configured compatibility signals. It does not establish safety, trustworthiness or likely learning success.
49. **What does exchange acceptance authorize?** The participants can propose online learning sessions for the exchange’s skill directions. Status transitions are checked by service/ExchangeTransitionPolicy and related services.
50. **How does rescheduling work?** A proposed replacement keeps the existing reservation until the other participant confirms. The history is retained.
51. **When can a session be completed?** After the end time, both participants independently confirm. An exchange requires completed sessions in both directions and no unresolved sessions.
52. **When can someone review a session?** service/ReviewService checks full session completion and participant eligibility. A unique session-author constraint prevents duplicate submissions.
53. **Why exclude hidden reviews from ratings?** Published aggregates should reflect only eligible visible reviews. Moderation changes the next computed aggregate.
54. **How are notifications generated?** service/NotificationPublisher stores recipient-scoped events in the transaction. Unique deduplication keys prevent repeated notifications.
55. **How do reminders work?** service/SessionReminderWorker scans upcoming confirmed sessions. Reminder keys include the session and confirmed start, so a changed time can receive a new reminder.
56. **How does blocking affect history?** service/SafetyService excludes blocked pairs from new interactions and discovery. Authorized historical records remain available.
57. **How is report confidentiality maintained?** Administrative report DTOs omit the reporter identity. Access is restricted to administrators, and actions are audited.
58. **What does the audit log record?** service/AdminAuditService stores actor, action, target, time and sanitized context within the administrative transaction.

## React, testing and operations

59. **How is frontend state managed?** auth/AuthContext.jsx holds the current user and loading state. Feature hooks fetch remote data, while components hold form and display state.
60. **How does Axios refresh access?** api/client.js attaches the in-memory token and retries an unauthorized request once after a shared refresh operation.
61. **How does routing work?** main.jsx maps paths to lazy-loaded screens. auth/ProtectedRoute.jsx guards private screens and the API independently authorizes requests.
62. **How is theme preference handled?** theme.jsx manages light, dark and system modes. The design tokens in styles.css apply the selected appearance.
63. **How are forms and dialogs accessible?** Shared UI components provide labels, focus handling and Escape dismissal. Automated checks cover selected states, and manual assistive-technology review remains open.
64. **Where are unit tests useful?** Mockito isolates service dependencies and calculator tests verify scoring. Integration tests exercise real Spring security, persistence and HTTP behavior.
65. **Why test both H2 and MySQL?** H2 offers quick feedback. MySQL runs validate real migrations, SQL behavior and transaction locking against the intended engine.
66. **What does JaCoCo measure?** The coverage profile records backend instruction, branch and line coverage. Coverage does not establish correctness or security.
67. **How are containers configured?** Dockerfiles use multi-stage builds and non-root runtime users. Compose connects MySQL, the backend and Nginx with health checks and persistent database storage.
68. **What does CI do?** The prepared GitHub Actions workflows run tests, dependency audits and container checks. Remote execution requires a real approved GitHub workflow run.
69. **Why is public deployment blocked?** Dependency support, age safeguards, staffed moderation, data retention, TLS, monitoring and independent review remain outstanding.
70. **What is the main scaling limit?** Matching still scans all eligible candidates for global ordering. The benchmark is local and synthetic. Larger deployments need measurement and potentially incremental candidate indexing.
71. **How would you investigate a slow query?** Capture the endpoint latency and SQL statement counts, inspect MySQL EXPLAIN ANALYZE, and compare response fingerprints before and after a change.
72. **What would you change first?** Upgrade the supported dependency stack and address public privacy and moderation requirements. Verify Docker, CI and assistive technology before considering a public launch.
