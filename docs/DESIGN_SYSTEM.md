# Design system

## Tokens

The CSS variables live in `frontend/src/styles.css`. Tailwind semantic colors are bound in `frontend/tailwind.config.js`. Values below describe the light theme.

| Token | Value | Purpose |
|---|---|---|
| Primary | #4F46E5 | Main actions and brand mark |
| Primary hover | #4338CA | Hovered actions |
| Secondary | #0D9488 | Secondary brand color |
| Accent | #8B5CF6 | Reserved accent color |
| Canvas | #F8FAFC | Application background |
| Surface | #FFFFFF | Cards and navigation |
| Raised | #F1F5F9 | Secondary surfaces and tracks |
| Ink | #0F172A | Primary text |
| Muted | #475569 | Supporting text |
| Line | #CBD5E1 | Borders |
| Success | #15803D | Success text |
| Warning | #92400E | Warning text |
| Danger | #B91C1C | Error text |

The dark theme changes canvas, surfaces, text, borders and state colors through the same variables. Links have theme-specific contrast. Primary actions use white text on indigo. System fonts use Inter when installed, followed by Segoe UI and system sans-serif. No remote font request is made.

Tailwind spacing and breakpoints apply throughout. The main content padding uses `clamp(1rem, 2.8vw, 2.75rem)`. Cards use a 1rem radius, a subtle shadow and a border. Controls use a minimum 44px height where practical. The desktop sidebar begins at the Tailwind `lg` breakpoint, 1024px. UI transitions use 160ms and respect reduced-motion preferences. The focus outline is 3px with an offset.

## Components

`frontend/src/ui.jsx` contains buttons, inputs, textareas, selects, checkboxes, radio groups, cards, badges, avatars, dialogs, confirmation dialogs, dropdowns, tooltips, tabs, data tables, skeletons, empty and error states, toasts, search fields, page headers, breadcrumbs and progress indicators. Feature-level shared components in `features/shared.jsx` provide pagination, remote status and skill lists.

Icons use consistent 24px outline SVGs following Lucide conventions. No additional icon package or external font is required. Native controls retain keyboard behavior. Dialogs manage focus and restore it on close. Feature-specific status badges provide visible text alongside color.

## Themes

`theme.jsx` supports light, dark and system preferences. System mode follows the device media query and updates when it changes. Only the appearance preference is stored in local storage. The initial HTML sets the theme before React renders.
