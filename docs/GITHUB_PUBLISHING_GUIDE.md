# GitHub publishing preparation

Suggested repository name is skillswap-peer-learning. Suggested description is “A local peer skill-exchange platform with Spring Boot, React, explainable recommendations and session scheduling.”

## Review locally

    git status --short
    git ls-files
    git ls-files --others --exclude-standard
    git diff --stat
    git log --oneline --all

This checkout initially had no commits or tracked files. Review the candidate list and the [public source audit](../reports/PUBLIC_SOURCE_AUDIT.md). The ignore rules exclude environment files, local tools, build outputs, backups, dependencies and duplicate generated reports. Inspect screenshots for confidential content. Review scanner findings without printing values. The project includes Apache-2.0 in [LICENSE](../LICENSE).

Run the [verification script](LOCAL_DEPLOYMENT.md) and inspect the [final audit](../reports/FINAL_PROJECT_AUDIT.md). Review any remaining dependency advisories. Stage only reviewed files, then inspect git diff --cached --stat and git diff --cached before committing.

## Create a public repository when approved

Create an empty public repository in GitHub using the suggested name. Leave the README and license initialization options unchecked. Configure the remote locally using the URL provided by GitHub. Replace OWNER with the intended account or organization.

    git remote -v
    git remote add origin https://github.com/OWNER/skillswap-peer-learning.git
    git remote -v

Review the branch and commit metadata. Push only after explicit approval from the project owner. The initial local commit uses a project pseudonym to avoid exposing personal identity. GitHub may show the commit as unattributed. Choose an approved GitHub no-reply identity for future commits if attribution is desired.

    git branch --show-current
    git log --oneline -5
    git push -u origin main

## After an approved push

Inspect the Actions tab for the actual workflow runs and their logs. Record failures and environment limitations. Add the description above and topics such as Java, Spring Boot, React, MySQL, JWT, Flyway and peer learning. Keep deployment and CI claims tied to observed results. No remote was created or pushed during Phase 13.
