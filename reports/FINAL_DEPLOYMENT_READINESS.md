# Final readiness decisions

The decisions apply to the local portfolio prototype. The [verification report](FINAL_VERIFICATION_REPORT.md) contains the evidence and the [privacy guide](../docs/PRIVACY_AND_DEPLOYMENT_REQUIREMENTS.md) describes public-release gates.

| Area | Decision | Evidence and blockers |
|---|---|---|
| A. Functional implementation | CONDITIONAL GO | The original peer exchange and administration modules have local test and browser evidence. Public free-text moderation and operational safeguards remain incomplete. |
| B. Local development | GO | Java 17 and Vite builds, H2 and isolated MySQL 8.4.13 suites, Flyway startup and health recovery passed. Use fictional records. |
| C. Local portfolio demonstration | CONDITIONAL GO | Native Chrome workflows and screenshots are available. Use isolated data and follow the [demo guide](../docs/DEMO_GUIDE.md). H2 data is ephemeral. |
| D. GitHub repository preparation | CONDITIONAL GO | Apache-2.0 license, ignore rules, documentation and local pattern scan are present. This checkout had no commits or tracked files. Review candidate files and approve any push explicitly. |
| E. Docker execution | UNVERIFIED | Compose and Docker configuration passed static checks. Docker and its daemon were unavailable. Image builds, container health, proxy and persistence need an actual run. |
| F. Remote CI verification | UNVERIFIED | The workflow was reviewed locally. No remote run was triggered or observed. The Maven security job is expected to fail while advisory matches remain open. |
| G. Public deployment | NO-GO | Open Spring advisories, unmoderated public text, age safeguards, staffed moderation, retention and deletion, TLS, monitoring, incident response, independent security and accessibility review remain outstanding. |

## Container verification when available

On a machine with Docker Compose v2 and sufficient storage, create a private local environment file using the project script. Review the configuration before starting containers.

    ./scripts/New-LocalEnvironment.ps1
    docker compose -f compose.yaml -f compose.demo.yaml config --quiet
    docker compose -f compose.yaml -f compose.demo.yaml up -d --build --wait
    docker compose -f compose.yaml -f compose.demo.yaml ps
    Invoke-RestMethod http://127.0.0.1:3000/api/v1/system/status
    Invoke-RestMethod http://127.0.0.1:3000/actuator/health/readiness
    docker compose -f compose.yaml -f compose.demo.yaml restart
    docker compose -f compose.yaml -f compose.demo.yaml ps
    docker compose -f compose.yaml -f compose.demo.yaml stop

Verify a fictional account and its records after restart. Stop only the project Compose stack. Preserve volumes and backups. Review the [Docker guide](../docs/DOCKER_DEPLOYMENT.md) for environment settings and resource limits.

## Remote workflow verification

After the owner approves publishing, inspect the GitHub Actions run for the exact commit. Confirm each job and its artifacts. Review the dependency audit failure before considering a release. No source was pushed during this phase.
