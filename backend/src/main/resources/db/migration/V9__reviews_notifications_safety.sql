-- Keep the exchange foreign key indexed when removing the old unique index.
CREATE INDEX idx_review_exchange ON reviews(exchange_id);
ALTER TABLE reviews DROP CONSTRAINT uq_review_author;
ALTER TABLE reviews ADD COLUMN session_id BIGINT;
ALTER TABLE reviews ADD COLUMN skill_id BIGINT;
ALTER TABLE reviews ADD COLUMN reviewer_role VARCHAR(12);
ALTER TABLE reviews ADD COLUMN knowledge_rating INT;
ALTER TABLE reviews ADD COLUMN communication_rating INT;
ALTER TABLE reviews ADD COLUMN punctuality_rating INT;
ALTER TABLE reviews ADD COLUMN teaching_rating INT;
ALTER TABLE reviews ADD COLUMN moderation_status VARCHAR(20) NOT NULL DEFAULT 'HIDDEN';
ALTER TABLE reviews ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE reviews ADD CONSTRAINT fk_review_session FOREIGN KEY (session_id) REFERENCES learning_sessions(id);
ALTER TABLE reviews ADD CONSTRAINT fk_review_skill FOREIGN KEY (skill_id) REFERENCES skills(id);
ALTER TABLE reviews ADD CONSTRAINT uq_review_session_author UNIQUE (session_id, author_id);
ALTER TABLE reviews ADD CONSTRAINT chk_review_dimensions CHECK (
    (knowledge_rating IS NULL OR knowledge_rating BETWEEN 1 AND 5) AND
    (communication_rating IS NULL OR communication_rating BETWEEN 1 AND 5) AND
    (punctuality_rating IS NULL OR punctuality_rating BETWEEN 1 AND 5) AND
    (teaching_rating IS NULL OR teaching_rating BETWEEN 1 AND 5));
ALTER TABLE reviews ADD CONSTRAINT chk_review_moderation CHECK (moderation_status IN ('PUBLISHED','WITHDRAWN','HIDDEN'));
ALTER TABLE reviews ADD CONSTRAINT chk_review_role CHECK (reviewer_role IS NULL OR reviewer_role IN ('TEACHER','LEARNER'));
ALTER TABLE reviews ADD CONSTRAINT chk_published_review CHECK (moderation_status <> 'PUBLISHED' OR
    (session_id IS NOT NULL AND skill_id IS NOT NULL AND reviewer_role IS NOT NULL AND
     knowledge_rating IS NOT NULL AND communication_rating IS NOT NULL AND punctuality_rating IS NOT NULL AND
     ((reviewer_role='LEARNER' AND teaching_rating IS NOT NULL) OR (reviewer_role='TEACHER' AND teaching_rating IS NULL))));
CREATE INDEX idx_review_recipient_status ON reviews(recipient_id, moderation_status, created_at);
CREATE INDEX idx_review_skill_status ON reviews(skill_id, moderation_status, rating);
CREATE TABLE review_feedback (
    review_id BIGINT NOT NULL, category VARCHAR(40) NOT NULL,
    PRIMARY KEY (review_id, category), CONSTRAINT fk_feedback_review FOREIGN KEY (review_id) REFERENCES reviews(id)
);
CREATE TABLE review_audit (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, review_id BIGINT NOT NULL, actor_id BIGINT NOT NULL,
    action VARCHAR(20) NOT NULL, snapshot VARCHAR(2000) NOT NULL, created_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_audit_review FOREIGN KEY (review_id) REFERENCES reviews(id),
    CONSTRAINT fk_audit_actor FOREIGN KEY (actor_id) REFERENCES users(id)
);
CREATE INDEX idx_review_audit ON review_audit(review_id, created_at);
CREATE TABLE notification_preferences (
    user_id BIGINT PRIMARY KEY, exchanges BOOLEAN NOT NULL, sessions BOOLEAN NOT NULL,
    reminders BOOLEAN NOT NULL, reviews BOOLEAN NOT NULL, announcements BOOLEAN NOT NULL,
    created_at DATETIME(6) NOT NULL, updated_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_preferences_user FOREIGN KEY (user_id) REFERENCES users(id)
);
ALTER TABLE notifications ADD COLUMN title VARCHAR(120);
ALTER TABLE notifications ADD COLUMN resource_type VARCHAR(20);
ALTER TABLE notifications ADD COLUMN resource_id BIGINT;
ALTER TABLE notifications ADD COLUMN dedupe_key VARCHAR(150);
ALTER TABLE notifications ADD COLUMN dismissed_at DATETIME(6);
UPDATE notifications SET title=type,
    resource_type=CASE WHEN session_id IS NOT NULL THEN 'SESSION' WHEN exchange_id IS NOT NULL THEN 'EXCHANGE' ELSE NULL END,
    resource_id=COALESCE(session_id,exchange_id);
CREATE UNIQUE INDEX uq_notification_dedupe ON notifications(user_id, dedupe_key);
CREATE INDEX idx_notification_inbox ON notifications(user_id, dismissed_at, read_at, created_at);
CREATE TABLE user_blocks (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, blocker_id BIGINT NOT NULL, blocked_id BIGINT NOT NULL,
    created_at DATETIME(6) NOT NULL, updated_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_blocker FOREIGN KEY (blocker_id) REFERENCES users(id),
    CONSTRAINT fk_blocked FOREIGN KEY (blocked_id) REFERENCES users(id),
    CONSTRAINT uq_block_pair UNIQUE (blocker_id, blocked_id), CONSTRAINT chk_block_self CHECK (blocker_id <> blocked_id)
);
CREATE INDEX idx_block_target ON user_blocks(blocked_id, blocker_id);
CREATE TABLE safety_reports (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, reporter_id BIGINT NOT NULL,
    target_type VARCHAR(20) NOT NULL, target_id BIGINT NOT NULL, reason VARCHAR(40) NOT NULL,
    status VARCHAR(20) NOT NULL, created_at DATETIME(6) NOT NULL, updated_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_reporter FOREIGN KEY (reporter_id) REFERENCES users(id),
    CONSTRAINT uq_report_target UNIQUE (reporter_id, target_type, target_id),
    CONSTRAINT chk_report_target CHECK (target_type IN ('USER','REVIEW','EXCHANGE')),
    CONSTRAINT chk_report_status CHECK (status IN ('OPEN','RESOLVED','DISMISSED'))
);
CREATE INDEX idx_report_queue ON safety_reports(status, created_at);
CREATE TABLE system_announcements (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, author_id BIGINT NOT NULL, request_key VARCHAR(36) NOT NULL,
    kind VARCHAR(30) NOT NULL, created_at DATETIME(6) NOT NULL, updated_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_announcement_author FOREIGN KEY (author_id) REFERENCES users(id),
    CONSTRAINT uq_announcement_key UNIQUE (author_id, request_key),
    CONSTRAINT chk_announcement_kind CHECK (kind IN ('MAINTENANCE_NOTICE','FEATURE_UPDATE'))
);
