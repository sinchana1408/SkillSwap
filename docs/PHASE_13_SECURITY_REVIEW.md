# Phase 13 security review

## Dependency triage

The application resolves Spring Framework 6.2.19 through Spring Boot 3.5.16. The current Maven advisory scan remains a release blocker. The vendor lists the following affected-version conditions.

| Advisory | Affected component and application exposure | Fix path |
|---|---|---|
| [CVE-2026-47884](https://spring.io/security/cve-2026-47884/) | spring-webmvc 6.2.19. XsltView combined with an unspecified view name and a catch-all MVC mapping can expose path handling. No XsltView or view-rendering controller was found in the application. The dependency remains in the affected range. | Framework 6.2.20 is an enterprise fix. Framework 7.0.9 or later is an OSS fix. |
| [CVE-2026-47890](https://spring.io/security/cve-2026-47890/) | spring-webmvc 6.2.19. The issue requires server-sent view fragments with attacker-controlled data. No SSE fragment rendering was found. The dependency remains in the affected range. | The same vendor fix versions apply. |
| [CVE-2026-59281](https://spring.io/security/cve-2026-59281/) | spring-web 6.2.19. The issue requires HTML-escaped binding errors rendered through field-error accessors. The exception handler converts validation errors to JSON problem responses. No Spring error view rendering was found. | The same vendor fix versions apply. |

The OSV scan identifies these as [GHSA-pc63-qcmh-9cmg](https://github.com/advisories/GHSA-pc63-qcmh-9cmg), [GHSA-j9f9-w8pj-32f8](https://github.com/advisories/GHSA-j9f9-w8pj-32f8) and [GHSA-549f-4rpc-3rw9](https://github.com/advisories/GHSA-549f-4rpc-3rw9), respectively. The [scan output](../reports/phase13-evidence/maven-audit.json) covers 94 runtime coordinates.

These are dependency matches with feature-specific exposure assessments. They do not prove the absence of other attack paths. OSV severity labels can differ from the vendor ratings. Spring lists the three as medium, low and medium respectively. The [Spring Boot 3.5.16 announcement](https://spring.io/blog/2026/06/25/spring-boot-3-5-16-available-now/) identifies the end of OSS support for Boot 3.5. The [Framework support discussion](https://github.com/spring-projects/spring-framework/issues/37227) explains the 6.2 support boundary.

The application remains on its verified Java 17 and Boot 3 stack. A supported Boot 4 migration requires dependency alignment and full regression testing. A commercially supported 6.2 patch is another option when entitled. No advisory suppression was added.

## Security controls

- SecurityConfig validates JWT signatures, expiry, issuer and audience. JwtAccountValidator checks the current account status, role and token version.
- TokenSessionService rotates hashed refresh tokens under locks and revokes token families on reuse. Password changes and suspension invalidate existing sessions.
- BCrypt hashes passwords. CSRF protects mutations, including administrative requests. CORS permits explicitly configured origins.
- Services check ownership and participant membership. Administrative endpoints require the administrator role. Rate limits are bounded and process-local.
- Structured reviews exclude hidden records from aggregates. Report DTOs omit reporter identity. Administrative actions write audit records.
- DTOs exclude private contact information and full schedules from public profiles. React renders text through normal escaping.

## Remaining exposure

Public display names and biographies are not premoderated. Contact-pattern screening has limited coverage. Administrative audit records are protected by application permissions, with database privileges and external tamper-evident retention requiring operational controls.

The prototype lacks public age assurance, staffed moderation, comprehensive retention and deletion, independent penetration testing, distributed abuse controls and verified public TLS. Keep the system local with fictional accounts.
