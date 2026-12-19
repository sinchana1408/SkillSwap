-- Development catalog fixtures. Existing catalog entries are preserved.
INSERT IGNORE INTO skills (name, category_id, description)
SELECT 'Java', id, 'Java language fundamentals and applications' FROM categories WHERE normalized_name = 'programming';
INSERT IGNORE INTO skills (name, category_id, description)
SELECT 'Python', id, 'Python programming and scripting' FROM categories WHERE normalized_name = 'programming';
INSERT IGNORE INTO skills (name, category_id, description)
SELECT 'Spring Boot', id, 'Spring application development' FROM categories WHERE normalized_name = 'web development';
INSERT IGNORE INTO skills (name, category_id, description)
SELECT 'React', id, 'React user interfaces' FROM categories WHERE normalized_name = 'web development';
INSERT IGNORE INTO skills (name, category_id, description)
SELECT 'SQL', id, 'Relational database queries' FROM categories WHERE normalized_name = 'database management';
INSERT IGNORE INTO skills (name, category_id, description)
SELECT 'Machine Learning', id, 'Machine learning concepts and applications' FROM categories WHERE normalized_name = 'data science and ai';
INSERT IGNORE INTO skills (name, category_id, description)
SELECT 'English', id, 'English language practice' FROM categories WHERE normalized_name = 'languages';
INSERT IGNORE INTO skills (name, category_id, description)
SELECT 'Kannada', id, 'Kannada language practice' FROM categories WHERE normalized_name = 'languages';
INSERT IGNORE INTO skills (name, category_id, description)
SELECT 'UI/UX Design', id, 'User interface and experience design' FROM categories WHERE normalized_name = 'graphic design';
UPDATE skills SET category_id = (SELECT id FROM categories WHERE normalized_name = 'programming')
WHERE normalized_name = 'java' AND category_id = (SELECT id FROM categories WHERE normalized_name = 'technology');
UPDATE skills SET category_id = (SELECT id FROM categories WHERE normalized_name = 'web development')
WHERE normalized_name = 'react' AND category_id = (SELECT id FROM categories WHERE normalized_name = 'technology');
