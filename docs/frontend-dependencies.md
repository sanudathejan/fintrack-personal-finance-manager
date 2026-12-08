# FinTrack frontend dependencies

The frontend manifest declares version ranges. `frontend/package-lock.json` records the exact versions used by `npm ci`.

See the [development guide](development-guide.md) for frontend commands and [architecture](architecture.md) for the frontend's current and planned responsibilities.

| Library | Intended use in FinTrack |
| --- | --- |
| `react-router-dom` | Define client-side routes, nested layouts, and route guards that redirect unauthenticated users. The backend enforces authorization. |
| `axios` | Send requests to the Spring Boot REST API and normalize request errors for the UI. |
| `recharts` | Build financial charts for spending trends, budget comparisons, and savings progress. |
| `lucide-react` | Use consistent icons in navigation, forms, and status displays. The welcome screen uses an icon in the FinTrack brand mark. |
| `react-hook-form` | Manage form fields, validation feedback, and submission state for transaction and budget forms. |
| `zod` | Define validation schemas and infer TypeScript types for validated data. |
| `@hookform/resolvers` | Connect Zod schemas to React Hook Form with `zodResolver`. |
| `react-hot-toast` | Show brief notifications after actions such as saving a transaction. |
| `date-fns` | Format transaction dates and calculate date ranges for budgets and reports. |
| `clsx` | Compose conditional class names from strings, arrays, and objects. |
| `tailwind-merge` | Resolve conflicting Tailwind utilities so callers can override component defaults. |

Use `cn()` from `frontend/src/utils/cn.ts` to compose component classes. It combines `clsx` and `tailwind-merge`, so `cn('p-2', isCompact && 'p-1', className)` accepts conditional values and lets a caller override the padding.
