# Exchange management

## Architecture

The authenticated exchange controller delegates to `ExchangeService`. The service obtains the actor from the JWT subject, validates reciprocal catalog assignments, locks rows and writes notifications in the same transaction. `ExchangeTransitionPolicy` owns transition authorization. Repositories perform participant-scoped queries and batch relationship lookups. DTOs and `DomainMapper` expose safe participant summaries and immutable skill-name snapshots.

## Creation rules

Only mutual pairs qualify. The sender teaches the offered skill and wants to learn the requested skill. The receiver teaches the requested skill and wants to learn the offered skill. Both accounts, catalog skills and categories must be active. Users cannot request themselves. Introduction is optional and limited to 1,000 characters. The server rejects unknown request properties, including sender and status. A receiver and two catalog skill IDs identify the requested pair.

## Lifecycle and authorization

```mermaid
stateDiagram-v2
    [*] --> PENDING
    PENDING --> ACCEPTED: receiver
    PENDING --> REJECTED: receiver
    PENDING --> CANCELLED: sender
    ACCEPTED --> CANCELLED: either participant
    ACCEPTED --> COMPLETED: Both confirm after session requirements
```

| Operation | Sender | Receiver | Other users |
|---|---|---|---|
| Read request | Yes | Yes | 404 |
| Accept pending | 403 | Yes | 404 |
| Reject pending | 403 | Yes | 404 |
| Cancel pending | Yes | 403 | 404 |
| Cancel accepted | Yes | Yes | 404 |
| Complete or reopen | 409 | 409 | 404 |

Terminal records remain visible to participants. Acceptance revalidates both accounts and reciprocal skills. Cancellation accepts an optional reason up to 500 characters. Completion requires a completed session in each direction, no unresolved sessions and independent confirmation by both participants. See [session scheduling](SESSION_SCHEDULING.md). Invalid transitions return 409. Missing resources return 404.

## Transactions and concurrency

Creation locks both user rows in ascending ID order, the same locks used for skill edits. The canonical active key contains the lower and higher participant IDs and their respective skill IDs. The nullable unique index prevents equivalent pending or accepted requests in either direction. Terminal transitions clear the key, permitting a new request while preserving history. Distinct skill pairs can coexist.

Transitions lock the exchange row before checking its current status and use the existing optimistic version as an additional safeguard. Acceptance also locks both participants before revalidation. Notifications are written in the same transaction. A unique exchange/event index prevents duplicate event notifications. Retries after a successful transition receive 409 and produce no additional notification. Database conflicts are returned as problem details.

## API

All routes require a bearer token. Unsafe requests use the existing security configuration. Cookie-based authentication operations require the CSRF token. The frontend supplies the CSRF header for mutations. See [API.md](API.md) for parameters and response codes.

| Method | Path | Purpose |
|---|---|---|
| POST | /api/exchanges | Create a mutual request |
| GET | /api/exchanges | All participant requests |
| GET | /api/exchanges/incoming | Received requests |
| GET | /api/exchanges/outgoing | Sent requests |
| GET | /api/exchanges/active | Accepted exchanges |
| GET | /api/exchanges/history | Rejected, cancelled and completed records |
| GET | /api/exchanges/{id} | Participant detail |
| PATCH | /api/exchanges/{id}/accept | Receiver accepts |
| PATCH | /api/exchanges/{id}/reject | Receiver rejects |
| PATCH | /api/exchanges/{id}/cancel | Authorized participant cancels |
| PATCH | /api/exchanges/{id}/complete | Participant confirms exchange completion |
| GET | /api/exchanges/statistics | Counts and recent activity |
| GET | /api/exchanges/relationships | Batch active pair statuses |
| GET | /api/notifications | Recipient notification list |
| GET | /api/notifications/{id} | Recipient notification detail |

## Matching and notifications

The recommendation formula is unchanged. Mutual cards offer a pair selector based on the matched teaching and learning skills. A single batched relationship request supplies pending and accepted statuses for the visible page. One-way cards explain the reciprocal requirement. Submission always revalidates on the server.

Creation notifies the receiver. Acceptance and rejection notify the sender. Cancellation notifies the other participant. Notification reads are recipient scoped. Notifications contain fixed text and a linkable exchange ID. The full notification center remains planned for Phase 8.

## Privacy, moderation and limitations

Responses exclude email, contact details, authentication data and exact meeting locations from structured profile fields. User messages render as React text. The interface asks users to keep contact details and meeting locations out of messages. Free text has no automated moderation. Before public deployment, define moderation and abuse-reporting procedures, retention and deletion policies, privacy notices, and operational review of rate limits. Exchange mutation limits are per source IP and application instance. Deployments behind proxies need trusted proxy configuration and a shared limiter for multiple instances. Set `EXCHANGE_REQUESTS_PER_MINUTE` to adjust the mutation limit.

The existing 10,000-user matching benchmark took approximately 2.4 seconds per local H2 request. Query-plan tuning and representative MySQL load testing remain Phase 11 work. Session scheduling and completion are documented in [session scheduling](SESSION_SCHEDULING.md).

