# Lexis frontend

The Lexis web app: Next.js 16 (App Router), React 19, TypeScript, TanStack Query, Tailwind CSS 4
and shadcn/ui. Why this stack: [ADR 0001](../docs/adr/0001-web-frontend-stack.md). How the code
is built: [docs/architecture/frontend.md](../docs/architecture/frontend.md).

## What it does

- **Read a page.** Choose, drop or paste a JPG, PNG or TIFF (up to 50 MB), or take one with your
  phone. Crop it if you need to, pick a model and read it.
- **See what the model read.** A box over each word on the page, a transcript with line numbers,
  and a panel for the word you pick: a close-up, the translation, the dictionary form, the
  definition and the confidence. The arrow keys move between words and Escape clears the pick.
  With translation shows a gloss under each word, or the line translation when the model gives one.
- **Correct a line.** Signed-in users can fix a line the model misread. The words keep their place
  on the page.
- **History.** Every page you read while signed in is saved. History lists them, newest first,
  and opens one again with its image.
- **Vocabulary.** Save a word from the word panel, with your own note. Vocabulary lists your
  words and links each one back to its page.
- **Search.** History and Vocabulary filter as you type, ignoring case, accents and breathings.
- **Accounts are optional.** Guests can read pages, but nothing is saved. History and Vocabulary
  ask them to sign in.

Everything the model returns is labelled as machine output.

![The word panel next to a read page, in light mode](docs/result-light.jpg)

## Getting started

Needs Node 24 (`nvm use` reads the repo's `.nvmrc`) and the backend on http://localhost:8000.

```bash
# Terminal 1: the backend, with the sample page model (more in backend/README.md)
cd backend
uv sync
ML_PREDICTOR=eparchos uv run uvicorn app.main:app --reload

# Terminal 2: the web app
cd frontend
npm install
npm run dev
```

Open http://localhost:3000 and upload page `6791 (1).png` from the
[Eparchos dataset](https://zenodo.org/records/4095301). The `eparchos` model returns a prepared
reading of that page whatever you upload, so the boxes only line up on that page. Without
`ML_PREDICTOR` the backend runs `dummy`, which returns six digits. To read your own pages, run
`kraken` or `claude-code` as described in `backend/README.md`.

## Configuration

| Variable           | Default                 | What it does                                                                                            |
| ------------------ | ----------------------- | ------------------------------------------------------------------------------------------------------- |
| `API_INTERNAL_URL` | `http://localhost:8000` | The backend the `/api` proxy forwards to. Read at runtime. Set it in `.env.local` (see `.env.example`). |
| `E2E_BASE_URL`     | `http://localhost:3000` | Where `npm run e2e` points. When set, Playwright uses that app instead of starting `npm run dev`.       |

The browser only talks to `/api/*`. The Next.js server forwards it to `API_INTERNAL_URL`, so the
backend needs no CORS setup.

## Scripts

| Command              | What it does                                                                     |
| -------------------- | -------------------------------------------------------------------------------- |
| `npm run dev`        | Dev server with hot reload                                                       |
| `npm run build`      | Production build                                                                 |
| `npm run start`      | Serve the production build                                                       |
| `npm run pre-commit` | The full gate (`check.sh`): install, lint, format, type check, unit tests, build |
| `npm run lint`       | ESLint (warnings fail); `lint:fix` fixes what it can                             |
| `npm run format`     | Prettier write; `format:check` only checks                                       |
| `npm run type-check` | Route type generation + `tsc --noEmit`                                           |
| `npm test`           | Vitest unit and component tests (`test:watch`, `test:coverage`)                  |
| `npm run e2e`        | Playwright end-to-end tests (backend must be running)                            |
| `npm run api:types`  | Regenerate `src/lib/api/schema.ts` from the backend OpenAPI                      |
| `npm run api:check`  | Fail if `schema.ts` is out of date with the backend                              |

`check.sh` also runs `npm audit`, but advisories only print a warning. Set `CHECK_SKIP_INSTALL=1`
to skip the `npm ci` step when `node_modules` is already there.

## Development workflow

- Branch off `develop` and open the PR back to `develop` ([git workflow](../docs/workflow/git-workflow.md)).
- Turn on the shared git hooks once per clone: `bash scripts/install-hooks.sh` from the repo root.
  pre-commit runs ESLint and Prettier on the staged files. pre-push runs `check.sh`.
- Run `npm run pre-commit` before you open a PR. CI runs the same `check.sh`.
- The rules for new code (where backend calls go, server state, loaders, empty and error states,
  styling) are in [docs/architecture/frontend.md](../docs/architecture/frontend.md).

## Testing

**Unit and component tests** (Vitest and Testing Library) sit next to the code as
`*.test.ts(x)` and run in `check.sh`, so on pre-push and in CI.

- Query by role and label, not by class names.
- `renderWithProviders` in `src/test/render.tsx` gives each test a fresh query client.
- `src/test/` has factories for backend data: `makeRecognition`, `makeVocabularyWord`,
  `makeModelList`.
- Tests stub `fetch` with `vi.stubGlobal` and never call a real backend.

**End-to-end tests** (Playwright) are in `e2e/` and drive the real app against a real backend.

```bash
npx playwright install --only-shell chromium   # first time only
npm run e2e                                    # backend on :8000, any model
```

`npm run e2e` starts `npm run dev`, or reuses one that is already running. `e2e/auth.setup.ts`
signs up a new user once and the other specs reuse its cookie. CI doesn't run the e2e tests,
since they need the backend.

## Keeping in sync with the backend

Request and response types are generated from the backend's OpenAPI schema, never typed by
hand. After a backend change:

```bash
npm run api:types                          # backend running on :8000
npm run api:types -- path/to/openapi.json  # or from a saved schema
npm run type-check                         # shows every place the change breaks
```

## Project structure

```
src/app/                      routes (App Router); api/[...path] is the backend proxy
src/components/recognition/   upload, crop, model choice and the reading panel
src/components/transcript/    word boxes on the page, the transcript and the word panel
src/components/history/       the results history and one saved result
src/components/vocabulary/    the vocabulary, one saved word and the note form
src/components/phone-capture/ QR code dialog and the phone camera page
src/components/auth/          sign-in and sign-up forms, the account card, sign out
src/components/ui/            shadcn primitives, LoadingOrb, Skeleton, Chip, Annotation
src/components/*.tsx          shared parts: page headers, empty and error states, the sidebar
src/hooks/                    TanStack Query hooks and small React hooks
src/lib/api/                  API client, generated schema, one module per endpoint group
src/lib/                      plain helpers: words and boxes, image files, cropping, formatting
src/test/                     test helpers and data factories
e2e/                          Playwright specs
```

## Use your phone

"Use your phone" shows a QR code. Scanning it opens `/capture/<id>` on the phone, which takes a
photo with the phone camera and sends it to the backend. The page on the computer checks every
1.5 seconds and puts each new photo in place of the current page, until you unlink or the link goes
30 minutes without a photo.

- The phone and the computer need to be on the same Wi-Fi.
- A phone can't open `localhost`, so when the app is open on `localhost` the QR code uses the
  computer's network address instead (`src/lib/lan-address.ts`).
- `next dev` only serves its runtime to localhost, so `next.config.ts` adds the computer's network
  addresses and the private network ranges to `allowedDevOrigins`. Without it the phone page loads
  but never becomes interactive.

## Choose a model

The Model dropdown lists the models the backend can run (`GET /models`) and starts on the
backend's default. It lists the models by the names the backend sends and puts the demo models
in their own group. The info button next to it shows what the chosen model does. The chosen
model goes with the page in the `model` form field. If the list can't load, the page is read
with the backend's default.

Which models are on the list depends on the backend install (see `backend/README.md`). Results
from `mock` and `eparchos-…` are marked as placeholder output, since those models return the same
words for every page.

## Image cropping

Crop a JPG or PNG before you read it. The cropped image replaces the page and is sent like any
other page. TIFF pages can't be cropped, since most browsers can't show them, but they are still
read as they are.

## Docker

```bash
docker build -t lexis-frontend .
docker run -p 3000:3000 -e API_INTERNAL_URL=http://host.docker.internal:8000 lexis-frontend
```

`API_INTERNAL_URL` is read at runtime, so one image works against any backend.
