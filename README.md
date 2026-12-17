# FinTrack – Personal Finance Manager

> Track smarter. Spend better.

![React 19](https://img.shields.io/badge/React-19-087EA4)
![TypeScript 7](https://img.shields.io/badge/TypeScript-7-3178C6)
![Spring Boot 4](https://img.shields.io/badge/Spring%20Boot-4-3F8624)
![PostgreSQL 17](https://img.shields.io/badge/PostgreSQL-17-336791)
[![MIT License](https://img.shields.io/badge/License-MIT-65758B)](LICENSE)

FinTrack is a personal finance manager in development. It is designed to bring income, expenses, budgets, and savings goals into one view. Phase 1 is complete with a verified local development stack and documented product designs.

## Current functionality

- Responsive React welcome screen, Tailwind design tokens, and validated public frontend settings.
- Spring Boot backend with a public health endpoint, local-only Swagger and OpenAPI, configuration profiles, CORS, and CSRF protection.
- A PostgreSQL Compose service with loopback binding and persistent storage. The backend connects through HikariCP and Flyway has initialized its migration history.
- Standard H2-based backend tests and a separately activated real PostgreSQL smoke test.

Planned features include registration and login, accounts and categories, income and expense tracking, monthly budgets, savings goals, an interactive dashboard, analytics, and CSV and PDF reporting. The [planned API](docs/api-documentation.md) and [data model](docs/database-design.md) show the intended contracts.

## Stack and architecture

| Tier | Technology |
| --- | --- |
| Frontend | React 19.3.1, TypeScript 7.0.2, Vite 8.4.1, Tailwind CSS 4.3.5 |
| Backend | Java 21, Spring Boot 4.2.0, Spring Security, Spring Data JPA, Maven Wrapper 3.10.2 |
| Data | PostgreSQL 17.12, HikariCP, Flyway |
| Local development and tests | Docker Compose for PostgreSQL, JUnit and H2 for standard backend tests, and Failsafe for the PostgreSQL smoke test |

React and Spring Boot run on the host. Spring Boot uses JDBC to connect to a loopback-published PostgreSQL service in Docker. The planned REST interface between the frontend and backend is `/api/v1`. [Architecture and diagrams](docs/architecture.md)

```text
fintrack-personal-finance-manager/
├── frontend/           React application
├── backend/            Spring Boot application and Maven Wrapper
├── docs/               Setup guides and planned designs
├── docker-compose.yml  Local PostgreSQL service
└── .env.example        Backend and Compose configuration template
```

## Quick start

Install Git, JDK 21, Node.js 24 with npm, and Docker Desktop with a Linux engine. The verified setup used Java 21.0.13.1, Node.js 24.11.1, npm 11.7.0, Docker Engine 29.9.3, and Compose 5.7.1. Set `JAVA_HOME` to JDK 21 before running the wrapper.

```powershell
git clone https://github.com/sanudathejan/fintrack-personal-finance-manager.git
Set-Location fintrack-personal-finance-manager
```

1. Follow the [database guide](docs/docker-database-setup.md) to create the ignored root `.env` with a random database password if it is absent. Copy `frontend/.env.example` to `frontend/.env.local` only if you need overrides and the destination does not exist.
2. The verified developer configuration uses `DB_PORT=5433` and `DB_URL=jdbc:postgresql://localhost:5433/fintrack` because another PostgreSQL process occupies `5432`. The tracked example uses `5432`. Choose a free port and keep the JDBC URL in sync with the mapping.
3. From the root, run the following and wait for `fintrack-db` to report healthy.

   ```powershell
   docker compose config --quiet
   docker compose up -d postgres
   docker compose ps
   ```

4. Start the backend with the `local` profile using the [root env-file launcher](docs/docker-database-setup.md#run-the-backend-and-integration-test). If you already supplied backend variables to your PowerShell or IDE run configuration, run `.\mvnw.cmd spring-boot:run` from `backend/`. Compose reads the root `.env` for interpolation. Spring Boot receives its values through the backend process environment.
5. In a separate terminal, run the frontend.

   ```powershell
   Set-Location frontend
   npm.cmd ci
   npm.cmd run dev
   ```

| Local address | Purpose |
| --- | --- |
| [Frontend](http://localhost:5173) | Vite dev server |
| [Backend health](http://localhost:8080/actuator/health) | Public backend readiness check |
| [Swagger UI](http://localhost:8080/swagger-ui/index.html) | Interactive documentation with the explicit `local` profile |
| [OpenAPI JSON](http://localhost:8080/v3/api-docs) | Generated backend documentation with the explicit `local` profile |

Use `Ctrl+C` to stop each app. Use `docker compose stop postgres` to stop the database and preserve its volume. On macOS or Linux, use `npm` instead of `npm.cmd` and `./mvnw` instead of `.\mvnw.cmd`.

## Verification

| From | Command |
| --- | --- |
| `frontend/` | `npm.cmd run lint` and `npm.cmd run build` |
| `backend/` | `.\mvnw.cmd clean test` and `.\mvnw.cmd clean package` |
| `backend/` with a healthy PostgreSQL service and backend environment supplied | `.\mvnw.cmd -Ppostgres-integration verify` |

The standard Maven suite runs 165 tests without Docker, including registration DTO validation and serialization. The PostgreSQL profile checks JDBC, Flyway, health, and queries for all seven core tables against the local database. For the npm certificate workaround, port conflicts, or connection troubleshooting, see the [development guide](docs/development-guide.md).

## Documentation and roadmap

| Guide | Contents |
| --- | --- |
| [Development guide](docs/development-guide.md) | Prerequisites, setup, conventions, and troubleshooting |
| [Environment configuration](docs/environment-configuration.md) and [Docker database setup](docs/docker-database-setup.md) | Variables, profiles, database startup, and opt-in test commands |
| [Architecture](docs/architecture.md) and [security](docs/security.md) | Current system boundaries and planned application design |
| [Database design](docs/database-design.md) and [domain enumerations](docs/domain-enumerations.md) | Implemented schema, ownership constraints, and persisted enum values |
| [Repository layer](docs/repository-layer.md) | Implemented owner-scoped queries, pagination, and monetary aggregates |
| [Database performance](docs/database-performance.md) and [integrity](docs/database-integrity.md) | Index inventory, measured query plans, and ownership controls |
| [API documentation](docs/api-documentation.md) | Operational endpoints and planned REST contracts |
| [Authentication contract](docs/authentication-contract.md) | Registration DTOs, password validation, and planned HTTP behavior |
| [Testing strategy](docs/testing-strategy.md) | Existing verification and planned test coverage |
| [Frontend dependencies](docs/frontend-dependencies.md) and [backend dependencies](docs/backend-dependencies.md) | Library roles and dependency management |
| [Roadmap](docs/roadmap.md) and [contribution guide](CONTRIBUTING.md) | Phase milestones and contribution workflow |

Phase 2 delivers the seven PostgreSQL tables, JPA entities and repositories, the three domain enums, and the verified index and ownership design. Authentication, application services, and financial REST APIs remain planned.

## Author and license

**Sanuda Thejan** · [GitHub](https://github.com/sanudathejan) · [Portfolio](https://sanudathejan.online)

FinTrack is available under the [MIT License](LICENSE).
