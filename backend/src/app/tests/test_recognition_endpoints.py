import pytest
from fastapi.testclient import TestClient

from app.auth.router import ERROR_401
from app.main import app
from app.prediction import get_aligner, get_predictor
from app.recognitions.router import ERROR_404
from app.search import MAX_QUERY_LENGTH
from app.uploads import ERROR_415_PAGE
from ml.aligner import EvenAligner
from ml.predictor import AbstractPredictor, ModelFailed, Prediction


class UnreadablePredictor(AbstractPredictor):
    @property
    def model_version(self) -> str:
        return "unreadable"

    def predict(self, image: bytes) -> list[Prediction]:
        raise ValueError("Impossible to decode image")


class TimedOutPredictor(AbstractPredictor):
    @property
    def model_version(self) -> str:
        return "timed-out"

    def predict(self, image: bytes) -> list[Prediction]:
        raise ModelFailed("Claude Code did not answer within 280 s")


def sign_up(client, email="ada@example.com"):
    response = client.post(
        "/auth/sign-up", json={"email": email, "password": "correct horse"}
    )
    assert response.status_code == 201


def recognize(client, content=b"png bytes", content_type="image/png"):
    return client.post(
        "/recognitions", files={"image": ("folio-1r.png", content, content_type)}
    )


def correct(client, recognition_id, line=0, text="λόγος ἐστί"):
    return client.put(
        f"/recognitions/{recognition_id}/lines/{line}", json={"text": text}
    )


class UnplacedAligner(EvenAligner):
    def align(self, image, line, words):
        return [(0, 0, 0, 0)] * len(words)


@pytest.fixture
def ada(client):
    sign_up(client)
    app.dependency_overrides[get_aligner] = lambda: UnplacedAligner()
    return client


def test_reading_a_page_saves_it_to_your_history(ada):
    response = recognize(ada)

    assert response.status_code == 201
    created = response.json()
    assert set(created) == {
        "id",
        "created_at",
        "filename",
        "model_version",
        "predictions",
    }
    assert created["filename"] == "folio-1r.png"
    assert created["model_version"] == "mock"
    assert [p["text"] for p in created["predictions"]] == ["2", "5", "0", "0", "0", "0"]
    assert created["predictions"][0]["probabilities"] == {"2": 1.0}
    assert created["created_at"].endswith("Z")

    assert ada.get("/recognitions").json() == [created | {"matched_word": None}]
    assert ada.get(f"/recognitions/{created['id']}").json() == created


def test_the_saved_page_comes_back_as_uploaded(ada):
    recognition_id = recognize(ada).json()["id"]

    response = ada.get(f"/recognitions/{recognition_id}/image")

    assert response.status_code == 200
    assert response.content == b"png bytes"
    assert response.headers["content-type"] == "image/png"
    assert response.headers["cache-control"] == "no-store"


@pytest.mark.parametrize(
    ("method", "path"),
    [
        ("POST", "/recognitions"),
        ("GET", "/recognitions"),
        ("GET", "/recognitions/1"),
        ("GET", "/recognitions/1/image"),
        ("PUT", "/recognitions/1/lines/0"),
    ],
)
def test_history_needs_you_to_be_signed_in(client, method, path):
    response = client.request(method, path)

    assert response.status_code == 401
    assert response.json() == {"detail": ERROR_401}


def test_someone_elses_result_is_not_found(ada):
    recognition_id = recognize(ada).json()["id"]
    bob = TestClient(app)
    sign_up(bob, "bob@example.com")

    assert bob.get("/recognitions").json() == []
    for path in [
        f"/recognitions/{recognition_id}",
        f"/recognitions/{recognition_id}/image",
    ]:
        response = bob.get(path)
        assert response.status_code == 404
        assert response.json() == {"detail": ERROR_404}
    response = correct(bob, recognition_id)
    assert response.status_code == 404
    assert response.json() == {"detail": ERROR_404}


@pytest.mark.parametrize(
    ("content", "content_type", "status"),
    [
        (b"hello", "text/plain", 415),
        (b"", "image/png", 400),
        (b"<svg><script>alert(1)</script></svg>", "image/svg+xml", 415),
    ],
)
def test_only_page_images_are_saved(ada, content, content_type, status):
    assert recognize(ada, content, content_type).status_code == status
    assert ada.get("/recognitions").json() == []


@pytest.mark.parametrize("content_type", ["text/plain", "image/gif"])
def test_a_file_that_is_not_a_page_says_which_types_work(ada, content_type):
    response = recognize(ada, b"GIF89a", content_type)

    assert response.status_code == 415
    assert response.json() == {"detail": ERROR_415_PAGE}


def test_a_failed_model_is_502_and_nothing_is_saved(ada):
    app.dependency_overrides[get_predictor] = lambda: TimedOutPredictor()

    response = recognize(ada)

    assert response.status_code == 502
    assert response.json() == {"detail": "Claude Code did not answer within 280 s"}
    assert ada.get("/recognitions").json() == []


def test_a_page_the_model_cannot_read_is_422_and_not_saved(ada):
    app.dependency_overrides[get_predictor] = lambda: UnreadablePredictor()

    response = recognize(ada)

    assert response.status_code == 422
    assert response.json() == {"detail": "Impossible to decode image"}
    assert ada.get("/recognitions").json() == []


def test_results_can_be_searched(ada):
    saved = recognize(ada).json()

    found = ada.get("/recognitions", params={"q": "0"}).json()

    assert found == [saved | {"matched_word": 2}]
    assert (
        ada.get("/recognitions", params={"q": "FOLIO"}).json()[0]["matched_word"]
        is None
    )
    assert ada.get("/recognitions", params={"q": "λογος"}).json() == []


def test_a_search_has_a_length_limit(ada):
    response = ada.get("/recognitions", params={"q": "x" * (MAX_QUERY_LENGTH + 1)})

    assert response.status_code == 422


def test_a_corrected_line_is_saved_with_your_words(ada):
    recognition_id = recognize(ada).json()["id"]

    response = correct(ada, recognition_id)

    assert response.status_code == 200
    corrected = response.json()
    assert [(p["text"], p["corrected"]) for p in corrected["predictions"]] == [
        ("λόγος", True),
        ("ἐστί", True),
    ]
    assert corrected["predictions"][0]["probabilities"] == {}
    assert ada.get(f"/recognitions/{recognition_id}").json() == corrected


def test_words_the_model_read_are_not_marked_corrected(ada):
    created = recognize(ada).json()

    assert {p["corrected"] for p in created["predictions"]} == {False}


def test_a_line_the_page_does_not_have_is_404(ada):
    recognition_id = recognize(ada).json()["id"]

    response = correct(ada, recognition_id, line=4)

    assert response.status_code == 404
    assert response.json() == {"detail": "This result has no line 5."}


@pytest.mark.parametrize("text", ["", "   ", "λ" * 1001])
def test_a_line_needs_words_and_a_sane_length(ada, text):
    recognition_id = recognize(ada).json()["id"]

    assert correct(ada, recognition_id, text=text).status_code == 422
    predictions = ada.get(f"/recognitions/{recognition_id}").json()["predictions"]
    assert [p["text"] for p in predictions] == ["2", "5", "0", "0", "0", "0"]
