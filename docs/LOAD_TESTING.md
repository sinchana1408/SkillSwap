# Local load testing

The opt-in `Phase11Benchmark` runs through a real loopback HTTP server backed by a newly initialized MySQL 8.4.13 instance. It refuses to run without the isolated-test guard. The verification script creates and removes only its own GUID-named data directory.

The deterministic dataset includes 100, 1,000, 5,000 and 10,000 fictional candidates. Each has two skills and a weekly interval. Matching runs three warm-ups and seven timed requests at each size. Endpoint checks use the same warm-up and sample counts. The mixed test at 1,000 candidates uses six requests per worker at concurrency 1, 5, 10 and 25. HTTP failures are counted as errors. The reported percentiles use nearest rank. The short runs are sensitive to JVM warm-up and background activity.

SQL statistics come from differences in MySQL Performance Schema statement digests. They include authentication queries and report server execution time. CPU is process CPU time divided by elapsed wall time, expressed as a percentage of one core. Heap and active Hikari connections are sampled during the mixed test.

The machine had 12 logical processors and 7.74 GiB physical RAM, with approximately 1.69 GiB available during inspection. The test stopped at 25 workers to leave room for MySQL, Chrome and the operating system. Fifty concurrent users were not tested. Do not infer sustained capacity from these short local runs.

Use `scripts/verify-mysql.ps1 -MySqlHome <path> -Maven <path> -Java <path> -RunPhase11Benchmark -BenchmarkLabel optimized`. The script requires the existing isolated MySQL binaries and does not modify the Windows MySQL service.
