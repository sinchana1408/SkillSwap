ALTER TABLE safety_reports DROP CONSTRAINT chk_report_status;
ALTER TABLE safety_reports ADD COLUMN assigned_admin_id BIGINT;
ALTER TABLE safety_reports ADD COLUMN reviewed_at DATETIME(6);
ALTER TABLE safety_reports ADD COLUMN resolved_at DATETIME(6);
ALTER TABLE safety_reports ADD COLUMN moderation_notes VARCHAR(2000);
ALTER TABLE safety_reports ADD COLUMN resolution_reason VARCHAR(500);
ALTER TABLE safety_reports ADD COLUMN resolution_action VARCHAR(30);
ALTER TABLE safety_reports ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE safety_reports ADD CONSTRAINT fk_report_admin FOREIGN KEY (assigned_admin_id) REFERENCES users(id);
ALTER TABLE safety_reports ADD CONSTRAINT chk_report_status CHECK (status IN ('OPEN','UNDER_REVIEW','RESOLVED','DISMISSED'));
CREATE INDEX idx_report_assignment ON safety_reports(assigned_admin_id,status,created_at);
ALTER TABLE system_announcements DROP CONSTRAINT chk_announcement_kind;
ALTER TABLE system_announcements ADD COLUMN title VARCHAR(120);
ALTER TABLE system_announcements ADD COLUMN message VARCHAR(1000);
ALTER TABLE system_announcements ADD COLUMN audience VARCHAR(20) NOT NULL DEFAULT 'ALL';
ALTER TABLE system_announcements ADD COLUMN status VARCHAR(20) NOT NULL DEFAULT 'PUBLISHED';
ALTER TABLE system_announcements ADD COLUMN scheduled_at DATETIME(6);
ALTER TABLE system_announcements ADD COLUMN expires_at DATETIME(6);
ALTER TABLE system_announcements ADD COLUMN published_at DATETIME(6);
ALTER TABLE system_announcements ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
UPDATE system_announcements SET title=CASE WHEN kind='MAINTENANCE_NOTICE' THEN 'Maintenance notice' ELSE 'Feature update' END,
 message=CASE WHEN kind='MAINTENANCE_NOTICE' THEN 'A platform maintenance update is available.' ELSE 'A SkillSwap feature update is available.' END,
 published_at=created_at;
ALTER TABLE system_announcements ADD CONSTRAINT chk_announcement_kind CHECK (kind IN ('MAINTENANCE_NOTICE','FEATURE_UPDATE','CUSTOM'));
ALTER TABLE system_announcements ADD CONSTRAINT chk_announcement_status CHECK (status IN ('DRAFT','SCHEDULED','PUBLISHED','ARCHIVED'));
ALTER TABLE system_announcements ADD CONSTRAINT chk_announcement_audience CHECK (audience IN ('ALL','USERS','ADMINS'));
CREATE INDEX idx_announcement_schedule ON system_announcements(status,scheduled_at);
CREATE TABLE admin_audit_logs (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 admin_id BIGINT NOT NULL, action_type VARCHAR(50) NOT NULL, target_type VARCHAR(30) NOT NULL,
 target_id BIGINT NOT NULL, occurred_at DATETIME(6) NOT NULL, reason VARCHAR(500),
 change_summary VARCHAR(500) NOT NULL, outcome VARCHAR(20) NOT NULL, correlation_id VARCHAR(64),
 CONSTRAINT fk_admin_audit_actor FOREIGN KEY (admin_id) REFERENCES users(id)
);
CREATE INDEX idx_admin_audit_target ON admin_audit_logs(target_type,target_id,occurred_at);
CREATE INDEX idx_admin_audit_time ON admin_audit_logs(occurred_at,id);
CREATE INDEX idx_admin_audit_actor ON admin_audit_logs(admin_id,occurred_at);
CREATE INDEX idx_admin_users_status_created ON users(active,created_at);
CREATE INDEX idx_admin_exchange_status_created ON exchange_requests(status,created_at);
CREATE INDEX idx_admin_session_status_created ON learning_sessions(status,created_at);

