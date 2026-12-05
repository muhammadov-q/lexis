from collections.abc import Callable
from dataclasses import dataclass
from datetime import UTC, datetime
from itertools import chain

from app.prediction import PredictionItem
from app.recognitions.models import Recognition
from app.recognitions.repository import RecognitionRepository
from app.search import first_match, matches
from app.uploads import ImageUpload
from ml import AbstractPredictor

MAX_FILENAME_LENGTH = 255


class RecognitionNotFound(Exception):
    pass


@dataclass(frozen=True)
class HistoryEntry:
    recognition: Recognition
    matched_word: int | None = None


def _word_fields(recognition: Recognition) -> list[list[str | None]]:
    rows: list[list[str | None]] = []
    for word in recognition.predictions:
        gloss = word.get("gloss") or {}
        rows.append([word.get("text"), gloss.get("lemma"), gloss.get("translation")])
    return rows


class RecognitionService:
    def __init__(
        self,
        repository: RecognitionRepository,
        clock: Callable[[], datetime] = lambda: datetime.now(UTC),
    ) -> None:
        self._repository = repository
        self._clock = clock

    def recognize(
        self, user_id: int, upload: ImageUpload, predictor: AbstractPredictor
    ) -> Recognition:
        results = predictor.predict(upload.content)
        return self._repository.add(
            Recognition(
                user_id=user_id,
                created_at=self._clock(),
                filename=upload.filename[:MAX_FILENAME_LENGTH],
                content_type=upload.content_type,
                image=upload.content,
                model_version=predictor.model_version,
                predictions=[PredictionItem.of(r).model_dump() for r in results],
            )
        )

    def history(self, user_id: int, query: str = "") -> list[HistoryEntry]:
        entries = []
        for recognition in self._repository.list_for_user(user_id):
            words = _word_fields(recognition)
            lines = [[word.get("line_translation")] for word in recognition.predictions]
            if matches([recognition.filename, *chain(*words, *lines)], query):
                match = first_match(words, query)
                if match is None:
                    match = first_match(lines, query)
                entries.append(HistoryEntry(recognition, match))
        return entries

    def get(self, user_id: int, recognition_id: int) -> Recognition:
        recognition = self._repository.get_for_user(user_id, recognition_id)
        if recognition is None:
            raise RecognitionNotFound(recognition_id)
        return recognition

    def image(self, user_id: int, recognition_id: int) -> tuple[bytes, str]:
        recognition = self.get(user_id, recognition_id)
        return recognition.image, recognition.content_type
