# Privacy and deployment requirements

SkillSwap remains a local portfolio prototype with fictional accounts. Public deployment is outside Phase 11.

## Current safeguards

- Public profiles omit email addresses, authentication data and detailed weekly schedules.
- Match explanations expose limited overlap information. Private schedules remain restricted to their owner.
- Report responses omit reporter identities. Moderation endpoints require an administrator and record audit events.
- Blocks exclude users from discovery and new interactions. Historical records remain available to authorized participants.
- Suspended accounts lose active access and refresh sessions. Hidden reviews are excluded from published rating aggregates.
- Coordination text checks reject detected contact details, meeting locations and links. Detection is heuristic and requires human moderation.
- Public profile biographies and display names can be published without human premoderation. Pattern screening rejects or hides some contact details. Establish a moderation and reporting policy for all public free text before any public launch.
- Password hashes and refresh-token hashes remain server-side. Access tokens are held in frontend memory.

## Required before any public launch

Define a data inventory, purpose and retention period for accounts, profile data, availability, sessions, reviews, reports, notifications, token records and audit logs. The current application retains historical records and has no complete account erasure workflow. Establish deletion and anonymization procedures, including backups, legal holds and report confidentiality. Review applicable privacy obligations with qualified counsel.

Provide age-appropriate access controls, age assurance and safeguarding procedures. Establish moderation policies, trained staff, escalation coverage, appeals and abuse response. Assess risks from user-generated text and prevent unsafe contact exchange. The current prototype has no unrestricted messaging, external meeting links or physical meeting coordination.

Use verified TLS, Secure cookies, explicit allowed origins, secret management, least-privilege database accounts and protected backups. Establish monitoring, alerting, recovery testing and incident response. Use distributed abuse controls and trusted proxy configuration for multiple instances. Resolve outstanding dependency advisories and commission independent security and accessibility reviews.

Phase 12 prepares local deployment files and verifies native MySQL recovery. Docker Compose execution, production TLS, public moderation, age controls and retention automation remain unverified or unimplemented. Public deployment is unauthorized. The [deployment readiness matrix](DEPLOYMENT_READINESS.md) tracks each requirement and the remaining release gates.
