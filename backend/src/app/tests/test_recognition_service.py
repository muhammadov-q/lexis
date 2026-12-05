from collections.abc import Sequence
from datetime import UTC, datetime

import pytest

from app.recognitions.repository import RecognitionRepository
from app.recognitions.service import (
    LineNotFound,
    RecognitionNotFound,
    RecognitionService,
)
from app.uploads import ImageUpload
from app.vocabulary.models import VocabularyWord
from app.vocabulary.repository import VocabularyRepository
from ml.aligner import AbstractAligner, LineBox
from ml.predictor import AbstractPredictor, Box, DummyPredictor, Prediction
from ml.translator import Gloss, GlossaryTranslator

PAGE = ImageUpload(content=b"png bytes", content_type="image/png", filename="1r.png")
NOON = datetime(2026, 10, 15, 12, 0, tzinfo=UTC)


class UnreadablePredictor(AbstractPredictor):
    @property
    def model_version(self) -> str:
        return "unreadable"

    def predict(self, image: bytes) -> list[Prediction]:
        raise ValueError("Impossible to decode image")


class GreekPredictor(AbstractPredictor):
    @property
    def model_version(self) -> str:
        return "greek"

    def predict(self, image: bytes) -> list[Prediction]:
        return [
            Prediction(
                "Φύσις",
                {"Φύσις": 0.9},
                (1, 2, 3, 4),
                gloss=Gloss(lemma="φύσις", translation="nature", definition="noun"),
                line_translation="Nature is a power",
            ),
            Prediction(
                "δύναμις",
                {"δύναμις": 0.9},
                (5, 2, 7, 4),
                gloss=Gloss(lemma="δύναμις", translation="power", definition="noun"),
                line_translation="Nature is a power",
            ),
        ]


class StepAligner(AbstractAligner):
    def __init__(self) -> None:
        self.calls: list[tuple[bytes, LineBox, list[str]]] = []

    def align(self, image: bytes, line: LineBox, words: Sequence[str]) -> list[Box]:
        self.calls.append((image, line, list(words)))
        return [
            (line[0] + 10 * i, line[1], 10, line[3] - line[1])
            for i in range(len(words))
        ]


def word(text, line, x=0, **fields):
    return {
        "text": text,
        "probabilities": {text: 0.9},
        "box": {"x": x, "y": 10 * line, "w": 8, "h": 5},
        "line": line,
        "gloss": None,
        "line_translation": None,
        **fields,
    }


LINES = [
    word("Φύσις", 0),
    word("καιἡ", 1, x=0),
    word("ψυχὴ", 1, x=20),
    word("ἐστί", 2),
]


@pytest.fixture
def ada(make_user):
    return make_user("ada@example.com")


@pytest.fixture
def bob(make_user):
    return make_user("bob@example.com")


@pytest.fixture
def service(db):
    return RecognitionService(
        RecognitionRepository(db), VocabularyRepository(db), clock=lambda: NOON
    )


@pytest.fixture
def page(make_recognition, ada):
    return make_recognition(ada, LINES)


@pytest.fixture
def aligner():
    return StepAligner()


def correct(service, user, page, line, text, aligner):
    return service.correct_line(user, page, line, text, aligner, GlossaryTranslator())


def test_recognize_saves_the_page_and_what_the_model_read(service, db, ada):
    recognition = service.recognize(ada, PAGE, DummyPredictor())
    db.expire_all()

    saved = service.get(ada, recognition.id)
    assert saved.filename == "1r.png"
    assert saved.model_version == "mock"
    assert saved.created_at == NOON
    assert [p["text"] for p in saved.predictions] == ["2", "5", "0", "0", "0", "0"]
    assert saved.predictions[0] == {
        "text": "2",
        "probabilities": {"2": 1.0},
        "box": {"x": 0, "y": 0, "w": 0, "h": 0},
        "line": 0,
        "gloss": None,
        "line_translation": None,
        "corrected": False,
    }
    assert service.image(ada, recognition.id) == (b"png bytes", "image/png")
    assert [e.recognition.id for e in service.history(ada)] == [recognition.id]


def test_an_image_the_model_cannot_read_is_not_saved(service, ada):
    with pytest.raises(ValueError, match="decode"):
        service.recognize(ada, PAGE, UnreadablePredictor())

    assert service.history(ada) == []


def test_someone_elses_result_is_not_found(service, ada, bob):
    recognition = service.recognize(ada, PAGE, DummyPredictor())

    with pytest.raises(RecognitionNotFound):
        service.get(bob, recognition.id)
    with pytest.raises(RecognitionNotFound):
        service.image(bob, recognition.id)


def test_an_unknown_result_is_not_found(service, ada):
    with pytest.raises(RecognitionNotFound):
        service.get(ada, 999)


def test_long_filenames_are_shortened(service, ada):
    upload = ImageUpload(content=b"x", content_type="image/png", filename="a" * 300)

    assert len(service.recognize(ada, upload, DummyPredictor()).filename) == 255


@pytest.mark.parametrize(
    ("query", "found"),
    [
        ("", ["folio-1r.png", "1r.png"]),
        ("φυσισ", ["folio-1r.png"]),
        ("NATURE", ["folio-1r.png"]),
        ("power", ["folio-1r.png"]),
        ("folio", ["folio-1r.png"]),
        ("2 5", ["1r.png"]),
        ("λογος", []),
    ],
)
def test_results_can_be_searched(service, ada, query, found):
    service.recognize(ada, PAGE, DummyPredictor())
    folio = ImageUpload(
        content=b"png", content_type="image/png", filename="folio-1r.png"
    )
    service.recognize(ada, folio, GreekPredictor())

    assert [e.recognition.filename for e in service.history(ada, query)] == found


def test_a_search_only_finds_your_own_results(service, ada, bob):
    service.recognize(ada, PAGE, DummyPredictor())

    assert service.history(bob, "1r") == []


@pytest.mark.parametrize(
    ("query", "matched_word"),
    [("", None), ("1r", None), ("5", 1), ("0 5", 1), ("1r 0", 2)],
)
def test_a_search_points_at_the_first_word_that_matches(
    service, ada, query, matched_word
):
    service.recognize(ada, PAGE, DummyPredictor())

    [entry] = service.history(ada, query)

    assert entry.matched_word == matched_word


@pytest.mark.parametrize(
    ("query", "matched_word"), [("nature", 0), ("power", 1), ("is", 0)]
)
def test_a_word_translation_wins_over_its_line_translation(
    service, ada, query, matched_word
):
    folio = ImageUpload(content=b"png", content_type="image/png", filename="folio.png")
    service.recognize(ada, folio, GreekPredictor())

    assert [e.matched_word for e in service.history(ada, query)] == [matched_word]


def test_correcting_a_line_replaces_only_its_words(service, db, ada, page, aligner):
    correct(service, ada, page, 1, "καὶ ἡ ψυχὴ", aligner)
    db.expire_all()

    saved = service.get(ada, page)
    assert [(p["text"], p["line"]) for p in saved.predictions] == [
        ("Φύσις", 0),
        ("καὶ", 1),
        ("ἡ", 1),
        ("ψυχὴ", 1),
        ("ἐστί", 2),
    ]
    assert [p["corrected"] for p in saved.predictions] == [
        False,
        True,
        True,
        False,
        False,
    ]


def test_the_aligner_places_the_new_words_in_the_line_around_the_old_ones(
    service, ada, page, aligner
):
    recognition = correct(service, ada, page, 1, "καὶ ἡ ψυχὴ", aligner)

    assert aligner.calls == [(b"png bytes", (0, 10, 28, 15), ["καὶ", "ἡ", "ψυχὴ"])]
    assert [p["box"]["x"] for p in recognition.predictions[1:4]] == [0, 10, 20]


def test_the_corrected_text_is_nfc_and_split_at_any_spaces(service, ada, page, aligner):
    decomposed = "  ".join(["καὶ", "ἡ"]).replace("ὶ", "ι\u0300")

    recognition = correct(service, ada, page, 1, f" {decomposed}\tψυχὴ ", aligner)

    assert [p["text"] for p in recognition.predictions[1:4]] == ["καὶ", "ἡ", "ψυχὴ"]


def test_a_corrected_word_gets_a_translation_from_the_glossary(
    service, ada, page, aligner
):
    recognition = correct(service, ada, page, 1, "καὶ ἡ ψυχὴ", aligner)

    assert recognition.predictions[1]["gloss"]["translation"] == "and"


@pytest.mark.parametrize("line", [3, -1])
def test_a_line_the_page_does_not_have_is_not_found(service, ada, page, aligner, line):
    with pytest.raises(LineNotFound):
        correct(service, ada, page, line, "λόγος", aligner)


def test_a_line_needs_words(service, ada, page, aligner):
    with pytest.raises(ValueError, match="words"):
        correct(service, ada, page, 1, " \n ", aligner)
    assert aligner.calls == []


def test_someone_elses_line_is_not_found(service, bob, page, aligner):
    with pytest.raises(RecognitionNotFound):
        correct(service, bob, page, 1, "λόγος", aligner)


def test_saved_words_keep_pointing_at_their_place(service, db, ada, page, aligner):
    def saved(index):
        entry = VocabularyWord(
            user_id=ada,
            recognition_id=page,
            created_at=NOON,
            word=LINES[index]["text"],
            gloss=None,
            line=LINES[index]["line"],
            word_index=index,
        )
        db.add(entry)
        return entry

    before, merged, inside, after = saved(0), saved(1), saved(2), saved(3)
    db.commit()

    correct(service, ada, page, 1, "καὶ ἡ ψυχὴ", aligner)
    db.expire_all()

    assert [w.word_index for w in (before, merged, inside, after)] == [0, 1, 3, 4]
