# User discovery

Authenticated users can search `GET /api/users/search` and read `GET /api/users/{userId}`. These endpoints return a privacy-limited public representation. Email, password hashes, tokens, timezone and detailed availability are omitted. Inactive accounts are excluded and return 404 when requested directly.

Query parameters include `q` for username or display name, `teachingSkill` and `learningSkill` for skill-name substrings, `categoryId`, `proficiency`, `language` for an exact BCP 47 tag, `learningMode` and `minRating`. Category and proficiency apply to each requested skill direction, or to any active assignment when no direction is specified. Search is case-insensitive for names. A minimum rating above zero excludes users without reviews.

Pagination uses zero-based `page`, `size` from 1 to 100, `sort` from id, username, displayName or createdAt, and `direction` ASC or DESC. An ID tie-breaker keeps pages stable. Skills, languages and aggregate statistics are fetched in batches for each page.

Discovery is a general search. Personalized reciprocal matching is documented separately in [MATCHING_ALGORITHM.md](MATCHING_ALGORITHM.md).

