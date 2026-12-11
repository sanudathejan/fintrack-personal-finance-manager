# Database performance

Task 20 reviewed index coverage, transaction history and count queries, and exact monetary aggregation. FinTrack uses PostgreSQL 17.12 in `fintrack-db`. The application reaches the `fintrack` database on `127.0.0.1:5433`, and `fintrack_data` holds persistent data. Hibernate validates the schema and Flyway manages changes. [Docker setup](docker-database-setup.md)

## Index inventory

The live baseline had 20 B-tree indexes across the seven business tables. V8 adds one, bringing the total to 21. The inventory excludes Flyway's internal history indexes. Positions below are ascending unless marked `DESC`. PostgreSQL backs each listed primary key or unique constraint with its matching index.

| Table | Index | Keys or expression | Role and aligned queries |
| --- | --- | --- | --- |
| `users` | `pk_users` | `id` | Primary key and UUID lookup |
| `users` | `uq_users_email` | `email` | Unique constraint and exact canonical email lookup or existence |
| `accounts` | `pk_accounts` | `id` | Primary key and direct account lookup |
| `accounts` | `uq_accounts_user_id_id` | `user_id, id` | Unique constraint, owner/ID lookups, and transaction FK target |
| `accounts` | `uq_accounts_user_name_normalized` | `user_id, lower(name)` | Unique expression index supporting owner-scoped name checks and lists |
| `categories` | `pk_categories` | `id` | Primary key and direct category lookup |
| `categories` | `uq_categories_user_id_id` | `user_id, id` | Unique constraint and owner/ID lookup. Its prefix overlaps the wider key. |
| `categories` | `uq_categories_user_id_id_type` | `user_id, id, type` | Unique constraint and transaction and budget FK target |
| `categories` | `uq_categories_user_type_name_normalized` | `user_id, type, lower(name)` | Unique expression index supporting owner/type lists and name checks |
| `transactions` | `pk_transactions` | `id` | Primary key and direct transaction lookup |
| `transactions` | `ix_transactions_user_date_id` | `user_id, transaction_date DESC, id DESC` | Owner/date history, date filtering and UUID tie-breaking |
| `transactions` | `ix_transactions_user_account_date` | `user_id, account_id, transaction_date` | Account history and aggregate filtering, plus transaction-to-account FK support |
| `transactions` | `ix_transactions_user_category_type_date` | `user_id, category_id, type, transaction_date` | Category/type filtering and budget expense totals, plus category FK support |
| `transactions` | `ix_transactions_user_type_date` | `user_id, type, transaction_date` | V8. Owner/type totals across all accounts and categories within a date interval. |
| `budgets` | `pk_budgets` | `id` | Primary key and direct budget lookup |
| `budgets` | `uq_budgets_user_category_month` | `user_id, category_id, month` | Unique constraint, category/month lookup and existence, plus category FK lookup prefix |
| `budgets` | `ix_budgets_user_month` | `user_id, month` | Monthly lists across categories |
| `savings_goals` | `pk_savings_goals` | `id` | Primary key and contribution FK target |
| `savings_goals` | `ix_savings_goals_user_created_id` | `user_id, created_at DESC, id DESC` | Owner pages and the user FK lookup prefix |
| `savings_contributions` | `pk_savings_contributions` | `id` | Primary key and direct contribution lookup |
| `savings_contributions` | `ix_savings_contributions_goal_date_id` | `goal_id, contribution_date DESC, id DESC` | Goal history, total input, and goal FK lookup prefix |

## Query alignment

- User email uses exact equality on the canonical column. Account and category name checks apply the same PostgreSQL `lower(name)` expression as the unique indexes. Owner/type lists sort by the stored name and UUID, so the expression index can locate the rows while PostgreSQL sorts them separately.
- Transaction history uses the mandatory owner, optional account/category/type predicates written with `COALESCE`, and nullable date bounds. Both history and its count use the same filters. Pages use `transaction_date DESC, id DESC`. The start is inclusive and the end exclusive. Account totals span all business dates, while category/type and owner/type totals use the requested interval.
- Budget owner/month lists can use the owner/month index and sort the matching rows by UUID. The monthly unique index supports exact owner/category/month lookup. Goal pages use an order aligned with their index. Contribution pages and sums join through the goal to apply its owner, while the contribution index covers the goal's ordered history.
- Monetary totals use `SUM(numeric)` and return `BigDecimal` with numeric zero for an empty result. Sums can exceed the precision of one stored amount. Offset pagination and exact counts still do work proportional to the rows processed, especially on later pages. Cursor pagination is a future option if measured usage warrants it. [Repository layer](repository-layer.md)

## Benchmark

An isolated temporary database on the same PostgreSQL instance started empty. The packaged backend successfully applied V1–V7 there before synthetic data was loaded. The workload used 64 owners with 6 accounts and 12 categories each, 7,680 budgets, 192 goals, 11,520 contributions, and 65,000 transactions. One owner had 16,000 transactions, seven had 3,000 each, and 56 had 500 each. The transactions spanned 730 calendar dates from January 2024, with repeated business dates and a 10% income share. The scratch database and backend were removed after verification.

The benchmark used parameterized SQL equivalent to the repository queries, including the optional filters and count predicates. It used `VACUUM (ANALYZE)` on the scratch data. Each case used two warm-ups and five recorded `EXPLAIN (ANALYZE, BUFFERS)` executions. The tables below report medians of server execution time and shared buffer hits. All measured samples were cached with zero shared blocks read. Candidates were added one at a time using the same data. Forced custom and generic modes applied only to the benchmark session, with normal sequential scan selection available throughout. Monthly samples used January 2025. Most transaction measurements targeted the 16,000-row owner. The sparse income sample used a 500-row owner. [PostgreSQL EXPLAIN](https://www.postgresql.org/docs/17/sql-explain.html) · [Prepared plans](https://www.postgresql.org/docs/17/sql-prepare.html)

| Baseline query | Plan and observed rows | Buffer hits | Median ms |
| --- | --- | ---: | ---: |
| Canonical email | Sequential scan with one match out of 64 users | 2 | 0.004 |
| Account by owner and ID | Index scan on the owner/ID key, one match | 3 | 0.004 |
| Account owner/type list | Bitmap scan on the owner/name index and a three-row sort | 6 | 0.011 |
| Account / category normalized name | Expression-index scans with one match each | 3 / 3 | 0.005 / 0.007 |
| Category owner/type list | Bitmap scan on the owner/type/name index and a ten-row sort | 9 | 0.015 |
| Owner/date transaction page, offset 0 / 400 | Bitmap scan of 680 matching rows, then sort. Both pages return 25. | 272 / 272 | 0.288 / 0.398 |
| Owner/date transaction count | Same bitmap scan over 680 matching rows, then aggregate | 272 | 0.206 |
| Account/date transaction page | Account/date bitmap scan of 110 rows and a sort | 114 | 0.068 |
| Combined account/category/type/date page / count | Category/type/date index. Ten matches after filtering 52 rows. The page uses incremental sort. | 68 / 66 | 0.021 / 0.019 |
| Account/type total across dates | Account/date bitmap scan of 2,667 matching rows | 272 | 0.559 |
| Category expense total within the month | Category/type/date index scan of 62 rows | 66 | 0.026 |
| Budget owner/month list | Budget month bitmap scan and a ten-row sort | 4 | 0.009 |
| Savings goal page | Sequential scan of 192 goals, then a three-row sort | 3 | 0.009 |
| Contribution history / sum | Nested loop with owner-scoped goal lookup. History uses an ordered index scan and sums use a bitmap scan across the goal's 60 contributions. | 6 / 7 | 0.017 / 0.026 |

For the custom owner/date page, the bitmap index scan estimated 680 matching rows and found 680, while the filtered heap node estimated one and returned 680. The custom combined page used the category index and found ten matches. Its generic plan retrieved 16,000 owner rows from the account/date index and filtered 15,990. The median rose from 0.021 to 1.370 ms for that page and from 0.019 to 1.404 ms for its count. The generic owner/date page rose from 0.288 to 1.552 ms. These forced modes show potential sensitivity to parameter selectivity. They do not establish how often a deployed driver and server use a generic plan, so the current repository methods were retained.

## Candidate decisions

| Candidate keys | Observed comparison against the baseline | Decision |
| --- | --- | --- |
| `user_id, type, transaction_date` | Dense income went from 0.157 to 0.028 ms and 272 to 42 hits. Dense expense went from 0.228 to 0.174 ms and 272 to 247 hits. Sparse income went from 0.018 to 0.008 ms and 10 to 5 hits. The untyped history count used the existing index. | Added by V8. The index avoids reading rows of the other direction and measured 1,957,888 bytes, about 12% of the existing transaction index footprint in the scratch workload. |
| `user_id, account_id, transaction_date DESC, id DESC` | Account history held at 0.068 ms and 114 hits, and PostgreSQL still sorted. The candidate measured 5,054,464 bytes. | Retained the existing account/date index. |
| `user_id, account_id, type` | The account/type total went from 0.559 to 0.476 ms and 272 to 267 hits. The indexed range still returned 2,667 rows for the sampled account. The candidate measured 516,096 bytes. | Deferred pending more selective account/type workloads. |
| `user_id, transaction_date DESC, created_at DESC, id DESC` | Owner/date pages still sorted and used 272 hits. The extra time key changes index order relative to the repository's UUID tie-breaker. The candidate measured 4,423,680 bytes. | Retained the existing ordering index and page semantics. |

Retain the primary keys, expression indexes, and FK target keys. Keep the overlapping category owner/ID unique key pending a dedicated compatibility review. The owner/type/date candidate serves a different access path from the category/type/date index because totals can cross categories. A zero usage counter on a small development database gives no basis for removing an index. [PostgreSQL multicolumn indexes](https://www.postgresql.org/docs/17/indexes-multicolumn.html)

V8 uses a regular transactional `CREATE INDEX` for the current local database. It adds index writes and storage for transaction inserts, deletes, and updates to indexed keys. A large production table requires sizing the index, reviewing maintenance and replication impact, and planning around the lock or using a separately managed concurrent build with its transaction requirements. The synthetic results characterize warm local reads. They do not predict production latency, concurrent-write overhead, data skew, or cold-cache behavior.
