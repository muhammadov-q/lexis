# Frontend

The web app in `frontend/`. Setup and scripts are in [frontend/README.md](../../frontend/README.md); why this stack is in [ADR 1: Web frontend stack](../adr/0001-web-frontend-stack.md).

## Request path

```mermaid
sequenceDiagram
    participant B as Browser
    participant N as Next.js server (/api proxy)
    participant F as FastAPI backend
    B->>N: POST /api/recognitions (multipart "image", session cookie)
    N->>F: POST /recognitions (same body and cookie)
    F-->>N: 201 {id, created_at, filename, model_version, predictions}
    N-->>B: same status, headers and body
```

- The browser only calls `/api/*`. The proxy (`frontend/src/app/api/[...path]/route.ts`) forwards to the backend URL in `API_INTERNAL_URL`, read at runtime, so the backend needs no CORS.
- It's a Route Handler rather than a rewrite, so FastAPI's redirects are followed on the server instead of sending the browser to the backend.
- It holds no logic. If the backend is down it answers 502 with a FastAPI-style `detail`, so the UI handles one error shape.

## Code layout

| Where                                    | What                                                                                   |
| ---------------------------------------- | -------------------------------------------------------------------------------------- |
| `frontend/src/lib/api/client.ts`         | `apiRequest` and `ApiError`, the only way to call the backend.                         |
| `frontend/src/lib/api/recognitions.ts`   | One module per endpoint group, typed from the generated schema.                        |
| `frontend/src/hooks/use-recognitions.ts` | TanStack Query hooks. All server state goes through hooks.                             |
| `frontend/src/components/recognition/`   | The upload and recognition flow.                                                       |
| `frontend/src/components/transcript/`    | The transcript with its line editor, the word boxes on the page and the word panel.    |
| `frontend/src/components/history/`       | The results history (`/dashboard/history`) and its search, and one saved result.       |
| `frontend/src/components/vocabulary/`    | The vocabulary (`/dashboard/vocabulary`) and its search, one saved word, its note.     |
| `frontend/src/components/phone-capture/` | The QR code dialog on the computer and the camera page on the phone (`/capture/[id]`). |
| `frontend/src/components/ui/`            | shadcn primitives plus `LoadingOrb` and `Skeleton`.                                    |
| `frontend/src/components/auth/`          | Sign-in and sign-up forms, the sign-out button and the account card in the sidebar.    |
| `frontend/src/proxy.ts`                  | Sends signed-in visitors away from `/sign-in` and `/sign-up`.                          |
| `frontend/src/components/*.tsx`          | Parts every page shares: headers, empty and error states, the sidebar.                 |
| `frontend/src/lib/words.ts`              | Plain functions over the model's words: lines, boxes on the page, the close-up crop.   |
| `frontend/src/test/`                     | Test helpers and factories for backend data.                                           |

## Signing in

- Signing in is optional. Guests can read pages, but nothing is saved.
- `/sign-in` and `/sign-up` post to the backend, which sets the `lexis_session` cookie. The rules are in [Authentication](authentication.md).
- `frontend/src/proxy.ts` sends signed-in visitors away from `/sign-in` and `/sign-up`. It only checks that the cookie is there; the backend checks the session.
- `useCurrentUser` in `frontend/src/hooks/use-auth.ts` treats a 401 from `/auth/me` as a guest, and the sidebar offers Sign in.
- `useRecognize` in `frontend/src/hooks/use-recognitions.ts` sends a signed-in user's page to `POST /recognitions`, which saves it to the history, and a guest's page to `POST /predict`, which saves nothing. If the session ended in between, it reads the page as a guest.
- History, Vocabulary and their detail pages answer a 401 with a sign-in prompt, not an error.
- `/api/*` and the phone's `/capture/*` page stay open, since the phone never signs in.
- In the e2e tests, `frontend/e2e/auth.setup.ts` signs up once and the other specs reuse its cookie.

## Loading, empty and error states

Every page uses the same parts for these, so they look and read the same everywhere.

| State   | Part                                                        | Use                                                                                                                  |
| ------- | ----------------------------------------------------------- | -------------------------------------------------------------------------------------------------------------------- |
| Loading | `LoadingOrb` (`frontend/src/components/ui/loading-orb.tsx`) | Waits the user watches, like the model reading a page.                                                               |
| Loading | `Skeleton` (`frontend/src/components/ui/skeleton.tsx`)      | Stands in for content that is loading, in the same shape, so nothing jumps when the data arrives.                    |
| Empty   | `EmptyState` (`frontend/src/components/empty-state.tsx`)    | Says what is missing and links to the next step, like Read a page when the history is empty.                         |
| Guest   | `SignInPrompt` (`frontend/src/components/empty-state.tsx`)  | An `EmptyState` that links to Sign in, for a 401.                                                                    |
| Search  | `NoMatches` (`frontend/src/components/empty-state.tsx`)     | A search that found nothing: what was searched and Clear search.                                                     |
| Error   | `ErrorNotice` (`frontend/src/components/error-notice.tsx`)  | An alert with a title, the reason and, where it helps, an action like Try again.                                     |
| Success | the result itself, or a toast (`sonner`)                    | A result replaces the waiting state. Short confirmations, like a photo from the phone or a removed word, are toasts. |

- Error reasons come from the backend's `detail`. When it sends none, the API function's `fallback` is used, like "Could not load your history."
- A page that crashes shows `frontend/src/app/error.tsx`, and an unknown address shows `frontend/src/app/not-found.tsx`.
- Page titles use `PageHeader` on the list pages and `DetailHeader` (back link, title, date) on one item, both in `frontend/src/components/page-header.tsx`.

## Styling

Tokens live in `frontend/src/app/globals.css`, and components use tokens, never raw colours. The rules are in [Design system](design-system.md).

## Gotcha

The root `.gitignore` ignores every `lib/` folder. `frontend/.gitignore` re-includes `src/lib`; without that line the API client never reaches git.
