# Matching algorithm

Phase 11 uses batches of up to 2,048 candidate IDs and bounded request-local caches for repeated skill and availability calculations. Ranking and score weights remain unchanged. The deterministic MySQL benchmark compared full ordered response fingerprints with the original implementation. See [Performance optimization](PERFORMANCE_OPTIMIZATION.md) and the [measured comparison](../reports/PERFORMANCE_BENCHMARK.md).

## Purpose and architecture

SkillSwap recommends peers who can exchange knowledge. This is a deterministic, explainable weighted heuristic, not a trained model or a probability of learning success. Matching reads the authenticated user's active catalog assignments and private weekly availability. It does not create exchanges or schedule sessions.

`MatchingController` delegates to `SkillMatchingService`. The service selects eligible IDs, loads projections in batches, calculates independent components, filters and ranks results. `SkillCompatibilityCalculator`, `AvailabilityCompatibilityCalculator`, `ProficiencyCompatibilityCalculator`, `ReliabilityScoreCalculator` and `MatchScoreCalculator` are independently testable. The clock is injectable. Metrics record candidate selection, scoring and request durations through Micrometer.

## Components

All components are in [0,1]. The default score is

```
100 × (0.35 F + 0.35 R + 0.10 A + 0.10 P + 0.10 Q)
```

Weights are configured under `app.matching.weights`. Each must be nonnegative and the decimal sum must equal 1. Scores use decimal weights and are rounded half-up to two decimal places. The API returns the active weights and unrounded normalized components.

### Forward and reverse skills

Let ML and MT be the current user's learning and teaching skill ID sets, and CT and CL the candidate's sets.

- F = |ML ∩ CT| / |ML|, or 0 when ML is empty.
- R = |CL ∩ MT| / |CL|, or 0 when CL is empty.

IDs, not names, define equality. Sets remove duplicates. A mutual match has at least one intersection in both directions. A one-way match has exactly one. No match has neither and is excluded.

### Availability

The evaluation window begins at 00:00 UTC on the Monday of the current UTC week and spans four weeks. The current week can include past times. Each local weekly interval is expanded on the corresponding local dates in the user's IANA timezone, converted to instants, clipped to the window, and merged with overlapping or adjacent intervals. Cross-day UTC conversions and multiple intervals are supported.

Java timezone rules shift nonexistent local times forward through a daylight-saving gap and select the earlier offset during an overlap. A converted interval whose end does not follow its start is discarded. The calculation uses actual elapsed seconds across the window.

A = duration(intersection) / duration(union). If either schedule is missing, invalid, or cannot be expanded, A is 0.5 and availability is marked unknown. Known schedules without overlap score 0. The response includes total shared minutes and at most five shared UTC intervals, never the candidate's complete schedule or timezone.

### Proficiency

Levels are ordered BEGINNER=1, INTERMEDIATE=2, ADVANCED=3, EXPERT=4. For a matched skill, t is the teacher's level, c the learner's current level and d the desired level. If d is missing, use min(4,c+1). When d > c, the pair score is clamp((t-c)/(d-c),0,1). When d ≤ c, the pair score is 1 if t ≥ c and 0 otherwise.

For each direction, sum pair scores and divide by the total number of that direction's learners, including unmatched skills as zero. An empty direction scores zero. P is the mean of the two directional scores. Thus a candidate with no relevant teaching skills cannot receive a high forward proficiency score.

### Rating and reliability

Use the candidate's actual review average, review count n and completed session count c. Normalize the average from 1–5 to 0–1 using (average−1)/4. The rating component is (n × normalizedRating + 5 × 0.5)/(n+5), or 0.5 without reviews. Reliability is (c+2)/(c+4), giving a neutral 0.5 with no completed sessions. Q = 0.7 × rating + 0.3 × reliability. These priors are fixed heuristics. No ratings or sessions are synthesized.

## Selection and ranking

```
read current active user, active skills and availability
find distinct active candidate IDs with a relevant opposite-direction skill
apply optional skill/category and learning-mode filters in the database
for each ascending-ID batch:
    fetch user, skill, availability and aggregate projections
    calculate directional intersections; discard no-match candidates
    calculate A, P, Q and the weighted score
    apply match type and minimum score
    retain the globally best (page + 1) × size results in a bounded heap
sort retained results; return the requested slice and the full filtered count
```

The authenticated user, inactive accounts, inactive skills and inactive categories are excluded. A skill and category filter must refer to the same relevant assignment. Scoring still uses all active assignments. ONLINE and IN_PERSON filters include candidates preferring BOTH; BOTH selects only BOTH. A NO_MATCH filter returns an empty page.

Mutual matches rank before one-way matches. Within each class, order by the rounded score descending, number of matching directional skill pairs descending, actual average rating descending with unrated users last, then user ID ascending. Labels are descriptive. Scores ≥90 are Excellent compatibility, ≥75 Strong compatibility, ≥60 Good compatibility, and lower scores Limited compatibility.

Pagination is global across all eligible candidates. Page numbers are zero based and bounded to 0–1000, and size is 1–100. The bound limits heap growth for deep offsets. Filtering by minimum score uses the rounded score returned to clients. Identical data and the same UTC evaluation week produce identical results. Changes to data or the evaluation week can change ordering between requests.

## Worked example

A teaches Java and learns Python. B teaches Python, wants Java, and both relevant proficiency pairs reach their desired level. A is available Monday 09:00–11:00 UTC and B Monday 10:00–12:00 UTC. F=1, R=1, A=1/3, P=1, and Q=0.5 for a new user. The score is 88.33. If C only teaches Python, has no availability and has no relevant learning skills, F=1, R=0, A=0.5, P=0.5 and Q=0.5, producing 50.00. B ranks first.

## Query and complexity notes

Candidate selection can use the existing skill/direction/user index and keyset batches of up to 2,048 IDs. The database returns distinct IDs. Each batch uses projection queries for users, active skill facts, availability, review aggregates and completed-session aggregates. This avoids per-user queries and avoids retaining managed entities across the scan. Request-local caches reuse repeated skill and availability calculations. Existing category and skill indexes support filtering. V5 converts legacy availability time encoding without adding tables or indexes.

For N eligible candidates, S skill facts per candidate, W weekly intervals and K=(page+1)×size, work includes skill indexing O(S log S), expansion over a fixed 28-day window and sorting expanded intervals, plus heap maintenance O(log K) per candidate. Memory is bounded by a batch of projections and K result DTOs, with their skill lists. Every request scans all eligible candidates for globally correct ranking. Database selection and batch hydration can dominate latency. The benchmark in the Phase 5 report measures a local synthetic H2 workload and does not establish production capacity.

## Cold start and limitations

No relevant skills means no recommendations. Missing availability is neutral and clearly marked unknown. New users receive neutral rating and reliability values. The model does not infer expertise, trustworthiness or learning success. Four-week windows can include past intervals and change at UTC week boundaries. High-volume deployments should measure real query plans and latency, consider incremental ranking or precomputed candidate indexes, and evaluate recommendations with consent before changing weights.

Blocked relationships are excluded in both directions. Only published reviews linked to fully completed sessions contribute to rating. Edits, withdrawal and moderation affect the next request. Ratings and scores do not establish trustworthiness or safety. Phase 11's isolated MySQL benchmark averaged about 323 ms at 10,000 candidates. See the [measured comparison](../reports/PERFORMANCE_BENCHMARK.md) and [ratings and reviews](RATINGS_AND_REVIEWS.md).


Availability uses timezone-independent wall-clock TIME storage after V5. Existing installations must review the [availability migration instructions](DATABASE.md#availability-storage-upgrade) before upgrading.

