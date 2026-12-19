-- Development-only fixtures. The password marker cannot authenticate as a BCrypt hash.
INSERT IGNORE INTO categories (name) VALUES ('Technology'), ('Languages');
INSERT IGNORE INTO skills (name, category_id) SELECT 'Java', id FROM categories WHERE name = 'Technology';
INSERT IGNORE INTO skills (name, category_id) SELECT 'React', id FROM categories WHERE name = 'Technology';
INSERT IGNORE INTO skills (name, category_id) SELECT 'Spanish', id FROM categories WHERE name = 'Languages';
INSERT IGNORE INTO users (email, username, password_hash, display_name, timezone, role) VALUES
    ('alex@example.test', 'alex_example', '!disabled-development-account!', 'Alex Example', 'UTC', 'USER'),
    ('sam@example.test', 'sam_example', '!disabled-development-account!', 'Sam Example', 'UTC', 'USER');
