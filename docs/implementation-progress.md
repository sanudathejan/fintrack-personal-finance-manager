# FinTrack implementation progress

The starting baseline was 165 standard tests and 155 PostgreSQL integration tests. Tasks 1–21 were complete.

| Milestone | Tasks | Status |
| --- | --- | --- |
| Authentication and security | 22–30 | Verified with 168 standard and 156 PostgreSQL tests |
| Core financial backend | 31–40 | Verified with 168 standard and 158 PostgreSQL tests |
| Advanced financial backend | 41–50 | Verified with 168 standard and 160 PostgreSQL tests |
| Backend reports | 81–82 | Verified with 168 standard and 161 PostgreSQL tests |
| Backend service verification | 87–88 | Verified with 169 standard and 162 PostgreSQL integration tests, plus a packaged HTTP run |

## Final backend verification

All commands ran with JDK 21 using the Maven Wrapper from `backend/`.

| Command | Result |
| --- | --- |
| `./mvnw.cmd clean test` | 169 tests passed |
| `./mvnw.cmd clean package` | 169 tests passed and the executable JAR was built |
| `./mvnw.cmd -Ppostgres-integration verify` | 169 standard tests and 162 PostgreSQL integration tests passed |

The HTTP regression confirms that `POST /api/v1/accounts` rejects `"type": 0` with `400` and accepts canonical values such as `"CASH"`. The PostgreSQL integration workflow uses two synthetic users to check owner scoping, transaction filters and pagination, balance calculations, budgets, savings, dashboard and analytics totals, CSV escaping, and parsed PDF content.

The packaged backend returned HTTP `200` with `UP` at `/actuator/health` on port `8080`. It served local Swagger and OpenAPI and was exercised across all 37 documented operations on 20 API paths. The HTTP run included registration, login, JWT authentication, protected profile and financial endpoints, local CORS, update and deletion flows, and both report downloads.

The verification server was stopped and its synthetic records were removed. A comparison with the resumed verification baseline confirmed the existing records, application schema, Flyway V1–V8 checksums, database container and volume, and ignored environment file. PostgreSQL stayed on host port `5433`.

The backend is ready for local frontend integration. [API reference](api-documentation.md) · [Frontend integration guide](backend-integration.md)

## Frontend foundation

Tasks **51–60 are complete**. React Router exposes `/`, `/register`, `/login`, and the protected `/dashboard`. The workspace uses a desktop sidebar, mobile drawer, shared UI components, and a header with light, dark, and system themes. This milestone introduced a browser-local theme preference and in-memory bearer tokens. Reloading or ending a session requires a fresh login. The dashboard reads live balances and activity from the backend and shows empty states when the API returns no data.

| Verification | Result |
| --- | --- |
| `npm.cmd run lint` from `frontend/` | Passed |
| `npm.cmd run build` from `frontend/` | Passed |
| Chrome production preview at `1440 × 960` and `390 × 844` | Passed. Verified desktop navigation, mobile drawer and Escape, theme switching, and rendering without horizontal overflow. |
| Live API integration | Passed. Verified client-side validation, registration `201`, duplicate registration `409`, incorrect credentials `401`, login `200`, authenticated profile and dashboard data, and logout `204`. A synthetic account balance displayed the exact amount returned by the backend. |
| Session handling | Passed. Verified direct protected-route access without a token, reload, a real server `401` triggered by an invalid bearer token, and expiration using a 16-second test lifetime. Browser storage held only the theme preference. |

The Chrome run used a Vite production preview on port `5173`, the packaged Spring Boot application on port `8080`, and the existing `fintrack-db` on port `5433`. The verification processes were stopped and the synthetic records removed. The resulting PostgreSQL fingerprints matched the existing data, Flyway history, volume, and credentials-file baseline.

## Dashboard and ledger management

The dashboard and the `/transactions`, `/accounts`, and `/categories` screens were completed first. The dashboard includes read-only budget and savings summaries with links to the dedicated management pages. [Workspace integration](backend-integration.md#financial-workspace) · [Roadmap](roadmap.md)

| Verification | Result |
| --- | --- |
| `npm.cmd run lint`, `npm.cmd exec -- tsc -b`, and `npm.cmd run build` | Passed |
| Accounts and categories | Live Chrome checks covered creation, editing, deletion, duplicate names, referenced-record deletion conflicts, account filters, and account-specific transaction history. Signup defaults appeared in the category list. |
| Transactions | Live Chrome checks covered create, edit, delete, exact decimal validation, category selection by type, combined filters, sorting, and server pagination. A second synthetic user could not retrieve the first user’s account or see their transactions or dashboard totals. |
| Dashboard | The selected month reconciled `LKR 25.01` income and `LKR 0.01` expenses to `LKR 25.00` net cash flow. The all-time balance changed to `LKR 126.20` and returned to `LKR 101.20` when the entries were deleted. Selecting another month changed the period totals while preserving the account balance. |
| Responsive layout | Chrome production preview was checked at `1440 × 960` in light mode and `390 × 844` in dark mode. No uncaught browser errors or unexpected API responses were observed. |

The ledger verification used the existing PostgreSQL service on `5433` and two isolated synthetic users. The verification processes were stopped and the synthetic records removed. The post-run fingerprint matched the original records, schema, checksums, container, volume, and credentials-file baseline.

## Advanced financial frontend

The protected `/budgets`, `/goals`, `/analytics`, `/reports`, and `/settings` pages are complete. The header and settings share the profile-backed theme selector. The ledger currency is fixed, and the browser continues to hold bearer tokens in memory. [Workspace integration](backend-integration.md#financial-workspace)

| Verification | Result |
| --- | --- |
| `npm.cmd run lint`, `npm.cmd exec -- tsc -b`, and `npm.cmd run build` | Passed |
| Targeted Maven verification with `postgres-integration` | 169 standard and 63 PostgreSQL integration tests passed. The targeted classes covered the authenticated backend workflow, budgets, savings goals, savings contributions, insights, and reports. |
| Budgets and savings | Chrome verified CRUD, duplicate monthly budgets, near-limit and over-budget states, safe deletion, contributions above target, and contribution pagination. A contribution changed goal progress while the account balance remained unchanged. |
| Analytics | Chrome verified date validation, monthly and category queries, the interactive tooltip, empty states, and exact backend values. The synthetic month reconciled `LKR 100.50` income and `LKR 12.25` expenses to `LKR 88.25` net cash flow. |
| Reports | Chrome verified the download progress indicator, backend validation feedback, and a successful retry. Both files used the expected filenames. CSV rows and PDFBox-extracted PDF text matched the authenticated owner’s synthetic records and excluded the other owner’s fixtures. |
| Settings and layout | The display name and light, dark, and system settings persisted through the real profile endpoint. Logout and signing in again retained the saved preference. Chrome checked desktop `1440 × 960` and mobile `390 × 844` without unexpected browser errors. |

Only isolated fixtures were created for verification. After cleanup, the existing database fingerprint matched its baseline, including records, schema, Flyway checksums, credentials-file fingerprint, container, and volume. PostgreSQL remained on port `5433`.

## Quality assurance

Phase 9 is complete. The frontend gained Vitest, React Testing Library, Playwright, and axe. QA corrected select-label associations and settings definition-list markup, tightened the landing layout at narrow widths, and improved loading skeletons, transaction and trend empty states, and toast wrapping. [Testing strategy](testing-strategy.md)

| Check | Verified result |
| --- | --- |
| Frontend install and build | Clean npm install, Oxlint, TypeScript, and Vite production build passed. The install used the trusted Yarn HTTPS registry with strict TLS after the official registry certificate chain failed in this environment. |
| Frontend tests | 18 Vitest cases passed across authentication, validation, and financial forms and reports. |
| Live browser tests | 3 Playwright cases passed. They exercised the owner workflow from registration through logout, two-user isolation, real CSV and PDF downloads, and HTTP security boundaries. PDFBox extracted and checked exact totals from the browser-downloaded PDF and confirmed that the second user’s records were absent. |
| UI review | Screenshots and overflow checks covered `1440 × 900`, `1280 × 800`, `768 × 1024`, `390 × 844`, and `320 × 720`. Chrome verified full-width and narrow layouts, maximum-precision balances, native dialog focus, and axe checks on settings and an account dialog. |
| Maven `clean test` and `clean package` | 169 standard tests passed on each run, and the executable JAR was generated. |
| Maven `-Ppostgres-integration verify` | 169 standard and 162 PostgreSQL integration tests passed. |
| Dependency advisories | On 2026-12-18, npm audit reported zero vulnerabilities and OSV found zero matches across 107 packaged Maven dependencies. |

The security checks verified missing and invalid bearer rejection, client-side expiration, owner-scoped API and report access, exact decimal validation, registration response confidentiality, CORS allowlisting, CSRF enforcement outside the bearer API, CSV formula escaping, sanitized errors, and exclusion of server secrets from the browser build. The browser token stays in memory. Logout clears it in the client and issued tokens expire under the existing stateless contract. [Security design](security.md) · [OWASP REST Security](https://cheatsheetseries.owasp.org/cheatsheets/REST_Security_Cheat_Sheet.html)

The browser suite used isolated databases created on the existing PostgreSQL service. The databases were removed after verification. The original records, credentials file, volume, Flyway history, and port `5433` matched the baseline. The scope of browser verification was Chromium. Deployment remains a separate milestone.

## Release 1.0.0

The release artifact is `backend/target/fintrack.jar`. The separate release Compose project serves the React bundle and `/api/v1` through NGINX, connects Spring Boot to PostgreSQL on a private network, and keeps a separate persistent volume. Container images use pinned base-image digests and runtime-only application credentials.

| Acceptance check | Verified result |
| --- | --- |
| Frontend | Clean lockfile install, lint, TypeScript checking, 18 Vitest cases, and Vite production build passed. |
| Backend | `clean test` and `clean package` each passed 169 tests. `-Ppostgres-integration verify` passed 169 standard and 162 PostgreSQL integration tests. |
| Chromium | The 3 Playwright cases covered the protected workflow, owner isolation, HTTP security boundaries, and the five viewport sizes. The isolated release stack independently passed browser checks through NGINX for registration, login, financial routes and calculations, analytics, CSV/PDF, themes, and logout. |
| Docker | Both images built and all three services became healthy. Verified SPA fallback, same-origin proxying, immutable asset caching, private database access, non-superuser app role, and no release secrets in the app image metadata, JavaScript, or backend logs. Flyway V1–V8 applied cleanly. |
| Recovery | A `pg_dump` archive restored successfully into an empty test database with matching fixture and Flyway fingerprints. The release stack retained data across container recreation and became healthy again. |
| Dependencies | npm audit reported zero vulnerabilities. OSV found no advisory matches for the 107 packaged Maven dependencies. The Docker frontend build used the trusted Yarn HTTPS registry with strict verification. |
| GitHub Actions | Hosted frontend CI passed lockfile install, lint, TypeScript, all 18 tests, and the production build. Hosted backend CI failed during job setup because its Java setup action SHA had a one-character typo. The replacement matches the official `actions/setup-java` v6.3.0 release commit. Java 21 setup, Maven, PostgreSQL integration, and JAR packaging remain unverified on GitHub pending a new backend run. [Frontend run](https://github.com/sanudathejan/fintrack-personal-finance-manager/actions/runs/50267015846) · [Backend run](https://github.com/sanudathejan/fintrack-personal-finance-manager/actions/runs/50267015691) |
| Documentation | Verified relative links and anchors. The desktop dashboard, transaction history, and mobile dashboard screenshots came from the isolated release stack populated with synthetic data. |

The original `fintrack-db` container, port `5433`, records, credentials file, `fintrack_data` volume, and Flyway checksums matched the baseline after acceptance. The disposable release resources were removed. [Roadmap](roadmap.md#phase-10-task-record) · [Release notes](release-notes.md) · [Deployment guide](deployment-guide.md)
