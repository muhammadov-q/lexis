# Word benchmark

`python -m ml.benchmark` (`backend/src/ml/benchmark/`) measures how well a model finds and reads the words of a page. It compares the model's words with the words the Eparchos authors marked by hand, on the fixed split of [kraken Eparchos](../models/kraken-eparchos.md). The results are in the model cards.

## Run it

```bash
cd backend
uv run python -m ml.benchmark --data /path/to/eparchos --model kraken --split val
```

- `--data` is the unpacked [Eparchos](https://zenodo.org/records/4095301) folder with `image/` and `xml/`. It is not in git.
- `--split val` (12 pages) is for trying a change. `--split test` (24 pages) is only for the final numbers of a model. Training pages can't be scored.
- `--true-lines` gives the model the true lines instead of letting it find them. That shows the word step on its own. Only the kraken models can do this.
- `--align kraken` or `--align even` measures line correction: as if the user corrected every true line to its true text, the aligner places the words in the box around what kraken read on that line, like the app does. `kraken` is forced alignment, `even` shares the line out by word length.
- `--out results.json` saves the numbers, with the counts of every page and the words and line translations the model read.

## What it measures

A predicted word matches a true word when their boxes overlap with an IoU of at least 0.5. Each word is matched at most once, best overlap first.

| Metric | Meaning |
| --- | --- |
| Word boxes: precision, recall, F1 | Predicted boxes that match a true word, true words that are matched, and the two combined. |
| Overlap of matched boxes | The mean IoU of the matched pairs: how tight the boxes are. |
| Words merged with a neighbour | True words that share one predicted box with another true word. The box covers at least half of each. |
| Words split in two or more | True words that hold two or more predicted boxes. At least half of each box is inside the word. |
| Word boundaries in the text | Are the spaces in the right places, whatever the boxes say. The letters of both readings are lined up without accents, case or punctuation, and the word ends are compared on the letters both have. |
| Right word in the right box | True words matched by a box with exactly the same text, accents and punctuation included. |
| Character error rate | Edits needed to turn the read text of the page into the true text, over the length of the true text (NFC). |
| Word error rate | The same with whole words: words to insert, delete or swap, over the number of true words. A word is only right with exactly the same text. |
| Error rates per line | Both rates again, line by line. A read line is paired with the true line it overlaps most, comparing the boxes around their words, best overlap first. Lines need no minimum IoU, since a tall initial can make a true line twice as high as the line read. A line left without a pair counts as all deleted or all inserted, so a line merged with another or found in the wrong place costs more here than on the page, and lines read in the wrong order cost nothing. |

Each number is taken over all the words of the pages together, not as a mean of page scores. The 95% interval comes from drawing the pages again with replacement 1000 times, so it shows how much a number depends on which pages are in the split. Intervals that don't overlap mean a real difference. Intervals that do overlap don't rule one out when both runs read the same pages.

Eparchos does not always list the words of a line in reading order, so the loader sorts them from left to right.

## Check the translations

```bash
cd backend
uv run python -m ml.benchmark.judge --results results.json --data /path/to/eparchos
```

`ml.benchmark.judge` takes the saved results of a model that translates lines (`claude-code`) and lets Claude Opus, through Claude Code, judge every line translation against the true Greek text of that line: correct, partly (the main sense is right but something is missing, added or mistaken) or wrong. A read line is paired with the true line it overlaps most. Lines without a translation or without a true line are left out.

This is a light check, not a benchmark. The judge is the same model that wrote the translations, so it can share their mistakes, and nobody who reads Greek has checked its verdicts. The translation is judged against the true text, so a line the reader misread counts against the translation too.


## Damaged pages

The notebook `backend/src/ml/notebooks/benchmarking.ipynb` tests the models on pages altered to look like bad photos, at four levels: original, light, moderate and heavy. Each level is a stronger random mix of tilt, blur, uneven lighting, noise and JPEG compression; heavy adds page curl, folds, perspective and low resolution. The damage is synthetic. Real phone photos are not measured.

kraken and kraken-base ran on 20 of the 24 test pages, claude-code on 8, since it takes long and uses up the plan. The models are compared on the 8 pages they all read. The notebook has its own scoring code, so its numbers differ a little from the tables in the model cards.

### The models compared

Character error rate on those 8 pages, with the lines kraken finds. Lower is better.

| Model                                | Original | Light | Moderate | Heavy |
| ------------------------------------ | -------- | ----- | -------- | ----- |
| kraken-base (not fine-tuned)         | 37.1%    | 37.3% | 74.6%    | 101%  |
| kraken                               | 8.3%     | 8.3%  | 63.2%    | 101%  |
| claude-code                          | 13.8%    | 14.3% | 60.3%    | 101%  |
| kraken, page straightened (notebook) | 6.8%     | 7.2%  | 38.1%    | 94.7% |

- Fine-tuning makes 4.5 times fewer errors on clean pages.
- claude-code gets more letters wrong than kraken on clean pages (2.2 to 9.5 points more, 95% interval). On moderate damage there is no clear difference.
- At the heavy level kraken finds almost no lines, so no model can read the page. The rate can pass 100% because extra letters count as errors too.
- With 8 pages the intervals at the moderate level are wide, for example 13% to 65% for the straightened page.

### What hurts the reading most

One kind of damage at a time, on 8 test pages, reading the true lines:

<img width="1690" height="578" alt="Character error rate against the strength of ten kinds of damage" src="https://github.com/user-attachments/assets/9dc31ce0-80a9-49b0-aff5-d24c342ea548" />

Tilt hurts most: the character error rate goes from 7.5% on a straight page to 19% at 2°, 36% at 3° and 82% at 5°. Blur, motion blur and low resolution also break the reading past a certain strength. Noise, JPEG compression, shade and contrast barely matter.

Straightening the page before kraken reads it removes most of the tilt problem and needs no training. It is only tried in the notebook; the app does not do it yet. What the app does is straighten each line it finds ([kraken Eparchos](../models/kraken-eparchos.md)).

### Whole lines or single words

kraken on 20 test pages, starting from the true lines and words, so only the reading is compared:

| Damage   | Reading      | Character error rate | Words right | Lines entirely right |
| -------- | ------------ | -------------------- | ----------- | -------------------- |
| Original | whole line   | 8.1%                 | 68.3%       | 15.1%                |
| Original | word by word | 24.3%                | 35.5%       | 0.3%                 |
| Light    | whole line   | 13.5%                | 57.1%       | 7.5%                 |
| Light    | word by word | 26.3%                | 32.9%       | 0.3%                 |
| Moderate | whole line   | 61.5%                | 17.0%       | 1.9%                 |
| Moderate | word by word | 58.5%                | 12.2%       | 0.3%                 |

Reading the whole line and then cutting it at the spaces is better on everything except the character error rate at the moderate level. That is how the app works. kraken was trained on whole lines, so single words are new to it.
