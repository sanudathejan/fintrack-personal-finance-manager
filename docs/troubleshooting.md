# Troubleshooting

| Symptom | Check |
| --- | --- |
| The release port is already occupied | Choose a free `FINTRACK_RELEASE_PORT` in `.env.release`. The existing development database mapping on `5433` is independent. |
| Compose cannot interpolate release variables | Pass `--env-file .env.release -f compose.release.yml`. Set both database passwords and the Base64 signing key. Use `config --quiet` for validation. |
| The backend fails to become healthy | Use `docker compose --env-file .env.release -f compose.release.yml logs --tail 100 backend`. Check the database health, existing role credentials, and Flyway history before retrying. |
| PostgreSQL credentials changed after initialization | Existing volumes retain their users and passwords. Rotate the role through PostgreSQL and update the corresponding runtime secret. |
| An npm install reports a certificate error | Check the machine’s trust store. For a release image build, set `FINTRACK_RELEASE_NPM_REGISTRY=https://registry.yarnpkg.com/` in `.env.release` and retry. Local install instructions use the same HTTPS workaround with strict verification. [Development network troubleshooting](development-guide.md#troubleshooting) |
| A local request is blocked by CORS | Use `http://localhost:5173` for Vite or update the exact allowed origin. The release stack serves the app and API through the same web port. |
| Playwright times out on Windows loopback | Stop other preview servers, then set `$env:NODE_OPTIONS='--dns-result-order=ipv4first'` for the test command. The final local acceptance run passed with this setting. |
| A deep link returns to sign-in | Log in again. The app keeps bearer tokens in memory and ends the browser session on reload or expiry. |
| An export is empty | Confirm the selected ledger has transactions in the period and remember that **Before date** is exclusive. |
| A migration checksum differs | Keep the existing volume and inspect the applied history. Restore the original migration file or recover from a verified backup. Plan schema changes as new migrations. |

[Deployment and recovery](deployment-guide.md) · [Environment configuration](environment-configuration.md)
