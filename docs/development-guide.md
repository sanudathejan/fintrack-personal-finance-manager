# Development guide

## Prerequisites

| Tool | Verified version or setup |
| --- | --- |
| OS and shell | Windows 11 with PowerShell. Git and an editor such as VS Code. |
| Java | JDK 21, verified with Microsoft OpenJDK 21.0.13.1. Set `JAVA_HOME` to the JDK 21 directory used by the wrapper. |
| Maven | The checked-in wrapper uses Maven 3.10.2. |
| Node.js and npm | Node.js 24.11.1 and npm 11.7.0. |
| Docker | Docker Desktop with a running Linux engine, verified with Engine 29.9.3 and Compose 5.7.1. PostgreSQL runs from `postgres:17.12`. |
| Frontend packages | React 19.3.1, TypeScript 7.0.2, Vite 8.4.1, and Tailwind CSS 4.3.5 from `frontend/package-lock.json`. |
| Backend | Spring Boot 4.2.0 from `backend/pom.xml`. |

Verify `node --version`, `npm.cmd --version`, `docker --version`, `docker compose version`, and `docker info`. From `backend/`, use `.\mvnw.cmd -version` to check the Java runtime Maven actually selects.

On Windows, set `$env:JAVA_HOME = 'C:\path\to\jdk-21'` in the current PowerShell session if the default Java is a different major version. Use `java.exe -version` to check the Java on `PATH` and the wrapper command to check Maven separately. In IntelliJ, select JDK 21 for the project and for Maven runs.

## Get the code and configure local services

```powershell
git clone https://github.com/sanudathejan/fintrack-personal-finance-manager.git
Set-Location fintrack-personal-finance-manager
```

1. Follow the [Docker database guide](docker-database-setup.md) to create the ignored root `.env` with a generated password if needed. Preserve existing credentials. Docker Compose reads the root file for interpolation. Spring Boot receives its values through the backend process environment.
2. On the verified developer machine, PostgreSQL port `5432` is in use. FinTrack publishes `127.0.0.1:5433` to container port `5432`. For a new checkout on that machine, use `DB_PORT=5433` and `DB_URL=jdbc:postgresql://localhost:5433/fintrack`. On another machine, choose a free port and keep both variables consistent. The tracked example uses `5432`.
3. Run `docker compose config --quiet`, `docker compose up -d postgres`, and `docker compose ps` from the root. Wait for `fintrack-db` to be healthy.
4. If frontend overrides are needed, copy `frontend/.env.example` to `frontend/.env.local` only when the destination is absent. The example already uses the default local API URL. [Environment variable reference](environment-configuration.md)

## Start and stop the application

Start the backend from the root using the [Docker guide's Node env-file launcher](docker-database-setup.md#run-the-backend-and-integration-test), or supply `DB_URL`, `DB_USER`, `DB_PASSWORD`, and `JWT_SECRET` to PowerShell or an IDE run configuration. Set `SPRING_PROFILES_ACTIVE` to `local` and run from `backend/`.

```powershell
.\mvnw.cmd spring-boot:run
```

In a separate PowerShell terminal, start Vite from `frontend/`.

```powershell
npm.cmd ci
npm.cmd run dev
```

Open `http://localhost:5173`. Check `http://localhost:8080/actuator/health` for `UP`. With the explicit local profile, Swagger is at `http://localhost:8080/swagger-ui/index.html` and OpenAPI JSON is at `http://localhost:8080/v3/api-docs`. Vite's default localhost origin matches the backend CORS allowlist. If Vite chooses another port, free port 5173 or adjust `CORS_ALLOWED_ORIGINS` in the backend process and restart it.

Use `Ctrl+C` in the two app terminals to stop Vite and Spring Boot. To stop only the database service and retain its volume, run `docker compose stop postgres`. On macOS or Linux, use `npm` in place of `npm.cmd` and, after exporting backend settings or using your IDE's environment configuration, use `./mvnw spring-boot:run` from `backend/`.

## Development conventions

| Location | Use |
| --- | --- |
| `frontend/src/` | React layout, public routes, protected financial workspace, and Tailwind theme. `features/` owns feature-specific UI and API clients. |
| `frontend/tests/` | Vitest component and validation cases, plus Playwright end-to-end scenarios. |
| `backend/src/main/java/com/fintrack/` | Spring Boot entry point, configuration, entities, enums, repositories, DTOs, services, and REST controllers. |
| `backend/src/main/resources/` | Application configuration and Spring profiles. Future Flyway migrations belong in `db/migration/`. |
| `backend/src/test/` | JUnit tests, H2 configuration, and the opt-in PostgreSQL integration test. |
| `docs/` | Operational setup, architecture, and proposed product contracts. |

- Use PascalCase for React components and Java types, camelCase for functions and variables, and lowercase package names. Follow nearby formatting. Frontend code uses single quotes and two-space indentation. Java code uses tabs in the existing sources.
- Keep TypeScript interfaces and Zod schemas close to their boundary. Use configured Tailwind tokens and `cn()` when composing class names.
- Follow [REST conventions](api-documentation.md) for JSON naming, DTO validation, pagination, error responses, and resource ownership. Keep business rules in services and persistence details in repositories.
- Add versioned Flyway migrations with descriptive names once migration work starts, for example `V1__create_users.sql`. Review SQL against PostgreSQL, validate upgrades, and leave applied shared migrations intact. Standard tests use H2 for smoke coverage and the opt-in suite checks real PostgreSQL.
- Store secrets in ignored environment files, the process environment, or a secret manager. Keep `VITE_` values public and use placeholder examples. [Secret handling](security.md)

## Troubleshooting

| Symptom | Checks |
| --- | --- |
| Port `5432` already in use | Inspect the listener with `Get-NetTCPConnection -LocalPort 5432 -State Listen`. Use an available FinTrack port such as `5433` and update `DB_PORT` and `DB_URL` together. Leave unrelated services running. |
| Docker Engine or WSL unavailable | Open Docker Desktop, use Linux containers, and check `docker context show` and `docker info`. For the WSL backend, inspect `wsl --status` and `wsl --list --verbose`. |
| PostgreSQL login fails | Compare the process environment with the intended `DB_URL`, `DB_USER`, and `DB_PASSWORD` without printing credentials. Changing bootstrap variables does not change the credentials inside an existing volume. |
| Backend health is `DOWN` | Confirm the service is healthy, the JDBC URL matches the loopback mapping, and the backend received the database settings. Inspect backend and Flyway logs locally for datasource or validation failures. |
| npm certificate verification fails | Check the effective registry with `npm.cmd config get registry` and test it with `npm.cmd ping`. Use the verified HTTPS workaround below if needed. |
| Maven dependency resolution fails | Confirm the wrapper JDK and HTTPS Maven Central access. Flyway's upstream metadata can advertise vendor repositories that return HTTP 401. The wrapper supports `--ignore-transitive-repositories` for Maven Central-only resolution in this project. |

The official npm registry has returned `UNABLE_TO_VERIFY_LEAF_SIGNATURE` on the verified Windows machine. The following commands run in a child PowerShell process so the registry setting remains temporary. Yarn's HTTPS registry previously worked with strict TLS and the Windows certificate store.

```powershell
powershell -NoProfile -Command {
    $env:NODE_OPTIONS = '--use-system-ca'
    npm.cmd ping --registry=https://registry.yarnpkg.com/ --strict-ssl=true
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
    npm.cmd ci --registry=https://registry.yarnpkg.com/ --strict-ssl=true
    exit $LASTEXITCODE
}
```

Use the wrapper's normal HTTPS endpoints and trusted certificates for Maven. Do not disable certificate verification or send credentials to an unapproved mirror.

Use `compose.release.yml` for a production-profile release smoke test. The local PostgreSQL-only service uses `docker-compose.yml`. Each stack keeps independent settings and a separate volume. [Release guide](deployment-guide.md) · [Troubleshooting guide](troubleshooting.md)

[Testing commands](testing-strategy.md) · [Contributing](../CONTRIBUTING.md)
