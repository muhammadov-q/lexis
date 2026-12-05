import unicodedata
from collections.abc import Callable
from dataclasses import dataclass
from datetime import UTC, datetime
from itertools import chain

from app.prediction import PredictionItem
from app.recognitions.corrections import box_of, correct_words
from app.recognitions.models import Recognition
from app.recognitions.repository import RecognitionRepository
from app.search import first_match, matches
from app.uploads import ImageUpload
from app.vocabulary.repository import VocabularyRepository
from ml import AbstractPredictor
from ml.aligner import AbstractAligner, around
from ml.translator import AbstractTranslator

MAX_FILENAME_LENGTH = 255


class RecognitionNotFound(Exception):
    pass


class LineNotFound(Exception):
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
        vocabulary: VocabularyRepository,
        clock: Callable[[], datetime] = lambda: datetime.now(UTC),
    ) -> None:
        self._repository = repository
        self._vocabulary = vocabulary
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

    def correct_line(
        self,
        user_id: int,
        recognition_id: int,
        line: int,
        text: str,
        aligner: AbstractAligner,
        translator: AbstractTranslator,
    ) -> Recognition:
        recognition = self.get(user_id, recognition_id)
        words = [PredictionItem.model_validate(p) for p in recognition.predictions]
        positions = [i for i, word in enumerate(words) if word.line == line]
        if not positions:
            raise LineNotFound(line)
        texts = unicodedata.normalize("NFC", text).split()
        if not texts:
            raise ValueError("Write the words of the line.")

        start, end = positions[0], positions[-1] + 1
        old = words[start:end]
        line_box = around([box_of(word) for word in old])
        boxes = aligner.align(recognition.image, line_box, texts)
        new, moved = correct_words(old, texts, boxes, translator.translate(texts))
        recognition.predictions = [
            word.model_dump() for word in [*words[:start], *new, *words[end:]]
        ]

        for saved in self._vocabulary.list_for_recognition(recognition.id):
            if saved.word_index >= end:
                saved.word_index += len(new) - len(old)
            elif saved.word_index >= start:
                saved.word_index = start + moved[saved.word_index - start]
        return self._repository.save(recognition)
