import threading
import unicodedata
from abc import ABC, abstractmethod
from collections.abc import Sequence
from pathlib import Path
from typing import Any

import numpy as np
from numpy.typing import NDArray

from ml.kraken_predictor import (
    KrakenPredictor,
    ink_box,
    open_page,
    straight_lines,
    words_in_line,
)
from ml.predictor import Box

LineBox = tuple[int, int, int, int]


def around(boxes: Sequence[Box]) -> LineBox:
    return (
        min(box[0] for box in boxes),
        min(box[1] for box in boxes),
        max(box[0] + box[2] for box in boxes),
        max(box[1] + box[3] for box in boxes),
    )


def split_box(texts: Sequence[str], box: LineBox, gray: NDArray[np.uint8]) -> list[Box]:
    x0, y0, x1, y1 = box
    weights = [len(text) + 1 for text in texts]
    total = sum(weights)
    boxes = []
    left = float(x0)
    for weight in weights:
        right = left + (x1 - x0) * weight / total
        boxes.append(ink_box(gray, int(left), y0, int(right), y1))
        left = right
    return boxes


def gray_page(image: bytes) -> NDArray[np.uint8]:
    return np.asarray(open_page(image).convert("L"), dtype=np.uint8)


class AbstractAligner(ABC):
    @abstractmethod
    def align(self, image: bytes, line: LineBox, words: Sequence[str]) -> list[Box]:
        """Return where each of the given words of one line is on the page."""


class EvenAligner(AbstractAligner):
    def align(self, image: bytes, line: LineBox, words: Sequence[str]) -> list[Box]:
        return split_box(words, line, gray_page(image))


class KrakenAligner(AbstractAligner):
    def __init__(self, model_path: Path | None = None) -> None:
        from kraken.tasks import ForcedAlignmentTaskModel

        self.model: Any = ForcedAlignmentTaskModel.load_model(
            model_path or KrakenPredictor.weights_path()
        )
        self.lock = threading.Lock()

    def align(self, image: bytes, line: LineBox, words: Sequence[str]) -> list[Box]:
        from kraken.configs import RecognitionInferenceConfig

        page = open_page(image)
        gray = np.asarray(page.convert("L"), dtype=np.uint8)
        x0, y0, x1, y1 = line
        if x1 <= x0 or y1 <= y0:
            return split_box(words, line, gray)

        rectangle = [(x0, y0), (x1, y0), (x1, y1), (x0, y1)]
        text = self.encodable(" ".join(words))
        config = RecognitionInferenceConfig(accelerator="cpu", num_line_workers=0)
        try:
            with self.lock:
                aligned = self.model.predict(
                    page, straight_lines([rectangle], [text]), config
                )
        except (ValueError, AttributeError):
            return split_box(words, line, gray)

        record = aligned.lines[0]
        found = words_in_line(
            record.prediction, record.cuts, record.confidences, line, gray, 0
        )
        if len(found) != len(words):
            return split_box(words, line, gray)
        return [word.box for word in found]

    def encodable(self, text: str) -> str:
        letters = self.model.net.codec.c2l
        decomposed = unicodedata.normalize("NFD", text)
        return "".join(c for c in decomposed if c == " " or c in letters)


def create_aligner() -> AbstractAligner:
    return KrakenAligner() if KrakenPredictor.is_available() else EvenAligner()
