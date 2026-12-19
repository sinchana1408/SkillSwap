# Continuous integration

[The CI workflow](../.github/workflows/ci.yml) runs on pull requests and pushes to `main` and `develop`. It has read-only repository permissions, pinned action revisions, timeouts and cancellation of superseded runs. It has no deployment or image publishing step and does not require repository secrets.

| Job | Checks |
|---|---|
| Backend | Java 17 Maven clean verify, H2 tests and JaCoCo coverage |
| MySQL | A disposable MySQL 8.4.13 container and the backend integration suite |
| Frontend | Locked npm installation, tests, Vite build and npm audit |
| Maven security | Runtime dependency inventory and OSV advisory checks |
| Containers | Compose validation, image build, health and local smoke checks |

Artifacts contain sanitized test summaries, coverage XML, frontend test results, build size and audit reports. They are retained for 14 days. The workflow generates temporary random database and signing credentials on the runner and avoids uploading environment files or dumps.

The Maven security job fails when OSV reports an affected runtime dependency. The known Spring advisories therefore block a clean security gate until a supported fix is available. See [deployment readiness](DEPLOYMENT_READINESS.md). Workflow syntax and local structural checks were validated in Phase 12. Remote GitHub Actions execution remains pending.

Useful local checks

```powershell
mvn -f backend/pom.xml -Pcoverage clean verify
npm --prefix frontend ci
npm --prefix frontend test
npm --prefix frontend run build
node scripts/validate-deployment.mjs
```

The dependency checks use the current Maven runtime tree and npm lockfile.

```powershell
mvn -f backend/pom.xml dependency:tree '-Dscope=runtime' '-DoutputType=json' '-DoutputFile=target/dependency-tree.json'
node scripts/ci-maven-audit.mjs
npm audit --prefix frontend --audit-level=high
```

The Maven audit currently exits with a failure for the documented Spring findings.
