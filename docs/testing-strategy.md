# FinTrack testing strategy

## Current verification

### Frontend

From `frontend/`, use the existing npm scripts.

```powershell
npm.cmd ci
npm.cmd run lint
npm.cmd run build
```

`npm run lint` invokes Oxlint. Earlier one-off ESLint checks used temporary tooling outside the repository. The project build runs `tsc -b` followed by `vite build` and writes output to `frontend/dist/`. The repository currently provides no frontend unit-test runner or coverage pipeline.

For browser checks, start Vite and verify the welcome screen at desktop and narrow mobile widths. Check theme tokens, icon rendering, readable text, focus, horizontal scrolling, and console errors. For configuration changes, verify supported environment values, input rejection, and exclusion of backend settings from client assets.

### Backend

From `backend/` with JDK 21.

```powershell
.\mvnw.cmd clean test
.\mvnw.cmd clean package
```

The standard suite runs 110 JUnit cases. It covers user, account, category, transaction, budget, and savings goal validation and serialization, configuration binding and validation, an isolated H2 datasource, health, disabled documentation by default, local documentation, production profile restrictions, CORS, protected requests, and CSRF. H2 uses a separate in-memory database for each Spring context, Hibernate create/drop, and Flyway disabled. Mockito comes from the Spring Boot test starter. Spring Security tests exercise the real request chain over loopback.

The PostgreSQL smoke test is `PostgreSqlIntegrationIT`. Activate the Maven `postgres-integration` profile to run Failsafe's integration-test and verify goals. The profile fails when it finds no test. Start the existing Compose service and supply its local settings through the process environment first. From `backend/`, run `.\mvnw.cmd -Ppostgres-integration verify`. The [Docker guide](docker-database-setup.md#run-the-backend-and-integration-test) provides the exact command that loads the ignored env file without evaluating it as PowerShell.

The PostgreSQL suite runs 103 integration tests. It starts Spring Boot with `local`, checks a real JDBC connection and PostgreSQL major version, verifies Flyway V1–V6 and database health, and checks that the public health response omits internal details. Rollback-only tests cover user, account, category, transaction, budget, and savings goal persistence. Budget coverage includes same-owner expense categories, canonical months, monthly uniqueness, and overspending. Savings goal coverage includes restrictive ownership, exact targets, calendar deadlines, database-generated timestamps, and preservation of existing ledger records. Standard Maven builds do not need Docker. The executable JAR excludes H2 and the test profile.

### Known test output

Mockito's dynamic agent attachment warning on Java 21 and Maven's Windows cross-drive classpath diagnostic recurred during Task 16. Both suites passed, and the earlier Surefire fork-shutdown warning did not recur. Use Maven's exit status and test reports to check the outcome of a run.

## Planned coverage

| Area | Proposed checks |
| --- | --- |
| Services | Unit-test use cases, ownership decisions, date boundaries, and `BigDecimal` rounding rules. Use Mockito for focused collaborator isolation. |
| Repositories | Verify PostgreSQL constraints, owner-scoped queries, pagination, category and transaction compatibility, and financial aggregates. Use PostgreSQL for dialect-dependent behavior. |
| Flyway migrations | Validate a clean database and upgrades from an earlier schema using PostgreSQL. Check application schema validation after migration. Include recovery procedures for failed upgrades. |
| REST API | Verify request DTO validation, status codes, error bodies, filters, sorting, pagination, unauthenticated access, and access to another user's resources. |
| Financial calculations | Compare balances, period totals, budget usage, and savings progress against deterministic expected decimal values. Include exact scale, boundaries, and double-counting regressions. |
| Frontend components | Test form validation, loading and error states, keyboard navigation, responsive views, and accessible names. Select a test framework when this work starts. |
| End-to-end | Exercise sign-in and representative finance workflows after the features exist. Run against a disposable database with synthetic data. |
| Dependency audits | Run npm's audit against a trusted HTTPS registry and check the resolved Maven graph with a trusted advisory service such as OSV. Record results and review affected runtime scope. |
| CI/CD | Plan reproducible lint, type checks, builds, tests, and an isolated PostgreSQL job. Publishing, quality gates, and workflow configuration belong to future phases. |

Keep test data synthetic and deterministic. Use unique IDs or isolated database contexts, clean only resources created by a test, and keep saved reports free of secrets and personal data. Add a focused regression test for each fixed behavior when the existing suite cannot catch it.
