# Schema overview

The implemented schema is defined by Flyway migrations in `backend/src/main/resources/db/migration/`. See [Database reference](DATABASE.md) for the ER diagram, columns, relationships, constraints and indexes.

V1 creates the initial tables. V2 adds roles, categories, refresh tokens and auditing columns, updates session statuses and preserves existing data. Hibernate validates the schema on startup. The local profile loads fictional development fixtures from a separate repeatable migration.

Application services must enforce ownership, exchange membership, valid state transitions, session overlap checks and review eligibility when those workflows are implemented.

