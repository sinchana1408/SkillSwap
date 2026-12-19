# Accessibility audit

WCAG 2.2 AA is the target. Automated checks and keyboard workflows provide partial evidence. A comprehensive assistive-technology review remains necessary.

## Automated checks

Chrome ran axe-core 4.14.1 against production-preview pages in light and dark themes. The user scan covers dashboard, profile, teaching skills, calendar, notifications and matches. The administrator scan covers overview, users, reports and audit logs. Results are stored in [user scans](../reports/benchmarks/phase11/accessibility-user.json) and [admin scans](../reports/benchmarks/phase11/accessibility-admin.json).

The final run recorded zero violations across 12 user scans and 8 administrator scans. The dashboard had one incomplete check per theme.

The scans identified mismatched accessible names on account and pending-report controls and invalid definition-list markup. The controls and markup were corrected and the affected routes rescanned. The dashboard returned one incomplete axe check in each theme. Its result requires human review.

## Interaction and layout

- Browser workflows checked navigation, theme switching, opening and dismissing dialogs with Escape, focus entering dialogs, and responsive page widths.
- Shared dialogs trap Tab focus and restore focus to the previous control when closed. Visible focus styles and reduced-motion rules are present in the shared design system.
- Tests check core text and action color tokens against 4.5:1 contrast in both themes. Axe checks cover labels, semantic structure and detectable contrast issues.
- Calendar views provide textual session information. Administrative charts have a tabular alternative. Rating and reporting forms use labeled controls.
- User pages were checked at widths from 320 to 1,920 pixels. Administrative pages were checked at 390, 768, 1,024 and 1,440 pixels.

## Remaining review

Test with screen readers and keyboard-only navigation across all dialogs, calendar controls, notifications and charts. Review the incomplete checks, dynamic announcements, touch target sizes, zoom and text reflow with people using assistive technology. Automated scans cover selected pages and states and cannot establish complete WCAG compliance.

## Phase 13 review

The repeat axe scan recorded zero violations across 12 user and 8 administrator scans. The dashboard produced one incomplete color-contrast rule in each theme because the hero uses a radial gradient. The affected elements are the workspace label, heading and description. The CSS token calculation sampled 101 gradient opacity values and found minimum ratios of 5.77, 13.03 and 5.53 in light mode, and 5.70, 10.38 and 5.84 in dark mode. See the [calculation](../reports/phase13-evidence/hero-contrast.json) and [scan results](../reports/phase13-evidence/browser/).

Chrome verified modal focus entry and Escape dismissal, responsive navigation and theme switching. Calendar list views and administrative chart tables provide textual alternatives. Screen-reader testing, comprehensive keyboard review, zoom, touch targets and independent WCAG assessment remain open.
