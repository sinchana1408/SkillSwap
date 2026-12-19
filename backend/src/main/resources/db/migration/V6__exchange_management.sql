ALTER TABLE exchange_requests ADD COLUMN introduction VARCHAR(1000);
ALTER TABLE exchange_requests ADD COLUMN cancellation_reason VARCHAR(500);
ALTER TABLE exchange_requests ADD COLUMN accepted_at DATETIME(6);
ALTER TABLE exchange_requests ADD COLUMN rejected_at DATETIME(6);
ALTER TABLE exchange_requests ADD COLUMN cancelled_at DATETIME(6);
ALTER TABLE exchange_requests ADD COLUMN completed_at DATETIME(6);
ALTER TABLE exchange_requests ADD COLUMN offered_skill_name VARCHAR(100);
ALTER TABLE exchange_requests ADD COLUMN requested_skill_name VARCHAR(100);
ALTER TABLE exchange_requests ADD COLUMN active_key VARCHAR(100);
UPDATE exchange_requests SET offered_skill_name = (SELECT name FROM skills WHERE skills.id = exchange_requests.offered_skill_id),
    requested_skill_name = (SELECT name FROM skills WHERE skills.id = exchange_requests.requested_skill_id);
ALTER TABLE exchange_requests MODIFY COLUMN offered_skill_name VARCHAR(100) NOT NULL;
ALTER TABLE exchange_requests MODIFY COLUMN requested_skill_name VARCHAR(100) NOT NULL;
UPDATE exchange_requests SET active_key = CASE WHEN sender_id < receiver_id
    THEN CONCAT(sender_id, ':', receiver_id, ':', offered_skill_id, ':', requested_skill_id)
    ELSE CONCAT(receiver_id, ':', sender_id, ':', requested_skill_id, ':', offered_skill_id) END
    WHERE status IN ('PENDING', 'ACCEPTED');
CREATE UNIQUE INDEX uq_exchange_active_key ON exchange_requests(active_key);
CREATE INDEX idx_exchange_sender_updated ON exchange_requests(sender_id, updated_at, id);
CREATE INDEX idx_exchange_receiver_updated ON exchange_requests(receiver_id, updated_at, id);
ALTER TABLE notifications ADD COLUMN exchange_id BIGINT;
ALTER TABLE notifications ADD CONSTRAINT fk_notification_exchange FOREIGN KEY (exchange_id) REFERENCES exchange_requests(id);
CREATE UNIQUE INDEX uq_notification_exchange_event ON notifications(exchange_id, type);

