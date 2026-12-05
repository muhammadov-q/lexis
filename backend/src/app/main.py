from collections.abc import AsyncIterator
from contextlib import asynccontextmanager

from fastapi import FastAPI

from app.auth.router import not_signed_in
from app.auth.router import router as auth_router
from app.auth.service import NotSignedIn
from app.capture.router import capture_session_not_found
from app.capture.router import router as capture_router
from app.capture.service import CaptureSessionNotFound
from app.db import engine, migrate
from app.prediction import model_failed
from app.prediction import router as prediction_router
from app.recognitions.router import recognition_not_found
from app.recognitions.router import router as recognitions_router
from app.recognitions.service import RecognitionNotFound
from app.vocabulary.router import router as vocabulary_router
from app.vocabulary.router import vocabulary_word_not_found
from app.vocabulary.service import VocabularyWordNotFound
from ml import ModelFailed


@asynccontextmanager
async def lifespan(_app: FastAPI) -> AsyncIterator[None]:
    migrate(engine)
    yield


app = FastAPI(title="Lexis API", version="0.1.0", lifespan=lifespan)
app.include_router(auth_router)
app.include_router(capture_router)
app.include_router(recognitions_router)
app.include_router(vocabulary_router)
app.include_router(prediction_router)
app.add_exception_handler(CaptureSessionNotFound, capture_session_not_found)
app.add_exception_handler(ModelFailed, model_failed)
app.add_exception_handler(NotSignedIn, not_signed_in)
app.add_exception_handler(RecognitionNotFound, recognition_not_found)
app.add_exception_handler(VocabularyWordNotFound, vocabulary_word_not_found)
