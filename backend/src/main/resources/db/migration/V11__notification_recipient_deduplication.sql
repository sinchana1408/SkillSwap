-- An administrative cancellation notifies both exchange participants.
-- Preserve event deduplication independently for each recipient.
CREATE UNIQUE INDEX uq_notification_exchange_recipient ON notifications(exchange_id, type, user_id);
ALTER TABLE notifications DROP INDEX uq_notification_exchange_event;
