CREATE TABLE users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    email VARCHAR(254) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    display_name VARCHAR(100) NOT NULL,
    bio VARCHAR(1000),
    timezone VARCHAR(64) NOT NULL,
    role VARCHAR(20) NOT NULL DEFAULT 'USER',
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT chk_user_role CHECK (role IN ('USER', 'ADMIN'))
);
CREATE TABLE skills (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL UNIQUE
);
CREATE TABLE user_skills (
    user_id BIGINT NOT NULL,
    skill_id BIGINT NOT NULL,
    direction VARCHAR(10) NOT NULL,
    proficiency INT NOT NULL,
    PRIMARY KEY (user_id, skill_id, direction),
    CONSTRAINT fk_us_user FOREIGN KEY (user_id) REFERENCES users(id),
    CONSTRAINT fk_us_skill FOREIGN KEY (skill_id) REFERENCES skills(id),
    CONSTRAINT chk_us_direction CHECK (direction IN ('TEACH', 'LEARN')),
    CONSTRAINT chk_us_proficiency CHECK (proficiency BETWEEN 1 AND 5)
);
CREATE INDEX idx_user_skills_discovery ON user_skills(skill_id, direction, user_id);
CREATE TABLE exchange_requests (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    sender_id BIGINT NOT NULL,
    receiver_id BIGINT NOT NULL,
    offered_skill_id BIGINT NOT NULL,
    requested_skill_id BIGINT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    version BIGINT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_er_sender FOREIGN KEY (sender_id) REFERENCES users(id),
    CONSTRAINT fk_er_receiver FOREIGN KEY (receiver_id) REFERENCES users(id),
    CONSTRAINT fk_er_offered FOREIGN KEY (offered_skill_id) REFERENCES skills(id),
    CONSTRAINT fk_er_requested FOREIGN KEY (requested_skill_id) REFERENCES skills(id),
    CONSTRAINT chk_er_participants CHECK (sender_id <> receiver_id),
    CONSTRAINT chk_er_status CHECK (status IN ('PENDING', 'ACCEPTED', 'REJECTED', 'CANCELLED', 'COMPLETED'))
);
CREATE INDEX idx_er_receiver_status ON exchange_requests(receiver_id, status);
CREATE INDEX idx_er_sender_status ON exchange_requests(sender_id, status);
CREATE TABLE learning_sessions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    exchange_id BIGINT NOT NULL,
    starts_at DATETIME(6) NOT NULL,
    ends_at DATETIME(6) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'SCHEDULED',
    CONSTRAINT fk_session_exchange FOREIGN KEY (exchange_id) REFERENCES exchange_requests(id),
    CONSTRAINT chk_session_time CHECK (ends_at > starts_at),
    CONSTRAINT chk_session_status CHECK (status IN ('SCHEDULED', 'COMPLETED', 'CANCELLED'))
);
CREATE INDEX idx_session_exchange_time ON learning_sessions(exchange_id, starts_at);
CREATE TABLE reviews (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    exchange_id BIGINT NOT NULL,
    author_id BIGINT NOT NULL,
    recipient_id BIGINT NOT NULL,
    rating INT NOT NULL,
    comment VARCHAR(2000),
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_review_exchange FOREIGN KEY (exchange_id) REFERENCES exchange_requests(id),
    CONSTRAINT fk_review_author FOREIGN KEY (author_id) REFERENCES users(id),
    CONSTRAINT fk_review_recipient FOREIGN KEY (recipient_id) REFERENCES users(id),
    CONSTRAINT uq_review_author UNIQUE (exchange_id, author_id),
    CONSTRAINT chk_review_rating CHECK (rating BETWEEN 1 AND 5),
    CONSTRAINT chk_review_recipient CHECK (author_id <> recipient_id)
);
CREATE TABLE notifications (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    type VARCHAR(40) NOT NULL,
    message VARCHAR(1000) NOT NULL,
    read_at DATETIME(6),
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_notification_user FOREIGN KEY (user_id) REFERENCES users(id)
);
CREATE INDEX idx_notification_user_created ON notifications(user_id, created_at);
