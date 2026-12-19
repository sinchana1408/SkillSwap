# Safety and moderation

SkillSwap remains a local portfolio prototype using fictional accounts. Blocking and reporting provide a limited safety foundation. Public deployment remains blocked pending verified moderation, age-appropriate access controls and additional privacy safeguards. Ratings and match scores do not establish trustworthiness or safety.

## Blocking

An authenticated user can block another active user, unblock a user they blocked and list their own blocks. Self-blocking is rejected. Repeated block and unblock requests are safe. A block excludes both users from each other's discovery and recommendations and prevents new exchanges, acceptance of pending exchanges, new session proposals, confirmation and rescheduling. Participants can still read historical records, decline or cancel pending requests and sessions, and confirm completion of an existing session. These actions preserve records and allow participants to close existing commitments. A block does not automatically cancel a reservation. New reviews between blocked participants are prevented. Existing reviews remain subject to their normal withdrawal and moderation rules.

## Reports

An authenticated user can report an active user, a published review by another user, or an exchange they participate in. Reports use a fixed reason list and contain no free text. A unique reporter/target key prevents duplicate reports. The response does not identify the reporter or reveal a report record. There is no ordinary-user report list or feed. Reports are stored for future authorized moderation. No automated action is taken against reported users.

| Operation | Authorization |
|---|---|
| Block or unblock | Authenticated user, own block only |
| List blocks | Authenticated user, own list |
| Report user | Authenticated user, another active user |
| Report review | Authenticated user, published review by another user |
| Report exchange | Exchange participant |
| Review hiding | Active administrator, internal service |
| Publish system announcement | Active administrator |

Review and safety mutations use the existing bounded per-address rate limiter, CSRF protection and bearer authentication. Services enforce ownership. Reports and audit snapshots are not exposed through public DTOs. The application renders structured feedback as text and provides no unrestricted messaging or meeting links.

## Remaining work

Phase 10 should provide authorized moderation queues, review decisions and audit inspection. Deployment requires verified age-appropriate access controls, privacy review, moderation procedures, retention and deletion policies, abuse monitoring and distributed rate limiting. The current single-process controls and structured reports do not establish public deployment readiness.


## Phase 10 moderation

Reports enter an administrative queue. An assigned administrator starts an investigation and records a reasoned resolution or dismissal. Reports never automatically penalize users. Reporter identity is omitted from administrative responses and is never shared with the reported account. Internal notes are restricted to administrators. Review visibility, account suspension and exceptional cancellation use audited transactions.

See [Moderation workflow](MODERATION_WORKFLOW.md), [Administrative authorization](ADMIN_AUTHORIZATION.md) and [Audit logging](AUDIT_LOGGING.md). Public deployment still requires trained moderators, age-appropriate access controls, retention and deletion policies, abuse monitoring and privacy review.

