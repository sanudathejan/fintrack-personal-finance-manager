# FinTrack — Personal Finance Manager

**Track smarter. Spend better.**

FinTrack 1.0.0 is a full-stack portfolio MVP for tracking spending, planning monthly budgets, and saving toward goals. Each user has a private ledger with balances and reports calculated by the backend.

![FinTrack dashboard showing synthetic balances, spending, and income trends](docs/screenshots/dashboard.jpg)

| Workspace | Mobile |
| --- | --- |
| ![FinTrack transaction filters and history with synthetic entries](docs/screenshots/transactions.jpg) | <img src="docs/screenshots/mobile.jpg" width="220" alt="FinTrack mobile dashboard with synthetic balances"> |

The screenshots are from the running application and contain synthetic data.

## Features

- Register and sign in with Argon2id password protection and short-lived bearer sessions.
- Manage bank, cash, and savings accounts, income and expense categories, and transactions.
- Search, filter, sort, and page through the ledger. See balances and monthly cash flow.
- Track budget utilization and savings contributions, and compare monthly or category trends.
- Export a date range as CSV or PDF. Edit your display name and choose light, dark, or system appearance.

## Stack and architecture

| Layer | Technology |
| --- | --- |
| Browser | React 19, TypeScript, Vite, Tailwind CSS v4, React Router, Axios, React Hook Form, Zod, Recharts |
| API | Java 21, Spring Boot, Spring Security, Spring Data JPA, Maven Wrapper |
| Database | PostgreSQL 17 and Flyway |
| Operations | Docker Compose, NGINX, and GitHub Actions workflow definitions |
| Verification | JUnit, Vitest, React Testing Library, Playwright, and axe |

```mermaid
flowchart LR
    Browser["React browser app"] -->|"HTTP on loopback or HTTPS through ingress"| Web["NGINX static files and SPA routing"]
    Web -->|"Same-origin /api/v1"| API["Spring Boot and Spring Security"]
    API -->|"JDBC on private network"| DB[("PostgreSQL 17")]
    DB --> Store[("Release data volume")]
```

```mermaid
erDiagram
    USERS ||--o{ ACCOUNTS : owns
    USERS ||--o{ CATEGORIES : owns
    USERS ||--o{ TRANSACTIONS : records
    USERS ||--o{ BUDGETS : defines
    USERS ||--o{ SAVINGS_GOALS : sets
    ACCOUNTS ||--o{ TRANSACTIONS : contains
    CATEGORIES ||--o{ TRANSACTIONS : classifies
    CATEGORIES ||--o{ BUDGETS : scopes
    SAVINGS_GOALS ||--o{ SAVINGS_CONTRIBUTIONS : receives
```

[Architecture](docs/architecture.md) · [Database schema](docs/database-design.md) · [Ownership constraints](docs/database-integrity.md)

## Start the release stack

Install Docker with Compose and generate the ignored `.env.release` file following the deployment guide. Keep three separate secret values for PostgreSQL administration, the application login, and JWT signing. [Deployment setup](docs/deployment-guide.md#start-the-release-stack) · [Variable reference](docs/environment-configuration.md#release-compose-variables)

```powershell
docker compose --env-file .env.release -f compose.release.yml up --build --wait
```

Open [FinTrack](http://localhost:8088). The API is under `/api/v1` on the same origin, and [web health](http://localhost:8088/healthz) checks NGINX. The release stack has its own persistent database volume. Its PostgreSQL service has no published port. Stop the stack with `docker compose --env-file .env.release -f compose.release.yml down`. The release volume is retained.

## Run in development

Install JDK 21, Node.js 24, and Docker. Set `JAVA_HOME` to JDK 21. Follow the database guide to create the ignored root `.env`, start the PostgreSQL-only Compose service, and launch Spring Boot with the `local` profile. The verified development database uses host port `5433`. [Developer setup](docs/development-guide.md) · [Database commands](docs/docker-database-setup.md#run-the-backend-and-integration-test)

In a separate terminal, work from the repository root.

```powershell
Set-Location frontend
npm.cmd ci
npm.cmd run dev
```

| Address | Purpose |
| --- | --- |
| [localhost:5173](http://localhost:5173) | Vite development app |
| [localhost:8080/actuator/health](http://localhost:8080/actuator/health) | Development backend health |
| [Swagger UI](http://localhost:8080/swagger-ui/index.html) | Interactive API reference under the `local` profile |

[REST API](docs/api-documentation.md) · [Authentication contract](docs/authentication-contract.md) · [Frontend integration](docs/backend-integration.md)

## Verify

| Directory | Commands |
| --- | --- |
| `frontend/` | `npm.cmd ci`, `npm.cmd run lint`, `npm.cmd run typecheck`, `npm.cmd test`, `npm.cmd run build` |
| `backend/` | `.\mvnw.cmd clean test`, `.\mvnw.cmd clean package`, `.\mvnw.cmd -Ppostgres-integration verify` with the local database environment |
| `frontend/` with a packaged backend | `npm.cmd run test:e2e` against a temporary PostgreSQL database |

On macOS or Linux, use `npm` and `./mvnw`. Hosted frontend CI passed. Hosted backend CI stopped during job setup, and the corrected Java action pin awaits a new GitHub Actions run. [Frontend run](https://github.com/sanudathejan/fintrack-personal-finance-manager/actions/runs/50267015846) · [Backend run](https://github.com/sanudathejan/fintrack-personal-finance-manager/actions/runs/50267015691) · [Testing guide](docs/testing-strategy.md)

## Guides and limitations

[User guide](docs/user-guide.md) · [Development](docs/development-guide.md) · [Deployment and recovery](docs/deployment-guide.md) · [Security](docs/security.md) · [Troubleshooting](docs/troubleshooting.md) · [Release notes](docs/release-notes.md) · [Roadmap](docs/roadmap.md) · [Contributing](CONTRIBUTING.md)

FinTrack uses one LKR ledger per user and manual entries. Reloading the app requires sign-in. The MVP does not include bank synchronization, currency conversion, email verification, or password recovery. Hosted operation requires an HTTPS ingress and an operator-managed backup and monitoring policy. [Release limits](docs/release-notes.md#compatibility-and-limits)

**Author** · [Sanuda Thejan](https://github.com/sanudathejan)

**License** · [MIT](LICENSE)
