# Verified database relationships

Generated from the isolated MySQL 8.4 schema metadata. Columns shown are primary and foreign keys. The complete column and index inventory is in the [schema evidence](../reports/phase13-evidence/mysql-schema.json).

```mermaid
erDiagram
  ADMIN_AUDIT_LOGS {
    bigint id PK
    bigint admin_id FK
  }
  CATEGORIES {
    bigint id PK
  }
  EXCHANGE_REQUESTS {
    bigint id PK
    bigint sender_id FK
    bigint receiver_id FK
    bigint offered_skill_id FK
    bigint requested_skill_id FK
  }
  FLYWAY_SCHEMA_HISTORY {
    int installed_rank PK
  }
  LEARNING_SESSIONS {
    bigint id PK
    bigint exchange_id FK
    bigint proposer_id FK
    bigint teacher_id FK
    bigint learner_id FK
    bigint skill_id FK
  }
  NOTIFICATION_PREFERENCES {
    bigint user_id PK, FK
  }
  NOTIFICATIONS {
    bigint id PK
    bigint user_id FK
    bigint exchange_id FK
    bigint session_id FK
  }
  REFRESH_TOKENS {
    bigint id PK
    bigint user_id FK
  }
  REVIEW_AUDIT {
    bigint id PK
    bigint review_id FK
    bigint actor_id FK
  }
  REVIEW_FEEDBACK {
    bigint review_id PK, FK
    varchar_40 category PK
  }
  REVIEWS {
    bigint id PK
    bigint exchange_id FK
    bigint author_id FK
    bigint recipient_id FK
    bigint session_id FK
    bigint skill_id FK
  }
  ROLES {
    varchar_20 name PK
  }
  SAFETY_REPORTS {
    bigint id PK
    bigint reporter_id FK
    bigint assigned_admin_id FK
  }
  SESSION_RESCHEDULES {
    bigint id PK
    bigint session_id FK
    bigint proposer_id FK
  }
  SKILLS {
    bigint id PK
    bigint category_id FK
  }
  SYSTEM_ANNOUNCEMENTS {
    bigint id PK
    bigint author_id FK
  }
  USER_BLOCKS {
    bigint id PK
    bigint blocker_id FK
    bigint blocked_id FK
  }
  USER_LANGUAGES {
    bigint user_id PK, FK
    varchar_35 language_code PK
  }
  USER_SKILLS {
    bigint user_id PK, FK
    bigint skill_id PK, FK
    varchar_10 direction PK
  }
  USERS {
    bigint id PK
    varchar_20 role FK
  }
  WEEKLY_AVAILABILITY {
    bigint id PK
    bigint user_id FK
  }
  USERS ||--o{ ADMIN_AUDIT_LOGS : "fk_admin_audit_actor"
  SKILLS ||--o{ EXCHANGE_REQUESTS : "fk_er_offered"
  USERS ||--o{ EXCHANGE_REQUESTS : "fk_er_receiver"
  SKILLS ||--o{ EXCHANGE_REQUESTS : "fk_er_requested"
  USERS ||--o{ EXCHANGE_REQUESTS : "fk_er_sender"
  EXCHANGE_REQUESTS ||--o{ LEARNING_SESSIONS : "fk_session_exchange"
  USERS |o--o{ LEARNING_SESSIONS : "fk_session_learner"
  USERS |o--o{ LEARNING_SESSIONS : "fk_session_proposer"
  SKILLS |o--o{ LEARNING_SESSIONS : "fk_session_skill"
  USERS |o--o{ LEARNING_SESSIONS : "fk_session_teacher"
  USERS ||--o| NOTIFICATION_PREFERENCES : "fk_preferences_user"
  EXCHANGE_REQUESTS |o--o{ NOTIFICATIONS : "fk_notification_exchange"
  LEARNING_SESSIONS |o--o{ NOTIFICATIONS : "fk_notification_session"
  USERS ||--o{ NOTIFICATIONS : "fk_notification_user"
  USERS ||--o{ REFRESH_TOKENS : "fk_refresh_user"
  USERS ||--o{ REVIEW_AUDIT : "fk_audit_actor"
  REVIEWS ||--o{ REVIEW_AUDIT : "fk_audit_review"
  REVIEWS ||--o{ REVIEW_FEEDBACK : "fk_feedback_review"
  USERS ||--o{ REVIEWS : "fk_review_author"
  EXCHANGE_REQUESTS ||--o{ REVIEWS : "fk_review_exchange"
  USERS ||--o{ REVIEWS : "fk_review_recipient"
  LEARNING_SESSIONS |o--o{ REVIEWS : "fk_review_session"
  SKILLS |o--o{ REVIEWS : "fk_review_skill"
  USERS |o--o{ SAFETY_REPORTS : "fk_report_admin"
  USERS ||--o{ SAFETY_REPORTS : "fk_reporter"
  USERS ||--o{ SESSION_RESCHEDULES : "fk_reschedule_proposer"
  LEARNING_SESSIONS ||--o{ SESSION_RESCHEDULES : "fk_reschedule_session"
  CATEGORIES ||--o{ SKILLS : "fk_skill_category"
  USERS ||--o{ SYSTEM_ANNOUNCEMENTS : "fk_announcement_author"
  USERS ||--o{ USER_BLOCKS : "fk_blocked"
  USERS ||--o{ USER_BLOCKS : "fk_blocker"
  USERS ||--o{ USER_LANGUAGES : "fk_language_user"
  SKILLS ||--o{ USER_SKILLS : "fk_us_skill"
  USERS ||--o{ USER_SKILLS : "fk_us_user"
  ROLES ||--o{ USERS : "fk_users_role"
  USERS ||--o{ WEEKLY_AVAILABILITY : "fk_availability_user"
```
