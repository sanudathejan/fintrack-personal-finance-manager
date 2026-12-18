# FinTrack testing strategy

## Current verification

### Frontend

From `frontend/`, use the npm scripts below.

```powershell
npm.cmd ci
npm.cmd run lint
npm.cmd run typecheck
npm.cmd test
npm.cmd run build
```

Vitest and React Testing Library cover request payloads, in-memory authentication, client validation, redirects, exact decimals, financial forms, and report errors. The build runs TypeScript and Vite and writes the bundle to `frontend/dist/`. [Vitest testing guide](https://vitest.dev/guide/)

### Playwright and accessibility

Use JDK 21, `backend/target/fintrack.jar`, installed Chrome, and the existing healthy `fintrack-db` service on port `5433`. The repository root's ignored `.env` supplies local PostgreSQL credentials. Ports `8080` and `5173` must be free. From `frontend/`, run `npm.cmd run test:e2e`. Set `FINTRACK_E2E_CHANNEL=msedge` to use installed Edge or `FINTRACK_E2E_CHANNEL=chromium` to use Playwright's installed Chromium. [Playwright browser guide](https://playwright.dev/docs/browsers)

The runner allocates a temporary `fintrack_qa_<hex>` database on the same service, starts the packaged backend and production frontend preview, and runs Playwright. It stops its child processes and drops only the database it created. The original FinTrack database, credentials, volume, and migrations remain in place. The browser run checks the authenticated owner workflow, two-user isolation, report downloads, HTTP security boundaries, five viewport sizes, large balance display, native dialog focus, and axe rules. Synthetic screenshots and downloads are ignored under `frontend/test-results/`.

The browser sizes are `1440 × 900`, `1280 × 800`, `768 × 1024`, `390 × 844`, and `320 × 720`. Inspect the captured views alongside the automated overflow and focus assertions. Browser and axe checks cover the tested Chromium scenarios.

### Backend

From `backend/` with JDK 21.

```powershell
.\mvnw.cmd clean test
.\mvnw.cmd clean package
```

The standard suite runs 169 JUnit cases. It covers entity and registration DTO validation, canonical enum names and JPA mappings, all seven repository beans, canonical email lookup, configuration, health, and security. The registration tests use the Spring Boot Jackson mapper and check password confidentiality, approved response fields, and mapping from a user persisted in H2. H2 uses a separate in-memory database for each Spring context, Hibernate create/drop, and Flyway disabled. Spring Security tests exercise the real request chain over loopback. [Authentication contract](authentication-contract.md) · [Repository layer](repository-layer.md)

The PostgreSQL smoke test is `PostgreSqlIntegrationIT`. Activate the Maven `postgres-integration` profile to run Failsafe's integration-test and verify goals. The profile fails when it finds no test. Start the existing Compose service and supply its local settings through the process environment first. From `backend/`, run `.\mvnw.cmd -Ppostgres-integration verify`. The [Docker guide](docker-database-setup.md#run-the-backend-and-integration-test) provides the exact command that loads the ignored env file without evaluating it as PowerShell.

The PostgreSQL suite runs 162 integration tests alongside the standard suite. It starts Spring Boot with `local`, checks a real JDBC connection and PostgreSQL major version, verifies Flyway V1–V8 and database health, and checks that the public health response omits internal details. Rollback-only repository tests cover owner isolation, nested contribution ownership, page totals, ordered histories, date boundaries, and exact monetary totals. Database integrity tests check index keys and ordering, monetary and date column definitions, and rejection of ownership changes that would break existing references. Query plans are measured separately in an isolated database. Standard Maven builds do not need Docker. The executable JAR excludes H2 and the test profile. [Database integrity](database-integrity.md) · [Performance benchmark](database-performance.md#benchmark)

`PostgreSqlBackendApiIT` uses two synthetic users and the real HTTP request chain to check authentication, owner scoping, numeric enum rejection, transaction pagination, balances, budget and savings calculations, dashboard and analytics totals, CSV escaping, and PDF text. It removes records belonging to its two test users after the run. [Implementation progress](implementation-progress.md)

### Known test output

Mockito's dynamic agent attachment warning on Java 21 and Maven's Windows cross-drive classpath diagnostic appeared during the final backend verification. Both suites passed. Use Maven's exit status and test reports to check the outcome of a run.

## Planned coverage

| Area | Proposed checks |
| --- | --- |
| Services | Unit-test use cases, ownership decisions, date boundaries, and `BigDecimal` rounding rules. Use Mockito for focused collaborator isolation. |
| Repositories | Verify PostgreSQL constraints, owner-scoped queries, pagination, category and transaction compatibility, and financial aggregates. Use PostgreSQL for dialect-dependent behavior. |
| Flyway migrations | Validate a clean database and upgrades from an earlier schema using PostgreSQL. Check application schema validation after migration. Include recovery procedures for failed upgrades. |
| REST API | Verify request DTO validation, status codes, error bodies, filters, sorting, pagination, unauthenticated access, and access to another user's resources. |
| Financial calculations | Compare balances, period totals, budget usage, and savings progress against deterministic expected decimal values. Include exact scale, boundaries, and double-counting regressions. |
| Regression coverage | Extend the existing Vitest and Playwright suites when new routes, APIs, or supported browser targets are introduced. |
| Dependency audits | Run `npm audit` over the frontend lockfile and query the resolved Maven runtime coordinates with a trusted advisory service. Record scan scope and the result. [OSV API](https://google.github.io/osv.dev/post-v1-querybatch/) |
| Continuous integration | The workflow definitions run frontend lint, type checking, tests, and build. Backend verification packages the JAR and uses a separate PostgreSQL service. Trigger checks on GitHub to verify the remote runner configuration. |

Keep test data synthetic and deterministic. Use unique IDs or isolated database contexts, clean only resources created by a test, and keep saved reports free of secrets and personal data. Add a focused regression test for each fixed behavior when the existing suite cannot catch it.
