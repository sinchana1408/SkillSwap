# Administrative audit logging

The `admin_audit_logs` table stores the administrator ID, action, target type and ID, UTC time, optional reason, sanitized summary, outcome and an optional trace ID. Successful mutations and their audit entries share the same transaction. A rolled-back mutation has no success entry. Sensitive report and review detail access also creates an entry.

The application repository exposes only insertion. The HTTP API provides paginated read access and has no update or deletion route. Reasons are screened for common credential, bearer-token and email patterns. Administrators should avoid entering private details in reasons. Free-text screening is incomplete.

This is application-level append-only behavior. Database operators can still alter rows. Production requires restricted database grants, independent tamper-evident retention, access monitoring, a documented retention period and a controlled deletion process. Failure events are not persisted when a transaction rolls back.

