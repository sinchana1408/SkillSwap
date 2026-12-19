# Database reference

## Local deployment and recovery

The local Compose database uses MySQL 8.4.13, UTC and utf8mb4. A dedicated application account receives schema-scoped runtime and Flyway privileges when a new volume is initialized. Existing volumes keep their current credentials and grants. The default Docker-local profile applies versioned migrations without development seed data. The optional demo overlay adds the repeatable fictional seed migrations.

Phase 12 introduced no schema migrations. Flyway versions 1–11 include the Java migration V5. The [backup and restoration guide](DATABASE_BACKUP_RESTORE.md) describes checksum verification and restoration into a fresh isolated database.

Phase 11 changed query batching and dashboard aggregation. Existing indexes were checked using MySQL EXPLAIN ANALYZE. See [Database optimization](DATABASE_OPTIMIZATION.md) for the sampled plans and indexing decisions.

V11 scopes exchange notification uniqueness to the recipient. The previous exchange and event type key prevented an administrator from notifying both participants during cancellation. The replacement preserves per-recipient deduplication. No historical notification is removed.

MySQL 8.4 is the deployment target. Flyway applies SQL migrations V1–V4 and V6–V8 from backend/src/main/resources/db/migration and the Java migration V5 from backend/src/main/java/db/migration. Hibernate validates the mappings. H2 in MySQL mode is used for automated tests and the local profile. The migrations remain the source of truth.

```mermaid
erDiagram
    ROLES ||--o{ USERS : assigned_to
    CATEGORIES ||--o{ SKILLS : contains
    USERS ||--o{ USER_SKILLS : has
    SKILLS ||--o{ USER_SKILLS : identifies
    USERS ||--o{ EXCHANGE_REQUESTS : sends
    USERS ||--o{ EXCHANGE_REQUESTS : receives
    SKILLS ||--o{ EXCHANGE_REQUESTS : offered
    SKILLS ||--o{ EXCHANGE_REQUESTS : requested
    EXCHANGE_REQUESTS ||--o{ LEARNING_SESSIONS : schedules
    EXCHANGE_REQUESTS ||--o{ REVIEWS : receives
    USERS ||--o{ REVIEWS : authors
    USERS ||--o{ REVIEWS : receives
    USERS ||--o{ NOTIFICATIONS : owns
    EXCHANGE_REQUESTS ||--o{ NOTIFICATIONS : produces
    USERS ||--o{ REFRESH_TOKENS : owns
```

## Tables and constraints

Audited domain tables have `created_at DATETIME(6) NOT NULL` and `updated_at DATETIME(6) NOT NULL`. Join tables and the review audit log have the columns described below. Spring Data auditing writes UTC values for JPA changes. Database defaults cover older SQL inserts. MySQL connections are configured to use UTC. IDs below are `BIGINT AUTO_INCREMENT PRIMARY KEY` unless noted.

| Table | Columns and keys | Constraints |
|---|---|---|
| `roles` | `name VARCHAR(20)` primary key | USER or ADMIN. Reference rows are inserted by V2. |
| `users` | `id`, `username VARCHAR(32)` unique, `active BOOLEAN`, `token_version BIGINT`, `email VARCHAR(254)`, `password_hash VARCHAR(255)`, `display_name VARCHAR(100)`, `bio VARCHAR(1000)` nullable, `timezone VARCHAR(64)`, `role VARCHAR(20)` FK to roles.name | Required fields are non-null. Email is unique and normalized by the entity. Role is required. |
| `categories` | `id`, `name VARCHAR(100)` | Name is required and unique. |
| `skills` | `id`, `name VARCHAR(100)`, `category_id BIGINT` FK to categories.id | Name is required and unique. Category is required. |
| `user_skills` | `user_id BIGINT` FK to users.id, `skill_id BIGINT` FK to skills.id, `direction VARCHAR(10)`, `proficiency INT` | Composite primary key on user, skill and direction. Direction is TEACH or LEARN. Proficiency is 1–5. |
| `exchange_requests` | `id`, `sender_id BIGINT` and `receiver_id BIGINT` FKs to users.id, `offered_skill_id BIGINT` and `requested_skill_id BIGINT` FKs to skills.id, `status VARCHAR(20)`, `version BIGINT`, `introduction VARCHAR(1000)`, `cancellation_reason VARCHAR(500)`, `offered_skill_name` and `requested_skill_name VARCHAR(100)`, `active_key VARCHAR(100)`, lifecycle timestamps | Participants differ. Status is PENDING, ACCEPTED, REJECTED, CANCELLED or COMPLETED. Version supports optimistic locking. Skill names are required snapshots. The nullable active key is unique. |
| `learning_sessions` | `id`, `exchange_id BIGINT` FK to exchange_requests.id, `starts_at DATETIME(6)`, `ends_at DATETIME(6)`, `status VARCHAR(20)` | End follows start. Status is PROPOSED, CONFIRMED, DECLINED, CANCELLED or COMPLETED. |
| `reviews` | `id`, `exchange_id`, `author_id`, `recipient_id`, nullable `session_id` and `skill_id`, `rating`, nullable dimension ratings, `reviewer_role`, `moderation_status`, `version`, legacy `comment` | Foreign keys retain history. Session and author are unique. Ratings are 1–5. Published rows require session, skill, role and appropriate dimensions. |
| `notifications` | `id`, `user_id`, nullable `exchange_id` and `session_id`, `type`, `title`, `message`, `resource_type`, `resource_id`, `event_key`, `dedupe_key`, `read_at`, `dismissed_at` | Recipient owns the record. Unique recipient and dedupe key protect new events. |
| `refresh_tokens` | `id`, `user_id BIGINT` FK to users.id, `token_hash VARCHAR(64)`, `family_id VARCHAR(64)`, `expires_at DATETIME(6)`, `revoked_at DATETIME(6)` nullable | Token hash is required and unique. Raw tokens are never stored or returned by the mapper. |

All unmarked fields are non-null. Status defaults are PENDING and PROPOSED. The V2 migration maps legacy SCHEDULED sessions to CONFIRMED and assigns existing uncategorized skills to an Uncategorized category.

## Relationships and indexes

Each user has one role and can have many skill links, notifications and refresh tokens. A skill belongs to one category. An exchange references two users and two skills, and can have multiple sessions and reviews. Services enforce participant membership and state transitions. Session conflicts are checked by the scheduling service. Review eligibility requires dual session completion.

Unique indexes cover role names, user emails, category names, skill names, token hashes and review author per session. The user-skill primary key supports user lookups, and `idx_user_skills_discovery` supports skill and direction lookups. `idx_skills_category` covers category and name. The sender and receiver status indexes support exchange lists. Session, notification and refresh indexes support ordered lookups. MySQL also creates supporting indexes for foreign keys when needed.

## Development fixtures

The `local` profile adds the repeatable `db/dev-seed/R__development_seed.sql` migration. It inserts fictional users, categories and skills. The users have a disabled password marker and cannot authenticate. The default and `test` profiles do not load these fixtures. No production password is supplied.


V3 adds unique usernames, account activity and token versions, plus indexed refresh-token family IDs. Existing users receive a legacy username and existing tokens receive separate legacy family IDs.


## Phase 4 additions

V4 adds preferred_learning_mode to users and the normalized user_languages table with a composite primary key and user foreign key. Categories and skills gain description, active and generated normalized_name columns with unique indexes. The active/category/name index supports catalog filtering. user_skills gains experience_description, years_experience, desired_proficiency and learning_objective, plus a user/direction/proficiency index. Existing composite keys continue to support both directions for one skill.

weekly_availability has an identity primary key, user foreign key, day_of_week, start_time, end_time and UTC auditing timestamps. A unique user/day/start constraint and time/day checks protect basic integrity. The service serializes overlapping interval writes using a user row lock. Local times are interpreted using users.timezone. Language lookup is indexed by language_code and user_id. The migration preserves all previously applied versions.

## Availability storage upgrade

V5 converts legacy weekly availability TIME values written through Hibernate's UTC calendar into local wall-clock times. New writes use JDBC 4.2 LocalTime mapping, so their values do not depend on the server JVM timezone. The migration preserves row IDs and audit timestamps and orders updates to avoid transient unique-key collisions.

Before the first V5 deployment, back up the database and set `SKILLSWAP_LEGACY_AVAILABILITY_ZONE` to the IANA timezone of the JVM that wrote the existing rows, for example `Asia/Kolkata`. If the old JVM used UTC or the rows already contain literal wall times, set it to `UTC`. For nonempty legacy availability, V5 stops if the variable is missing. The value is applied only during migration. An empty table needs no setting. A database written by JVMs in different zones needs an audited, per-row correction before V5; the original zone cannot be recovered from TIME values. Run the upgrade with application writes paused.

## Exchange management upgrade

V6 adds the introduction, cancellation reason, UTC lifecycle timestamps, skill-name snapshots and a canonical active key. Existing skill names are copied into snapshots. Existing pending and accepted rows receive active keys. A unique index prevents duplicate active pairs in either direction. Terminal requests have a null key and remain in the database.

Notifications gain a nullable exchange foreign key and a unique index on exchange ID and event type. Sender and receiver update-time indexes support ordered lists.

Back up the database and pause writes before upgrading. If manually populated legacy data contains equivalent active requests, reconcile those records with an audited decision before applying V6. The unique index will reject duplicates. MySQL DDL can commit independently, so inspect Flyway history and the actual schema before retrying a failed migration. Historical lifecycle timestamps remain unknown when older records did not record them.

## Learning session scheduling upgrade

V7 extends `learning_sessions` with nullable proposer, teacher, learner and skill foreign keys, a skill-name snapshot, title, objectives, duration, display timezone, lifecycle timestamps, cancellation reason, participant completion timestamps, availability acknowledgement and an optimistic version. Start and end remain UTC `DATETIME(6)` values. The timezone is an IANA display identifier. Role and positive-duration checks protect basic integrity. Teacher/status/time and learner/status/time indexes support conflict checks.

`session_reschedules` has a primary key, session and proposer foreign keys, proposed and previous UTC times, both display timezones, acknowledgement, status, decision time and audit timestamps. A nullable unique `pending_session_id` permits one pending replacement per session. A session/creation index supports history. The previous reservation remains on the session until a replacement is accepted.

`exchange_requests` gains independent sender and receiver completion timestamps. `notifications` gains a nullable session foreign key and event key. A unique session/event/recipient index prevents duplicate session notifications. Existing exchange event uniqueness remains in place.

V8 adds nullable proposal keys and SHA-256 request fingerprints to `learning_sessions`. A unique proposer/key index protects explicit idempotency keys. A proposer/fingerprint index supports identical requests without a key. Existing rows remain valid and receive no inferred keys.

Legacy session participant fields are intentionally nullable. Sessions without the required metadata cannot be edited through the scheduling API. Audit and backfill those records before enabling edits. V7 does not infer attendance, completion or skill direction. Back up the database and pause writes before applying MySQL DDL.

```mermaid
erDiagram
    USERS ||--o{ LEARNING_SESSIONS : proposes
    USERS ||--o{ LEARNING_SESSIONS : teaches
    USERS ||--o{ LEARNING_SESSIONS : learns
    SKILLS ||--o{ LEARNING_SESSIONS : identifies
    EXCHANGE_REQUESTS ||--o{ LEARNING_SESSIONS : contains
    LEARNING_SESSIONS ||--o{ SESSION_RESCHEDULES : retains
    USERS ||--o{ SESSION_RESCHEDULES : proposes
    LEARNING_SESSIONS ||--o{ NOTIFICATIONS : produces
```




## Phase 8 review, notification and safety upgrade

V9 adds session-scoped review fields, notification metadata and preferences, blocking, reports and system announcements. Legacy review rows remain hidden without inferred session eligibility. The migration creates an exchange foreign-key index before removing the old exchange/author unique constraint. This preserves the MySQL foreign key when the old index is dropped.

| Table | Columns and constraints |
|---|---|
| `reviews` | Nullable session and skill foreign keys, reviewer_role, knowledge_rating, communication_rating, punctuality_rating, teaching_rating, moderation_status and version. The session/author pair is unique. Published reviews require valid dimensions and role-specific teaching ratings. Existing author, recipient and exchange foreign keys remain. |
| `review_feedback` | review_id foreign key and category VARCHAR(40). The pair is the primary key. |
| `review_audit` | id, review_id and actor_id foreign keys, action VARCHAR(20), snapshot VARCHAR(2000) and created_at. Indexed by review and creation time. |
| `notifications` | Adds title, resource_type, resource_id, dedupe_key and dismissed_at. Recipient and dedupe key are unique. The inbox index covers recipient, dismissal, read status and creation time. |
| `notification_preferences` | user_id primary and foreign key, five boolean category settings and UTC creation and update timestamps. Missing rows use application defaults. |
| `user_blocks` | id, blocker_id and blocked_id user foreign keys, UTC timestamps and a unique pair. Self-blocks are prohibited. A reverse index supports bidirectional exclusions. |
| `safety_reports` | id, reporter_id user foreign key, target_type, target_id, reason, status and UTC timestamps. A unique reporter/target tuple prevents duplicates. The status/created_at index supports a future moderation queue. |
| `system_announcements` | id, author_id user foreign key, request_key, kind and UTC timestamps. Author and request key are unique. Kinds are limited to predefined announcements. |

Published review aggregation uses recipient/status and skill/status/rating indexes. Existing session and exchange indexes remain in place. The audit and report tables contain sensitive operational data and must be restricted to authorized database access.

```mermaid
erDiagram
    LEARNING_SESSIONS ||--o{ REVIEWS : receives
    SKILLS ||--o{ REVIEWS : identifies
    REVIEWS ||--o{ REVIEW_FEEDBACK : contains
    REVIEWS ||--o{ REVIEW_AUDIT : records
    USERS ||--o| NOTIFICATION_PREFERENCES : configures
    USERS ||--o{ USER_BLOCKS : creates
    USERS ||--o{ SAFETY_REPORTS : submits
    USERS ||--o{ SYSTEM_ANNOUNCEMENTS : publishes
```

Back up and pause writes before applying V9 on MySQL. MySQL DDL can commit independently. If an upgrade fails, inspect the schema and Flyway history and restore the backup before retrying. The V5 legacy timezone instructions remain applicable to installations upgrading from older versions.


## V10 administration

V10 extends `safety_reports` with assigned administrator, investigation and resolution timestamps, notes, decision fields and a version. The existing reporter and target references remain intact. Report status now includes UNDER_REVIEW. A foreign key protects the assigned administrator reference.

V10 extends `system_announcements` with title, message, audience, status, scheduled and expiration times, publication time and a version. Existing predefined announcements are backfilled as published. A scheduling index supports due publication and expiration.

The new `admin_audit_logs` table records an administrator foreign key, action, target type and ID, UTC time, reason, sanitized summary, outcome and optional correlation ID. Indexes support target history, time ordering and actor history. Additional indexes support account status and exchange and session status queries. No existing records are deleted. V1–V9 remain unchanged.

