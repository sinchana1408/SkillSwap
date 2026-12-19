# Administration

The administration workspace is available at `/admin` to active administrators. The React route checks the role for navigation. Every administrative API also requires the ADMIN role on the server. Services own mutations and transactions. Read-only lists use explicit column projections and allowlisted sort expressions.

## Workspace

Overview combines current account and catalog totals with activity in a UTC date window. Users provides limited account details and moderation history. Categories and Skills support creation, editing and deactivation. Exchanges and Learning Sessions show limited operational records. Reviews, Reports, Announcements and Audit Logs provide the moderation workflows. Admin Settings links to personal security and appearance settings.

## Catalog policy

Names are trimmed, internal whitespace is collapsed and normalized names remain globally unique. A deactivated category hides its skills from discovery and new assignments. A deactivated skill also disappears from discovery and recommendations. Existing user-skill records, exchange snapshots, sessions and reviews remain intact. New exchange requests and pending acceptance require active skills. Existing accepted exchanges can continue using their recorded skills.

## Account suspension

Suspension and refresh-token revocation occur in one transaction. Account status and token version are checked on every authenticated request. Suspended users cannot sign in, refresh, discover or participate in new exchanges or session proposals. Reactivation requires a fresh login. Administrators cannot suspend themselves or the last active administrator.

Pending exchanges and upcoming sessions are retained. The active counterpart can cancel them under the existing rules. An administrator can separately cancel an eligible pending exchange or upcoming session with an audited reason. Historical records are retained. Suspension sends a fixed in-app notice that becomes accessible after reactivation.

## Announcements

Create and edit drafts, then publish immediately or schedule publication in UTC. Audiences are all active accounts, users or administrators. Only accounts that opted into announcements receive notifications. A unique notification event key prevents duplicates. Expiration archives the announcement. Already delivered inbox messages remain subject to normal dismissal. Publication and scheduling use the same database transaction and a locked announcement row.

