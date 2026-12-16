# Machine learning

The backend has several models behind one interface. Set the default with `ML_PREDICTOR`; each request can also pick one.

`DummyPredictor` is a mock that ignores the image and returns a fixed result. It is the default, so the whole path works without the `ml` extra.

`KnnPredictor` was our first real model, from before we moved to Greek manuscripts. It finds shapes on a picture that may be digits, scales each one to 28x28 and reads it with a k-nearest-neighbours classifier. Details are on its [model card](../models/KNN.md).

For the word by word reading, `EparchosPredictor` is a mock too: it ignores the image and returns the words of one page of the [Eparchos dataset](https://zenodo.org/records/4095301) (page 6791) with their boxes and line numbers. `TranslatingPredictor` then adds a gloss to each word (dictionary form, translation, definition) from `GlossaryTranslator`, a small hand-written Greek to English glossary in `backend/src/ml/data/glossary.json` that only covers that page.

`KrakenPredictor` reads the uploaded page for real with [kraken](https://kraken.re). The line model of kraken 7.1 finds the text lines, a CTC recognition model reads each line and gives a position for every character, and `words_in_line` splits the line into words at its spaces. Each line kraken finds is first turned into a rectangle with a straight baseline, the shape the model was trained on. A word's box runs from the space before it to the space after it, shrunk to the ink inside. #72 compared the options. The model, its data split and its results are in [kraken Eparchos](../models/kraken-eparchos.md).

`KrakenBasePredictor` reads the same way with the model before fine-tuning ([PP-OCRv6 small](../models/ppocrv6-small.md)), so the two can be compared on a page.

`ClaudeCodePredictor` lets Claude read and translate the page through Claude Code, with kraken's lines and word boxes ([Claude Code reader](../models/claude-code.md), [ADR 5: Claude Code as an optional reader](../adr/0005-claude-code-reader.md)).

`python -m ml.benchmark` measures how well a model finds and reads the words of the Eparchos pages: [Word benchmark](benchmark.md).

`ModelRegistry` lets a request choose which of these models reads its page: `GET /models` lists the ones this install can run, and the upload routes take a `model` form field. The usage is in [backend/README.md](../../backend/README.md).

The dataset, its split and the results of each model are in the [model cards](../models/README.md).
