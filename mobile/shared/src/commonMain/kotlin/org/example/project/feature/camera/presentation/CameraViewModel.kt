package org.example.project.feature.camera.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import org.example.project.common.presentation.linecorrection.LineEditController
import org.example.project.common.presentation.ui.helpers.UiText
import org.example.project.core.mvi.setEffect
import org.example.project.core.mvi.setState
import org.example.project.feature.camera.domain.model.Prediction
import org.example.project.feature.camera.domain.usecase.GetModelsUseCase
import org.example.project.feature.camera.presentation.helpers.CropArea
import org.example.project.feature.camera.presentation.helpers.PhotoCropper
import org.example.project.feature.camera.presentation.helpers.PlatformPhotoCropper
import org.example.project.feature.camera.domain.usecase.UploadPhotoUseCase
import org.example.project.feature.history.domain.usecase.CorrectLineUseCase
import org.example.project.feature.camera.presentation.mappers.mapPredictionToUiModel
import org.example.project.feature.camera.presentation.mappers.mapUploadErrorToUiModel
import org.example.project.feature.camera.presentation.models.CameraScreenErrorState.PhotoUnavailable
import org.example.project.feature.camera.presentation.models.CameraScreenState
import lexis.shared.generated.resources.Res
import lexis.shared.generated.resources.crop_error
import lexis.shared.generated.resources.error_photo_no_data
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

@OptIn(ExperimentalTime::class)
class CameraViewModel(
    private val uploadPhoto: UploadPhotoUseCase,
    private val getModels: GetModelsUseCase,
    correctLine: CorrectLineUseCase,
    private val photoCropper: PhotoCropper = PlatformPhotoCropper,
) : ViewModel() {
    private val _state = MutableStateFlow(CameraContract())
    val state = _state.asStateFlow()
    private val effectChannel = Channel<CameraEffect>(Channel.BUFFERED)
    val effects = effectChannel.receiveAsFlow()
    private var uploadJob: Job? = null
    private var latestUploadRequestId: Long = 0
    private var modelsJob: Job? = null
    private var cropJob: Job? = null
    private val lineEdits = LineEditController(
        scope = viewModelScope,
        correctLine = correctLine,
        read = { _state.value.lineEdit },
        write = { lineEdit -> _state.setState { it.copy(lineEdit = lineEdit) } },
        onCorrected = ::showCorrection,
    )

    init {
        loadModels()
        viewModelScope.launch { correctLine.corrections.collect(::showCorrection) }
    }

    private fun showCorrection(prediction: Prediction) {
        val savedId = prediction.savedId ?: return
        if (_state.value.prediction?.savedId != savedId) return
        val corrected = mapPredictionToUiModel(prediction)
        _state.setState {
            it.copy(
                prediction = corrected,
                selectedPredictionIndex = it.selectedPredictionIndex
                    ?.takeIf { index -> index in corrected.predictions.indices },
            )
        }
    }

    fun onEvent(event: CameraEvent) {
        when (event) {
            is CameraEvent.CapturePhotoRequested -> effectChannel.setEffect(CameraEffect.CapturePhoto)

            is CameraEvent.SelectPhotoRequested -> effectChannel.setEffect(CameraEffect.SelectPhoto)

            is CameraEvent.OnPhotoPicked -> onPhotoPicked(event.photoBytes)

            is CameraEvent.OnPhotoCaptureCancelled -> setLoading(false)

            is CameraEvent.OnPhotoCaptureFailed -> onPhotoCaptureFailed(event.message)

            is CameraEvent.RetryUploadRequested -> retryUpload()

            is CameraEvent.SelectPrediction -> onPredictionSelected(event.index)

            is CameraEvent.CancelReadRequested -> cancelRead()

            is CameraEvent.OnImagePickerProcessingStarted -> setLoading(true)
            is CameraEvent.SelectModel -> onSelectModel(event.id)
            is CameraEvent.ReloadModels -> loadModels()
            is CameraEvent.LineEdit -> lineEdits.onEvent(
                event = event.event,
                recognitionId = _state.value.prediction?.savedId,
                words = _state.value.prediction?.predictions.orEmpty(),
            )
            is CameraEvent.PhotoCleared -> clearPhoto()
            is CameraEvent.CropRequested -> startCrop()
            is CameraEvent.CropCancelled -> if (_state.value.crop?.isApplying == false) {
                _state.setState { it.copy(crop = null) }
            }
            is CameraEvent.CropApplied -> applyCrop(event.area)
        }
    }

    private fun startCrop() {
        if (_state.value.photo == null || _state.value.crop != null) return
        if (_state.value.isLoading) cancelRead()
        lineEdits.reset()
        _state.setState { it.copy(crop = PhotoCropState()) }
    }

    private fun applyCrop(area: CropArea) {
        val photo = _state.value.photo ?: return
        if (_state.value.crop?.isApplying != false) return
        _state.setState { it.copy(crop = PhotoCropState(isApplying = true)) }
        cropJob = viewModelScope.launch {
            try {
                val cropped = photoCropper.crop(photo, area)
                _state.setState {
                    it.copy(crop = null, photo = cropped, prediction = null, selectedPredictionIndex = null)
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                _state.setState {
                    it.copy(crop = PhotoCropState(error = UiText.Resource(Res.string.crop_error)))
                }
            }
        }
    }

    private fun onSelectModel(id: String) {
        if (!_state.value.isLoading && _state.value.models.any { it.id == id }) {
            _state.setState { it.copy(selectedModel = id) }
            if (_state.value.prediction != null) {
                retryUpload()
            }
        }
    }

    private fun loadModels() {
        modelsJob?.cancel()
        _state.setState { it.copy(modelsLoading = true, modelsError = false) }
        modelsJob = viewModelScope.launch {
            try {
                val result = getModels()
                require(result.models.isNotEmpty() && result.models.any { it.id == result.defaultModel }) {
                    "Model list is empty or has an invalid default"
                }
                _state.setState {
                    it.copy(
                        models = result.models,
                        selectedModel = it.selectedModel?.takeIf { id -> result.models.any { model -> model.id == id } }
                            ?: result.defaultModel,
                        modelsLoading = false,
                        modelsError = false,
                    )
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (exception: Exception) {
                _state.setState {
                    it.copy(
                        models = emptyList(),
                        selectedModel = null,
                        modelsLoading = false,
                        modelsError = true
                    )
                }
            }
        }
    }

    private fun onPredictionSelected(index: Int?) {
        val predictions = _state.value.prediction?.predictions ?: return
        if (index != null && index !in predictions.indices) return
        _state.setState { it.copy(selectedPredictionIndex = index) }
    }

    private fun onPhotoCaptureFailed(message: String) {
        _state.setState {
            it.copy(
                isLoading = false,
                cameraScreenState = CameraScreenState.Error(PhotoUnavailable(UiText.Plain(message))),
            )
        }
    }

    private fun retryUpload() {
        setLoading(true)
        val photo = _state.value.photo
        if (photo == null) {
            _state.setState {
                it.copy(
                    isLoading = false,
                    cameraScreenState =
                        CameraScreenState.Error(PhotoUnavailable(UiText.Resource(Res.string.error_photo_no_data)))
                )
            }
        } else {
            upload(photo)
        }
    }

    private fun clearPhoto() {
        uploadJob?.cancel()
        cropJob?.cancel()
        latestUploadRequestId++
        lineEdits.reset()
        _state.setState {
            it.copy(
                cameraScreenState = CameraScreenState.NoPhotoCaptured,
                photo = null,
                prediction = null,
                selectedPredictionIndex = null,
                isLoading = false,
                readStartedAtMs = null,
                readDurationMs = null,
                crop = null,
            )
        }
    }

    private fun onPhotoPicked(photoBytes: ByteArray?) {
        uploadJob?.cancel()
        cropJob?.cancel()
        latestUploadRequestId++
        lineEdits.reset()
        _state.setState { it.copy(crop = null) }
        photoBytes?.takeIf { it.isNotEmpty() }?.let { bytes ->
            _state.setState {
                it.copy(
                    cameraScreenState = CameraScreenState.PhotoCaptured,
                    photo = bytes,
                    prediction = null,
                    selectedPredictionIndex = null,
                    isLoading = false,
                )
            }
        } ?: _state.setState {
            it.copy(
                isLoading = false,
                cameraScreenState = CameraScreenState.Error(
                    PhotoUnavailable(UiText.Resource(Res.string.error_photo_no_data))
                )
            )
        }
    }

    private fun cancelRead() {
        latestUploadRequestId++
        lineEdits.reset()
        uploadJob?.cancel()
        _state.setState {
            it.copy(
                isLoading = false,
                prediction = null,
                selectedPredictionIndex = null,
            )
        }
    }

    private fun upload(photo: ByteArray) {
        uploadJob?.cancel()
        lineEdits.reset()
        val uploadRequestId = ++latestUploadRequestId
        val startedAtMs = Clock.System.now().toEpochMilliseconds()
        _state.setState { it.copy(isLoading = true, readStartedAtMs = startedAtMs) }
        uploadJob = viewModelScope.launch {
            try {
                val prediction = uploadPhoto(photo, _state.value.selectedModel)
                if (uploadRequestId != latestUploadRequestId) return@launch
                val predictionModel = mapPredictionToUiModel(prediction)
                _state.setState {
                    it.copy(
                        prediction = predictionModel,
                        selectedPredictionIndex = null,
                        isLoading = false,
                        readDurationMs = Clock.System.now().toEpochMilliseconds() - startedAtMs,
                        cameraScreenState = CameraScreenState.PhotoCaptured,
                    )
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (exception: Exception) {
                if (uploadRequestId != latestUploadRequestId) return@launch
                _state.setState {
                    it.copy(
                        isLoading = false,
                        cameraScreenState = CameraScreenState.Error(
                            mapUploadErrorToUiModel(exception)
                        )
                    )
                }
            }
        }
    }

    private fun setLoading(isLoading: Boolean) {
        _state.setState {
            if (isLoading) it.copy(isLoading = true, readStartedAtMs = null) else it.copy(isLoading = false)
        }
    }
}
