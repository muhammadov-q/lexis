import unicodedata

import cv2
import numpy as np
import pytest

from ml.aligner import EvenAligner, KrakenAligner, around, create_aligner
from ml.kraken_predictor import KrakenPredictor

needs_model = pytest.mark.skipif(
    not KrakenPredictor.is_available(),
    reason="needs the ml extra and the kraken models, see backend/README.md",
)


@pytest.fixture
def two_words() -> bytes:
    """A white 100 x 300 page with ink at x 20-60 and x 120-180."""
    img = np.full((100, 300), 255, dtype=np.uint8)
    img[30:60, 20:60] = 0
    img[35:65, 120:180] = 0
    ok, png = cv2.imencode(".png", img)
    assert ok
    return png.tobytes()


def test_around_is_the_box_holding_every_word():
    assert around([(10, 20, 5, 5), (40, 15, 10, 30)]) == (10, 15, 50, 45)


def test_even_aligner_shares_the_line_by_word_length_and_shrinks_to_the_ink(
    two_words,
):
    boxes = EvenAligner().align(two_words, (0, 20, 200, 70), ["ab", "cdef"])

    assert boxes == [(20, 30, 40, 30), (120, 35, 60, 30)]


def test_without_kraken_the_words_are_shared_out_evenly(monkeypatch):
    monkeypatch.setattr(KrakenPredictor, "is_available", classmethod(lambda cls: False))
    assert isinstance(create_aligner(), EvenAligner)


@pytest.fixture(scope="module")
def kraken():
    return KrakenAligner()


@needs_model
def test_kraken_places_each_word_on_the_line(kraken, digit_image):
    boxes = kraken.align(digit_image, (20, 20, 180, 180), ["7"])

    assert len(boxes) == 1
    x, y, w, h = boxes[0]
    assert 20 <= x and x + w <= 180 and w > 0 and h > 0


@needs_model
def test_text_too_long_for_the_line_is_shared_out_evenly(kraken, digit_image):
    words = ["λόγος"] * 30
    line = (20, 20, 180, 180)

    assert kraken.align(digit_image, line, words) == EvenAligner().align(
        digit_image, line, words
    )


@needs_model
def test_a_line_kraken_cannot_cut_out_is_shared_out_evenly(kraken, digit_image):
    words = ["λόγος", "ἐστί"]
    line = (300, 300, 600, 340)

    assert kraken.align(digit_image, line, words) == EvenAligner().align(
        digit_image, line, words
    )


@needs_model
def test_a_line_without_a_box_is_not_read(kraken, digit_image):
    assert kraken.align(digit_image, (0, 0, 0, 0), ["λόγος", "ἐστί"]) == [
        (0, 0, 0, 0),
        (0, 0, 0, 0),
    ]


@needs_model
def test_kraken_gets_decomposed_letters_and_only_ones_it_knows(kraken):
    text = kraken.encodable("ά \U0001f600x")

    assert text == unicodedata.normalize("NFD", "ά x")
