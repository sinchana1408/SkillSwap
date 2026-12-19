# Notifications

The application stores in-app notifications in the database. Event-producing services publish inside their transaction. An event key and recipient uniqueness prevent duplicates. Dismissal retains the event record and keeps the deduplication key. Existing Phase 6 and 7 notifications retain their resource links.

## Events and inbox

Exchange requests, decisions and completion, session proposals, decisions, rescheduling, cancellation and completion, reviews received and review reminders create recipient-scoped events. Administrators can publish predefined system announcements through the protected API. An announcement request uses a UUID key for retries and the same key cannot be reused for a different kind. The announcement audience consists of active users who opted in at publication time.

The inbox returns newest first and supports page, size, type and read filters. Read, read-all and dismiss operations are scoped to the authenticated recipient. Resource links lead to authorized session or exchange details. Review events open the reviews page. The React client polls while visible, refreshes on focus, and uses the existing Axios token refresh flow. Configure `VITE_NOTIFICATION_POLL_MS` in the frontend environment. The default is 30 seconds and the client clamps it to 15–300 seconds.

## Reminders

A Spring scheduler scans confirmed sessions starting within 24 hours. The default fixed delay is 60 seconds, configurable with `app.reminders.poll-ms`. Set `app.reminders.enabled=false` to disable the worker. UTC is used for calculations. A session within one hour receives the one-hour reminder, and a session in the remaining 24-hour window receives the 24-hour reminder. A unique key includes the session, interval and confirmed start. A changed confirmed start receives its own reminders. While a replacement is pending, the original confirmed time remains eligible. Cancelled, initially proposed, completed, blocked and inactive-participant sessions are skipped. Previously delivered reminders remain in the inbox as history.

The scheduler is intended for one application instance. Transactional row locks and unique keys protect individual sends, but a multi-instance deployment needs distributed scheduling, monitoring and capacity testing.

## Preferences and privacy

Exchange, session, reminder and review notifications default to enabled. System announcements default to disabled. Preferences are stored per user and apply to future events. Essential security and account notices are outside these optional categories and cannot be disabled. No email, SMS or push messages are sent. Notifications contain predefined messages and authorized resource identifiers, with no private contact details.

