# Domain enumerations

FinTrack keeps its domain enumerations in `com.fintrack.enums`. Their uppercase names are part of the persistence contract. The entity mappings, PostgreSQL constraints, and planned API use those identifiers consistently.

| Enum | Supported values | Meaning |
| --- | --- | --- |
| `Theme` | `LIGHT`, `DARK`, `SYSTEM` | A user's light, dark, or system-controlled appearance preference. |
| `AccountType` | `CASH`, `BANK`, `SAVINGS` | Cash, bank, and savings account classifications. |
| `TransactionType` | `INCOME`, `EXPENSE` | The financial direction shared by categories and transactions. |

## Persistence contract

| Entity field | Java enum | PostgreSQL column | Default |
| --- | --- | --- | --- |
| `User.theme` | `Theme` | `users.theme` | `SYSTEM` in Java and PostgreSQL |
| `Account.type` | `AccountType` | `accounts.type` | Required from the caller |
| `Category.type` | `TransactionType` | `categories.type` | Required from the caller |
| `Transaction.type` | `TransactionType` | `transactions.type` | Required from the caller |

All four fields use `@Enumerated(EnumType.STRING)`. JPA stores the enum name, so declaration order has no effect on existing rows. PostgreSQL uses `VARCHAR(10) NOT NULL` and named `CHECK` constraints for the allowed strings. Java Bean Validation rejects null in required fields. The three-argument `User` constructor initializes the theme to `SYSTEM`, and PostgreSQL supplies the same default when direct inserts omit the column. Explicit null fails validation.

An `INCOME` transaction uses an `INCOME` category, and an `EXPENSE` transaction uses an `EXPENSE` category. The PostgreSQL composite foreign keys enforce category ownership and type compatibility. V5 fixes the database-managed `budgets.category_type` discriminator to `EXPENSE` and uses it in the budget's category foreign key. `Budget` exposes no discriminator property. Existing references restrict category type changes that would invalidate transactions or budgets. [Database design](database-design.md)

## Planned API and presentation

Future REST requests and responses will use the exact uppercase strings in the reference table. Request validation will reject unknown values, case variants, and numeric ordinals. Omitting an optional theme on creation can use `SYSTEM`. Omitting it on a partial profile update leaves the current value in effect. Invalid input will receive a validation error without a fallback. Future frontend code can map each identifier to a localized display label while sending the canonical value to the backend. [Planned REST API](api-documentation.md)

## Evolving persisted values

Treat introducing, renaming, or retiring a constant as a database and API compatibility change. Review stored rows, current clients, column lengths, relevant checks and defaults, and category compatibility constraints before changing the enum. Use a new forward-only Flyway migration to change the accepted database values. During a staged release, ensure the database and deployed readers support the new value before writers emit it. Renames and removals require an explicit transition plan for stored data and clients.

## Verification

The domain contract tests pin the supported values, string mappings, null validation, default theme, and current Jackson behavior. The PostgreSQL suite compares the live checks with the Java constants, round-trips every value, and exercises rejection of unsupported strings, case variants, ordinals, and nulls. Existing transaction and budget tests cover ownership, category-type compatibility, the expense-only discriminator, and restrictions on category type changes. [Testing strategy](testing-strategy.md)
