# API contract

## Phase 11 operational behavior

Responses include a generated `X-Correlation-ID` for log and audit correlation. A rate-limited request returns HTTP 429 with `Retry-After` and `retryAfterSeconds` in the problem response. Matching, user search and administrative analytics share a per-address read limit configured by `READ_REQUESTS_PER_MINUTE`.

OpenAPI and Swagger are disabled by default and enabled in the local, test and Docker-local profiles. The [security audit](SECURITY_AUDIT.md) lists authorization requirements for all routes.

The public status endpoint remains `GET /api/v1/system/status`. Authentication routes use `/api`. Swagger UI is at `/swagger-ui.html`.

Minimal health responses are available at `GET /actuator/health/liveness` and `GET /actuator/health/readiness`. Readiness includes database connectivity. The local Nginx proxy restricts actuator routes to the container network. Its `/healthz` endpoint checks frontend availability.

The local Docker proxy serves Swagger at `/swagger-ui/index.html` and the generated contract at `/v3/api-docs` when enabled. OpenAPI derives request and response schemas from the controller DTOs and documents success statuses and problem responses. Mutating requests require the `X-XSRF-TOKEN` header from the CSRF cookie. Administrative routes require an active ADMIN role in addition to bearer authentication.

## Authentication and profile

| Method and path | Access | Request | Success |
|---|---|---|---|
| GET `/api/auth/csrf` | Public | None | 204 and XSRF-TOKEN cookie |
| POST `/api/auth/register` | Public, CSRF | fullName, username, email, password, confirmPassword | 201 account profile |
| POST `/api/auth/login` | Public, CSRF | email, password | 200 accessToken, expiresAt, user and HttpOnly refresh cookie |
| POST `/api/auth/refresh` | Refresh cookie, CSRF | None | 200 new access token and rotated cookie |
| POST `/api/auth/logout` | Bearer, CSRF | None | 204, revokes current refresh family |
| GET `/api/users/me` | Bearer | None | 200 own account profile |
| PUT `/api/users/me` | Bearer, CSRF | displayName, bio, timezone | 200 updated profile |
| PUT `/api/users/me/password` | Bearer, CSRF | currentPassword, newPassword, confirmPassword | 204, revokes all sessions |
| GET `/api/admin/status` | ADMIN bearer | None | 200 authorization probe |

For unsafe methods, obtain the CSRF cookie first and send its value in `X-XSRF-TOKEN`. Include credentials on refresh and logout requests. Access tokens use `Authorization: Bearer <token>`. Registration rejects unknown fields, including roles.

Errors use problem details. Invalid input returns 400, failed authentication 401, CSRF or authorization failures 403, duplicates 409 and rate limits 429. Authentication errors are generic. See [AUTHENTICATION.md](AUTHENTICATION.md) for lifecycle and configuration.

## Phase 4 profile and skill APIs

All routes require a bearer token. Mutations also require CSRF protection. Errors use problem details. Private profile responses use no-store.

| Method and path | Purpose |
|---|---|
| GET, PUT /api/users/me | Read or update the current profile |
| GET /api/users/search | Search active public profiles |
| GET /api/users/{userId} | Read a privacy-limited public profile |
| GET /api/categories, /api/categories/{id} | Browse active categories |
| GET /api/skills, /api/skills/{id} | Search or read active catalog skills |
| GET, POST /api/users/me/skills | List or assign skills |
| PUT, DELETE /api/users/me/skills/{id} | Edit or remove an owned assignment |
| GET, POST /api/users/me/availability | List or add weekly intervals |
| PUT, DELETE /api/users/me/availability/{id} | Edit or remove an owned interval |

Catalog search accepts q, categoryId, page, size, sort and direction. Assignment listing accepts type TEACH or LEARN. Discovery filters and sorting are described in [USER_DISCOVERY.md](USER_DISCOVERY.md). Profile updates accept displayName, bio, timezone, username, languages and preferredLearningMode. Assignment requests use skillId, type, currentProficiency and the direction-specific fields described in [SKILL_MANAGEMENT.md](SKILL_MANAGEMENT.md). Availability requests use dayOfWeek, startTime and endTime.

## Phase 5 recommendations

Both endpoints require a bearer token. They return privacy-limited candidate data and shared availability only.

| Method and path | Result |
|---|---|
| GET /api/matches | Paginated globally ranked recommendations |
| GET /api/matches/{userId} | One eligible candidate with the score explanation, or 404 |

List parameters include `page` (0–1000), `size` (1–100), `minScore` (0–100), `matchType` (MUTUAL_MATCH, ONE_WAY_MATCH or NO_MATCH), `categoryId`, `skillId` and `learningMode`. Skill and category filters apply to the same relevant assignment. ONLINE and IN_PERSON include candidates who select BOTH. NO_MATCH returns an empty page. Results contain normalized components, active weights, the rounded score, matched skills and up to five shared UTC intervals. See [the algorithm](MATCHING_ALGORITHM.md) for ordering and scoring rules.

## Phase 6 exchanges

All routes require a bearer token. Participant details and notifications return 404 to other users.

| Method and path | Result |
|---|---|
| POST /api/exchanges | Create a mutual request, 201 with Location |
| GET /api/exchanges | All own requests |
| GET /api/exchanges/incoming | Received requests |
| GET /api/exchanges/outgoing | Sent requests |
| GET /api/exchanges/active | Accepted exchanges |
| GET /api/exchanges/history | Terminal requests |
| GET /api/exchanges/{id} | Participant detail |
| PATCH /api/exchanges/{id}/accept | Receiver accepts |
| PATCH /api/exchanges/{id}/reject | Receiver rejects |
| PATCH /api/exchanges/{id}/cancel | Authorized participant cancels |
| GET /api/exchanges/statistics | Pending counts, accepted count and recent activity |
| GET /api/exchanges/relationships | Active pair statuses for `userIds` |
| GET /api/notifications | Recipient's paginated notifications |
| GET /api/notifications/{id} | Recipient's notification detail |

Creation accepts `receiverId`, `offeredSkillId`, `requestedSkillId` and optional `introduction` (1,000 characters). Cancellation accepts an optional `reason` (500 characters). The server derives the sender from the bearer token. Lists accept `page`, `size` (1–100), `q` (participant display name or skill), `sort` (createdAt or updatedAt) and `direction` (ASC or DESC). Status filtering applies to all, incoming, outgoing and history lists. Notifications accept page and size. Relationship lookup accepts up to 100 comma-separated user IDs.

Invalid input returns 400, missing authentication 401, disallowed participant actions 403, inaccessible resources 404 and duplicate or invalid transitions 409. See [exchange management](EXCHANGE_MANAGEMENT.md) for the authorization matrix and lifecycle.

## Phase 7 learning sessions

All routes require a bearer token. Mutations retain CSRF protection. Private session resources are visible only to exchange participants. OpenAPI describes the request and response DTOs.

| Method and path | Purpose |
|---|---|
| POST /api/sessions | Propose an online session, returns 201 and Location |
| GET /api/sessions | List own sessions |
| GET /api/sessions/upcoming | List upcoming reserved sessions |
| GET /api/sessions/history | List terminal sessions |
| GET /api/sessions/statistics | Read dashboard counts and recent activity |
| GET /api/sessions/{id} | Read session and rescheduling history |
| GET /api/exchanges/{id}/sessions | List sessions for an exchange |
| GET /api/exchanges/{id}/available-slots | Find shared slots |
| PATCH /api/sessions/{id}/confirm | Confirm a proposal or replacement |
| PATCH /api/sessions/{id}/decline | Decline a proposal or replacement |
| PATCH /api/sessions/{id}/cancel | Cancel a session or withdraw a replacement |
| PATCH /api/sessions/{id}/reschedule | Propose a replacement time |
| PATCH /api/sessions/{id}/complete | Independently confirm completion |
| PATCH /api/exchanges/{id}/complete | Independently confirm exchange completion |

Proposal fields are `exchangeId`, `teacherId`, `learnerId`, `skillId`, `title`, `objectives`, `localStart`, `offset`, `timezone`, `durationMinutes` and `acknowledgeUnknownAvailability`. Rescheduling accepts the time fields. Use an ISO local datetime and an IANA timezone. An offset such as `+01:00` is required for ambiguous local times. Confirmation accepts `acknowledgeUnknownAvailability` when needed. Cancellation accepts an optional `reason` of up to 500 characters.

Proposal clients should send a UUID in `Idempotency-Key` and reuse it for retries of the same request. A replay returns the existing session and creates no additional notification. Reusing a key with different content returns 409. Without a key, identical proposal content from the same proposer is deduplicated.

Session lists accept `page`, `size` (1–100), `sort` (startsAt, createdAt or updatedAt), `direction` (ASC or DESC), `exchangeId`, `from` and `to` as UTC instants. The all and history lists also accept `status`. Date filters select sessions overlapping the requested interval. The exchange session list accepts page and size.

Shared slots accept `durationMinutes`, `timezone` and an optional `excludeSessionId` for a replacement in the same exchange. The response includes `availabilityKnown`, the search window and candidate slots. Missing availability requires explicit acknowledgements from both participants. Conflicts and invalid transitions return 409. See [session scheduling](SESSION_SCHEDULING.md) for the lifecycle and authorization rules.


## Phase 8 reviews, notifications and safety

All endpoints require a bearer token. Unsafe browser requests also use the existing CSRF cookie and header. Inaccessible resources return 404, invalid input 400 and conflicting review state 409.

| Method and path | Purpose |
|---|---|
| POST /api/reviews | Submit a review for a completed session |
| GET /api/reviews/eligible-sessions | List sessions awaiting your review |
| GET /api/reviews/me/received | List reviews received |
| GET /api/reviews/me/submitted | List your submitted reviews |
| PUT /api/reviews/{id} | Edit your published review within the edit window |
| DELETE /api/reviews/{id} | Withdraw your review |
| GET /api/users/{userId}/reviews | List published structured reviews |
| GET /api/users/{userId}/rating-summary | Read eligible rating and session aggregates |
| GET /api/notifications | List your inbox |
| GET /api/notifications/unread-count | Read your unread count |
| PATCH /api/notifications/{id}/read | Mark one owned notification read |
| PATCH /api/notifications/read-all | Mark all owned notifications read |
| DELETE /api/notifications/{id} | Dismiss an owned notification |
| GET, PUT /api/users/me/notification-preferences | Read or update notification preferences |
| GET /api/users/me/blocked-users | List your blocks |
| POST, DELETE /api/users/{userId}/block | Block or unblock a user |
| POST /api/reports | Submit a confidential structured report |
| POST /api/admin/announcements | Publish a predefined announcement as an administrator |

Review submission and editing accept `sessionId`, integer `overall`, `knowledge`, `communication`, `punctuality`, nullable `teaching` and a `feedback` array of role-specific enum values. Only learners provide teaching quality. The server derives the recipient. Received, submitted and public review lists accept `rating` and `skillId`. Review lists accept `page`, `size`, `sort` and `direction` where supported. Allowed sort fields are createdAt, updatedAt and rating.

Inbox filters are `type` and `read` with `page` and `size`. Preferences contain boolean fields exchanges, sessions, reminders, reviews and announcements. Reports accept `target` (USER, REVIEW or EXCHANGE), `targetId` and `reason` (HARASSMENT, SPAM, PERSONAL_INFORMATION, INAPPROPRIATE_CONTENT or OTHER). A successful report returns 202 with no report details. Announcement requests contain a UUID `requestKey` and `kind` (MAINTENANCE_NOTICE or FEATURE_UPDATE). Repeating a key for the same kind returns the existing ID.

See [reviews](RATINGS_AND_REVIEWS.md), [notifications](NOTIFICATIONS.md) and [safety](SAFETY_AND_MODERATION.md) for authorization and behavior.


## Phase 10 administrative API

Every route below requires an active ADMIN. Mutations also require the CSRF cookie and header. Lists return the standard page response and accept `page`, `size`, `sort` and `direction` with allowlisted sort fields. Date filters use inclusive `from` and exclusive `until` UTC dates.

| Method | Route | Purpose |
|---|---|---|
| GET | `/api/admin/dashboard` | Current totals and activity |
| GET | `/api/admin/analytics/{registrations,exchanges,sessions,skills,reviews}` | Aggregate series |
| GET | `/api/admin/users`, `/api/admin/users/{id}` | Limited accounts |
| PATCH | `/api/admin/users/{id}/suspend` | Suspend with a reason |
| PATCH | `/api/admin/users/{id}/reactivate` | Reactivate |
| GET, POST | `/api/admin/categories`, `/api/admin/skills` | List or create catalog entries |
| PUT | `/api/admin/categories/{id}`, `/api/admin/skills/{id}` | Edit catalog entries |
| PATCH | `/api/admin/categories/{id}/status`, `/api/admin/skills/{id}/status` | Set active status |
| GET | `/api/admin/exchanges`, `/api/admin/sessions` | Limited monitoring |
| PATCH | `/api/admin/exchanges/{id}/cancel`, `/api/admin/sessions/{id}/cancel` | Exceptional cancellation with reason |
| GET | `/api/admin/reports`, `/api/admin/reports/{id}` | Confidential queue and detail |
| PATCH | `/api/admin/reports/{id}/{assign,start-review,notes,resolve,dismiss}` | Report workflow |
| GET | `/api/admin/reviews`, `/api/admin/reviews/{id}` | Review queue and restricted detail |
| PATCH | `/api/admin/reviews/{id}/{approve,hide,restore}` | Moderate with reason |
| GET, POST | `/api/admin/announcements` | List or create draft |
| PUT | `/api/admin/announcements/{id}` | Edit draft |
| PATCH | `/api/admin/announcements/{id}/{publish,archive}` | Publish, schedule or archive |
| GET | `/api/admin/audit-logs` | Read append-only audit history |

Dashboard and analytics accept `preset=7|30|90` or a custom date window. User lists accept `q`, `status=ACTIVE|INACTIVE` and `role`. Catalog lists accept `q`, `status` and skills accept `category`. Monitoring accepts `status`, `skill` and dates. Reports accept `type`, `reason`, `status` and dates. Reviews accept `status=REPORTED|PUBLISHED|HIDDEN|WITHDRAWN`. Audit logs accept `targetType` and `targetId`.

Catalog requests contain `name`, `description` and, for skills, `categoryId`. Status requests contain `active`. Moderation requests contain `reason`, report resolution adds `action`, assignment uses `adminId`, and notes use `notes`. Announcement drafts contain `title`, `message`, `audience` and optional UTC `scheduledAt` and `expiresAt`. The earlier predefined announcement request remains supported.

See [Moderation workflow](MODERATION_WORKFLOW.md) and [Analytics](PLATFORM_ANALYTICS.md) for lifecycle and date semantics. OpenAPI describes the individual routes.

