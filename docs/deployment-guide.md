# Deployment guide

FinTrack 1.0.0 includes a production-profile Compose stack. It runs locally behind unprivileged NGINX, uses a dedicated PostgreSQL volume, and publishes only the web port on loopback. The development service in `docker-compose.yml` remains separate.

## Start the release stack

Install Docker Engine with Compose v2 or newer. From the repository root, create the ignored release configuration once. This PowerShell example requires Node.js for secret generation. The three values are generated independently and written directly to the file.

```powershell
if (-not (Test-Path -LiteralPath '.env.release')) {
    node -e "const fs=require('node:fs'), random=require('node:crypto').randomBytes; let env=fs.readFileSync('.env.release.example','utf8'); for(const key of ['FINTRACK_RELEASE_POSTGRES_PASSWORD','FINTRACK_RELEASE_DB_PASSWORD','FINTRACK_RELEASE_JWT_SECRET']) env=env.replace(key+'=',key+'='+random(32).toString('base64')); fs.writeFileSync('.env.release',env,{flag:'wx',mode:0o600})"
}

docker compose --env-file .env.release -f compose.release.yml config --quiet
docker compose --env-file .env.release -f compose.release.yml up --build --wait
```

Open [FinTrack](http://localhost:8088). The published web readiness endpoint is [healthz](http://localhost:8088/healthz), and the JSON API prefixes paths with `/api/v1` on the same origin. NGINX serves `index.html` for browser routes and returns real 404s for missing assets and unmatched API prefixes. Production Swagger and backend management routes stay off the public web entry point.

```powershell
docker compose --env-file .env.release -f compose.release.yml ps
docker compose --env-file .env.release -f compose.release.yml logs --tail 100 backend
docker compose --env-file .env.release -f compose.release.yml down
```

`down` keeps the release database volume. To reset an explicitly disposable environment, first confirm its Compose project and volume names. The release stack uses a project-scoped `release-data` volume. The development stack uses `fintrack_data` and has its own lifecycle. [Development database setup](docker-database-setup.md)

## Network and secrets

NGINX is the only host-published service. It reaches the backend by the `backend` DNS name. The backend reaches the database on an internal network. The database image bootstraps a separate administrator and an application login. The application login owns the dedicated database for Flyway and has no cluster administrator capabilities. A mature installation can delegate migration and application access to separate roles.

The Compose environment file supplies credentials at runtime. Both Docker contexts allowlist the files they need and exclude environment files. Keep the release secrets protected by operating-system permissions or an approved secret manager. Docker administrators can inspect container configuration. Avoid printing interpolated Compose configuration. Update database passwords in PostgreSQL as part of any rotation. Editing the environment file alone does not alter an initialized PostgreSQL role. Rotating the JWT key invalidates existing sessions.

For external use, terminate HTTPS at an ingress in front of the loopback listener and forward the original `Host`. Set `FINTRACK_RELEASE_HTTPS_ORIGIN` to that exact HTTPS origin, with no trailing slash. Keep the frontend and API on one origin. Configure TLS, HSTS, request and authentication limits, and monitoring at the ingress. The bundled auth limiter counts traffic by direct peer, so traffic through one reverse proxy shares a bucket. [Security controls](security.md) · [Docker startup dependencies](https://docs.docker.com/compose/how-tos/startup-order)

## Back up and restore

On the release host, schedule encrypted backups outside the project and retain them according to your data policy. Dump the release database using the release stack. This example writes a custom-format archive inside the container first because some PowerShell versions handle native stdout redirection as text.

```powershell
$release = @('compose', '--env-file', '.env.release', '-f', 'compose.release.yml')
New-Item -ItemType Directory -Force -Path backups | Out-Null
docker @release exec -T database pg_dump -U postgres -d fintrack -Fc -f /tmp/fintrack-backup.dump
docker @release cp database:/tmp/fintrack-backup.dump ./backups/fintrack-backup.dump
docker @release exec -T database rm -f /tmp/fintrack-backup.dump
```

Test a restore on a disposable stack or a new database. Use a fresh empty database owned by `fintrack`. Check the application table counts and Flyway V1–V8 history before pointing any app at restored data.

```powershell
docker @release cp ./backups/fintrack-backup.dump database:/tmp/fintrack-backup.dump
docker @release exec -T database createdb -U postgres -O fintrack fintrack_restore_check
docker @release exec -T database pg_restore -U postgres --role=fintrack --no-owner --exit-on-error -d fintrack_restore_check /tmp/fintrack-backup.dump
docker @release exec -T database psql -U postgres -d fintrack_restore_check -c "SELECT version, success FROM flyway_schema_history ORDER BY installed_rank"
```

Back up data before application or PostgreSQL upgrades. Test the restored database and migration path before scheduling a production change. Preserve the previous image and the pre-upgrade backup for rollback. Versioned Flyway migrations must remain immutable after application.

[Release notes](release-notes.md) · [Troubleshooting](troubleshooting.md)
