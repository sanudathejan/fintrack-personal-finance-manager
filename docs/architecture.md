# FinTrack architecture

FinTrack is a personal finance manager for tracking money, planning budgets, and following savings goals. The browser owns presentation and form interaction. Spring Boot owns authentication, validation, authorization, and financial calculations. PostgreSQL preserves ledger records and constraints.

## Current three-tier architecture

```mermaid
flowchart LR
    UI["React browser workspace"]
    Ingress["NGINX release entry point"]
    Web["Spring Boot MVC and Security"]
    DB[("PostgreSQL 17")]
    Operator["Developer or health probe"]
    Operator -->|"HTTP health or local documentation"| Web
    UI -->|"Static routes and same-origin API"| Ingress
    Ingress -->|"JSON requests under /api/v1"| Web
    Web -->|"JDBC through HikariCP"| DB
```

| Tier | Responsibilities |
| --- | --- |
| React and TypeScript | Renders responsive routes, forms, charts, and accessible dialogs. Axios calls the API with the current in-memory bearer token. |
| Spring Boot | Provides authentication, input validation, resource authorization, financial calculations, versioned REST contracts, and internal health checks. |
| PostgreSQL | Persists financial records, enforces owner constraints, and applies versioned migrations. Hibernate validates the schema. |

Vite exposes public settings through `import.meta.env`. `frontend/src/config/env.ts` validates application name, API base URL, and currency. The development API URL defaults to `http://localhost:8080/api/v1`. The production frontend defaults to same-origin `/api/v1`. Backend credentials and signing material belong in the backend process environment.

| Spring profile | Behavior |
| --- | --- |
| Default | Public health and protected application requests. OpenAPI is disabled and embedded database fallback is disabled. |
| `local` | Loopback binding, explicitly enabled Swagger and OpenAPI, PostgreSQL through `DB_URL`, Hibernate schema validation, and Flyway. |
| `prod` | Container-compatible binding, explicit datasource and HTTPS CORS origins, sanitized error responses, schema validation, and Flyway. Production disables the local documentation rules when both profiles are active. |
| `test` | Test-resource H2 databases with Hibernate create/drop and Flyway disabled. The executable JAR excludes this profile. |

[Environment settings](environment-configuration.md) documents defaults and profile activation. [Security](security.md) explains the filter chain, CORS, and CSRF. Health, registration, and login are public. Protected endpoints require a bearer token. Local documentation has its own explicit exceptions.

## Backend layers

The authentication controller and service handle registration, login, and profile updates. Financial controllers pass the authenticated UUID to owner-scoped services. [Authentication contract](authentication-contract.md)

```mermaid
flowchart TD
    Http["Financial REST controller"]
    Dto["Request and response DTOs"]
    Service["Application service"]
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
- Repositories implement owner-scoped lookups, paginated history, and exact monetary sums. PostgreSQL constraints help preserve integrity. Services select scoped repository methods and derive ownership from the authenticated identity. [Repository layer](repository-layer.md)
- Controller advice maps validation failures, missing resources, and business conflicts to Problem Details. Security failures are handled at the filter boundary. Logs may retain a correlation ID while client responses omit internal details. [REST contracts](api-documentation.md)

## Authentication request flow

```mermaid
sequenceDiagram
    participant C as Browser client
    participant A as Authentication API
    participant U as User service and data store
    participant S as Security filter chain
    participant R as Protected API
    C->>A: Submit login credentials over HTTPS
    A->>U: Find normalized email and verify Argon2id hash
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

The browser holds the access token in memory and sends it in an Authorization header. A client discards its token after logout. The bearer API is stateless, and other paths retain CSRF protection. [Authentication security design](security.md)

## Current local Docker database

```mermaid
flowchart LR
    subgraph Host["Developer machine"]
        Front["React and Vite at localhost:5173"]
        Back["Spring Boot at localhost:8080"]
        Port["Loopback PostgreSQL port 5433"]
        Front -->|"Local JSON API traffic"| Back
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

## Release configuration

- Keep a modular Spring Boot application and a relational database for the initial product. Explicit application boundaries and database transactions fit the current scope without introducing separate network services.
- Use Flyway for versioned PostgreSQL changes and Hibernate validation for local and production. V1–V7 establish the seven core tables and V8 adds the monthly transaction aggregate index. H2 remains useful for fast smoke tests, with PostgreSQL checks covering engine behavior. [Database performance](database-performance.md) · [Database integrity](database-integrity.md)
- Persist domain enum names as stable strings. PostgreSQL constrains allowed values and links category type to transactions and budgets. [Domain enumerations](domain-enumerations.md)
- Separate business dates from audit instants. Use PostgreSQL fixed-precision values and Java `BigDecimal` for financial calculations. [Data model](database-design.md)
- Release Compose runs NGINX and Spring Boot on the edge network, and Spring Boot and PostgreSQL on a separate internal network. The release volume and loopback web listener are independent of the development database. Put a TLS ingress in front for external use. [Deployment guide](deployment-guide.md)
