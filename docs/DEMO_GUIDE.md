# Local demonstration guide

Allow 5–10 minutes. Use fictional accounts only. Start the application with the [local scripts](LOCAL_DEPLOYMENT.md). The in-memory local profile resets on restart. Use an isolated MySQL instance for persistent demonstrations.

## Preparation

Build the backend and frontend, then run the Start-SkillSwap script from the repository root. Open the frontend URL printed by the script. Register two fictional users with unique addresses under example.test and passwords generated locally. Keep passwords out of slides and recordings. Use separate browser profiles for the two users. For administrator access, follow the opt-in [local provisioning instructions](ADMIN_AUTHORIZATION.md).

The demonstration can use existing fictional records in an isolated MySQL database. Session completion requires the scheduled end to have passed. The browser verification harness uses an isolated test clock that is absent from the production JAR.

## Walkthrough

1. **0:00–0:45** Introduce the challenge of finding reciprocal learning partners. Show the React interface and Spring Boot API architecture.
2. **0:45–1:45** Register and complete a profile. Add Java as a teaching skill and Python as a learning skill. Set a timezone and weekly availability.
3. **1:45–2:45** Use a second fictional account with complementary skills. Browse the catalog and user discovery. Open Recommended Matches and expand Score breakdown.
4. **2:45–3:45** Send an exchange request and accept it from the other account. Explain participant authorization and the request lifecycle.
5. **3:45–4:45** Propose an online session, confirm it and show the calendar. Explain conflict checks and replacement confirmation. Use an already completed fictional session for the review demonstration.
6. **4:45–5:45** Show a structured review, the rating summary and notification preferences. Demonstrate blocking and confidential reporting with fictional records.
7. **5:45–6:45** Open the separately provisioned administrator workspace. Show aggregate analytics, review moderation, audit history and announcement delivery. Avoid displaying confidential report details.
8. **6:45–7:30** Explain the synthetic benchmark and the access-token, refresh-token and CSRF controls. Close with the local-only limitations.

## Fallback

If the application cannot start, show the real Chrome captures in [final user screenshots](screenshots/final/user/) and [final admin screenshots](screenshots/final/admin/). Use the [Phase 12 captures](screenshots/phase12/) for any screen absent from the final set. The screenshots use fictional records and confidential admin fields are masked.

Stop the application using the session ID printed by the start script. Check readiness with the Test-SkillSwapHealth script before the demonstration.
