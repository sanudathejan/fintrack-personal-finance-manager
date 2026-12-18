# FinTrack 1.0.0

Initial portfolio MVP of FinTrack Personal Finance Manager.

- Registration, Argon2id password storage, bearer-token sessions, scoped financial resources, profile editing, and saved appearance preferences.
- Bank, cash, and savings accounts, income and expense categories, transaction filters and pagination, monthly budgets, and savings contribution history.
- Dashboard, cash-flow and category analytics, and owner-scoped CSV and PDF reports.
- Responsive React UI with accessible dialogs, in-memory sessions, and light, dark, and system appearance.
- Multi-stage backend and frontend images, private PostgreSQL networking and storage, static NGINX serving, and documented local release operations.
- Separate GitHub Actions workflow definitions for frontend and backend CI.

## Compatibility and limits

The backend uses Java 21 and PostgreSQL 17. Flyway V1–V8 are unchanged. The app uses a single LKR ledger currency and manual financial entries. Savings contributions track progress. Session reload and expiry require sign-in. The MVP has no bank synchronization, currency conversion, password recovery, email verification, or server-side token revocation. CSV and PDF exports have date and row limits. PDF fonts can substitute unsupported glyphs.

The version is prepared for local evaluation. Hosted frontend CI passed all checks. Hosted backend CI failed during job setup and needs a new run with the corrected Java action pin. [Frontend run](https://github.com/sanudathejan/fintrack-personal-finance-manager/actions/runs/50267015846) · [Backend run](https://github.com/sanudathejan/fintrack-personal-finance-manager/actions/runs/50267015691) · [Verification record](implementation-progress.md) · [Deployment guide](deployment-guide.md) · [License](../LICENSE)
