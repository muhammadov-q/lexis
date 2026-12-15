# System overview

What exists today (as of 2026-12): a web app, an Android and iOS app, and a backend with sign-in, a results history, a vocabulary and phone capture. The backend reads pages with kraken, or with Claude Code on your own computer. Mock models keep the whole path working without the `ml` extra.

```mermaid
flowchart LR
    Browser --> Frontend["frontend<br/>Next.js"]
    Frontend -->|"/api proxy"| Backend["backend<br/>FastAPI"]
    Phone["Android / iOS"] --> Mobile["mobile<br/>Kotlin Multiplatform"]
    Mobile -->|"HTTP"| Backend
    Backend --> Predictor["predictor<br/>kraken, Claude Code or a mock"]
    Backend --> Database[("database<br/>SQLite")]
```

## Stack

| Part       | Stack                                                                       | More                                                                                    |
| ---------- | --------------------------------------------------------------------------- | --------------------------------------------------------------------------------------- |
| Web app    | Next.js 16, React 19, TypeScript, TanStack Query, Tailwind CSS 4, shadcn/ui | [Frontend](frontend.md), [ADR 1: Web frontend stack](../adr/0001-web-frontend-stack.md) |
| Mobile app | Kotlin Multiplatform, Compose Multiplatform, Ktor, Koin                     | [mobile/README.md](../../mobile/README.md)                                              |
| Backend    | Python 3.13, FastAPI, uv                                                    | [backend/README.md](../../backend/README.md), [API contract](api-contract.md)           |
| Database   | SQLite, SQLAlchemy 2, Alembic                                               | [Database](database.md), [ADR 3: SQLite database](../adr/0003-sqlite-database.md)       |
| Tests      | Vitest, Playwright, pytest, Bruno, kotlin.test                              | [Testing](testing.md)                                                                   |
| CI         | GitHub Actions                                                              | [Git workflow](../workflow/git-workflow.md)                                             |

The mobile app runs on Android and iOS and calls the backend directly, with the same session cookie and endpoints as the web app. Accounts live in the database ([Database](database.md)). Page images from the web app are kept in the database for the results history ([ADR 4: Page images in SQLite](../adr/0004-page-images-in-sqlite.md)). Phone capture sessions (a phone sends a photo to the web app through a QR code) live in the backend's memory, so a restart drops them.
