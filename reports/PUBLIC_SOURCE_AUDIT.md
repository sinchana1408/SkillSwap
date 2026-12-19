# Public source publication audit

## Decision

**GO for public source publication after owner approval.** The local initial commit is prepared for review. No remote was added, no push was performed and no application was deployed. Public application deployment remains **NO-GO**.

## Repository and privacy

- Before staging, the repository was on `main` with zero commits, tracked files, staged files or remotes.
- The scan checked working-tree candidates, the index, all refs and reflogs, and all 327 existing Git objects including 217 blobs. There were no commits or reachable history. Two categories of matches in the object scan were reviewed as required environment substitutions and a code expression. No credential value was found.
- Pattern checks covered private keys, common provider tokens, JWTs, bearer tokens, credential URLs, secret defaults, literal assignments, email addresses and home-directory paths. Configured local identity values were checked in memory and no matches were found. The scan does not establish the absence of every possible secret.
- The working-tree matches were required environment substitutions, code expressions, and one deliberately invalid login value in a browser test. Test-only values and generated CI credentials are confined to verification. Environment templates contain no real credentials.
- The image review covered 132 screenshot files before duplicate exclusions. Windows OCR checked 131 readable images, and the 96 distinct image contents were reviewed in contact sheets. No contact details, tokens or local identity matches were detected. Administrative report fields are masked in the captures. OCR can miss text, so review new screenshots before committing them.
- A file named `docs/screenshots/download.jpeg` was not a valid image. It is excluded from publication and remains on disk. Generated JaCoCo HTML and duplicate benchmark browser captures are also excluded and remain on disk.

## Files and configuration

The ignore rules cover environment files, local tools and logs, database files and dumps, private keys, dependency directories, build outputs, coverage output and generated report pages. The explicitly allowed environment templates and versioned Flyway SQL remain included. No source, tests or migrations were deleted. The license inventory uses standard Maven coordinates to avoid email-like version strings in automated scans.

The README, architecture diagrams and documentation links were reviewed. The link check covered 67 Markdown files and 21 Mermaid diagrams with zero missing local link targets or invalid diagram headers. Diagram rendering on GitHub remains unverified. The GitHub Actions workflow parsed successfully with five jobs, read-only repository permissions and 14 pinned action references. It uses temporary generated credentials and isolated services. Static deployment validation passed. Remote workflow execution and Docker execution remain unverified. The Maven security job is expected to fail while its advisory findings remain open.

The final offline verification passed 103 H2 tests and 23 frontend tests. The frontend production build passed. Earlier isolated MySQL and Chrome verification is recorded in the [final verification report](FINAL_VERIFICATION_REPORT.md).

The staged index was scanned again. Its findings matched the reviewed working-tree expressions and invalid test login value. Git's whitespace check reported 175 blank-line-at-end warnings and 10 trailing-whitespace warnings in the initial import. Existing source formatting and migration content were preserved.

## Security advisories

The local OSV scan matched Spring Framework 6.2.19 for [CVE-2026-47884](https://spring.io/security/cve-2026-47884/), [CVE-2026-47890](https://spring.io/security/cve-2026-47890/) and [CVE-2026-59281](https://spring.io/security/cve-2026-59281/). The [security review](../docs/PHASE_13_SECURITY_REVIEW.md) describes application exposure, vendor fix versions and upgrade options. The advisories remain unsuppressed.

Public deployment also requires age-appropriate access, staffed moderation, privacy and retention controls, operational security and independent reviews. Public source publication does not authorize deployment.

## Publishing

The initial local commit uses a project pseudonym and a reserved example email to avoid disclosing personal identity. GitHub may show it as unattributed. The [publishing guide](../docs/GITHUB_PUBLISHING_GUIDE.md) contains the commands for creating the remote after approval. Review the commit and repository visibility before pushing.
