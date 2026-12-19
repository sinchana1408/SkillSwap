# SkillSwap project conventions

- Work in `backend/` for Java and `frontend/` for React. Keep changes scoped to the current phase.
- Use Java 17, Spring Boot 3, Maven, constructor injection and package by layer under `com.skillswap`.
- Controllers accept and return DTOs. Services own authorization and transactions. Repositories own persistence. Never expose entities or password hashes.
- Use Flyway for all schema changes. Do not edit applied migrations. Store timestamps in UTC and use `BigDecimal` where precision matters.
- Validate input at API boundaries. Return consistent problem details for errors. Enforce ownership on every resource mutation.
- Keep credentials outside source control. Use environment variables and never commit real `.env` files.
- Use React components and hooks, Axios for HTTP and Tailwind for styling. Keep API access in `frontend/src/api/`.
- Add JUnit 5/Mockito tests for services and integration tests for security and persistence. Run `mvn test` and `npm run build` before submitting.
- Document endpoint and schema changes alongside code. Do not present placeholders as working features.
