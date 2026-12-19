# Frontend architecture

## Structure

The React application uses Vite, Tailwind CSS and Axios. `main.jsx` resolves routes and lazy-loads feature views. `shell.jsx` owns authenticated navigation and account controls. `ui.jsx` provides shared interface primitives. `theme.jsx` manages appearance. Feature views live in `features/` and API transport modules in `api/`.

The existing authentication context restores the session through the refresh endpoint. Access tokens stay in memory and refresh cookies remain HttpOnly. Axios coordinates a single refresh, supplies CSRF headers and retries eligible requests. Remote hooks cancel obsolete requests and search inputs debounce changes. Calendar requests use explicit abort signals and pagination.

## Routes

| Route | View |
|---|---|
| `/`, `/login`, `/register` | Public landing and authentication |
| `/dashboard` | Personalized dashboard |
| `/profile`, `/profile/edit`, `/users/:id` | Own, edit and public profiles |
| `/skills`, `/skills/teach`, `/skills/learn` | Catalog and own skills |
| `/discover`, `/matches` | Authenticated discovery and recommendations |
| `/availability` | Private weekly availability |
| `/exchanges`, `/exchanges/:id` | Requests, scoped lists and details |
| `/sessions`, `/sessions/calendar`, `/sessions/:id` | Session lists, calendar and details |
| `/reviews`, `/reviews/received`, `/reviews/submitted` | Review workflows |
| `/notifications`, `/notifications/preferences` | Inbox and preferences |
| `/settings`, `/settings/password`, `/settings/appearance`, `/settings/blocked`, `/settings/privacy` | Account and safety settings |

Additional exchange and session list routes select incoming, outgoing, active, upcoming and history views. Unknown routes display a 404 view. The browser history API supplies navigation and back/forward handling. A production static host needs an SPA fallback to `index.html`.

## Integration and security

The UI uses the existing API contracts documented in [API.md](API.md). Server-side authorization, privacy, scheduling, matching and review eligibility remain authoritative. Notification destinations are restricted to known local routes with numeric resource IDs. Public profiles omit private contact data and schedules. The session completion action becomes available after the local clock reaches the scheduled end, and the server validates the actual time.

No admin dashboard or unrestricted messaging is included. Local portfolio use remains the supported deployment scope. See [Safety and moderation](SAFETY_AND_MODERATION.md).

## Verification

Run `npm --prefix frontend test` and `npm --prefix frontend run build` from the repository root. The Node tests cover route highlighting, notification destinations, timezone calendar boundaries and password indicators. After Maven tests have generated the test classpath, run `node scripts/phase9-e2e.mjs` with Java 17, Chrome and Node 22 or newer available. The browser harness uses an isolated H2 database, fictional accounts and a test-only clock. It writes captures under `docs/screenshots/phase09/`.
