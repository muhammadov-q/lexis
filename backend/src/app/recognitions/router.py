from datetime import datetime
from typing import Annotated, Any

from fastapi import APIRouter, Depends, HTTPException, Query, Request, Response
from fastapi.responses import JSONResponse
from pydantic import BaseModel, Field
from sqlalchemy.orm import Session

from app.auth.router import NOT_SIGNED_IN, CurrentUser
from app.db import get_db
from app.prediction import PredictionItem, get_aligner, get_predictor, get_translator
from app.recognitions.models import Recognition
from app.recognitions.repository import RecognitionRepository
from app.recognitions.service import HistoryEntry, LineNotFound, RecognitionService
from app.search import MAX_QUERY_LENGTH
from app.uploads import (
    ERROR_415_PAGE,
    PAGE_TYPES,
    UPLOAD_ERRORS,
    ErrorResponse,
    ImageUpload,
    capped_upload,
)
from app.vocabulary.repository import VocabularyRepository
from ml import AbstractPredictor
from ml.aligner import AbstractAligner
from ml.translator import AbstractTranslator

ERROR_404 = "This result is not in your history."
MAX_LINE_LENGTH = 1000

NOT_FOUND: dict[int | str, dict[str, Any]] = {
    404: {"model": ErrorResponse, "description": "Not one of your results"}
}

router = APIRouter(
    prefix="/recognitions", tags=["recognitions"], responses=NOT_SIGNED_IN
)


def get_recognition_service(
    db: Annotated[Session, Depends(get_db)],
) -> RecognitionService:
    return RecognitionService(RecognitionRepository(db), VocabularyRepository(db))


Service = Annotated[RecognitionService, Depends(get_recognition_service)]


class RecognitionResponse(BaseModel):
    id: int
    created_at: datetime
    filename: str
    model_version: str
    predictions: list[PredictionItem]

    @classmethod
    def of(cls, recognition: Recognition) -> "RecognitionResponse":
        return cls(
            id=recognition.id,
            created_at=recognition.created_at,
            filename=recognition.filename,
            model_version=recognition.model_version,
            predictions=[
                PredictionItem.model_validate(p) for p in recognition.predictions
            ],
        )


class HistoryItem(RecognitionResponse):
    matched_word: int | None = Field(
        default=None,
        description="Position in predictions of the first word that matches q",
    )

    @classmethod
    def of_entry(cls, entry: HistoryEntry) -> "HistoryItem":
        return cls(
            **RecognitionResponse.of(entry.recognition).model_dump(),
            matched_word=entry.matched_word,
        )


class LineCorrection(BaseModel):
    text: str = Field(
        min_length=1,
        max_length=MAX_LINE_LENGTH,
        description="The line as it is written on the page, words split by spaces",
    )


async def recognition_not_found(_request: Request, _exc: Exception) -> JSONResponse:
    return JSONResponse(status_code=404, content={"detail": ERROR_404})


@router.post("", status_code=201, responses=UPLOAD_ERRORS)
def create_recognition(
    user: CurrentUser,
    service: Service,
    upload: Annotated[ImageUpload, Depends(capped_upload)],
    predictor: Annotated[AbstractPredictor, Depends(get_predictor)],
) -> RecognitionResponse:
    if upload.content_type not in PAGE_TYPES:
        raise HTTPException(status_code=415, detail=ERROR_415_PAGE)
    try:
        recognition = service.recognize(user.id, upload, predictor)
    except ValueError as e:
        raise HTTPException(status_code=422, detail=str(e)) from e
    return RecognitionResponse.of(recognition)


SearchQuery = Annotated[
    str,
    Query(
        max_length=MAX_QUERY_LENGTH,
        description="Only results whose file name, words or translations "
        "contain every term. Case, accents and breathings are ignored.",
    ),
]


@router.get("")
def list_recognitions(
    user: CurrentUser, service: Service, q: SearchQuery = ""
) -> list[HistoryItem]:
    return [HistoryItem.of_entry(e) for e in service.history(user.id, q)]


@router.get("/{recognition_id}", responses=NOT_FOUND)
def get_recognition(
    recognition_id: int, user: CurrentUser, service: Service
) -> RecognitionResponse:
    return RecognitionResponse.of(service.get(user.id, recognition_id))


@router.get(
    "/{recognition_id}/image",
    response_class=Response,
    responses={
        200: {
            "description": "The page as it was uploaded",
            "content": {"image/*": {"schema": {"type": "string", "format": "binary"}}},
        },
        **NOT_FOUND,
    },
)
def download_recognition_image(
    recognition_id: int, user: CurrentUser, service: Service
) -> Response:
    image, content_type = service.image(user.id, recognition_id)
    return Response(
        content=image, media_type=content_type, headers={"Cache-Control": "no-store"}
    )


@router.put(
    "/{recognition_id}/lines/{line}",
    responses={
        404: {"model": ErrorResponse, "description": "Not one of your results"},
        422: {"model": ErrorResponse, "description": "No words in the line"},
    },
)
def correct_line(
    recognition_id: int,
    line: int,
    correction: LineCorrection,
    user: CurrentUser,
    service: Service,
    aligner: Annotated[AbstractAligner, Depends(get_aligner)],
    translator: Annotated[AbstractTranslator, Depends(get_translator)],
) -> RecognitionResponse:
    try:
        recognition = service.correct_line(
            user.id, recognition_id, line, correction.text, aligner, translator
        )
    except LineNotFound as e:
        raise HTTPException(
            status_code=404, detail=f"This result has no line {line + 1}."
        ) from e
    except ValueError as e:
        raise HTTPException(status_code=422, detail=str(e)) from e
    return RecognitionResponse.of(recognition)
