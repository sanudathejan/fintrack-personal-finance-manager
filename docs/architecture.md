# FinTrack architecture

FinTrack is a personal finance manager designed to help people track money, plan budgets, and follow savings goals. The current project establishes the frontend, backend, and database boundaries. The financial application will be built on those boundaries in later phases.

## Current three-tier architecture

```mermaid
flowchart LR
    UI["Browser and React welcome screen"]
    Web["Spring Boot MVC and Security"]
    DB[("PostgreSQL 17")]
    Operator["Developer or health probe"]
    Operator -->|"HTTP health or local documentation"| Web
    UI -.->|"Planned JSON requests under /api/v1"| Web
    Web -->|"JDBC through HikariCP"| DB
```

| Tier | Current responsibilities | Planned responsibilities |
| --- | --- | --- |
| React and TypeScript | Renders the responsive welcome screen with Tailwind, Lucide, and Inter. Validates public runtime settings from Vite with Zod. | Owns routes, forms, UI state, and presentation. Requests data from the API using the configured base URL. |
| Spring Boot | Provides the HTTP runtime, public health, local API documentation, Spring Security, profile configuration, and Spring Data JPA repositories. | Owns authentication, input validation, resource authorization, financial calculations, and versioned REST contracts. |
| PostgreSQL | Persists data on a local Docker volume. Flyway V1–V7 create all seven core application tables and V8 adds the owner/type/date transaction index. Hibernate validates the schema. | Supports future financial services and further optimization based on production workloads. |

Vite exposes public settings through `import.meta.env`. `frontend/src/config/env.ts` validates application name, API base URL, and currency. The development API URL defaults to `http://localhost:8080/api/v1`. The production frontend defaults to same-origin `/api/v1`. Backend credentials and signing material belong in the backend process environment.

| Spring profile | Behavior |
| --- | --- |
| Default | Public health and protected application requests. OpenAPI is disabled and embedded database fallback is disabled. |
| `local` | Loopback binding, explicitly enabled Swagger and OpenAPI, PostgreSQL through `DB_URL`, Hibernate schema validation, and Flyway. |
| `prod` | Container-compatible binding, explicit datasource and HTTPS CORS origins, sanitized error responses, schema validation, and Flyway. Production disables the local documentation rules when both profiles are active. |
| `test` | Test-resource H2 databases with Hibernate create/drop and Flyway disabled. The executable JAR excludes this profile. |

[Environment settings](environment-configuration.md) documents defaults and profile activation. [Security](security.md) explains the filter chain, CORS, and CSRF. The only public application endpoint in the default security policy is `GET /actuator/health`. Local documentation has its own explicit exceptions.

## Backend layers

Registration request validation and public profile mapping are implemented as DTOs. The registration controller and service remain planned. [Registration contract](authentication-contract.md)

```mermaid
flowchart TD
    Http["Financial REST controller (planned)"]
    Dto["Request and response DTOs (registration implemented)"]
    Service["Application service (planned)"]
    Repo["Spring Data JPA repository (implemented)"]
    Entity["JPA entities and constraints"]
    Db[("PostgreSQL")]
    Errors["Controller advice and stable error responses"]
    Http --> Dto
    Http --> Service
    Service --> Repo
    Repo --> Entity
    Entity --> Db
    Http -.-> Errors
```

- Controllers bind HTTP input to DTOs, apply Jakarta Bean Validation, and map results to HTTP responses. Entities stay behind the API boundary.
- Services apply business rules, check ownership from the authenticated principal, coordinate repositories, and define transaction boundaries for related writes.
- Repositories implement owner-scoped lookups, paginated history, and exact monetary sums. PostgreSQL constraints help preserve integrity. Future services will select the repository methods and authorize access from the authenticated identity. [Repository layer](repository-layer.md)
- A planned `@RestControllerAdvice` will map validation failures, missing resources, and business conflicts to one error contract. Security failures are handled at the filter boundary. Logs may retain a correlation ID while client responses omit internal details. [Planned REST contracts](api-documentation.md)

## Planned authentication request flow

```mermaid
sequenceDiagram
    participant C as Browser client
    participant A as Authentication API
    participant U as User service and data store
    participant S as Security filter chain
    participant R as Protected API
    C->>A: Submit login credentials over HTTPS
    A->>U: Find normalized email and verify BCrypt hash
    alt Credentials are valid
        A-->>C: Issue a short-lived signed access token
        C->>S: Call a protected endpoint with the access token
        S->>S: Validate token claims and signature
        S->>R: Pass authenticated principal
        R->>R: Check resource ownership
        R-->>C: Return authorized data or an error
    else Credentials are invalid
        A-->>C: Return 401 with a generic error
    end
```

Token storage and transport will be finalized during authentication development. The current filter chain preserves CSRF protection. A bearer header and a cookie-backed flow carry different exposure and CSRF trade-offs. Logout and revocation will depend on the model selected. [Authentication security design](security.md)

## Current local Docker database

```mermaid
flowchart LR
    subgraph Host["Developer machine"]
        Front["React and Vite at localhost:5173"]
        Back["Spring Boot at localhost:8080"]
        Port["Loopback PostgreSQL port 5433"]
        Front -.->|"Planned API traffic"| Back
        Back -->|"JDBC"| Port
    end
    subgraph Docker["Docker Compose"]
        Db["fintrack-db PostgreSQL at container port 5432"]
        Storage[("fintrack_data")]
        Db -->|"Mount PostgreSQL data directory"| Storage
    end
    Port -->|"5433 maps to 5432"| Db
```

The local diagram uses the verified developer-machine mapping. Other developers can select a free host port. Vite and Spring Boot run directly on the host. [Docker setup](docker-database-setup.md)

## Decisions and future deployment

- Keep a modular Spring Boot application and a relational database for the initial product. Explicit application boundaries and database transactions fit the current scope without introducing separate network services.
- Use Flyway for versioned PostgreSQL changes and Hibernate validation for local and production. V1–V7 establish the seven core tables and V8 adds the monthly transaction aggregate index. H2 remains useful for fast smoke tests, with PostgreSQL checks covering engine behavior. [Database performance](database-performance.md) · [Database integrity](database-integrity.md)
- Persist domain enum names as stable strings. PostgreSQL constrains allowed values and links category type to transactions and budgets. [Domain enumerations](domain-enumerations.md)
- Separate business dates from audit instants. Use PostgreSQL fixed-precision values and Java `BigDecimal` for financial calculations. [Planned data model](database-design.md)
- Deployment is planned. One candidate is a static frontend and Spring Boot behind a TLS-enabled ingress, preferably on one origin, with a private PostgreSQL service. Deployment ownership, secrets, observability, backups, and recovery will be finalized before release. [Roadmap](roadmap.md)
