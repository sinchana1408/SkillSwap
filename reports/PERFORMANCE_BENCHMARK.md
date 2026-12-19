# Phase 11 performance benchmark

## Method

The baseline and optimized runs used the same deterministic fictional candidate generator, isolated MySQL 8.4.13, Java 17.0.21.1, 12 logical processors and 7.74 GiB of physical RAM. The JVM reported a maximum heap of 2,080,374,784 bytes. The host ran Windows. The baseline used the original matching implementation and Spring Boot 3.5.7. The optimized run included compatible dependency updates to Spring Boot 3.5.16. These changes can affect timings independently of query changes.

Each endpoint had three warm-ups and seven timed requests. Matching ran at 100, 1,000, 5,000 and 10,000 candidates. Each generated candidate had two skill assignments and weekly availability. The benchmark compares SHA-256 fingerprints of the full ordered recommendation responses at each size. All four fingerprints matched. MySQL Performance Schema digest deltas measure SQL statements and server execution time, including authentication overhead. The SQL columns below are per request and per statement respectively.

The final optimized run includes V11's notification uniqueness correction. The JSON artifacts preserve full precision, P50, P95, P99, throughput, error rates and EXPLAIN ANALYZE output.

## Matching

| Candidates | Mean ms before → after | P95 ms before → after | SQL/request before → after | SQL ms/statement before → after | Mean reduction |
|---:|---:|---:|---:|---:|---:|
| 100 | 43.66 → 72.14 | 57.56 → 96.57 | 16 → 16 | 0.38 → 0.62 | −65.2% |
| 1,000 | 141.04 → 60.39 | 150.27 → 68.37 | 52 → 16 | 0.91 → 0.93 | 57.2% |
| 5,000 | 611.32 → 159.31 | 664.64 → 173.44 | 208 → 28 | 1.97 → 2.61 | 73.9% |
| 10,000 | 1,434.58 → 322.23 | 1,498.58 → 352.70 | 406.14 → 40 | 2.76 → 4.23 | 77.5% |

The 10,000-candidate mean met the 500 ms target in this local run. Larger batches perform more work per statement, increasing average statement time at larger sizes while reducing total round trips. The 100-candidate run was 65.2% slower. Seven samples give limited confidence in tail percentiles.

## Other endpoints

| Endpoint | Mean ms before → after | P95 ms before → after | SQL/request before → after | SQL ms/statement before → after |
|---|---:|---:|---:|---:|
| Login | 242.88 → 240.72 | 254.46 → 246.74 | 11 → 11 | 0.23 → 0.33 |
| User discovery | 26.81 → 28.61 | 31.99 → 34.75 | 13 → 13 | 0.31 → 0.31 |
| Exchange list | 11.42 → 11.01 | 13.44 → 12.61 | 7 → 7 | 0.17 → 0.15 |
| Session list | 11.05 → 11.66 | 12.23 → 12.63 | 7 → 7 | 0.17 → 0.17 |
| Session proposal | 25.65 → 24.90 | 30.54 → 32.36 | 20 → 20 | 0.22 → 0.20 |
| Notifications | 10.46 → 11.09 | 11.74 → 14.04 | 7 → 7 | 0.16 → 0.16 |
| Admin dashboard | 13.74 → 11.40 | 14.19 → 12.67 | 29 → 12 | 0.13 → 0.22 |

All timed endpoint requests succeeded. Discovery, session list and notification means rose by 6.7%, 5.5% and 6.0% respectively. The dashboard reduced SQL round trips by 58.6%, with a 17.0% lower mean and lower measured P95. Repeat with longer runs before attributing small changes to code.

## Mixed load

At 1,000 candidates, each worker sent six requests. CPU is process CPU time as a percentage of one logical core. Heap and connection values are sampled peaks. All runs recorded zero HTTP errors.

| Workers | Requests | RPS before → after | Mean ms before → after | P50 ms before → after | P95 ms before → after | P99 ms before → after |
|---:|---:|---:|---:|---:|---:|---:|
| 1 | 6 | 34.47 → 48.17 | 28.89 → 20.62 | 13.25 → 12.09 | 108.19 → 50.47 | 108.19 → 50.47 |
| 5 | 30 | 98.39 → 172.73 | 50.19 → 28.74 | 18.18 → 15.51 | 199.35 → 82.45 | 204.91 → 82.87 |
| 10 | 60 | 130.23 → 225.38 | 74.86 → 40.62 | 34.51 → 25.03 | 285.63 → 112.22 | 295.33 → 135.88 |
| 25 | 150 | 138.78 → 266.99 | 157.95 → 80.92 | 77.17 → 55.86 | 494.86 → 222.96 | 629.03 → 285.19 |

| Workers | Peak heap MiB before → after | CPU % before → after | Peak active connections |
|---:|---:|---:|---:|
| 1 | 453 → 100 | 287 → 351 | 1 |
| 5 | 495 → 171 | 620 → 738 | 5 |
| 10 | 513 → 172 | 712 → 945 | 10 |
| 25 | 535 → 194 | 763 → 901 | 10 |

The maximum tested concurrency was 25. Hardware headroom limited testing. These subsecond to roughly one-second runs do not establish sustained capacity.

## Startup and frontend

Spring test-context startup to the benchmark test was 15.59 s before and 14.81 s after. This includes test initialization and does not measure packaged application startup. The browser run measured 11.26 s to the backend's health response using the test classpath and a test-only clock. The packaged backend was separately verified to start on MySQL.

| Production assets | Before | After |
|---|---:|---:|
| JavaScript, raw bytes | 548,246 | 571,471 |
| JavaScript, gzip bytes | 183,366 | 191,628 |
| CSS, raw bytes | 24,296 | 24,296 |
| CSS, gzip bytes | 5,528 | 5,528 |

Total JavaScript grew 4.2% raw and 4.5% gzip. The admin page chunk fell from approximately 190 kB to 33 kB with Chart.js moved to a separately loaded chunk. The total includes all lazy chunks.

Five cache-disabled Chrome production-preview navigations measured landing FCP and LCP of 456–572 ms, with a median of 488 ms. Load event times were 82–121 ms. A comparable pre-change browser paint measurement was not captured, so no paint improvement percentage is claimed.

## Artifacts and reproduction

See [baseline](benchmarks/phase11/baseline.json), [optimized](benchmarks/phase11/optimized.json), [browser timing](benchmarks/phase11/browser-performance.json) and [bundle measurements](benchmarks/phase11/bundle-optimized.json). Run the isolated benchmark using the command in [Load testing](../docs/LOAD_TESTING.md). Reproducing the original baseline requires the pre-optimization source revision.
