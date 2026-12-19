# Performance optimization

Matching keeps the existing 35% forward, 35% reverse, 10% availability, 10% proficiency and 10% rating/reliability formula. Mutual matches remain first, with the existing stable tie breakers and filters. Projections and batched queries retrieve candidate facts. Request-local bounded caches reuse identical calculations. DTOs are produced only for the selected page.

The deterministic MySQL benchmark compares SHA-256 fingerprints of the complete ordered recommendation response with the original baseline at each dataset size. The benchmark also measures endpoint latency, SQL statement counts and time, and short mixed-load runs. See the [measured comparison](../reports/PERFORMANCE_BENCHMARK.md).

Frontend routes remain lazy loaded. Chart.js is now in a separate dynamic chunk loaded when chart data is displayed. Notification polling pauses in hidden tabs and cancels superseded requests. Search uses debouncing and remote hooks cancel stale requests. The total JavaScript bundle grew after dependency updates and chunk splitting, while the administrative page chunk became substantially smaller.

Run the isolated benchmark using `scripts/verify-mysql.ps1 -RunPhase11Benchmark -BenchmarkLabel optimized` with the MySQL, Maven and Java paths documented in the README. The baseline artifact describes the original implementation and dependency versions. Reproducing the original baseline requires that revision of the source.
