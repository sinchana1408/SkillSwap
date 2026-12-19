# Deployment readiness

SkillSwap is a local portfolio prototype. Public deployment is blocked. Phase 12 does not authorize a public launch or external publication.

| Requirement | Status | Evidence or remaining work |
|---|---|---|
| Native H2 and MySQL regression | Verified | Phase 12 report records both suites |
| Native backup and isolated restoration | Verified | Checksum and restored fictional records verified |
| Native readiness and database recovery | Verified | Healthy, unavailable and recovered states checked |
| Docker image builds and Compose execution | Not verified | Docker and Compose unavailable on this host |
| CI workflow | Partially verified | YAML and structural checks passed, remote execution pending |
| Spring dependency advisories | Blocked | Supported compatible open-source patch unavailable for the affected Spring 6.2 line |
| HTTPS and certificate management | Blocked | Local HTTP only, certificate lifecycle requires implementation |
| Secure production cookies | Partially verified | Production guard requires Secure cookies, HTTPS deployment remains untested |
| Production secret management | Partially verified | Explicit values and startup checks exist, managed secret storage remains required |
| Distributed rate limiting | Blocked | Limits are process-local |
| Moderation staffing and escalation | Blocked | Administrative workflows exist, staffed operations are required |
| Age-appropriate access controls | Blocked | Age assurance and safeguarding policy remain required |
| Privacy safeguards | Partially verified | Public DTO restrictions and blocking exist, independent review is required |
| Retention and account deletion | Blocked | Full deletion, anonymization and retention automation remain outstanding |
| Incident response | Blocked | Operational runbooks and response coverage required |
| Backup encryption | Blocked | Native restore verified, encryption and managed retention required |
| Operational monitoring | Partially verified | Minimal readiness and logs exist, alerting and monitoring coverage required |
| Abuse prevention | Partially verified | Blocking, reporting and rate limits exist, broader controls and staffing required |
| Accessibility | Partially verified | Automated scans passed in Phase 11, two checks remain incomplete and manual review is required |

## Spring advisories

Spring Boot is on 3.5.16 with Spring Framework 6.2.19. The advisories below match the runtime dependency versions. The application uses JSON REST responses and does not render the affected Spring views.

| Dependency | Advisory | Severity | Affected functionality |
|---|---|---|---|
| `spring-webmvc` 6.2.19 | [CVE-2026-47890](https://github.com/advisories/GHSA-j9f9-w8pj-32f8) | Critical | Server-sent events with view fragments |
| `spring-webmvc` 6.2.19 | [CVE-2026-47884](https://github.com/advisories/GHSA-pc63-qcmh-9cmg) | Critical | XsltView with implicit view rendering |
| `spring-web` 6.2.19 | [CVE-2026-59281](https://github.com/advisories/GHSA-549f-4rpc-3rw9) | Moderate | Spring error view escaping |

Severity in the table follows GitHub's advisory database. Spring rates the same issues low, medium and medium respectively. The [SSE advisory](https://spring.io/security/cve-2026-47890/), [XsltView advisory](https://spring.io/security/cve-2026-47884/) and [EscapedErrors advisory](https://spring.io/security/cve-2026-59281/) list 7.0.9 as an open-source fix and 6.2.20 as an enterprise-only fix. The open-source fix requires a major stack migration. The [Spring Boot support announcement](https://spring.io/blog/2026/06/25/spring-boot-3-5-16-available-now/) and [framework support discussion](https://github.com/spring-projects/spring-framework/issues/37227) describe the 6.2 open-source support boundary. Assess a supported commercial patch or a major migration and run the full regression suite before adoption. The CI security gate retains these findings.

## Release gate

Complete the blocked and partially verified items, verify actual container startup and recovery, and obtain independent security, privacy and accessibility reviews before any public deployment. See [Privacy and deployment requirements](PRIVACY_AND_DEPLOYMENT_REQUIREMENTS.md).
