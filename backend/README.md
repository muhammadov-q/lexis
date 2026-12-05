# Backend for ASE project

Small FastAPI service exposing a mock `/predict` endpoint, taking in parameter an image and answering something.

## Structure

```bash
backend/
├── pyproject.toml
├── uv.lock
├── src/app/main.py          # FastAPI app
├── tests/                   # pytest tests
│   ├── conftest.py
│   └── integration/
└── bruno/                   # Bruno API tests
    ├── bruno.json
    ├── environments/local.bru
    └── predict/
```

## Setup

Install `uv` on the system the way you prefer. If you use nixos, you may use the `shell.nix` file to setup.

## Install dependencies

```bash
cd backend
uv sync
```

This create `.venv` and add everything in `uv.lock`.

## Install Bruno-cli

Via npm

```bash
npm install -g @usebruno/cli
bru --version
```

On nixos, you may found it on the packages.

## Train the k-NN

> [!IMPORTANT]
> You must train the k-nn **before** starting the API with the knn predictor. Skipping this step will result in a `FileNotFoundError`. You only need to do it once (and when you want to retrain the model).

Training take around 20 seconds on a Lenovo IdeaPad Pro 5.

```bash
cd backend
uv run src/ml/train_knn.py
```

## Run the API

Start the API with the knn predictor (requires the training step above),

```bash
cd backend
ML_PREDICTOR="knn" uv run uvicorn app.main:app --reload
```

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

`KRAKEN_MODEL=/path/to/model.safetensors` uses another kraken recognition model.

To compare, `kraken-base` reads with the same model before fine-tuning ([model card](../docs/models/ppocrv6-small.md)). It needs the `ml` dependencies too, and its own weights from Zenodo:

```bash
cd backend
curl -fL --create-dirs -o src/ml/models/ppocrv6_small.safetensors \
  https://zenodo.org/records/21788405/files/small.safetensors
```

## Choose a model

`ML_PREDICTOR` sets the default model, and a request can pick another one:

- `GET /models` lists the models this install can run, and the default. Each has a name in plain words with the engine in brackets, such as `Greek handwriting (kraken)`, and a description written for the people reading pages. `demo` is true for the models that return a prepared answer whatever you upload. A model that needs weights or the `ml` extra is only listed once they are there.
- `POST /predict` and `POST /recognitions` take an optional form field `model` next to `image`. Without it they use the default. A model that isn't on the list gets a 422.

```bash
curl -F image=@page.png -F model=kraken http://localhost:8000/predict
```

`model_version` in the response says which model read the page, and the results history saves it.

The default model loads when the API starts, the others on their first page, which takes a few seconds longer. A loaded model stays in memory until the API stops. On a laptop, kraken took 4 to 5 GB while reading, and about 5.5 GB with both kraken models loaded.

## Read with Claude Code

`claude-code` reads a page with Claude Opus 5.5 through Claude Code on your computer ([model card](../docs/models/claude-code.md)). kraken finds the lines and word boxes. Claude reads the words, translates each word, and translates each line so it reads naturally. The web app shows the line translations under each line in its translation view. It is listed once kraken works (see above) and the `claude` command is installed and signed in. It uses your Claude Code plan, not an API key.

- A page takes one to two minutes.
- The page is sent to Anthropic. Use it on your own computer with your own login, never on a shared server for other people.
- Claude Code gets no tools. The page goes inside the request, so writing on a page can't make it open a file or run anything.
- `RUN_CLAUDE_CODE=1 uv run pytest` also runs the tests that call Claude Code.

To add a model, add its predictor to `PREDICTORS` in `src/ml/factory.py`. Give it a `display_name` in plain words with the engine in brackets, and a `description` that a reader understands: what it does, what you get back and how long it takes. Set `demo = True` if it ignores the uploaded page, and add an `is_available` if it needs files.

## Measure a model

`ml.benchmark` scores a model on the Eparchos validation or test pages: word boxes, merged and split words, word boundaries, and character error rate, each with a 95% interval. It needs the unpacked [Eparchos dataset](https://zenodo.org/records/4095301) (`image/` and `xml/`), which is not in git.

```bash
cd backend
uv run python -m ml.benchmark --data /path/to/eparchos --model kraken --split val
```

Use `--split test` only for the final numbers of a model, and `--true-lines` to give a kraken model the true lines. What each number means is in `docs/ml/benchmark.md`.

`--out results.json` also saves the words and line translations. `uv run python -m ml.benchmark.judge --results results.json --data /path/to/eparchos` then lets Claude judge the line translations of a `claude-code` run against the true text. It uses your Claude Code plan.

## Run the tests

### pytest (no server needed)

```bash
cd backend
uv run pytest
uv run pytest --cov --cov-report=term-missing   # with coverage
```

### Type check

```bash
cd backend
uv run mypy
```

mypy runs in strict mode (settings in `pyproject.toml`), so new functions need type annotations. Tests are checked too, but their functions don't need annotations.

### Bruno (needs the API)

```bash
# terminal 1
cd backend
ML_PREDICTOR="knn" uv run uvicorn app.main:app --reload

# terminal 2
cd backend/bruno
bru run --env local
```

## Database

The backend stores accounts in SQLite at `data/lexis.db` (not committed). It creates the file and runs any pending migrations when it starts, so there's no setup step. Set `DATABASE_URL` to use another file; delete `data/` to start over.

After changing a model in `src/app/auth/models.py`, add a migration and read it before committing. The command compares the models with your local database, so start the backend once first:

```bash
cd backend
uv run alembic revision --autogenerate -m "describe the change"
```

More in `docs/architecture/database.md`.

## Sign-in

`/auth/sign-up`, `/auth/sign-in`, `/auth/sign-out` and `/auth/me` handle accounts. A signed-in browser holds the `lexis_session` cookie. The code is in `src/app/auth/`, the rules in `docs/architecture/authentication.md`.

## Results history

`/recognitions` reads a page like `/predict` and also saves it for the signed-in user, image included. `GET /recognitions` lists your results, newest first, and `?q=` searches their file names, words and translations like the vocabulary search below. Each result found this way has `matched_word`, the index of the first word that matched, so the web app can open the page at that word. `GET /recognitions/{id}` and `/recognitions/{id}/image` return one. The web app uses these; `/predict` stays open for the mobile app. The code is in `src/app/recognitions/`.

`PUT /recognitions/{id}/lines/{line}` with `{"text": "..."}` corrects a misread line (`line` is the `line` of its words). kraken lines the new text up with the page to find each word's box (forced alignment); without the kraken models the line is shared out by word length. Words you changed come back with `corrected: true` and no confidence. Words you left as they were keep what the model said, and saved vocabulary words keep pointing at their place.

## Vocabulary

`POST /vocabulary` with `recognition_id`, `word_index` and an optional `note` saves a word from one of your results, with its gloss and where it came from. `GET /vocabulary` lists your words, newest first, and `?q=` searches them in the word, its translation, its dictionary form and your note, ignoring case, accents and breathings (`εστι` finds `ἐστί`). `GET`, `PATCH` (the note) and `DELETE /vocabulary/{id}` work on one. A word is saved once, without the punctuation around it, so a second `ἐστί,` gets a 409. The code is in `src/app/vocabulary/`.

## Phone capture sessions

`/capture-sessions` lets a phone send photos to the web app (the "Use your phone" QR code). Sessions
and their last photo are kept in memory, so a restart drops them, and they end 30 minutes after the
last photo. The code is in `src/app/capture/`.

## API Documentation

After running the server,

```bash
# terminal 1
cd backend
ML_PREDICTOR="knn" uv run uvicorn app.main:app --reload
```

you may find the Swagger documentation at the adress: [http://localhost:8000/docs](http://localhost:8000/docs).
