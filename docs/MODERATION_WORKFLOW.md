# Moderation workflow

Reports retain the reporter reference internally. Administrative queue and detail responses omit that identity. The reported account never receives reporter information. The target ID is the evidence reference for the structured report. Reports do not trigger automatic punishment.

An administrator assigns a report to an active administrator. The assignee starts an investigation, adds internal notes and resolves or dismisses it with a reason. The row is locked during each transition and closed reports cannot be changed. Decisions can take no action, hide or restore an eligible review, warn or suspend the reported account, or cancel a pending exchange. Each action is restricted to its matching resource type.

Review moderation preserves the original rating and review record. Hidden reviews are excluded by the same published-review queries used for public summaries and matching reputation. Restoration requires a fully completed session and matching participant and skill metadata. Rating aggregates are calculated from eligible records on read. Withdrawn reviews cannot be restored.

Separate cancellation actions require a reason and preserve the normal state rules. Session cancellation applies to upcoming proposed or confirmed sessions and closes any pending reschedule. The application never fabricates acceptance, attendance or completion.

Internal notes are visible only in the administrative report detail. Report detail and restricted review detail access are audited. Public deployment requires trained moderation staff, escalation procedures, age-appropriate access controls, retention and deletion policies, and privacy review.

