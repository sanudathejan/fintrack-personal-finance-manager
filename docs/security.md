# FinTrack security

## Current controls

- Spring Security permits health, registration, and login. Local documentation GET routes are available under `local & !prod`. Other application requests require authentication. Spring Boot's generated user is disabled.
- Only health is exposed through Actuator. Its public response reports overall status and omits detailed datasource and component information. Internal error dispatch preserves error statuses. Direct requests to the error route still require authentication.
- `/api/v1/**` accepts bearer credentials in the Authorization header and uses stateless security. Browsers do not attach these credentials automatically, so this API path is exempt from CSRF checks. Other paths retain CSRF protection.
- CORS applies to `/api/v1/**`. The local default is `http://localhost:5173`. The production profile requires a non-empty allowlist of exact HTTPS origins. Allowed methods are `GET`, `HEAD`, `POST`, `PUT`, `PATCH`, and `DELETE`. Allowed request headers are `Authorization` and `Content-Type`. Cross-origin credentials are disabled.
- The `local` backend and the published PostgreSQL port bind to loopback. The `prod` profile disables Swagger and OpenAPI even if `local` is also active, and suppresses sensitive error details.
- Database credentials belong in the backend process environment. Git exclusions cover local env files, private keys, keystores, and backups. Tracked examples contain blank secret fields. Vite configuration is public browser data.

## Authentication and authorization

Registration canonicalizes email and encodes passwords with Argon2id. Login performs a dummy hash verification for unknown accounts and uses the same credential error for unknown emails and incorrect passwords. A bounded peer-address throttle and hashing concurrency limit protect the registration and login handlers locally. Production reverse proxies or multiple instances require an external rate-limiting policy. The application keys the limiter on the direct peer and does not trust forwarded IP headers itself. [Authentication contract](authentication-contract.md)

The bearer filter validates HS256 signatures, issuer, required claims, and expiry. The JWT subject is the user's UUID, and the filter requires the referenced user to exist. `JWT_SECRET` must decode to 32 bytes outside isolated tests. Generate those bytes randomly and store the value in a secret store or ignored local environment file. Token lifetime defaults to 15 minutes. [Authentication contract](authentication-contract.md)

The frontend retains tokens in memory. Logout clears client state and issued tokens remain valid until expiry. This design has no refresh token or server-side revocation. Browser script execution can still expose an in-memory token.

Financial operations authorize the authenticated owner. Services scope list and detail queries through the principal, reject cross-user relationships, and return `404` when a resource is outside the caller's scope. PostgreSQL also enforces owner and category type consistency. Server-side validation, parameterized repository queries, and allowlisted sort keys apply to the ledger. [Ownership constraints](database-design.md#ownership-retention-and-indexes)

Repositories scope financial reads by owner, including savings contributions through `savings_goals.user_id`. Services derive the owner from the authenticated caller and verify ownership before mutations. Generic repository operations require scoped lookups at the service boundary. [Repository authorization conventions](repository-layer.md#lookup-and-authorization) · [Ownership mutation audit](database-integrity.md#ownership-mutation-limits)

The release stack publishes only NGINX on loopback. NGINX supplies a Content Security Policy, content type protection, and a same-origin referrer policy. The frontend and backend containers run unprivileged with read-only root filesystems. PostgreSQL uses a private network and a separate application role. [Deployment security](deployment-guide.md#network-and-secrets)

## Production and data protection requirements

- Terminate public traffic over HTTPS. Provision PostgreSQL on a private network with separately managed least-privilege roles. Split application and migration permissions as appropriate. The Docker image's elevated bootstrap role is for local development.
- Treat financial records, exports, and backups as sensitive. Minimize data collection, restrict access, encrypt and protect backups, verify restores, and define retention rules before release. Use synthetic data in development and test environments.
- Log only the diagnostics needed to operate the application. Exclude credentials, token values, raw request bodies with personal data, and unnecessary financial details. Configure access controls for logs and avoid returning internal exceptions to clients.
- Review npm and Maven dependency changes and query trusted advisories for resolved versions. Record scan scope and the result date. Assess applicability, update supported versions, and retest changes. An advisory scan reflects the data available at the time it runs.

[Architecture](architecture.md) · [Environment configuration](environment-configuration.md) · [Testing strategy](testing-strategy.md)
