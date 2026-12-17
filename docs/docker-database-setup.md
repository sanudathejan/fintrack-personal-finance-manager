# FinTrack local PostgreSQL setup

Run these commands from the repository root in PowerShell unless indicated otherwise. Start Docker Desktop in Linux container mode and check `docker --version`, `docker compose version`, `docker info`, and `docker ps`. Docker must have available memory, CPU, and disk space for the image and database volume.

## Database service and credentials

Compose runs the official `postgres:17.12` image as `fintrack-db`, publishes PostgreSQL on `127.0.0.1` only, and mounts `fintrack_data` at `/var/lib/postgresql/data`. The application runs on the host and connects through the published port. The database service uses `pg_isready` for readiness and `unless-stopped` for restart behavior.

When `.env` is absent, create it from the example and generate a random password without displaying it. Existing files and credentials are preserved.

```powershell
if (-not (Test-Path -LiteralPath '.env')) {
    node -e "const fs=require('node:fs'); const value=fs.readFileSync('.env.example','utf8'); const password=require('node:crypto').randomBytes(32).toString('hex'); fs.writeFileSync('.env',value.replace(/^DB_PASSWORD=(?=\r?$)/m,'DB_PASSWORD='+password),{flag:'wx',mode:0o600})"
    if ($LASTEXITCODE -ne 0) { throw 'Could not create the local .env file' }
}
```

Compose reads `.env` for interpolation. It requires `DB_NAME`, `DB_USER`, and a non-empty `DB_PASSWORD`. The example uses database and role `fintrack`. `DB_PORT` defaults to `5432`. `DB_HOST` documents the host-side address, and the Compose binding is always loopback. Spring Boot uses `DB_URL` as its single connection URL. If port `5432` is occupied, choose a free port such as `5433` and update both `DB_PORT` and the port in `DB_URL`. Supply `JWT_SECRET` to the backend process. [Signing key setup](environment-configuration.md#spring-profiles)

On the verified developer machine, the existing FinTrack container publishes `127.0.0.1:5433` to internal port `5432`. Its JDBC URL is `jdbc:postgresql://localhost:5433/fintrack`. Preserve the existing local file, container, and volume when working on that machine. [Full development workflow](development-guide.md)

The official image creates an elevated bootstrap user for local development. Its initialization variables apply when the volume is first created. Editing `.env` after initialization does not change credentials in the database. Use separately provisioned least-privilege roles in production and keep credentials in the deployment environment or a secret manager. [Official PostgreSQL image](https://hub.docker.com/_/postgres)

## Start, check, and stop PostgreSQL

```powershell
docker compose config --quiet
docker compose pull postgres
docker compose up -d postgres
docker compose ps
docker inspect --format '{{.State.Health.Status}}' fintrack-db
docker compose port postgres 5432
```

After the service reports `healthy`, open `docker compose exec postgres sh` and run the following commands inside that shell. The SQL check uses a TCP connection and the configured credentials.

```sh
export PGPASSWORD="$POSTGRES_PASSWORD"
psql -X -w -h postgres -U "$POSTGRES_USER" -d "$POSTGRES_DB" \
  -c 'SELECT version(), current_database(), current_user, 1;'
unset PGPASSWORD
exit
```

Use `docker compose stop postgres` to stop the service and retain its container and volume. Use `docker compose up -d postgres` to start it again. `docker compose restart postgres` restarts the service while retaining its storage. Volume removal permanently deletes database contents, so keep the volume when stopping, restarting, or recreating the container. Before maintenance or upgrades, take an authenticated `pg_dump` backup, store it securely outside the volume, and verify that it can be restored. The repository ignores `backups/` and database dump files.

## Run the backend and integration test

Spring Boot does not automatically load `.env`. Use the PowerShell example in the [environment configuration guide](environment-configuration.md) to pass variables explicitly, or use Node 24 to load the file as data and start Maven from the backend directory. Variables already set in the shell take precedence. Align them with the service before starting the backend.

```powershell
node --env-file=.env -e "const {spawnSync}=require('node:child_process'); const run=spawnSync('cmd.exe',['/d','/c','.\\mvnw.cmd','spring-boot:run'],{cwd:'backend',stdio:'inherit',env:{...process.env,SPRING_PROFILES_ACTIVE:'local'}}); process.exit(run.status??1)"
```

Check `/actuator/health` for `UP` at `http://localhost:8080`. With the explicit `local` profile, `/v3/api-docs` and `/swagger-ui/index.html` are available on loopback. Use `Ctrl+C` to stop the backend.

Run the opt-in PostgreSQL smoke test with the same configuration. Maven Failsafe requires a matching test and fails if the database is unavailable or the connection is misconfigured. Standard `clean test` and `clean package` continue to use H2 without Docker.

```powershell
node --env-file=.env -e "const {spawnSync}=require('node:child_process'); const run=spawnSync('cmd.exe',['/d','/c','.\\mvnw.cmd','-Ppostgres-integration','verify'],{cwd:'backend',stdio:'inherit'}); process.exit(run.status??1)"
```

Flyway 12.11.0 uses the PostgreSQL database module to initialize and validate migration history. V1 creates `users`, V2 creates `accounts`, V3 creates `categories`, V4 creates `transactions`, V5 creates `budgets`, V6 creates `savings_goals`, and V7 creates `savings_contributions`. V8 adds the owner/type/date transaction index. Hibernate validates schemas and leaves schema changes to Flyway. [Database performance](database-performance.md) · [Flyway PostgreSQL support](https://documentation.red-gate.com/flyway/reference/database-driver-reference/postgresql-database)

## Troubleshooting

- **Engine unavailable:** Open Docker Desktop and check `docker info`. For the WSL 2 backend, check `wsl --status` and `wsl --list --verbose`. Confirm that Docker Desktop is using Linux containers and that the active Docker context targets its engine.
- **Published port is in use:** Inspect the listener with `Get-NetTCPConnection -State Listen -LocalPort 5432`. Choose another free loopback port and update the two `.env` values described above. Leave unrelated processes running.
- **Wrong password or database:** Check `DB_URL`, `DB_USER`, and `DB_PASSWORD` against the initialized volume. Inspect `docker compose logs --tail 50 postgres` locally if startup fails. Avoid sharing full container inspection output or resolved Compose configuration because it may include credentials.
- **Image pull fails:** Check Docker Desktop's network or proxy configuration and the official image tag. Use the official registry with certificate verification enabled.
