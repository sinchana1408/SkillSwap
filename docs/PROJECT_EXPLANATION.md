# Explaining SkillSwap

## 30 seconds

SkillSwap is a local peer-learning platform where people exchange skills. A Spring Boot API manages profiles, recommendations, requests and sessions, while a React interface makes the workflows accessible. Recommendations use transparent weighted rules that users can inspect.

## One minute

People often know a skill they can teach and want to learn another. SkillSwap lets them select skills, set availability and find complementary peers. The application explains each recommendation using two skill directions, availability, proficiency and reputation. Participants exchange requests, confirm online sessions and leave structured reviews. Spring Security protects the REST API with JWTs and rotating refresh tokens. MySQL stores the data through Flyway migrations and JPA. An administrative workspace supports moderation and audit history. The project is verified locally and public deployment remains blocked.

## Two minutes

The frontend uses React, Vite, Tailwind and Axios. The API follows controller, service and repository layers. Services enforce authorization and manage transactions. Flyway owns schema changes, while Hibernate validates the schema. H2 supports fast automated tests, and isolated MySQL runs check the real database behavior.

The matching service scans eligible candidates in batches. Forward and reverse skill coverage contribute 35% each, availability, proficiency and reputation 10% each. Mutual matches rank first. The response explains the component scores and returns limited shared availability. Blocked and inactive accounts are excluded.

After a request is accepted, participants can propose and confirm online sessions. The service checks conflicts under ordered user locks and keeps rescheduling history. Both participants confirm completion before reviews become eligible. Moderators can hide reviews and investigate confidential reports. Their actions are recorded in the audit log.

## Five-minute technical explanation

Start with the system boundary. The browser communicates with a Spring Boot REST API. Controllers validate request DTOs and delegate to services. Repositories use Spring Data JPA and targeted queries. MySQL stores normalized users, catalog items, skill assignments, availability, exchanges and sessions. Flyway migrations are versioned and Hibernate runs in validation mode. H2 supports fast automated tests, and isolated MySQL runs check the real database behavior.

Authentication begins with BCrypt password verification. The server issues a short-lived signed JWT and an HttpOnly refresh cookie. Refresh tokens are stored as hashes and rotate on use. Reusing a revoked token revokes its family. The JWT validator checks issuer, audience, expiry, account status, role and token version. CSRF cookies and headers protect mutations. Password changes and suspension invalidate existing sessions.

The recommendation service retrieves relevant active candidates in batches, excludes blocked users and scores each candidate with a deterministic formula. It retains the best results in a bounded heap before applying the requested page. Sorting prioritizes mutual matches, then score, relevant skill count, rating and ID. The result includes component explanations. Missing availability and reputation use neutral priors.

Scheduling converts local weekly availability through IANA timezone rules. Participant locks serialize competing confirmations and reschedules. A replacement preserves the original reservation until approved. Completion and review eligibility are checked from persisted participant records. Hidden reviews do not contribute to published aggregates.

The administrative workspace provides account controls, catalog management, moderation, announcements, analytics and audit history. Server-side authorization protects each action. The local benchmark measured a 10,000-candidate mean of 322.23 ms after batching, compared with 1,434.58 ms before. SQL statements fell from about 406 to 40 per request. These synthetic measurements depend on the machine and workload.

Close by describing the boundaries. The project runs locally with fictional data. Docker configuration and CI are prepared, and their execution remains unverified. Public deployment requires supported dependency updates, age safeguards, moderation staffing, retention controls, TLS and independent review.

## Architecture and workflow

See the [architecture diagrams](PROJECT_ARCHITECTURE.md), [database reference](DATABASE.md) and [API reference](API.md). A user completes a profile, adds skills and availability, inspects matches, sends a request and coordinates online sessions. An administrator reviews aggregate activity, manages accounts and catalog entries, resolves reports, moderates reviews and publishes announcements.

## Example score

For two fictional users with full forward and reverse skill coverage, one-third availability overlap, full proficiency compatibility and neutral reputation, the score is 100 × (0.35 + 0.35 + 0.10/3 + 0.10 + 0.05), or 88.33. A one-way candidate can still appear after mutual matches. [Matching details](MATCHING_ALGORITHM.md) explain rounding and cold starts.

## Challenges and solutions

Ordered participant locks protect scheduling transitions from competing requests. Recipient-scoped notification keys preserve deduplication for both participants. Batched projection queries reduce repeated matching reads. Structured review feedback and contact-pattern screening reduce exposure to unsafe text, with human moderation and broader privacy controls still required for public use.

## Future work

Upgrade to a supported Spring release, verify container and remote CI execution, complete assistive-technology testing, and establish age-appropriate access, staffed moderation, retention, incident response and protected operational infrastructure.
