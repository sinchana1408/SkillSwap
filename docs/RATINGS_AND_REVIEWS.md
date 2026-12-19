# Ratings and reviews

Reviews describe a specific learning session. A participant can submit one review per session, and each participant can review independently. The server derives the recipient from the session. Both completion timestamps and COMPLETED status are required, along with identified participants and skill. Unfinished, cancelled, legacy incomplete and unrelated sessions are ineligible. Blocked pairs cannot submit new reviews.

## Ratings and lifecycle

Every rating is an integer from 1 to 5. Overall, knowledge, communication and punctuality are required. A learner also rates teaching quality. A teacher supplies role-appropriate structured feedback about the learner, and teaching quality must be absent. Up to six predefined feedback categories are accepted. No free-text review is accepted or published.

The author can edit a published review within `app.reviews.edit-hours` (default 48, range 1–720) after creation. The author can withdraw it at any time. Withdrawal is permanent and the original session/reviewer uniqueness remains. Submission, edits, withdrawal and administrator-authorized hiding write audit snapshots in the same transaction. A service for future moderation can hide a published review. There is no moderator dashboard or public moderation endpoint in this phase.

Legacy exchange-only reviews remain hidden. Their session eligibility cannot be safely inferred. The database retains their original records and comments for authorized audit work.

## Aggregates

Public summaries include only PUBLISHED reviews linked to a completed session with both completion timestamps. The summary returns the arithmetic mean of overall and each dimension, the number of reviews in each overall star bucket and the completed session count. Teaching quality averages use non-null learner ratings. An unrated user has a null average and zero reviews. Withdrawal and hiding remove a review from the aggregates immediately. Completed session counts use recorded COMPLETED sessions.

## Authorization

| Action | Allowed |
|---|---|
| Submit | Either participant after dual completion, once per session |
| Read submitted or received | The author or recipient of the corresponding list |
| Edit or withdraw | The author, subject to the edit window for edits |
| Read published reviews or summary | Authenticated users of active, unblocked profiles |
| Hide | Active administrator through the internal moderation service |

Public review DTOs contain a display name, skill and structured ratings, without session identifiers, email, contact details or authentication data. See [matching](MATCHING_ALGORITHM.md) for the reputation formula.

Public profiles and recommendations suppress common contact or location patterns in existing profile text. Profile updates reject those patterns. Private skill notes and learning objectives are omitted from public profiles. Pattern screening has limits and requires further privacy review before deployment.

