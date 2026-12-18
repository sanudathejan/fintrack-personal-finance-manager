# Contributing to FinTrack

## Set up and branch

Follow the [development guide](docs/development-guide.md) to configure JDK 21, Node.js, Docker, PostgreSQL, and local environment files. Use the [roadmap](docs/roadmap.md) and repository issues to identify the intended scope. Update your local `main` and create a focused feature branch such as `feat/account-validation` or `docs/local-setup`.

```powershell
git switch main
git pull --ff-only
git switch -c docs/local-setup
```

## Implement and verify

1. Review the affected configuration, existing implementation, and tests. Keep changes scoped to one understandable outcome and follow nearby formatting.
2. Add or update tests for changed behavior, including validation, owner isolation, and money calculations when relevant. Use synthetic data.
3. From `frontend/`, run `npm.cmd run lint`, `npm.cmd run typecheck`, `npm.cmd test`, and `npm.cmd run build`. Run the Maven suites from `backend/` and the isolated Playwright runner for workflow changes. For Docker changes, use the separate release project. [Testing strategy](docs/testing-strategy.md) · [Release verification](docs/deployment-guide.md)
4. Update setup, API, security, or architecture documentation affected by the change. Label proposals clearly and check relative links.
5. Review the staged diff for unrelated changes and sensitive information. Keep database passwords, signing material, private keys, actual `.env` files, and personal financial data out of Git.

## Commit and submit

Use [Conventional Commits](https://www.conventionalcommits.org/en/v1.0.0/) with a concise description of one meaningful, tested change. The examples show commit format for possible FinTrack work.

| Type | Example |
| --- | --- |
| `feat` | `feat(accounts): add account creation validation` |
| `fix` | `fix(security): restrict category lookup to the current owner` |
| `docs` | `docs: explain the local PostgreSQL port mapping` |
| `style` | `style: format the transaction DTO without behavior changes` |
| `refactor` | `refactor(budgets): extract month-boundary calculation` |
| `perf` | `perf(analytics): aggregate category totals in PostgreSQL` |
| `test` | `test: cover unauthorized goal contribution requests` |
| `build` | `build: update the pinned Maven Wrapper distribution` |
| `ci` | `ci: run the PostgreSQL smoke test with an isolated service` |
| `chore` | `chore: update the local PostgreSQL image patch version` |

Commit real changes as they are made and verified. Push the feature branch when authorized and open a pull request against `main`. Describe the problem, the solution, exact checks run, known limitations, and any configuration or database impact. Use sanitized screenshots or logs when they help reviewers.

Reviewers should check correctness, ownership and secret boundaries, failure paths, migration safety, test evidence, and documentation accuracy. Respond to feedback with focused fixes and rerun affected checks.

## Report a bug or propose a feature

For a bug, provide the version or commit, platform, steps to reproduce, expected result, actual result, and sanitized diagnostics. For a feature, explain the user problem, a proposed scope, acceptance criteria, and any data or API impact. Discuss changes that affect authentication, money, migrations, or retention before implementation. Report sensitive security findings privately to the maintainer.
