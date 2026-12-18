# FinTrack environment configuration

Copy the examples from the repository root to create local reference files. The commands preserve existing files.

```powershell
if (-not (Test-Path -LiteralPath '.env')) {
    Copy-Item -LiteralPath '.env.example' -Destination '.env'
}
if (-not (Test-Path -LiteralPath 'frontend/.env.local')) {
    Copy-Item -LiteralPath 'frontend/.env.example' -Destination 'frontend/.env.local'
}
```

Docker Compose reads the repository-root `.env` file for interpolation. Spring Boot does not automatically load it, so pass backend values through the process environment. See the [local PostgreSQL setup](docker-database-setup.md) for service startup and a Node-based environment loader. Vite reads environment files from `frontend/` when it starts. Restart Vite or rebuild the bundle after changing its settings.

The tracked example uses PostgreSQL port `5432`. The verified developer configuration uses `5433` and `jdbc:postgresql://localhost:5433/fintrack` because another local process owns `5432`. Keep the existing ignored file and choose a free port when provisioning on a different machine.

## Backend and Compose variables

| Variable | Required and default behavior |
| --- | --- |
| `APP_ENV` | Optional label (`development`, `production`, or `test`). Defaults to `development`, or `production` under the `prod` profile. Profile selection uses `SPRING_PROFILES_ACTIVE`. |
| `SERVER_PORT` | Optional HTTP port. Defaults to `8080`. |
| `SPRING_PROFILES_ACTIVE` | Set `local` explicitly for local documentation and datasource defaults. Set `prod` explicitly for production settings. By default the backend uses Spring's default profile. |
| `DB_URL` | The backend's single JDBC connection URL. `local` defaults to `jdbc:postgresql://localhost:5432/fintrack`. `prod` requires an explicit PostgreSQL JDBC URL. Keep credentials in the separate variables. |
| `DB_USER` | PostgreSQL username. Defaults to `fintrack` in `local`; required in `prod`. |
| `DB_PASSWORD` | Required for PostgreSQL access. The example is empty and the profiles supply no password default. |
| `DB_HOST`, `DB_PORT`, `DB_NAME` | `DB_HOST` documents the host-side address. Compose uses `DB_PORT` for the loopback port and requires `DB_NAME` for database initialization. The example uses `localhost`, `5432`, and `fintrack`. Update `DB_URL` when changing the connection target. |
| `CORS_ALLOWED_ORIGINS` | Comma-separated exact browser origins. `local` defaults to `http://localhost:5173`. The base profile has no allowlist entries. `prod` requires at least one explicit HTTPS origin. |
| `JWT_EXPIRATION_MS` | Access token lifetime in milliseconds, between `1000` and `3600000`. Default `900000`. |
| `JWT_ISSUER` | Issuer issued and required by the JWT verifier. Default `fintrack`. |
| `JWT_SECRET` | Required outside the isolated test profile. Supply 32 cryptographically random bytes encoded as Base64. |

CORS applies to `/api/v1/**`. Origins include scheme and host plus a port when applicable, with no trailing slash, wildcard, credentials, path, query, or fragment. The API permits `GET`, `HEAD`, `POST`, `PUT`, `PATCH`, and `DELETE` and accepts the `Authorization` and `Content-Type` request headers. Cross-origin credentials are disabled. Protected API routes require bearer authentication. Other paths retain CSRF protection.

## Spring profiles

- **Default** exposes public `GET /actuator/health`, disables OpenAPI and Swagger UI, and disables embedded datasource fallback.
- **`local`** binds to `127.0.0.1` and enables `/v3/api-docs` and `/swagger-ui/index.html`. It uses PostgreSQL settings from the process environment, with local defaults for the URL and username.
- **`prod`** binds to `0.0.0.0` for container compatibility. It requires an explicit datasource and trusted HTTPS origins, validates the database schema, enables Flyway, and omits sensitive error details. Documentation stays disabled when `prod` and `local` are both active.
- **`test`** lives in test resources. Standard Maven smoke tests use isolated in-memory H2 databases with Hibernate create/drop and Flyway disabled. The test profile and H2 are excluded from the executable JAR. Use the opt-in `postgres-integration` Maven profile to test the local PostgreSQL service and Flyway initialization.

Once PostgreSQL is provisioned, generate the JWT key using the example below, then set backend variables in the PowerShell session that will launch Maven. `Read-Host -AsSecureString` keeps the password out of shell history and console output.

```powershell
$env:SPRING_PROFILES_ACTIVE = 'local'
$env:APP_ENV = 'development'
$env:DB_URL = 'jdbc:postgresql://localhost:5432/fintrack'
$env:DB_USER = 'fintrack'
$databasePassword = Read-Host 'PostgreSQL password' -AsSecureString
$env:DB_PASSWORD = [System.Net.NetworkCredential]::new('', $databasePassword).Password

Push-Location backend
try {
    .\mvnw.cmd spring-boot:run
} finally {
    Pop-Location
    Remove-Item Env:DB_PASSWORD -ErrorAction SilentlyContinue
}
```

In IntelliJ, use the Spring Boot or Maven run configuration's **Environment variables** field to pass the same variables to the backend process. Keep configurations with secrets private and use a secret manager or deployment-injected environment for shared systems.

The following PowerShell example generates the required Base64 signing secret without printing it. Use a managed secret store for shared environments.

```powershell
$keyBytes = New-Object byte[] 32
$random = [System.Security.Cryptography.RandomNumberGenerator]::Create()
try {
    $random.GetBytes($keyBytes)
    $env:JWT_SECRET = [Convert]::ToBase64String($keyBytes)
} finally {
    $random.Dispose()
    [Array]::Clear($keyBytes, 0, $keyBytes.Length)
}
```

## Frontend variables

| Public variable | Defaults and validation |
| --- | --- |
| `VITE_APP_NAME` | Defaults to `FinTrack`. A supplied value must be non-empty. |
| `VITE_API_BASE_URL` | Development defaults to `http://localhost:8080/api/v1`. Production builds default to the same-origin `/api/v1`. Supply an absolute HTTP(S) URL for a separate API origin, without credentials, a query, or a fragment. |
| `VITE_APP_CURRENCY` | Defaults to `LKR`. A supplied value must be three uppercase letters. |

From `frontend/`, run `npm ci` and then `npm run dev`. For example, set `$env:VITE_APP_NAME = 'FinTrack Local'` before starting Vite to override the local file for that process. To use the same-origin production default, leave `VITE_API_BASE_URL` unset in the production build environment and Vite env files. In particular, the example frontend file supplies a local URL and should be used for local development.

Every `VITE_` variable is public and can be embedded in browser code. Keep database passwords, JWT signing secrets, and private API keys in backend-only configuration. Commit the `.env.example` files and placeholder-only Spring profiles. Keep actual `.env` files, private keys, and keystores out of Git.

## Release Compose variables

Use the separate ignored `.env.release` file with `compose.release.yml`. Its settings apply to the release project only. [Release setup](deployment-guide.md#start-the-release-stack)

| Variable | Purpose |
| --- | --- |
| `FINTRACK_RELEASE_PORT` | Loopback host port for NGINX. Defaults to `8088`. |
| `FINTRACK_RELEASE_POSTGRES_PASSWORD` | PostgreSQL bootstrap administrator password. This value is used during first initialization. |
| `FINTRACK_RELEASE_DB_PASSWORD` | Dedicated non-superuser application database password. The database initializer and backend use it. |
| `FINTRACK_RELEASE_JWT_SECRET` | Base64-encoded 32-byte backend signing key. |
| `FINTRACK_RELEASE_HTTPS_ORIGIN` | Exact HTTPS origin required by the `prod` profile. The reserved example value supports local same-origin loopback testing. |
| `FINTRACK_RELEASE_NPM_REGISTRY` | Public build-time registry. Defaults to `https://registry.npmjs.org/`. The verified alternative is `https://registry.yarnpkg.com/`. Both use strict TLS. |

The release profile always uses `jdbc:postgresql://database:5432/fintrack`. The Dockerized frontend uses same-origin `/api/v1` and needs no credentials or separate environment file.
