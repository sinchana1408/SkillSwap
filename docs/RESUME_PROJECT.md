# SkillSwap for a résumé

**SkillSwap – Peer-to-Peer Skill Exchange Platform**  
Java 17, Spring Boot, Spring Security, JWT, Spring Data JPA, Hibernate, MySQL, Flyway, React, Vite, Tailwind CSS, Axios, JUnit, Mockito

SkillSwap is a local peer-learning prototype for reciprocal skill exchange. It connects learners through explainable recommendations, exchange requests, online session scheduling and structured reviews.

## Three résumé bullets

- Built a Java 17 and Spring Boot REST platform with role-based authorization, rotating refresh tokens, BCrypt and Flyway-managed MySQL schemas.
- Implemented an explainable weighted recommendation system and batched database queries. In a 10,000-candidate synthetic MySQL benchmark, mean latency fell from 1,434.58 ms to 322.23 ms and SQL statements per request fell from about 406 to 40.
- Delivered responsive React workspaces for discovery, scheduling, notifications and administration, with integration tests for security and concurrent state transitions.

## Five detailed bullets

- Designed layered controllers, services, repositories and DTOs with transaction boundaries and ownership checks.
- Implemented JWT validation, refresh-token rotation and reuse detection, CSRF protection, restricted CORS and rate limiting.
- Developed a rule-based scoring system with forward and reverse skills, availability, proficiency and reputation, and exposed the component breakdown.
- Implemented timezone-aware scheduling, conflict checks, rescheduling history and participant confirmation using database locks and versioning.
- Added moderation, structured reviews, notification preferences and audit records, with H2 and isolated MySQL regression suites.

## Java developer version

- Developed Spring Security and Spring Data JPA services with transactional state transitions, Flyway migrations and MySQL constraints.
- Optimized candidate retrieval in batches, reducing measured 10,000-candidate mean latency by approximately 77.54% and SQL queries by approximately 90.15%.
- Tested authorization, token rotation, scheduling conflicts and moderation with JUnit 5 and Mockito.

## Full-stack developer version

- Built a responsive React and Tailwind interface integrating authenticated Spring Boot APIs through Axios.
- Connected profile editing, skill selection, recommendations, session calendars and an administrative moderation workspace.
- Implemented light, dark and system themes and verified representative workflows in Chrome.

## ATS-friendly summary

SkillSwap | Java 17, Spring Boot, Spring Security, JWT, MySQL, Flyway, React, Vite, Tailwind CSS, REST APIs, JUnit 5, Mockito. Built a peer skill-exchange prototype with explainable recommendations, scheduling and role-based administration.

The benchmark used fictional data on a local machine. Docker execution, remote CI and public deployment remain unverified or blocked. See the [benchmark report](../reports/PERFORMANCE_BENCHMARK.md).
