# Repository layer

Spring Boot discovers the seven Spring Data JPA interfaces in `com.fintrack.repository`. Each extends `JpaRepository<Entity, UUID>`. Derived methods handle straightforward lookups and ordering. Parameterized JPQL handles case-insensitive names, combined filters, and exact monetary aggregates.

```mermaid
flowchart LR
    C["REST controllers"] --> S["Application services"]
    S --> R["Spring Data JPA repositories (implemented)"]
    R --> E["JPA entities (existing)"]
    E --> P["PostgreSQL schema (existing)"]
```

| Repository | Owner-scoped data access | List or history order |
| --- | --- | --- |
| `UserRepository` | UUID lookup and exact canonical email lookup or existence | Single-user lookups |
| `AccountRepository` | ID lookup, ownership existence, lists with optional type filtering, name existence | Name ascending, then UUID ascending |
| `CategoryRepository` | ID lookup, lists and single lookups by financial direction, name existence scoped to owner and direction | Name ascending, then UUID ascending |
| `TransactionRepository` | ID lookup, filtered history, sums by account and type, category and type, or owner and type | Business date descending, then UUID descending |
| `BudgetRepository` | ID lookup, lists by owner or owner and month, lookup or existence by owner, category, and month | Month descending, then UUID ascending |
| `SavingsGoalRepository` | ID lookup, ownership existence, paginated lists | Creation time descending, then UUID descending |
| `SavingsContributionRepository` | ID lookup and ownership existence through the goal, paginated goal history, goal total scoped by owner | Contribution date descending, then UUID descending |

## Lookup and authorization

- **User email.** Callers normalize with `strip().toLowerCase(Locale.ROOT)`, matching the `User` constructor. Exact equality can use the unique email index.
- **Account and category names.** Callers strip surrounding whitespace as the entity constructors do. The database compares `lower(name)` to `lower(:name)` under its collation, matching the expression indexes. Category name existence requires both owner and `TransactionType`. Treat existence checks as advisory during concurrent writes and handle the database unique constraint at the service boundary.
- **Budgets.** Supply the first calendar day as a `LocalDate`. The entity canonicalizes its input on construction, and repository queries compare the supplied month exactly. PostgreSQL continues enforcing the expense-only category constraint.
- **Ownership.** Services derive the owner UUID from the authenticated identity, use scoped reads, check ownership before mutations, and control transaction boundaries. Inherited methods such as `findById`, `findAll`, and `deleteById` perform unscoped operations. Contribution queries check the goal's `user.id` as part of the query. Repository methods are internal and require service-layer authorization before use from a request. [Security architecture](security.md)

## Pagination, dates, and amounts

Use an unsorted `Pageable` for the defined transaction, goal, and contribution orders. The fixed UUID tie-breaker makes pages deterministic within the same dataset. `Page` provides total rows and pages for the same owner and filters. Services validate page sizes and allowlist transaction orderings. User-facing history should be bounded. Query methods preserve lazy mappings and use no collection fetch joins. Future DTO reads can use targeted projections or fetch plans if profiling shows repeated association reads.

Transaction history accepts a required owner and optional account, category, direction, start date, and end date. Supply null to omit a filter. Date ranges use the business date with an inclusive start and exclusive end. For example, query a month using the first day of that month and the first day of the next month. The category-and-type and owner-and-type sums require both bounds. Account-and-type sums cover all dates.

Financial sums return `BigDecimal`. Empty aggregates return numeric zero without a fixed scale. A sum may exceed the precision of an individual stored amount. Services use grouped projections and exact repository totals for balances, budgets, savings progress, and analytics. Reports fetch bounded transaction rows and their account and category names. [Integration reference](backend-integration.md)

## Index alignment and verification

| Query | Existing index alignment |
| --- | --- |
| Exact email and scoped account or category name checks | Unique email index, `(user_id, lower(name))` for accounts, and `(user_id, type, lower(name))` for categories |
| Account and category lists and single reads | Owner-first keys support scoping. Name ordering or account type filtering can still require a sort or filtering. |
| Transaction history and sums | `(user_id, transaction_date DESC, id DESC)` supports the base history order. Account/date and category/type/date indexes align with scoped histories and sums. V8 adds `(user_id, type, transaction_date)` for owner/type totals across accounts and categories. |
| Budget month lookups | `(user_id, month)` supports month lists. `(user_id, category_id, month)` supports the specific budget lookup. |
| Goal and contribution pages | `(user_id, created_at DESC, id DESC)` for goals and `(goal_id, contribution_date DESC, id DESC)` for contributions |

Task 20 measured the history and count queries under custom and generic plans and retained their current implementations. V8 adds the aggregate index supported by the benchmark. The additional account history and ordering candidates were deferred. [Query plans and index decisions](database-performance.md)

The standard H2 suite verifies discovery of all seven repository beans and the canonical email contract. The opt-in PostgreSQL suite executes derived queries and JPQL against the migrated schema with rollback-only fixtures. It checks owner isolation, page totals and ordering, date boundaries, and exact sums beyond the precision of a single amount. Existing integration tests cover database ownership and type constraints. [Testing strategy](testing-strategy.md)
