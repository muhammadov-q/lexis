# Design patterns

Patterns that are in the code today. When a new one lands, add a row with the file and the symbol.

| Pattern              | Where                                                                                              | Why                                                                                                                                                |
| -------------------- | -------------------------------------------------------------------------------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------- |
| Factory              | `create_predictor` in `backend/src/ml/factory.py`                                                  | Builds the predictor named by its argument or by the `ML_PREDICTOR` environment variable, so switching models doesn't touch the route.             |
| Registry             | `ModelRegistry` in `backend/src/ml/registry.py`                                                    | Lists the models this install can run and shares one instance of each, built on first use, so a request only names the model it wants.             |
| Strategy             | `AbstractPredictor` in `backend/src/ml/predictor.py`                                               | Every model has the same `predict` and `model_version`, so `/predict` works with any of them.                                                      |
| Strategy             | `AbstractTranslator` in `backend/src/ml/translator.py`                                             | The glossary mock and a real translation model can be swapped without touching the predictors.                                                     |
| Strategy             | `AbstractAligner` in `backend/src/ml/aligner.py`                                                   | Places the words of a corrected line: kraken's forced alignment when the models are there, an even split by word length when they are not.         |
| Decorator            | `TranslatingPredictor` in `backend/src/ml/translating_predictor.py`                                | Wraps any predictor and adds a gloss to each word that has none, so no predictor has to know about translation.                                    |
| Dependency injection | `get_predictor` in `backend/src/app/prediction.py`, `capped_image` in `backend/src/app/uploads.py` | FastAPI `Depends` hands the route the predictor the request chose and the checked image bytes, so the route doesn't build them itself.             |
| Repository           | `InMemoryCaptureSessionRepository` in `backend/src/app/capture/repository.py`                      | All storage of phone capture sessions goes through it, so `CaptureService` doesn't know where they live.                                           |
| Repository           | `RecognitionRepository` in `backend/src/app/recognitions/repository.py`                            | All access to saved results goes through it, and every query is scoped to one user.                                                                |
| Repository           | `VocabularyRepository` in `backend/src/app/vocabulary/repository.py`                               | All access to saved words goes through it, and every query is scoped to one user.                                                                  |
| Repository           | `UserRepository`, `AuthSessionRepository` in `backend/src/app/auth/repository.py`                  | All database access goes through them, so services and routes never run a query.                                                                   |
| Service layer        | `CaptureService` in `backend/src/app/capture/service.py`                                           | Holds the session rules (random ids, 30 minute expiry, one photo at a time), so the routes in `backend/src/app/capture/router.py` stay thin.       |
| Service layer        | `RecognitionService` in `backend/src/app/recognitions/service.py`                                  | Runs the chosen predictor and saves the page with its result, and corrects a line, so the history routes only map errors to status codes.          |
| Service layer        | `VocabularyService` in `backend/src/app/vocabulary/service.py`                                     | Copies a word and its gloss from your own result and holds the word rules (no punctuation, once per user) and the search, so the routes stay thin. |
| Service layer        | `AuthService` in `backend/src/app/auth/service.py`                                                 | Holds the account rules (email format, password length, session expiry), so the auth routes only map errors to status codes.                       |
| Adapter              | `ClaudeCodePredictor` in `backend/src/ml/claude_code_predictor.py`                                 | Runs the Claude Code command line behind `AbstractPredictor`, so Claude is chosen like any other model.                                            |
| Adapter              | `LoadingOrb` in `frontend/src/components/ui/loading-orb.tsx`                                       | The only import of `thinking-orbs`, so the animation library can be swapped in one place.                                                          |

## Predictor classes

```mermaid
classDiagram
    class AbstractPredictor {
        <<abstract>>
        +str display_name
        +str description
        +str model_version
        +is_available() bool
        +predict(bytes image) list[Prediction]
    }
    class DummyPredictor
    class KnnPredictor
    class EparchosPredictor
    class KrakenPredictor
    class KrakenBasePredictor
    class ClaudeCodePredictor
    class TranslatingPredictor {
        +AbstractPredictor predictor
        +AbstractTranslator translator
    }
    class AbstractTranslator {
        <<abstract>>
        +translate(list[str] words) list[Gloss | None]
    }
    class GlossaryTranslator
    class factory {
        <<module>>
        +create_predictor(name) AbstractPredictor
    }
    AbstractPredictor <|-- DummyPredictor
    AbstractPredictor <|-- KnnPredictor
    AbstractPredictor <|-- EparchosPredictor
    AbstractPredictor <|-- KrakenPredictor
    KrakenPredictor <|-- KrakenBasePredictor
    AbstractPredictor <|-- ClaudeCodePredictor
    ClaudeCodePredictor o-- KrakenPredictor : finds lines with
    AbstractPredictor <|-- TranslatingPredictor
    TranslatingPredictor o-- AbstractPredictor : wraps
    TranslatingPredictor o-- AbstractTranslator
    AbstractTranslator <|-- GlossaryTranslator
    factory ..> AbstractPredictor : creates
    class ModelRegistry {
        +str default
        +available() list[ModelInfo]
        +get(model_id) AbstractPredictor
    }
    ModelRegistry ..> factory : builds with
    ModelRegistry o-- AbstractPredictor : shares
```

`backend/src/app/prediction.py` builds the registry so that every model it hands out is wrapped in a `TranslatingPredictor` with a `GlossaryTranslator`.
