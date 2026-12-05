# Lexis backend

FastAPI service behind the web and mobile apps. It reads a page image with the model you choose, and keeps accounts, a results history and a vocabulary in SQLite.

## Setup

You need Python 3.13 and [uv](https://docs.astral.sh/uv/). On NixOS, `shell.nix` gives you both.

```bash
cd backend
uv sync
```

This creates `.venv` with everything in `uv.lock`. The Bruno API tests also need Node.js (`npx`).

## Run the API

```bash
cd backend
uv run uvicorn app.main:app --reload
```

The API listens on port 8000, with Swagger documentation at http://localhost:8000/docs. It creates the database on its first start. Without `ML_PREDICTOR` the default model is `dummy`, which returns the same six digits whatever you upload.

For the word by word demo, run the `eparchos` mock. It ignores the uploaded image and always returns the 139 words of Eparchos page 6791 with their translations, so upload that page (`6791 (1).png` from the [Eparchos dataset](https://zenodo.org/records/4095301)) for the boxes to line up.

```bash
cd backend
ML_PREDICTOR="eparchos" uv run uvicorn app.main:app --reload
```

To read the uploaded page for real, run the `kraken` predictor. It needs the optional `ml` dependencies (kraken and torch, about 1 GB) and two models in `src/ml/models/`, which git ignores: the recognition model, fine-tuned on Eparchos, and the line model of kraken 7.1, which finds the lines better on these pages than the one kraken 7.2 ships. Both are in a release ([model card](../docs/models/kraken-eparchos.md)). A page takes about 8 seconds on a laptop CPU.

```bash
cd backend
uv sync --extra ml
for model in kraken_eparchos.safetensors blla_7_1.mlmodel; do
  curl -fL --create-dirs -o "src/ml/models/$model" \
    "https://github.com/muhammadov-q/lexis/releases/download/model-kraken-eparchos-v1/$model"
done
ML_PREDICTOR="kraken" uv run uvicorn app.main:app --reload
```

To compare, `kraken-base` reads with the same model before fine-tuning ([model card](../docs/models/ppocrv6-small.md)). It needs the `ml` dependencies too, and its own weights from Zenodo:

```bash
cd backend
curl -fL --create-dirs -o src/ml/models/ppocrv6_small.safetensors \
  https://zenodo.org/records/21788405/files/small.safetensors
```

The `knn` model reads handwritten digits ([model card](../docs/models/KNN.md)). Train it once before you use it, which takes about 20 seconds on a laptop:

```bash
cd backend
uv run src/ml/train_knn.py
```

## Configuration

The backend reads these environment variables. None of them is a secret, and nothing reads a `.env` file.

| Variable          | Default                                     | What it does                                                                            |
| ----------------- | ------------------------------------------- | --------------------------------------------------------------------------------------- |
| `ML_PREDICTOR`    | `dummy`                                     | The default model: `dummy`, `eparchos`, `knn`, `kraken`, `kraken-base` or `claude-code` |
| `DATABASE_URL`    | `backend/data/lexis.db`                     | Another database file, for example `sqlite:////tmp/scratch.db`                          |
| `KRAKEN_MODEL`    | `src/ml/models/kraken_eparchos.safetensors` | Another kraken recognition model                                                        |
| `RUN_CLAUDE_CODE` | unset                                       | `1` makes `pytest` also run the tests that call Claude Code                             |
| `CHECK_PORT`      | `8000`                                      | The port `check.sh` starts its test server on                                           |

## Choose a model

`ML_PREDICTOR` sets the default model, and a request can pick another one:

- `GET /models` lists the models this install can run, and the default. Each has a name in plain words with the engine in brackets, such as `Greek handwriting (kraken)`, and a description written for the people reading pages. `demo` is true for the models that return a prepared answer whatever you upload. A model that needs weights or the `ml` extra is only listed once they are there.
- `POST /predict` and `POST /recognitions` take an optional form field `model` next to `image`. Without it they use the default. A model that isn't on the list gets a 422.

```bash
curl -F image=@page.png -F model=kraken http://localhost:8000/predict
```

`model_version` in the response says which model read the page, and the results history saves it.

The default model loads when the API starts, the others on their first page, which takes a few seconds longer. A loaded model stays in memory until the API stops. On a laptop, kraken took 4 to 5 GB while reading, and about 5.5 GB with both kraken models loaded.

To add a model, add its predictor to `PREDICTORS` in `src/ml/factory.py`. Give it a `display_name` in plain words with the engine in brackets, and a `description` that a reader understands: what it does, what you get back and how long it takes. Set `demo = True` if it ignores the uploaded page, and add an `is_available` if it needs files. If it fails for a reason outside the page, such as a timeout, raise `ModelFailed` and the API answers 502 with your message.

## Read with Claude Code

`claude-code` reads a page with Claude Opus 5.5 through Claude Code on your computer ([model card](../docs/models/claude-code.md)). kraken finds the lines and word boxes. Claude reads the words, translates each word, and translates each line so it reads naturally. The web app shows the line translations under each line in its translation view. It is listed once kraken works (see above) and the `claude` command is installed and signed in. It uses your Claude Code plan, not an API key.

- A page takes one to two minutes. After 280 seconds, or if Claude Code fails, the API answers 502 with the reason.
- The page is sent to Anthropic. Use it on your own computer with your own login, never on a shared server for other people.
- Claude Code gets no tools. The page goes inside the request, so writing on a page can't make it open a file or run anything.

## Endpoints

| Endpoint                                                         | Sign-in | What it does                                                                     |
| ---------------------------------------------------------------- | ------- | -------------------------------------------------------------------------------- |
| `GET /models`                                                    | no      | The models this install can run, and the default                                 |
| `POST /predict`                                                  | no      | Reads a page and saves nothing. The mobile app uses it as a guest                |
| `POST /auth/sign-up`, `/auth/sign-in`, `/auth/sign-out`          | no      | Accounts. Sign-up and sign-in set the `lexis_session` cookie, sign-out clears it |
| `GET /auth/me`                                                   | yes     | The signed-in user                                                               |
| `POST /recognitions`                                             | yes     | Reads a page and saves it in your history, image included                        |
| `GET /recognitions`                                              | yes     | Your results, newest first. `?q=` searches them                                  |
| `GET /recognitions/{id}`, `/recognitions/{id}/image`             | yes     | One result, and its page as uploaded                                             |
| `PUT /recognitions/{id}/lines/{line}`                            | yes     | Corrects a misread line with `{"text": "..."}`                                   |
| `POST /vocabulary`                                               | yes     | Saves a word from one of your results, with an optional note                     |
| `GET /vocabulary`                                                | yes     | Your words, newest first. `?q=` searches them                                    |
| `GET`, `PATCH` (the note), `DELETE /vocabulary/{id}`             | yes     | One word                                                                         |
| `POST /capture-sessions`, `GET`, `DELETE /capture-sessions/{id}` | no      | A session for the QR code that lets a phone send a photo to the web app          |
| `PUT`, `GET /capture-sessions/{id}/image`                        | no      | The phone sends its photo, the web app fetches it                                |

- Pages are JPG, PNG or TIFF, up to 50 MB. `/predict` takes any image type.
- Errors come back as `{"detail": "..."}` with a message the apps can show as it is: 400 empty file, 401 not signed in or a wrong password, 404 not yours or gone, 409 already exists, 413 too large, 415 wrong file type, 422 an unknown model, a page the model can't read, a word that isn't there or a line without words, 502 the model failed. When the request itself doesn't fit the schema, the 422 has FastAPI's list of problems instead.
- The history search looks in file names, words, their dictionary forms and translations, and line translations. The vocabulary search looks in the word, its translation, its dictionary form and your note. Both ignore case, accents and breathings (`εστι` finds `ἐστί`), and every term must match. A history result found by `q` has `matched_word`, the index of the first word that matched, so the web app can open the page at that word.
- A line correction uses the `line` of its words. kraken lines the new text up with the page to find each word's box (forced alignment); without the kraken models the line is shared out by word length. Words you changed come back with `corrected: true` and no confidence. Words you left as they were keep what the model said, and saved vocabulary words keep pointing at their place.
- A word is saved once, without the punctuation around it, so a second `ἐστί,` gets a 409.
- Capture sessions and their last photo are kept in memory, so a restart drops them, and they end 30 minutes after the last photo.
- Sign-in rules are in `docs/architecture/authentication.md`.

## Database

The backend stores accounts, sessions, results and vocabulary in SQLite at `data/lexis.db` (not committed). It creates the file and runs any pending migrations when it starts, so there's no setup step. Delete `data/` to start over.

After changing a model in `src/app/*/models.py`, add a migration and read it before committing. The command compares the models with your local database, so start the backend once first:

```bash
cd backend
uv run alembic revision --autogenerate -m "describe the change"
```

The tables and how to change them are in `docs/architecture/database.md`.

## Measure a model

`ml.benchmark` scores a model on the Eparchos validation or test pages: word boxes, merged and split words, word boundaries, and character error rate, each with a 95% interval. It needs the unpacked [Eparchos dataset](https://zenodo.org/records/4095301) (`image/` and `xml/`), which is not in git.

```bash
cd backend
uv run python -m ml.benchmark --data /path/to/eparchos --model kraken --split val
```

Use `--split test` only for the final numbers of a model, and `--true-lines` to give a kraken model the true lines. What each number means is in `docs/ml/benchmark.md`.

`--out results.json` also saves the words and line translations. `uv run python -m ml.benchmark.judge --results results.json --data /path/to/eparchos` then lets Claude judge the line translations of a `claude-code` run against the true text. It uses your Claude Code plan.

## Run the tests

`check.sh` runs what CI runs: install, ruff, mypy, pytest, and the Bruno API tests against a server it starts with the `dummy` model and a throwaway database. The pre-push hook runs it too. If port 8000 is taken, it stops and asks for another port:

```bash
cd backend
bash check.sh
CHECK_PORT=8001 bash check.sh
CHECK_PORT=8001 git push
```

On their own:

```bash
cd backend
uv run pytest
uv run pytest --cov --cov-report=term-missing
uv run mypy
uv run ruff check && uv run ruff format --check
```

mypy runs in strict mode (settings in `pyproject.toml`), so new functions need type annotations. Tests are checked too, but their functions don't need annotations. More on the tests in `docs/architecture/testing.md`.

To run Bruno by hand, start the API with the `dummy` model and a throwaway database, then:

```bash
cd backend/bruno
npx @usebruno/cli run --env local
```

`--env-var baseUrl=http://127.0.0.1:8001` points it at another port.

## Code layout

```text
backend/
├── check.sh                  the checks CI runs
├── bruno/                    API tests, one folder per endpoint group
└── src/
    ├── app/                  the FastAPI app
    │   ├── main.py           wires the routers together
    │   ├── prediction.py     GET /models, POST /predict and the model choice
    │   ├── uploads.py        reads uploads, with the type and size checks
    │   ├── search.py         the accent-free search
    │   ├── auth/             one folder per feature: router, service,
    │   ├── recognitions/     repository and database models
    │   ├── vocabulary/
    │   ├── capture/
    │   ├── migrations/
    │   └── tests/
    └── ml/                   the models, the benchmark, k-NN training and notebooks
        ├── factory.py        the list of models
        ├── data/             the Eparchos split, page 6791 and the glossary
        └── tests/
```

Routes stay thin: services hold the logic and repositories hold all database access. The patterns are in `docs/architecture/design-patterns.md`.
