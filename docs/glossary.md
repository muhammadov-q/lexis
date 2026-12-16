# Glossary

Words we use in the code and the notes. Add a term when it first shows up in a PR.

| Term       | Meaning                                                                                                                                                                                                             |
| ---------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Predictor  | A backend class that takes an image and returns a prediction. Each one implements `AbstractPredictor`, like `KrakenPredictor` or the mock `DummyPredictor`. See [Design patterns](architecture/design-patterns.md). |
| Gloss      | The dictionary form, English translation and short definition of one word. `TranslatingPredictor` adds one to each word a predictor reads. See [Machine learning](ml/README.md).                                    |
| Proxy      | The Next.js route that forwards the browser's `/api/*` calls to the backend. See [Frontend](architecture/frontend.md).                                                                                              |
| API types  | `frontend/src/lib/api/schema.ts`, generated from the backend's OpenAPI schema. See [API contract](architecture/api-contract.md).                                                                                    |
| `check.sh` | An app's check script (lint, types, tests). The pre-push hook and CI run it. See [Git workflow](workflow/git-workflow.md).                                                                                          |
