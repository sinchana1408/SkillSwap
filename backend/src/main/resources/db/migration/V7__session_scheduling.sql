ALTER TABLE learning_sessions ADD COLUMN proposer_id BIGINT;
ALTER TABLE learning_sessions ADD COLUMN teacher_id BIGINT;
ALTER TABLE learning_sessions ADD COLUMN learner_id BIGINT;
ALTER TABLE learning_sessions ADD COLUMN skill_id BIGINT;
ALTER TABLE learning_sessions ADD COLUMN skill_name VARCHAR(100);
ALTER TABLE learning_sessions ADD COLUMN title VARCHAR(120);
ALTER TABLE learning_sessions ADD COLUMN objectives VARCHAR(2000);
ALTER TABLE learning_sessions ADD COLUMN duration_minutes INT;
ALTER TABLE learning_sessions ADD COLUMN display_timezone VARCHAR(64) NOT NULL DEFAULT 'UTC';
ALTER TABLE learning_sessions ADD COLUMN confirmed_at DATETIME(6);
ALTER TABLE learning_sessions ADD COLUMN cancelled_at DATETIME(6);
ALTER TABLE learning_sessions ADD COLUMN completed_at DATETIME(6);
ALTER TABLE learning_sessions ADD COLUMN cancellation_reason VARCHAR(500);
ALTER TABLE learning_sessions ADD COLUMN teacher_completed_at DATETIME(6);
ALTER TABLE learning_sessions ADD COLUMN learner_completed_at DATETIME(6);
ALTER TABLE learning_sessions ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE learning_sessions ADD COLUMN availability_acknowledged BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE learning_sessions ADD CONSTRAINT fk_session_proposer FOREIGN KEY (proposer_id) REFERENCES users(id);
ALTER TABLE learning_sessions ADD CONSTRAINT fk_session_teacher FOREIGN KEY (teacher_id) REFERENCES users(id);
ALTER TABLE learning_sessions ADD CONSTRAINT fk_session_learner FOREIGN KEY (learner_id) REFERENCES users(id);
ALTER TABLE learning_sessions ADD CONSTRAINT fk_session_skill FOREIGN KEY (skill_id) REFERENCES skills(id);
ALTER TABLE learning_sessions ADD CONSTRAINT chk_session_roles CHECK (teacher_id IS NULL OR learner_id IS NULL OR teacher_id <> learner_id);
ALTER TABLE learning_sessions ADD CONSTRAINT chk_session_duration CHECK (duration_minutes IS NULL OR duration_minutes > 0);
CREATE INDEX idx_session_teacher_time ON learning_sessions(teacher_id, status, starts_at, ends_at);
CREATE INDEX idx_session_learner_time ON learning_sessions(learner_id, status, starts_at, ends_at);
CREATE TABLE session_reschedules (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    session_id BIGINT NOT NULL,
    proposer_id BIGINT NOT NULL,
    starts_at DATETIME(6) NOT NULL,
    ends_at DATETIME(6) NOT NULL,
    display_timezone VARCHAR(64) NOT NULL,
    previous_start DATETIME(6) NOT NULL,
    previous_end DATETIME(6) NOT NULL,
    previous_timezone VARCHAR(64) NOT NULL,
    availability_acknowledged BOOLEAN NOT NULL DEFAULT FALSE,
    status VARCHAR(20) NOT NULL,
    pending_session_id BIGINT,
    decided_at DATETIME(6),
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_reschedule_session FOREIGN KEY (session_id) REFERENCES learning_sessions(id),
    CONSTRAINT fk_reschedule_proposer FOREIGN KEY (proposer_id) REFERENCES users(id),
    CONSTRAINT uq_reschedule_pending UNIQUE (pending_session_id),
    CONSTRAINT chk_reschedule_time CHECK (ends_at > starts_at),
    CONSTRAINT chk_reschedule_status CHECK (status IN ('PENDING','ACCEPTED','DECLINED','CANCELLED'))
);
CREATE INDEX idx_reschedule_session_created ON session_reschedules(session_id, created_at);
ALTER TABLE exchange_requests ADD COLUMN sender_completion_at DATETIME(6);
ALTER TABLE exchange_requests ADD COLUMN receiver_completion_at DATETIME(6);
ALTER TABLE notifications ADD COLUMN session_id BIGINT;
ALTER TABLE notifications ADD COLUMN event_key VARCHAR(100);
ALTER TABLE notifications ADD CONSTRAINT fk_notification_session FOREIGN KEY (session_id) REFERENCES learning_sessions(id);
CREATE UNIQUE INDEX uq_notification_session_event ON notifications(session_id, event_key, user_id);

