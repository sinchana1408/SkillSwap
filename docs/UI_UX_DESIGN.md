# SkillSwap interface design

SkillSwap uses the tagline **Learn together. Grow together.** The interface supports a local peer-to-peer knowledge exchange. It uses a restrained indigo identity, clear hierarchy, rounded surfaces, and a consistent set of outline icons. The landing page introduces the workflow with an explicitly illustrative Java and Python exchange. Discovery and personal information remain behind authentication.

## Frontend inventory

The initial application had a working authenticated workspace with a wrapping navigation bar and dark-only Tailwind utilities. The following inventory records the existing views and integrations carried forward.

| Existing views | API integration | Phase 9 treatment |
|---|---|---|
| Login, registration, inline password change | Auth, refresh, CSRF, password endpoints | Branded forms, visibility controls, requirements, settings route |
| Dashboard | Profile, skills, matches, exchange/session statistics, reviews, notifications | Personalized summary cards and activity panels |
| Own, edit and public profiles | Users, rating summary, reviews, safety | Profile cards, completion and skill sections, privacy preserved |
| Teaching and learning skills, catalog | User skills, categories, skill catalog | Shared forms, dialogs, skill navigation and confirmation |
| User discovery | User search and categories | Responsive filter panel, clear action and profile cards |
| Weekly availability | Own availability and profile timezone | Day-grouped editor with confirmation |
| Recommendations | Matches, catalog, categories, exchange relationships | Score breakdown bars, explanation and eligible request action |
| Exchanges and details | Exchange lifecycle, statistics, sessions and reports | Shared cards, status indicators and confirmation dialogs |
| Sessions, calendar and details | Session lists, slots, proposals, transitions | Responsive calendar and list view, timezone and duration |
| Reviews | Eligible, submitted, received and public reviews | Structured review dialogs, accessible radio ratings and distributions |
| Notifications and preferences | Inbox, unread count, preferences and read/dismiss | Header bell, dated groups, filters and settings links |
| Blocked users and reporting | Blocks and confidential reports | Shared dialogs and privacy settings |

The existing reusable pieces were `Link`, `Modal`, `Pager`, `Status`, `Badge`, skill lists, authenticated routing and remote-data hooks. Existing inconsistencies included dark-only colors, mixed button and input styles, native confirmation prompts, limited focus management, long navigation wrapping, and calendar cells on narrow screens. Several empty and error messages lacked a recovery action. The shared theme, components, responsive shell, modal focus handling and retry controls address these areas. Some feature-specific messages and controls remain candidates for a broader accessibility review.

## Navigation and responsive behavior

The desktop sidebar highlights the current route. A keyboard-dismissable navigation dialog replaces it below 1024px. The header provides appearance, notifications and account controls. Browser history remains available. Calendar grids switch to a chronological list on small screens, and an explicit list option is available at all widths. Layouts use fluid widths and wrap actions.

Light, dark and system themes share semantic color tokens. Appearance is stored locally under `skillswap.appearance`. Authentication tokens continue to use the existing in-memory access token and HttpOnly refresh cookie.

## Accessibility

Semantic landmarks, labelled inputs, visible focus, reduced-motion support, native form controls, descriptive button names and status announcements support keyboard and assistive-technology use. Dialogs trap focus, close with Escape and restore focus. Star controls use native radio inputs. Automated checks and manual review of the included browser flows cover selected practices. A comprehensive WCAG 2.2 AA audit and assistive-technology testing remain outstanding.

## Browser captures

The [Phase 9 screenshot directory](screenshots/phase09/) contains actual Chrome captures using fictional accounts. The [verification report](../reports/PHASE_09_REPORT.md) records the environment and results.
