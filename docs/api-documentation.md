# FinTrack REST API

## Available operational endpoints

These endpoints are outside the planned financial API prefix. The local backend listens at `http://localhost:8080`.

| Method and path | Access | Verified behavior |
| --- | --- | --- |
| `GET /actuator/health` | Public | HTTP 200 with `"status": "UP"` when healthy. Public output omits internal health details. |
| `GET /v3/api-docs` | Explicit `local` profile, with `prod` inactive | HTTP 200 with the current OpenAPI metadata. |
| `GET /swagger-ui/index.html` | Explicit `local` profile, with `prod` inactive | HTTP 200 with the Swagger UI. |

The current OpenAPI document describes the running backend. The endpoints below are a proposed contract for future implementation.

The planned API will use canonical uppercase enum strings and reject unsupported values. Optional preference defaults apply when a value is omitted on creation. [Domain enumeration conventions](domain-enumerations.md#planned-api-and-presentation)

Future services will derive the owner from the authenticated caller and invoke the owner-scoped repository methods. Controllers will expose DTOs through the planned API. [Repository layer](repository-layer.md)

## Planned endpoint catalog

Prefix every path in this section with `/api/v1`. Registration and login are planned public entry points. The remaining endpoints require an authenticated principal. Status codes below describe successful requests unless noted.

| Method and path | Purpose | Success |
| --- | --- | --- |
| `POST /auth/register` | Accept `fullName`, `email`, and `password` and return the public profile. The DTO contract is implemented and the endpoint is planned. [Registration contract](authentication-contract.md) | `201` |
| `POST /auth/login` | Verify `email` and `password`. Issue access under the chosen JWT transport. | `200` |
| `POST /auth/logout` | End the client session and apply the server-side behavior defined by the final token design. | `204` |
| `GET /users/me` | Read the current public profile. | `200` |
| `PATCH /users/me` | Update permitted profile fields such as `fullName` and `theme`. | `200` |
| `GET /dashboard` | Get owner-scoped balances, income, expenses, budget usage, and savings summaries. | `200` |
| `GET /transactions` | List transactions with pagination and filters. | `200` |
| `POST /transactions` | Create a transaction for an owned account and compatible category. | `201` |
| `GET /transactions/{id}` | Read an owned transaction. | `200` |
| `PUT /transactions/{id}` | Replace mutable transaction fields. | `200` |
| `DELETE /transactions/{id}` | Delete an owned transaction through the explicit delete operation. | `204` |
| `GET /accounts` | List owned accounts and their balances. | `200` |
| `POST /accounts` | Create an account using `name`, `type`, and `openingBalance`. | `201` |
| `GET /accounts/{id}` | Read an owned account. | `200` |
| `PUT /accounts/{id}` | Replace allowed account settings. Define balance-edit behavior before implementation. | `200` |
| `DELETE /accounts/{id}` | Delete an unused account. Referenced accounts return `409`. | `204` |
| `GET /categories` | List owned categories, optionally filtered by type. | `200` |
| `POST /categories` | Create a category using `name`, `type`, and optional `color` and `icon`. | `201` |
| `PUT /categories/{id}` | Replace editable category metadata while preserving its type. | `200` |
| `DELETE /categories/{id}` | Delete an unused category. Referenced categories return `409`. | `204` |
| `GET /budgets` | List monthly category budgets and usage, optionally filtered by `month`. | `200` |
| `POST /budgets` | Create a budget using `categoryId`, `month`, and `amount`. | `201` |
| `PUT /budgets/{id}` | Replace mutable budget fields and recheck uniqueness. | `200` |
| `DELETE /budgets/{id}` | Remove an owned budget definition. | `204` |
| `GET /goals` | List owned savings goals and progress. | `200` |
| `POST /goals` | Create a goal using `name`, `targetAmount`, and optional `deadline`. | `201` |
| `PUT /goals/{id}` | Replace mutable goal fields. | `200` |
| `DELETE /goals/{id}` | Delete an unused goal. Goals with contribution history return `409`. | `204` |
| `POST /goals/{id}/contributions` | Record progress with `amount` and `contributionDate`. Creates no account debit. | `201` |
| `GET /analytics/monthly` | Return monthly income and expense totals for the selected range. | `200` |
| `GET /analytics/categories` | Return an owner-scoped category breakdown for the selected range and type. | `200` |
| `GET /reports/csv` | Download a filtered report as `text/csv`. | `200` |
| `GET /reports/pdf` | Download a filtered report as `application/pdf`. | `200` |

Logout is a planned contract. Clearing local client state can end that browser session, but a previously issued JWT may remain valid until expiry unless the server implements revocation. Token storage, transport, refresh, and revocation will be finalized during authentication development.

## Data and query conventions

- JSON uses camelCase fields and UUID strings. The server derives ownership from the authenticated principal. Requests never select an owner by supplying `userId`.
- Money is represented as a quoted decimal string such as `"1250.00"`. The server uses `BigDecimal` and PostgreSQL `NUMERIC(19,2)`. Transaction and contribution amounts are positive, with transaction direction defined by `type`. LKR is the MVP currency.
- Business dates use `YYYY-MM-DD`. Budget and dashboard months use `YYYY-MM`. Audit timestamps use ISO 8601 UTC such as `2026-12-08T03:30:00Z`.
- List endpoints use zero-based `page` and `size`. The proposed defaults are page `0` and size `20`, with a maximum size of `100`. Order transactions by `transactionDate,desc` then `id,desc` for stability. Expose only supported sort keys.
- Use `from` and `to` for inclusive business-date filters, `type` for income or expense, and resource IDs for applicable account or category filters. Reports use bounded date ranges. Monthly data is grouped by business date rather than the audit timestamp.
- An ID outside the caller's ownership scope returns `404`, including lookup, update, and deletion. Return `403` when authentication succeeds but an action is disallowed for a resource the caller may know about. Validate related account, category, and goal IDs within the same ownership scope before writes.

## Example requests and responses

### Create a transaction

`POST /api/v1/transactions` with `Content-Type: application/json`.

```json
{
  "accountId": "11111111-1111-4111-8111-111111111111",
  "categoryId": "22222222-2222-4222-8222-222222222222",
  "type": "EXPENSE",
  "amount": "1250.00",
  "description": "Groceries",
  "transactionDate": "2026-12-08"
}
```

Proposed `201 Created` response with `Location: /api/v1/transactions/33333333-3333-4333-8333-333333333333`.

```json
{
  "id": "33333333-3333-4333-8333-333333333333",
  "accountId": "11111111-1111-4111-8111-111111111111",
  "categoryId": "22222222-2222-4222-8222-222222222222",
  "type": "EXPENSE",
  "amount": "1250.00",
  "currency": "LKR",
  "description": "Groceries",
  "transactionDate": "2026-12-08",
  "createdAt": "2026-12-08T03:30:00Z"
}
```

### List transactions and create a budget

`GET /api/v1/transactions?from=2026-12-01&to=2026-12-31&type=EXPENSE&page=0&size=20&sort=transactionDate,desc` returns a page of transaction representations. An empty result has the same envelope.

```json
{
  "items": [],
  "page": 0,
  "size": 20,
  "totalItems": 0,
  "totalPages": 0
}
```

Example body for `POST /api/v1/budgets`. The response includes the new ID, the budget fields, and computed `usedAmount` and `remainingAmount` as decimal strings.

```json
{
  "categoryId": "22222222-2222-4222-8222-222222222222",
  "month": "2026-12",
  "amount": "25000.00"
}
```

### Error contract

The planned API uses `application/problem+json` with field-level violations on request validation failures. Keep error messages useful without exposing SQL, tokens, stack traces, or private data.

```json
{
  "type": "about:blank",
  "title": "Request validation failed",
  "status": 400,
  "detail": "One or more fields are invalid.",
  "instance": "/api/v1/transactions",
  "errors": [
    {
      "field": "amount",
      "code": "positive",
      "message": "Amount must be greater than zero."
    }
  ]
}
```

| Status | Planned use |
| --- | --- |
| `200 OK` | Successful read, login, or update. |
| `201 Created` | A resource was created. Include `Location` when it has a canonical GET endpoint. |
| `204 No Content` | Successful delete or logout with an empty response body. |
| `400 Bad Request` | Invalid input, unsupported field, or malformed query. |
| `401 Unauthorized` | Missing or invalid authentication or invalid login credentials. |
| `403 Forbidden` | Disallowed authenticated action or rejected CSRF check. |
| `404 Not Found` | The resource does not exist in the caller's ownership scope. |
| `409 Conflict` | Unique constraint conflict or a request to delete a referenced resource. |
| `500 Internal Server Error` | Unexpected failure with a generic public message. |

[Planned database rules](database-design.md) · [Security design](security.md)
