ALTER TABLE users ADD COLUMN preferred_learning_mode VARCHAR(20) NOT NULL DEFAULT 'BOTH';
ALTER TABLE users ADD CONSTRAINT chk_users_learning_mode CHECK (preferred_learning_mode IN ('ONLINE','IN_PERSON','BOTH'));
CREATE TABLE user_languages (
    user_id BIGINT NOT NULL,
    language_code VARCHAR(35) NOT NULL,
    PRIMARY KEY (user_id, language_code),
    CONSTRAINT fk_language_user FOREIGN KEY (user_id) REFERENCES users(id)
);
CREATE INDEX idx_language_code ON user_languages(language_code, user_id);
ALTER TABLE categories ADD COLUMN description VARCHAR(1000) NOT NULL DEFAULT '';
ALTER TABLE categories ADD COLUMN active BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE categories ADD COLUMN normalized_name VARCHAR(100) GENERATED ALWAYS AS (LOWER(TRIM(name)));
CREATE UNIQUE INDEX uq_category_normalized ON categories(normalized_name);
ALTER TABLE skills ADD COLUMN description VARCHAR(1000) NOT NULL DEFAULT '';
ALTER TABLE skills ADD COLUMN active BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE skills ADD COLUMN normalized_name VARCHAR(100) GENERATED ALWAYS AS (LOWER(TRIM(name)));
CREATE UNIQUE INDEX uq_skill_normalized ON skills(normalized_name);
CREATE INDEX idx_skill_active_category ON skills(active, category_id, normalized_name);
ALTER TABLE user_skills ADD COLUMN experience_description VARCHAR(1000);
ALTER TABLE user_skills ADD COLUMN years_experience INT;
ALTER TABLE user_skills ADD COLUMN desired_proficiency INT;
ALTER TABLE user_skills ADD COLUMN learning_objective VARCHAR(1000);
ALTER TABLE user_skills ADD CONSTRAINT chk_us_years CHECK (years_experience IS NULL OR years_experience BETWEEN 0 AND 80);
ALTER TABLE user_skills ADD CONSTRAINT chk_us_desired CHECK (desired_proficiency IS NULL OR desired_proficiency BETWEEN 1 AND 5);
CREATE INDEX idx_us_user_direction ON user_skills(user_id, direction, proficiency);
CREATE TABLE weekly_availability (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    day_of_week VARCHAR(10) NOT NULL,
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_availability_user FOREIGN KEY (user_id) REFERENCES users(id),
    CONSTRAINT uq_availability_start UNIQUE (user_id, day_of_week, start_time),
    CONSTRAINT chk_availability_time CHECK (start_time < end_time),
    CONSTRAINT chk_availability_day CHECK (day_of_week IN ('MONDAY','TUESDAY','WEDNESDAY','THURSDAY','FRIDAY','SATURDAY','SUNDAY'))
);
INSERT IGNORE INTO categories (name, description) VALUES
('Programming','Programming languages and software development'),
('Web Development','Web applications and interfaces'),
('Data Science and AI','Data analysis and artificial intelligence'),
('Database Management','Data storage and querying'),
('Languages','Spoken and written languages'),
('Mathematics','Mathematical concepts and methods'),
('Graphic Design','Visual and interface design'),
('Music','Music theory and performance'),
('Communication','Communication and presentation'),
('Technology','General technology skills'),
('Business','Business and entrepreneurship'),
('Photography','Photography and image editing'),
('Others','Other skills');
