# API contract

The backend's OpenAPI schema is the contract between the apps. FastAPI generates it, and the frontend generates its types from it. With the backend running, Swagger UI is at http://localhost:8000/docs.

[backend/README.md](../../backend/README.md) lists the endpoints and their error codes. Swagger and the Bruno tests in `backend/bruno/` show each request and response in full.

## Keeping the frontend in sync

- `frontend/src/lib/api/schema.ts` is generated with `npm run api:types`. Never edit it by hand.
- Endpoint modules derive their types from `paths[...]` (see `frontend/src/lib/api/recognitions.ts`), so a renamed route, field or response key fails `npm run type-check` instead of failing at runtime.
- `npm run api:check` fails when the committed types don't match a running backend. It isn't in `check.sh` because it needs the backend up.
