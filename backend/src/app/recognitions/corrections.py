from collections.abc import Sequence
from dataclasses import asdict
from difflib import SequenceMatcher

from app.prediction import BoxResponse, GlossResponse, PredictionItem
from ml.predictor import Box
from ml.translator import Gloss


def box_of(word: PredictionItem) -> Box:
    return word.box.x, word.box.y, word.box.w, word.box.h


def correct_words(
    old: Sequence[PredictionItem],
    texts: Sequence[str],
    boxes: Sequence[Box],
    glosses: Sequence[Gloss | None],
) -> tuple[list[PredictionItem], list[int]]:
    line = old[0].line
    changed = [word.text for word in old] != list(texts)
    translation = None if changed else old[0].line_translation
    words: list[PredictionItem] = []
    moved = [0] * len(old)
    matcher = SequenceMatcher(a=[word.text for word in old], b=texts, autojunk=False)
    for tag, i1, i2, j1, j2 in matcher.get_opcodes():
        for j in range(j1, j2):
            x, y, w, h = boxes[j]
            box = BoxResponse(x=x, y=y, w=w, h=h)
            if tag == "equal":
                words.append(
                    old[i1 + j - j1].model_copy(
                        update={"box": box, "line_translation": translation}
                    )
                )
            else:
                gloss = glosses[j]
                words.append(
                    PredictionItem(
                        text=texts[j],
                        probabilities={},
                        box=box,
                        line=line,
                        gloss=None if gloss is None else GlossResponse(**asdict(gloss)),
                        corrected=True,
                    )
                )
        for i in range(i1, i2):
            moved[i] = j1 + i - i1 if tag == "equal" else min(j1, len(texts) - 1)
    return words, moved
