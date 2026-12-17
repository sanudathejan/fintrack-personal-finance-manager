# FinTrack security

## Current controls

- Spring Security applies one filter chain. It permits `GET /actuator/health`, allows local documentation GET routes only under `local & !prod`, and requires authentication for other application requests. Spring Boot's generated user is disabled.
- Only health is exposed through Actuator. Its public response reports overall status and omits detailed datasource and component information. Internal error dispatch preserves error statuses. Direct requests to the error route still require authentication.
- CSRF protection remains enabled. Current integration tests exercise rejection of unsafe requests without a CSRF token.
- CORS applies to `/api/v1/**`. The local default is `http://localhost:5173`. The production profile requires a non-empty allowlist of exact HTTPS origins. Allowed methods are `GET`, `HEAD`, `POST`, `PUT`, `PATCH`, and `DELETE`. Allowed request headers are `Authorization` and `Content-Type`. Cross-origin credentials are disabled.
- The `local` backend and the published PostgreSQL port bind to loopback. The `prod` profile disables Swagger and OpenAPI even if `local` is also active, and suppresses sensitive error details.
- Database credentials belong in the backend process environment. Git exclusions cover local env files, private keys, keystores, and backups. Tracked examples contain blank secret fields. Vite configuration is public browser data.

## Planned authentication and authorization

The registration DTO canonicalizes email and validates an unchanged, write-only password. Task 22 will review Argon2id and the planned BCrypt encoder before choosing a password hashing policy. Future login will verify hashes through Spring Security and return generic failures. Keep passwords, hashes, tokens, and signing material out of logs and keep credential material out of public profile responses. [Registration contract](authentication-contract.md)

An authenticated session will use signed JWTs with a short access-token lifetime. Validate the signature, allowed algorithm, required claims, and expiry before accepting a principal. `JWT_EXPIRATION_MS` currently binds a positive value and defaults to 3,600,000 ms. `JWT_SECRET` will become required when the token provider is introduced. Generate signing material with a cryptographically secure random generator, store it in an approved secret store, and plan rotation. [Local secret-generation example](environment-configuration.md#spring-profiles)

Browser token storage and transmission remain design decisions for authentication development. A memory-held bearer token avoids persistent browser storage but remains exposed to script execution in that page. An HttpOnly cookie can reduce direct script access while requiring appropriate CSRF and cookie controls. Keep CSRF protection during the transition and reevaluate it against the selected transport. Expiry, refresh, logout, and revocation must share one documented session policy. Clearing client state alone leaves a previously issued token usable until expiry unless the server revokes it.

Every data operation will authorize the authenticated owner. Scope list and detail queries through the principal, reject cross-user relationships, and return a consistent response when a resource is outside the caller's scope. PostgreSQL enforces owner and category type consistency for transactions and requires budgets to reference an expense category owned by the same user. Validate DTO fields and business constraints server-side. Use parameterized repository queries and allowlists for dynamic sort keys. [Ownership constraints](database-design.md#ownership-retention-and-indexes)

Repositories scope financial reads by owner, including savings contributions through `savings_goals.user_id`. Future services must derive the owner from the authenticated caller and verify ownership before mutations. Inherited operations such as `findById`, `findAll`, `save`, and `deleteById` are unscoped. [Repository authorization conventions](repository-layer.md#lookup-and-authorization) · [Ownership mutation audit](database-integrity.md#ownership-mutation-limits)

## Production and data protection requirements

- Terminate public traffic over HTTPS. Provision PostgreSQL on a private network with separately managed least-privilege roles. Split application and migration permissions as appropriate. The Docker image's elevated bootstrap role is for local development.
- Treat financial records, exports, and backups as sensitive. Minimize data collection, restrict access, encrypt and protect backups, verify restores, and define retention rules before release. Use synthetic data in development and test environments.
- Log only the diagnostics needed to operate the application. Exclude credentials, token values, raw request bodies with personal data, and unnecessary financial details. Configure access controls for logs and avoid returning internal exceptions to clients.
- Review npm and Maven dependency changes and query trusted advisories for resolved versions. Record scan scope and the result date. Assess applicability, update supported versions, and retest changes. An advisory scan reflects the data available at the time it runs.

[Architecture](architecture.md) · [Environment configuration](environment-configuration.md) · [Testing strategy](testing-strategy.md)
