# PostgreSQL data model

Flyway migration [V1](../backend/src/main/resources/db/migration/V1__create_users_table.sql) creates `users`, the first application table. The local PostgreSQL schema contains `users` and Flyway's `flyway_schema_history`. The six remaining application tables and the relationships shown below are planned.

## Shared conventions

- All entities have a `UUID` primary key. Java uses `UUID` for IDs and `BigDecimal` for money. Monetary columns use `NUMERIC(19,2)`. Validate scale and range before persistence so PostgreSQL rounding cannot silently alter submitted values.
- Business dates use PostgreSQL `DATE` and Java `LocalDate`. Audit values use `TIMESTAMPTZ` and Java `Instant`, with `created_at` defaulting to the database's current time.
- Columns are required unless stated otherwise. Types such as `INCOME` and `EXPENSE` use text columns with named check constraints and corresponding Java enums.
- LKR is the initial default and MVP ledger currency. Every amount within a user's ledger uses that currency. Currency conversion and multi-currency aggregation are deferred.

## Planned relationships

```mermaid
erDiagram
    USERS ||--o{ ACCOUNTS : owns
    USERS ||--o{ CATEGORIES : owns
    USERS ||--o{ TRANSACTIONS : owns
    USERS ||--o{ BUDGETS : owns
    USERS ||--o{ SAVINGS_GOALS : owns
    ACCOUNTS ||--o{ TRANSACTIONS : contains
    CATEGORIES ||--o{ TRANSACTIONS : classifies
    CATEGORIES ||--o{ BUDGETS : scopes
    SAVINGS_GOALS ||--o{ SAVINGS_CONTRIBUTIONS : receives
```

## Users (implemented)

| Field | Type | Implemented rules |
| --- | --- | --- |
| `id` | `UUID` | Primary key. JPA generates the identifier when persisting the entity. |
| `full_name` | `VARCHAR(100)` | Java strips edge whitespace. Both layers reject blank names. |
| `email` | `VARCHAR(254)` | Java strips edge whitespace, lowercases with `Locale.ROOT`, and validates email format. PostgreSQL requires non-empty lowercase text with no edge whitespace and enforces uniqueness on that canonical value. |
| `password_hash` | `VARCHAR(255)` | Required, nonblank, previously encoded hash. The entity excludes it from JSON and its string representation. BCrypt encoding and DTOs belong to the authentication phase. |
| `currency` | `VARCHAR(3)` | Defaults to `LKR` and accepts three ASCII uppercase letters. Ledger currency policy belongs to financial feature work. |
| `theme` | `VARCHAR(10)` | Defaults to `SYSTEM`. Java and PostgreSQL use the string values `LIGHT`, `DARK`, and `SYSTEM`. |
| `created_at` | `TIMESTAMPTZ` | Uses the database creation time. Hibernate reads it as a Java `Instant` and excludes the column from normal entity updates. |

The canonical email check and named `uq_users_email` unique constraint enforce normalized uniqueness for accepted rows. Direct SQL writers must supply canonical email text. PostgreSQL provides the index through the unique constraint. Apply subsequent schema changes through new Flyway migrations so V1's checksum stays stable.

## Accounts

| Field | Type | Proposed rules |
| --- | --- | --- |
| `id` | `UUID` | Primary key. |
| `user_id` | `UUID` | Foreign key to `users.id`. |
| `name` | `VARCHAR(100)` | Trim and require a non-empty name. A case-insensitive unique index on owner and normalized name prevents ambiguous labels. |
| `type` | `VARCHAR(12)` | `CASH`, `BANK`, or `SAVINGS`. |
| `opening_balance` | `NUMERIC(19,2)` | Signed initial amount. Defaults to zero. |
| `created_at` | `TIMESTAMPTZ` | Creation timestamp. |

Add `UNIQUE (user_id, id)` to support the transaction ownership foreign key.

## Categories

| Field | Type | Proposed rules |
| --- | --- | --- |
| `id` | `UUID` | Primary key. |
| `user_id` | `UUID` | Foreign key to `users.id`. |
| `name` | `VARCHAR(80)` | Trim and require a non-empty name. The normalized name is unique per owner and type. |
| `type` | `VARCHAR(8)` | `INCOME` or `EXPENSE`. Keep the type immutable after creation. |
| `color` | `CHAR(7)` | Nullable. Accept `#RRGGBB` when supplied. |
| `icon` | `VARCHAR(60)` | Nullable. Validate against supported icon identifiers. |

Add `UNIQUE (user_id, id)` for budget ownership and `UNIQUE (user_id, id, type)` for transaction ownership and type compatibility.

## Transactions

| Field | Type | Proposed rules |
| --- | --- | --- |
| `id` | `UUID` | Primary key. |
| `user_id` | `UUID` | Foreign key to `users.id`. Derived from the authenticated principal on writes. |
| `account_id` | `UUID` | Composite foreign key `(user_id, account_id) → accounts(user_id, id)`. |
| `category_id` | `UUID` | Composite foreign key `(user_id, category_id, type) → categories(user_id, id, type)`. |
| `type` | `VARCHAR(8)` | `INCOME` or `EXPENSE`. The category foreign key enforces compatibility. |
| `amount` | `NUMERIC(19,2)` | Check `amount > 0`. Direction comes from `type`. |
| `description` | `VARCHAR(500)` | Nullable. Trim and validate length when supplied. |
| `transaction_date` | `DATE` | Business date used for filtering and reporting. |
| `created_at` | `TIMESTAMPTZ` | Creation timestamp. |

## Budgets

| Field | Type | Proposed rules |
| --- | --- | --- |
| `id` | `UUID` | Primary key. |
| `user_id` | `UUID` | Foreign key to `users.id`. |
| `category_id` | `UUID` | Composite foreign key `(user_id, category_id) → categories(user_id, id)`. Service requires an `EXPENSE` category. |
| `amount` | `NUMERIC(19,2)` | Check `amount > 0`. |
| `month` | `DATE` | Store the first day of the month. Enforce the day-of-month check and `UNIQUE (user_id, category_id, month)`. |

## Savings goals

| Field | Type | Proposed rules |
| --- | --- | --- |
| `id` | `UUID` | Primary key. |
| `user_id` | `UUID` | Foreign key to `users.id`. |
| `name` | `VARCHAR(120)` | Trim and require a non-empty name. |
| `target_amount` | `NUMERIC(19,2)` | Check `target_amount > 0`. |
| `deadline` | `DATE` | Nullable. Validate the chosen date on creation or update. |
| `created_at` | `TIMESTAMPTZ` | Creation timestamp. |

## Savings contributions

| Field | Type | Proposed rules |
| --- | --- | --- |
| `id` | `UUID` | Primary key. |
| `goal_id` | `UUID` | Foreign key to `savings_goals.id`. Find and authorize the goal by both goal ID and authenticated owner. Reads join through the goal to enforce ownership. |
| `amount` | `NUMERIC(19,2)` | Check `amount > 0`. |
| `contribution_date` | `DATE` | Business date for tracking goal progress. |

## Ownership, retention, and indexes

Composite foreign keys prevent cross-user account and category links even if service validation fails. Services still scope every read, list, update, and delete to the current owner. Contributions inherit ownership through the goal. Use `ON DELETE RESTRICT` for relationships that could remove financial history. Deleting a referenced account, category, user, or goal should fail with a conflict until an explicit retention or archive workflow is designed. Transaction deletion is a deliberate owner-authorized operation under the planned API.

| Table | Proposed supporting index beyond primary and unique keys |
| --- | --- |
| `transactions` | `(user_id, transaction_date DESC, id DESC)` for date-bounded lists. `(user_id, account_id, transaction_date)` for balances and account histories. `(user_id, category_id, type, transaction_date)` for category totals, budget usage, and category foreign-key checks. |
| `budgets` | `(user_id, month)` for monthly budget lists. The owner, category, and month unique key supports category lookups. |
| `savings_goals` | `(user_id, created_at DESC, id DESC)` for owner-scoped lists. |
| `savings_contributions` | `(goal_id, contribution_date, id)` for progress and goal history. |

Account and category owner index coverage comes from their owner-first unique keys. Confirm index choices against real PostgreSQL query plans before adding further indexes.

## Financial calculations

- **Account balance** equals opening balance plus the sum of income minus the sum of expenses for that account. Transactions are the authoritative record of activity. Balance summaries can be computed as of a business date.
- **Income and expenses** sum positive amounts independently by type and selected business-date range. Net income is their difference. Apply the same owner and account filters consistently across the dashboard, analytics, and exports.
- **Budget usage** sums expenses for the owner and category from the first day of the budget month to the first day of the next month, exclusive. Remaining budget is planned amount minus usage. A negative remainder means overspending.
- **Savings progress** sums contributions for the goal and compares the total with its target. Contributions are goal-progress records. They create no account debit and add no expense. Actual movement between accounts requires a separate transaction design with explicit debit and credit behavior.
