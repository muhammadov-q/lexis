from dataclasses import asdict
from functools import cache
from typing import Annotated, Any

from fastapi import APIRouter, Depends, Form, HTTPException, Request
from fastapi.responses import JSONResponse
from pydantic import BaseModel, ConfigDict
from starlette.concurrency import run_in_threadpool

from app.uploads import UPLOAD_ERRORS, ErrorResponse, capped_image
from ml import (
    AbstractPredictor,
    ModelInfo,
    ModelRegistry,
    UnknownModel,
    create_predictor,
)
from ml.aligner import AbstractAligner, create_aligner
from ml.predictor import Prediction
from ml.translating_predictor import TranslatingPredictor
from ml.translator import AbstractTranslator, GlossaryTranslator

MODEL_FAILED: dict[int | str, dict[str, Any]] = {
    502: {"model": ErrorResponse, "description": "The model could not read the page"}
}

router = APIRouter(tags=["prediction"])

translator = GlossaryTranslator()


def build_predictor(name: str) -> AbstractPredictor:
    return TranslatingPredictor(create_predictor(name), translator)


registry = ModelRegistry(build=build_predictor)


def get_registry() -> ModelRegistry:
    return registry


def get_translator() -> AbstractTranslator:
    return translator


@cache
def get_aligner() -> AbstractAligner:
    return create_aligner()


def get_predictor(
    registry: Annotated[ModelRegistry, Depends(get_registry)],
    model: Annotated[
        str | None,
        Form(description="A model id from GET /models. Without it, the default model."),
    ] = None,
) -> AbstractPredictor:
    try:
        return registry.get(model)
    except UnknownModel as e:
        raise HTTPException(status_code=422, detail=str(e)) from e


class ModelResponse(BaseModel):
    id: str
    name: str
    description: str
    demo: bool

    @classmethod
    def of(cls, model: ModelInfo) -> "ModelResponse":
        return cls(**asdict(model))


class ModelsResponse(BaseModel):
    models: list[ModelResponse]
    default_model: str


class BoxResponse(BaseModel):
    x: int
    y: int
    w: int
    h: int


class GlossResponse(BaseModel):
    lemma: str
    translation: str
    definition: str


class PredictionItem(BaseModel):
    # The defaults are for old saved results; every response has the fields
    model_config = ConfigDict(json_schema_serialization_defaults_required=True)

    text: str
    probabilities: dict[str, float]
    box: BoxResponse
    line: int = 0
    gloss: GlossResponse | None = None
    line_translation: str | None = None
    corrected: bool = False

    @classmethod
    def of(cls, result: Prediction) -> "PredictionItem":
        x, y, w, h = result.box
        return cls(
            text=result.text,
            probabilities=result.probabilities,
            box=BoxResponse(x=x, y=y, w=w, h=h),
            line=result.line,
            gloss=None
            if result.gloss is None
            else GlossResponse(**asdict(result.gloss)),
            line_translation=result.line_translation,
        )


class PredictResponse(BaseModel):
    predictions: list[PredictionItem]
    model_version: str


async def model_failed(_request: Request, exc: Exception) -> JSONResponse:
    return JSONResponse(status_code=502, content={"detail": str(exc)})


@router.get("/models")
def list_models(
    registry: Annotated[ModelRegistry, Depends(get_registry)],
) -> ModelsResponse:
    return ModelsResponse(
        models=[ModelResponse.of(m) for m in registry.available()],
        default_model=registry.default,
    )


@router.post("/predict", responses={**UPLOAD_ERRORS, **MODEL_FAILED})
async def predict(
    content: Annotated[bytes, Depends(capped_image)],
    predictor: Annotated[AbstractPredictor, Depends(get_predictor)],
) -> PredictResponse:
    try:
        results = await run_in_threadpool(predictor.predict, content)
    except ValueError as e:
        raise HTTPException(status_code=422, detail=str(e)) from e

    return PredictResponse(
        predictions=[PredictionItem.of(r) for r in results],
        model_version=predictor.model_version,
    )
