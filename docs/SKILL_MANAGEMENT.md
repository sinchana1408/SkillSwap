# Skill management

The catalog contains active categories and skills. Browse with `GET /api/categories` and search with `GET /api/skills`. Search is case-insensitive, trims whitespace and treats SQL wildcard characters literally. Category and skill names have database-generated normalized names with unique indexes. Catalog creation and moderation remain reserved for the admin phase.

Users assign existing catalog skills with `POST /api/users/me/skills`. A user may have both TEACH and LEARN assignments for the same skill. A composite key prevents duplicates. The returned assignment ID combines the skill ID and direction, such as `12-TEACH`, and is scoped to the authenticated user. Edit or delete using that ID. Skill and direction cannot be changed through edit. Teaching requires an experience description and optionally years of experience. Learning requires a desired proficiency and objective. The four levels are BEGINNER, INTERMEDIATE, ADVANCED and EXPERT. Legacy numeric level 3 is interpreted as INTERMEDIATE.

Inactive skills cannot be newly assigned. Existing assignments can be edited or removed, and historical exchanges reference catalog skills independently of assignments. Public discovery hides inactive catalog entries.

Weekly availability stores day and local start/end times in separate rows. The profile timezone applies to every interval. Intervals may touch and multiple intervals per day are supported. Overlap checks run while holding the user row lock. Overnight intervals must be split across days. Availability is private and is not returned in public profiles. Session scheduling is reserved for a later phase.

Profile pictures use generated initials from the display name. No upload or remote URL is accepted. Languages use BCP 47 tags, and timezone identifiers must be supported IANA zones. Profile completion is the rounded percentage of nine items consisting of name, username, biography, languages, timezone, mode, teaching skills, learning skills and availability. Ratings and completed-session counts are calculated from persisted reviews and completed sessions.
