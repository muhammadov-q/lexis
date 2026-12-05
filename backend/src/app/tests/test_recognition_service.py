from datetime import UTC, datetime

import pytest

from app.recognitions.repository import RecognitionRepository
from app.recognitions.service import RecognitionNotFound, RecognitionService
from app.uploads import ImageUpload
from ml.predictor import AbstractPredictor, DummyPredictor, Prediction
from ml.translator import Gloss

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


@pytest.fixture
def ada(make_user):
    return make_user("ada@example.com")


@pytest.fixture
def bob(make_user):
    return make_user("bob@example.com")


@pytest.fixture
def service(db):
    return RecognitionService(RecognitionRepository(db), clock=lambda: NOON)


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
