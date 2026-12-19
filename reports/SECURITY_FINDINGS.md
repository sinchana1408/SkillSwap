# Phase 11 security findings

## Disposition

| Severity | Finding | Status |
|---|---|---|
| Critical | Initial npm audit reported a Vite development-server advisory. | Fixed through compatible Vite updates. The dev server binds to loopback by default. |
| High | Initial npm audit reported Axios and PostCSS advisories. | Fixed through compatible updates. The final npm audit reports zero vulnerabilities. |
| Critical | OSV reports two remaining Spring Web MVC advisories for 6.2.19. | Open dependency blocker for public deployment. The app uses neither XSLT views nor SSE fragment rendering. Upgrade to a supported stack or obtain an appropriate commercial patch. |
| Moderate | OSV reports an EscapedErrors XSS advisory for Spring Web 6.2.19. | Open dependency blocker. This REST application uses React and does not render Spring error views. |
| Medium | Expensive reads lacked dedicated limits. | Fixed with a bounded per-IP read bucket and retry headers. |
| Medium | Frontend security headers were incomplete. | Fixed in nginx configuration and Vite preview. |
| Medium | Unexpected exception logging included full exceptions. | Fixed with sanitized event logging and request correlation IDs. |
| Medium | Administrative cancellation could fail when notifying both exchange participants. The existing unique key omitted the recipient. | Fixed with V11's recipient-scoped unique key and regression tests for cancellation and repeated actions. Historical records are preserved. |
| Low | OpenAPI was enabled by default. | Fixed. Local and test profiles explicitly enable it. |
| Low | Registration conflicts can signal account existence. | Open. Generic conflict text remains. Verified-email registration would reduce this signal. |
| Informational | Rate limits are process-local. | Use shared or edge controls and trusted proxy configuration for multiple instances. |

## Dependency audit

The initial OSV query matched 19 of 125 Maven coordinates with 76 distinct advisories. The final query matched two coordinates with three distinct advisories. The final findings are GHSA-j9f9-w8pj-32f8, GHSA-pc63-qcmh-9cmg and GHSA-549f-4rpc-3rw9. These are advisory matches, not demonstrated exploits in SkillSwap.

Spring Boot was updated to 3.5.16. Tomcat, Jackson, Log4j API and Commons Lang received compatible patch overrides. Spring Framework 6.2.19 is the last open-source release of its line. [Spring Boot support announcement](https://spring.io/blog/2026/06/25/spring-boot-3-5-16-available-now/) and [Spring Framework support discussion](https://github.com/spring-projects/spring-framework/issues/37227) explain the support limitation. A major stack migration is outside this phase.

The final npm audit reported zero vulnerabilities. License metadata was collected for 125 Maven coordinates and 205 npm lockfile entries. The inventory requires legal review before distribution. See the [audit artifacts](benchmarks/phase11).

## Verification and limits

Authentication, authorization, CSRF, privacy and competing state transitions are exercised by the H2 and isolated MySQL integration suites. The [security audit](../docs/SECURITY_AUDIT.md) lists the endpoint matrix and implementation controls. The source pattern scan found no matching private keys, JWTs, cloud access keys or GitHub tokens in its scanned files. This limited scan cannot establish the absence of secrets. The checkout has zero Git commits, so historical scanning is unavailable.

Public deployment remains blocked pending dependency support, age-appropriate safeguards, staffed moderation, retention and deletion policies, TLS verification and an independent security review.
