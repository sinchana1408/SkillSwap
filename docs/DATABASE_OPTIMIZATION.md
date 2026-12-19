# Database optimization

## Measurements

The [benchmark artifacts](../reports/benchmarks/phase11) contain MySQL 8.4.13 read-only EXPLAIN ANALYZE plans and statement statistics. The matching plan uses `idx_user_skills_discovery` and `idx_skill_active_category`, then checks active users by primary key. It materializes and sorts distinct candidates. Repeating that work for small batches was expensive.

The matching service now processes at most 2,048 candidate IDs per batch, retrieves projections in bulk and caches repeated skill and availability calculations within one request. The cache is bounded to 512 entries per calculation type. The top-ranked page is maintained in a bounded priority queue. All eligible candidates are still evaluated for the total and ordering.

The dashboard uses one parameterized UNION ALL query for its counts, with grouped status totals. The existing response keys and date windows are preserved. Measured dashboard statements fell from 29 to 12 per request, including authentication and other request overhead.

## Index review

| Query area | Existing index or constraint |
|---|---|
| Account status and roles | `idx_admin_users_status_created`, user primary key, role foreign key |
| Categories and skill names | normalized-name unique keys, `idx_skill_active_category`, `idx_skills_category` |
| Skill relationships | composite primary key, `idx_user_skills_discovery`, `idx_us_user_direction` |
| Exchange participants and status | sender and receiver status and updated indexes, active-key uniqueness, `idx_admin_exchange_status_created` |
| Session participants and time | `idx_session_teacher_time`, `idx_session_learner_time`, exchange/time index and `idx_admin_session_status_created` |
| Reviews and moderation | session/author uniqueness, `idx_review_recipient_status`, `idx_review_skill_status` |
| Notifications | recipient inbox index and recipient/deduplication uniqueness |
| Reports and blocking | report queue and assignment indexes, unique block pair and reverse target index |
| Administrative audit | time, actor/time and target/time indexes |

The sampled notification and review plans used existing indexes. The dashboard status plan used the existing exchange status/created index. No new performance index was justified by these plans. V11 replaces an exchange notification uniqueness index to support notifying both participants. The sample has few review and notification rows. Recheck plans with realistic distributions and production-like cardinalities before changing indexes.

## Transactions and connections

Spring Boot uses its Hikari pool defaults unless configured through Spring datasource properties. The benchmark observed at most 10 active connections. Matching uses a read-only transaction. Mutations use service transactions, database constraints and ordered pessimistic locks where concurrent state changes require them. Several workflow transactions explicitly use READ COMMITTED. MySQL defaults apply where no isolation level is specified.

The test suite includes competing exchange creation and transitions, session confirmation conflicts, duplicate reviews and report resolution. Monitor pool wait time, lock waits and deadlocks under sustained load before deployment. Review transaction scope and pool sizing against the actual database connection budget.
