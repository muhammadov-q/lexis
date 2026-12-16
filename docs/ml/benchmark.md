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



## Models Benchmark
### What hurt the line recognition
<img width="1690" height="578" alt="image" src="https://github.com/user-attachments/assets/9dc31ce0-80a9-49b0-aff5-d24c342ea548" />

We apply transformation to the original images one by one to measure what causes problems to the kraken line segmenter. It appear that the most impacting transformation is the tilt of the image. When the angle is more than ~7°, the model stop recognizing anything. The blur and motion blur are the to next that impact the most the model, but in real case people ll try to not move or redo the picture if it is two blurry even for them to read. 

So the real impacting things, is the tilt, 7° is not a lot. 
<img width="330" height="120" alt="image" src="https://github.com/user-attachments/assets/c0add141-be59-4b5b-8aad-ef65bd4452a5" />
_7 degree angle: https://grinebiter.com/angles/7-degree-angle.html_

### Short model difference explanation
All three use the same first step, Kraken's line finder (segmenter). They differ in who
reads the text and where the word boxes come from.

- **kraken**: Kraken finds the lines, then our trained reader (`kraken_eparchos`,
  trained on Eparchos manuscripts) reads each line as a straight rectangle. Words are cut
  at the spaces of its reading and each box is shrunk to the ink.
- **kraken-base**: exactly the same pipeline, but with the reader *before* training
  (`ppocrv6_small`). The difference with kraken is the gain from our training.
- **claude-code**: Kraken does everything first, then Claude (Opus 5.5) rereads the whole
  page with Kraken's line boxes and returns the text (plus translations). A word Claude
  reads like Kraken keeps Kraken's box; a different word gets an estimated box cut from
  the line by letter count.

### What performance for models
<img width="1710" height="378" alt="image" src="https://github.com/user-attachments/assets/84d9b1bc-b52f-417a-b20b-94d30a5a6c33" />

Each model perform equally, except the kraken-base model underperform compare to others. Image with no modification and with light modification are close to the same challenge for the models, where medium transformation  more challenging. On heavy modification, all models stop performing at all. It is in fact because the line segmenter stop finding line for this type of transformation.
