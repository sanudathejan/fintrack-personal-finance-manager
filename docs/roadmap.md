# FinTrack development roadmap

The task ranges organize development milestones. Scope and acceptance criteria guide work and review. A commit represents a meaningful, verified change.

| Phase | Tasks | Status | Milestone acceptance criteria |
| --- | --- | --- | --- |
| 1. Project Initialization | 01–10 | Completed | A developer can start the frontend, backend, and isolated database, run both Maven suites, and follow accurate project documentation. |
| 2. Database Development | 11–20 | Completed | Versioned PostgreSQL migrations, entities, and repositories enforce ownership and relational integrity. Clean install and upgrade paths are verified. |
| 3. Authentication and Security | 21–30 | Completed | Registration, login, and session behavior are documented and tested. Credentials and signing material remain private, and unauthorized access is rejected. |
| 4. Core Financial Backend | 31–40 | Completed | Owner-scoped accounts, categories, and transactions have validated REST contracts and accurate balance calculations. |
| 5. Advanced Backend Features | 41–50 | Completed | Budgets, savings goals, contributions, and financial aggregations have verified business rules and consistent error behavior. |
| 6. Frontend Foundation | 51–60 | Completed | Responsive navigation, live registration and login, protected routes, themes, and a backend-powered dashboard were verified in Chrome. |
| 7. Financial Management UI | 61–70 | Completed | Dashboard, accounts, transactions, categories, monthly budgets, and savings goals are verified against the live API. |
| 8. Advanced Frontend Features | 71–80 | Completed | Verified responsive analytics, date-range filters, precise tooltips, and profile-backed theme preferences. |
| 9. Reporting and Quality Assurance | 81–90 | Completed | Verified the full owner workflow, cross-user isolation, CSV and PDF exports, five viewport sizes, accessibility checks, and dependency advisories. |
| 10. DevOps and Release | 91–100 | Local acceptance complete, backend CI rerun pending | The isolated release stack and operational documentation are verified locally. Hosted frontend CI passed. Hosted backend CI awaits verification of the corrected Java action pin. |

## Phase 1 task record

| Task | Deliverable | Status |
| --- | --- | --- |
| 01 | Initial project README | Completed |
| 02 | Repository ignore rules | Completed |
| 03 | React, TypeScript, and Vite setup | Completed |
| 04 | Spring Boot backend and Maven Wrapper | Completed |
| 05 | Tailwind CSS and design foundation | Completed |
| 06 | Frontend dependencies and class-name utility | Completed |
| 07 | Backend dependencies, security, OpenAPI, and H2 smoke testing | Completed |
| 08 | Environment configuration, profiles, and CORS | Completed |
| 09 | PostgreSQL Compose service, Flyway initialization, and integration testing | Completed |
| 10 | Architecture and development documentation | Completed |

## Phase 2 task record

| Task | Deliverable | Status |
| --- | --- | --- |
| 11 | User entity and first Flyway migration | Completed |
| 12 | Account entity and Flyway V2 | Completed |
| 13 | Category entity, shared transaction type, and Flyway V3 | Completed |
| 14 | Transaction entity and Flyway V4 | Completed |
| 15 | Budget entity and Flyway V5 | Completed |
| 16 | Savings goal entity and Flyway V6 | Completed |
| 17 | Savings contribution entity and Flyway V7 | Completed |
| 18 | Domain enumeration audit and contract verification | Completed |
| 19 | Spring Data JPA repositories and PostgreSQL query verification | Completed |
| 20 | PostgreSQL index benchmark, integrity audit, and Flyway V8 | Completed |

Phase 2 acceptance verified all seven core tables, entities, and repositories, the three domain enumerations, exact monetary storage and aggregation, and database ownership constraints. The final JAR clean-installed V1–V8 in isolation, and the existing local database upgraded from V7 to V8 with unchanged financial records and prior checksums. [Database performance](database-performance.md) · [Database integrity](database-integrity.md)

## Phase 3 task record

| Task | Deliverable | Status |
| --- | --- | --- |
| 21 | Registration request and response DTOs | Completed |

Tasks 22–30 cover Argon2id password encoding, registration, login, JWT authentication, and protected profile and logout endpoints. The Maven suites and packaged backend verified the authentication workflow. [Authentication contract](authentication-contract.md)

## Backend verification record

| Tasks | Verified scope | Status |
| --- | --- | --- |
| 31–40 | Accounts, categories, transactions, balance calculations, filters, pagination, and owner scoping | Completed |
| 41–50 | Budgets, savings goals and contributions, dashboard, and analytics | Completed |
| 81–82 | CSV and PDF report endpoints and agreement with financial totals | Completed |
| 87–88 | Maven verification and packaged-backend HTTP workflows against PostgreSQL | Completed |

The backend verification record gives the Maven and HTTP results. [Implementation progress](implementation-progress.md)

## Phase 6 verification record

Tasks 51–60 deliver the React Router foundation, shared UI components, public landing and authentication pages, the protected workspace layout, a centralized Axios client, in-memory bearer sessions, light/dark/system themes, and a dashboard backed by `GET /api/v1/dashboard`. Chrome verified signup, login, dashboard access, and logout at desktop and mobile widths. Frontend lint and the production build passed. [Implementation progress](implementation-progress.md#frontend-foundation)

## Advanced frontend verification

The workspace now includes budgets, savings goals and contribution history, financial analytics, report downloads, and settings. The live browser tests verified derived values, ownership, downloadable file contents, and settings persistence. [Implementation progress](implementation-progress.md#advanced-financial-frontend)

## Quality assurance verification

Vitest and React Testing Library cover frontend validation and session behavior. Playwright and axe verified the full authenticated workflow, report downloads, HTTP security boundaries, narrow-screen layout, and dialog focus against a disposable PostgreSQL database. The Maven suites and dependency advisory checks also passed. [Verification results](implementation-progress.md#quality-assurance) · [Testing strategy](testing-strategy.md)

## Phase 10 task record

| Task | Implementation and verification | Status |
| --- | --- | --- |
| 91 | Multi-stage Java 21 backend image, executable JAR, and internal health check | Completed |
| 92 | Multi-stage frontend image with NGINX, SPA fallback, and asset caching | Completed |
| 93 | Separate release Compose project with private PostgreSQL networking and startup dependencies | Completed |
| 94 | Production profile, least-privilege database login, persistent storage, and image secret checks | Completed |
| 95 | Frontend CI workflow with lockfile install, lint, TypeScript, tests, and build | Hosted checks passed, including 18 tests. Final sign-off awaits Task 96. [Frontend run](https://github.com/sanudathejan/fintrack-personal-finance-manager/actions/runs/50267015846) |
| 96 | Java 21 backend CI workflow with isolated PostgreSQL, tests, and JAR packaging | Hosted setup failed because GitHub could not resolve the Java action SHA. The corrected pin needs a new hosted run. [Backend run](https://github.com/sanudathejan/fintrack-personal-finance-manager/actions/runs/50267015691) |
| 97 | Developer, API, architecture, database, security, environment, testing, user, and troubleshooting documentation | Completed |
| 98 | Local release operations, health checks, backup recovery, and persistence across container recreation | Completed |
| 99 | 1.0.0 release notes, verified screenshots, and portfolio README | Completed |
| 100 | Local full-stack acceptance, dependency checks, and documentation link review | Completed |

The release review retained the verified completion records for tasks 01–90 and verified eight Phase 10 tasks locally. **98 of 100 tasks are complete.** Tasks 95 and 96 receive joint sign-off after both hosted workflows pass. The repository owner needs to push the corrected backend workflow and verify the new run. [Release verification](implementation-progress.md#release-100) · [Release notes](release-notes.md)
