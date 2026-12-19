-- Local development catalog entries used by recommendation demonstrations.
INSERT IGNORE INTO skills (name,category_id,description)
SELECT 'Graphic Design',id,'Visual design practice' FROM categories WHERE normalized_name='graphic design';
INSERT IGNORE INTO skills (name,category_id,description)
SELECT 'Music',id,'Music theory and performance' FROM categories WHERE normalized_name='music';
INSERT IGNORE INTO skills (name,category_id,description)
SELECT 'Photography',id,'Photography techniques' FROM categories WHERE normalized_name='photography';
