# Learning session scheduling

SkillSwap schedules online learning between participants in an accepted exchange. Sessions carry a skill direction, proposer, teacher, learner, title, objectives, UTC start and end, duration, display timezone, status, lifecycle timestamps, independent completion confirmations and an optimistic version. The skill name is retained as a snapshot. The service validates every mutation and writes notifications in the same transaction.

## Architecture and transitions

The session controller accepts validated DTOs. `SessionService` owns authorization, transactions, conflict checks and notifications. `SessionTransitionPolicy` centralizes allowed actions. `SchedulingAvailability` expands the existing weekly availability into absolute intervals. Repositories query participant schedules and persist session and rescheduling history. The React screens use these APIs and render text as React text nodes.

```mermaid
stateDiagram-v2
    [*] --> PROPOSED
    PROPOSED --> CONFIRMED: Other participant confirms
    PROPOSED --> DECLINED: Other participant declines
    PROPOSED --> CANCELLED: Proposer cancels
    CONFIRMED --> PROPOSED: Propose replacement
    PROPOSED --> CONFIRMED: Replacement accepted, declined or withdrawn
    CONFIRMED --> CANCELLED: Either participant cancels
    PROPOSED --> CANCELLED: Cancel reserved session
    CONFIRMED --> COMPLETED: Both confirm after end
    DECLINED --> [*]
    CANCELLED --> [*]
    COMPLETED --> [*]
```

During a replacement proposal the session has PROPOSED status and retains its confirmed start and end. A separate pending reschedule stores the candidate and the previous schedule. Acceptance revalidates and replaces the reservation atomically. Decline or proposer withdrawal restores CONFIRMED with the original time. The other participant can cancel the entire reserved session. Previous replacement decisions remain in history. Terminal sessions cannot be reopened.

## Availability and time

Each participant's weekly intervals are interpreted in their profile's IANA timezone. Expansion covers the requested UTC window across local dates, merges adjacent intervals and intersects both users' intervals. Candidate starts are aligned to the configured UTC step and must fit completely within the overlap. Past starts and reserved sessions are excluded. The API returns shared candidates only, without the other participant's weekly schedule.

The default horizon is 30 days, duration limits are 15–120 minutes and slot spacing is 15 minutes. Configure `SCHEDULING_HORIZON_DAYS`, `SCHEDULING_MIN_MINUTES`, `SCHEDULING_MAX_MINUTES` and `SCHEDULING_STEP_MINUTES`. A proposal can use a time inside the horizon that passes the same server-side availability checks.

Nonexistent local boundaries during daylight saving gaps are skipped when expanding recurring intervals. Ambiguous recurring boundaries use the earlier offset. A manually submitted nonexistent time is rejected. An ambiguous submitted time requires an explicit valid offset. Duration is elapsed time on the UTC timeline. API timestamps are UTC instants, with the selected display timezone supplied separately.

When either user has no weekly intervals, the response marks availability unknown and returns no shared slots. The proposer and the confirming participant must each acknowledge the uncertainty. Known availability is still checked for the participant who has supplied it.

## Conflicts and concurrency

Reservations conflict when `existingStart < proposedEnd AND existingEnd > proposedStart`. Adjacent sessions are allowed. A confirmed session remains reserved while a replacement is pending. New proposals can overlap each other. Proposal, confirmation and rescheduling recheck reservations and availability.

Scheduling writes run in a transaction at READ COMMITTED. The service locks the exchange, then both user rows in ascending ID order, then the session when present. The user locks serialize competing changes even across different exchanges. Weekly availability edits also lock the user. The session version provides additional protection against stale updates. Notifications have unique per-session event keys and are committed with the transition.

The browser supplies a UUID idempotency key for each proposal form. Retries reuse that key and return the existing session. Reusing a key for different content returns 409. Clients without a key receive the same session for identical proposal content. The proposal fingerprint and key persist across restarts.

## Completion

After the scheduled end, each participant independently confirms a session. The second confirmation marks it COMPLETED, records the timestamp and sends persistent notifications. Repeating a confirmation leaves the original timestamp unchanged.

An accepted exchange can complete only after at least one completed session for each teacher-to-learner direction, with no PROPOSED or CONFIRMED sessions remaining. Both participants must confirm exchange completion. A new proposal or reschedule clears prior exchange confirmations. Exchange cancellation cancels unfinished sessions in the same transaction and preserves completed history. Ratings and reviews remain a later phase.

## Authorization

| Operation | Authorized actor |
|---|---|
| List, read, inspect shared slots | Exchange participant |
| Propose | Either active exchange participant for the exchange's skill direction |
| Confirm or decline | Participant other than the proposal's proposer |
| Cancel initial proposal | Proposer |
| Cancel confirmed session | Either participant |
| Propose replacement | Either participant in a confirmed session |
| Confirm session or exchange completion | Each participant independently |

Unrelated users receive 404 for private session and exchange resources. Invalid transitions and scheduling conflicts return 409. Invalid input returns 400. The existing authentication, CSRF, CORS and mutation rate limits remain in force. Clients cannot assign ownership or status through DTOs. See [API](API.md) for routes.

## Privacy and deployment

This is a local portfolio prototype using fictional accounts and online sessions. There are no location, phone, private contact, meeting-link, messaging or conferencing fields. Session descriptions, exchange introductions and cancellation reasons reject common contact, address and meeting-location patterns. Recognized patterns in older exchange text are omitted from API responses. Free-text screening is incomplete and requires moderation before public use.

Blocking and reporting, moderation, age-appropriate access controls and further privacy safeguards are mandatory deployment work before public access. Shared slot results necessarily reveal some availability. Rate limiting is currently per application instance.

Legacy sessions with incomplete participant metadata remain readable by their exchange participants and cannot be edited until an audited migration supplies the missing metadata. No historical attendance or completion is inferred.
