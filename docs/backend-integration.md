# Frontend integration with the FinTrack backend

Use `http://localhost:8080/api/v1` in development. The backend must use Java 21, the `local` profile, and the existing PostgreSQL settings for port 5433. The local CORS origin defaults to `http://localhost:5173`. Swagger runs at `/swagger-ui/index.html` and the OpenAPI document is at `/v3/api-docs`. [Backend setup](docker-database-setup.md#run-the-backend-and-integration-test)

Before starting the backend, supply a signing key through the backend process environment or your ignored local `.env`. This PowerShell example sets the key in the current shell without printing it.

```powershell
$env:JWT_SECRET = [Convert]::ToBase64String([System.Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
```

Start the application using the [existing local launch command](docker-database-setup.md#run-the-backend-and-integration-test). The existing database and credentials are reused. Keep signing keys in backend configuration.

## Financial workspace

| Browser route | Backend behavior |
| --- | --- |
| `/dashboard` | Reads the selected month’s dashboard, a six-month income and expense trend, and monthly expense totals by category. The total account balance spans all dates. Budget and savings summaries are read-only. |
| `/transactions` | Lists owner-scoped transactions with server-side filtering, sorting, and pagination. Filters are reflected in the browser URL. Account history links preselect `accountId`. The **Before date** is exclusive. |
| `/accounts` | Creates, updates, and deletes accounts and shows the balance returned by the backend alongside the opening balance. Accounts referenced by transactions return `409` on deletion. |
| `/categories` | Displays the owner’s income and expense categories, including any defaults provisioned during signup. Editing preserves the category type. Deleting a category referenced by transactions or budgets returns `409`. |
| `/budgets` | Manages expense-category budgets by month. Limits are planning targets. Actual expenses may exceed them. Spending, remaining amounts, usage percentages, and status come from the backend. |
| `/goals` | Manages savings goals and pages through contribution history. Contributions record progress and leave accounts and transactions untouched. A goal with history returns `409` on deletion. |
| `/analytics` | Reads monthly income, expenses, cash flow, and income or expense categories for one date range. Tooltips and data tables show the exact decimal values returned by the API. |
| `/reports` | Downloads authenticated CSV and PDF files using a shared date range. The browser uses the server-provided filename when available. |
| `/settings` | Updates the display name and persists the selected theme through `PATCH /users/me`. Email and ledger currency are shown for reference. The header theme selector updates the same preference. |

The workspace sends monetary inputs as decimal strings and renders authoritative totals from the API. Chart coordinates use numeric approximations for rendering. Exact trend values are available under **View exact chart values**. Protected requests use the existing bearer session. After a mutation the current list reloads, and opening the dashboard fetches fresh summaries.

To exercise the production frontend against the local backend directly, set `VITE_API_BASE_URL=http://localhost:8080/api/v1` before building and serve the bundle on `http://localhost:5173`. The default production build uses `/api/v1` and expects the API on the same origin. Serve `index.html` for browser routes such as `/transactions`.

## Authentication and profile

| Method and path | Request | Success |
| --- | --- | --- |
| `POST /auth/register` | `fullName`, `email`, `password` | 201 with public profile. Defaults are LKR and SYSTEM. |
| `POST /auth/login` | `email`, `password` | 200 with `accessToken`, `tokenType`, and `expiresIn` in seconds. |
| `POST /auth/logout` | No body, bearer token | 204. Clear the client's in-memory token. |
| `GET /users/me` | Bearer token | 200 with `id`, `fullName`, `email`, `currency`, `theme`, and `createdAt`. |
| `PATCH /users/me` | Optional `fullName` and `theme` | 200 with updated public profile. Omitted or null fields preserve current values. |

Send `Authorization: Bearer <accessToken>` on all protected routes. Keep access tokens in memory. When a token expires or the page reloads, prompt for login. Logout does not revoke the issued token server-side. Currency is fixed for the user to preserve the meaning of historical amounts. [Registration and login contract](authentication-contract.md)

## Financial resources

IDs are UUID strings. Prices, balances, totals, and percentages are returned as decimal strings. Send money as a JSON decimal string with up to 17 integer and two fractional digits. Dates use `YYYY-MM-DD`, months `YYYY-MM`, and timestamps UTC ISO 8601. Ownership is derived from the token. A reference to a resource outside that scope returns 404.

| Resource | Routes under `/api/v1` | Request and response fields |
| --- | --- | --- |
| Accounts | `GET/POST /accounts`, `GET/PUT/DELETE /accounts/{id}` | Create or update with `name`, `type`, and optional `openingBalance`. Types are CASH, BANK, SAVINGS. Omission defaults to zero on create and preserves the value on update. Responses also contain `id`, `balance`, `currency`, and `createdAt`. List accepts `type`. |
| Categories | `GET/POST /categories`, `GET/PUT/DELETE /categories/{id}` | `name`, `type` (INCOME or EXPENSE), optional `color` and `icon`. Use `#RRGGBB` and a lowercase hyphenated icon identifier. Responses add `id`. List accepts `type`. Category type is immutable after creation. |
| Transactions | `GET/POST /transactions`, `GET/PUT/DELETE /transactions/{id}` | `accountId`, `categoryId`, `type`, positive `amount`, optional `description`, and `transactionDate`. Responses add `id`, `currency` and `createdAt`. Category type must match. |
| Budgets | `GET/POST /budgets`, `GET/PUT/DELETE /budgets/{id}` | `categoryId` (expense), `month`, and positive `amount`. Responses add `id`, `usedAmount`, `remainingAmount`, `utilizationPercent`, `currency` and `status`. List accepts `month`. |
| Goals | `GET/POST /goals`, `GET/PUT/DELETE /goals/{id}` | `name`, positive `targetAmount`, and optional `deadline`. Responses add `id`, `createdAt`, `savedAmount`, `remainingAmount`, `progressPercent`, `currency` and `status`. The list is paginated. |
| Contributions | `GET/POST /goals/{id}/contributions` | Create using positive `amount` and `contributionDate`. Responses contain `id`, `goalId`, `amount`, `currency` and `contributionDate`. The list is paginated. |

Creates return 201, reads and updates 200, and deletes 204. The response includes `Location` for accounts, categories, transactions, budgets, and goals on creation. An account or category with references and a goal with contributions return 409 on deletion. Accounts and categories use name order. Transactions use business-date order by default. Goals and contributions use deterministic newest-first order.

Transaction lists accept `accountId`, `categoryId`, `type`, `from` (inclusive), `to` (exclusive), and optional `q` (case-insensitive literal description search). Missing date bounds leave that side open. The allowed `sort` values are `transactionDate,desc`, `transactionDate,asc`, `amount,desc`, and `amount,asc`. UUIDs break ties in the same direction. Page requests use `page` and `size`, defaulting to 0 and 20. Page is limited to 10000 and size to 100. Responses return `items`, `page`, `size`, `totalItems`, and `totalPages`.

Account balance equals opening balance plus income minus expenses across all business dates. Budget usage includes matching expenses in the selected month. A negative remaining amount indicates overspending. Budget statuses are `ON_TRACK`, `NEAR_LIMIT` (at least 80%), `LIMIT_REACHED`, and `OVER_BUDGET`. Contributions can exceed a goal target and leave accounts and transactions untouched. Goal remaining amount is floored at zero. Completion takes precedence over overdue status. Statuses are `IN_PROGRESS`, `COMPLETED`, and `OVERDUE`. Percentages use two decimal places, rounded half up.

## Read models and reports

| Endpoint | Filters and response |
| --- | --- |
| `GET /dashboard` | Optional `month` (default current UTC month). Returns `month`, `currency`, all-time `totalAccountBalance`, month `period` totals, ten recent period transactions, account summaries, budgets for the month, and the first 20 goals as a page. |
| `GET /analytics/monthly` | `from` and exclusive `to`, supplied together. Default last twelve calendar months including the current UTC month. Returns bounds, `currency`, and `months` with `month`, `income`, `expenses` and `netCashFlow`. Empty months contain zero totals. |
| `GET /analytics/categories` | Same paired range and optional `type` (default EXPENSE). Defaults to the current UTC month. Returns bounds, direction, currency and `categories` containing `categoryId`, `categoryName` and `amount`. |
| `GET /reports/csv` | Paired `from` and exclusive `to`, default current UTC month. UTF-8 CSV attachment with a 5,000-row limit. Columns are ID, business date, direction, amount, currency, account, category, and description. |
| `GET /reports/pdf` | Same period, with a 750-row limit. PDF attachment with period totals, transactions, category spending and generation time. |

Analytics accept up to 24 calendar months and reports up to 12. Narrow the period when an export returns 422 for exceeding the row limit. CSV quotes and escapes cells and prefixes user text that could be interpreted as a spreadsheet formula. CSV preserves Unicode. PDF uses standard PDF fonts and may substitute unsupported glyphs or shorten long category labels. Use the attachment filename from `Content-Disposition` and download the response as a blob.

## Error handling

Application errors use `application/problem+json` with `type`, `title`, `status` and `detail`. Bean Validation failures may include `violations` with field names and safe messages. Use 400 for invalid input or filters, 401 for invalid or missing authentication, 403 for forbidden requests, 404 for missing or out-of-scope resources, 409 for conflicts, and 429 to back off on authentication. Show generic messages for unexpected server errors. A denied browser origin is handled by the CORS filter.
