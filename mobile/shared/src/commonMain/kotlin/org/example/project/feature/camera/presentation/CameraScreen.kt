package org.example.project.feature.camera.presentation

import org.example.project.common.presentation.linecorrection.LineEditEvent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.example.project.common.presentation.ui.composables.loading.OverlayLoadingState
import org.example.project.common.presentation.ui.theme.LexisColors
import org.example.project.common.presentation.ui.theme.LexisSpacing
import org.example.project.common.presentation.ui.theme.LexisTypography
import org.example.project.feature.camera.presentation.composables.PhotoCropper
import org.example.project.feature.camera.presentation.composables.CameraPreview
import org.example.project.feature.camera.presentation.composables.CapturedPhotoContent
import org.example.project.feature.camera.presentation.composables.EmptyCameraState
import org.example.project.feature.camera.presentation.composables.ReadingProgressOverlay
import org.example.project.feature.camera.presentation.composables.error.ErrorState
import org.example.project.feature.camera.presentation.composables.modelPicker.ModelPicker
import org.example.project.feature.camera.presentation.models.CameraScreenState
import org.jetbrains.compose.resources.stringResource
import lexis.shared.generated.resources.Res
import lexis.shared.generated.resources.camera_subtitle
import lexis.shared.generated.resources.camera_title

@Composable
fun CameraScreen(
    viewModel: CameraViewModel,
    isAuthenticated: Boolean,
    onOpenSaved: (Long) -> Unit,
    onSignInRequested: () -> Unit,
    onOpenVocabularyWord: (Long) -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    CameraScreenContent(
        state = state,
        isAuthenticated = isAuthenticated,
        onOpenSaved = onOpenSaved,
        onSignInRequested = onSignInRequested,
        onOpenVocabularyWord = onOpenVocabularyWord,
        onTakePhotoClicked = { viewModel.onEvent(CameraEvent.CapturePhotoRequested) },
        onChooseFromPhotosClicked = { viewModel.onEvent(CameraEvent.SelectPhotoRequested) },
        onRetryClicked = { viewModel.onEvent(CameraEvent.RetryUploadRequested) },
        onPredictionSelected = { viewModel.onEvent(CameraEvent.SelectPrediction(it)) },
        onModelSelected = { viewModel.onEvent(CameraEvent.SelectModel(it)) },
        onModelsReload = { viewModel.onEvent(CameraEvent.ReloadModels) },
        onLineEditEvent = { viewModel.onEvent(CameraEvent.LineEdit(it)) },
        onCameraEvent = viewModel::onEvent,
    )

    CameraPreview(
        cameraEffects = viewModel.effects,
        onPhotoCaptured = { photo -> viewModel.onEvent(CameraEvent.OnPhotoPicked(photo)) },
        onCaptureCancelled = { viewModel.onEvent(CameraEvent.OnPhotoCaptureCancelled) },
        onCaptureError = { message ->
            viewModel.onEvent(CameraEvent.OnPhotoCaptureFailed(message))
        },
        onImagePickerProcessingStarted = {
            viewModel.onEvent(CameraEvent.OnImagePickerProcessingStarted)
        }
    )

    AnimatedVisibility(
        visible = state.isLoading,
        enter = fadeIn(tween(200)),
        exit = fadeOut(tween(200)),
    ) {
        val startedAtMs = state.readStartedAtMs
        if (startedAtMs != null) {
            ReadingProgressOverlay(
                startedAtMs = startedAtMs,
                onCancel = { viewModel.onEvent(CameraEvent.CancelReadRequested) },
            )
        } else {
            OverlayLoadingState()
        }
    }

}

@Composable
private fun CameraScreenContent(
    state: CameraContract,
    isAuthenticated: Boolean,
    onOpenSaved: (Long) -> Unit,
    onSignInRequested: () -> Unit,
    onOpenVocabularyWord: (Long) -> Unit,
    onTakePhotoClicked: () -> Unit,
    onChooseFromPhotosClicked: () -> Unit,
    onRetryClicked: () -> Unit,
    onPredictionSelected: (Int?) -> Unit,
    onModelSelected: (String) -> Unit,
    onModelsReload: () -> Unit,
    onLineEditEvent: (LineEditEvent) -> Unit = {},
    onCameraEvent: (CameraEvent) -> Unit = {},
) {
    val showIntro = state.cameraScreenState !is CameraScreenState.PhotoCaptured

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LexisColors.Background)
            .padding(LexisSpacing.padding_24)
    ) {

        AnimatedVisibility(visible = showIntro) {
            Column {
                Text(
                    text = stringResource(Res.string.camera_title),
                    style = LexisTypography.Title
                )

                Text(
                    text = stringResource(Res.string.camera_subtitle),
                    style = LexisTypography.Body,
                    color = LexisColors.Subtext
                )
            }
        }


        AnimatedContent(
            targetState = state.cameraScreenState,
            contentKey = { it::class },
            modifier = Modifier.weight(1f).fillMaxWidth(),
            transitionSpec = { fadeIn(tween(300)) togetherWith fadeOut(tween(150)) },
            label = "cameraScreenState",
        ) { cameraScreenState ->
            Box(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                contentAlignment = if (cameraScreenState is CameraScreenState.PhotoCaptured) {
                    Alignment.TopCenter
                } else {
                    Alignment.Center
                },
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    ModelPicker(state, onModelSelected, onModelsReload)

                    when (cameraScreenState) {
                        is CameraScreenState.NoPhotoCaptured ->
                            EmptyCameraState(
                                onTakePhotoClicked = onTakePhotoClicked,
                                onChooseFromPhotosClicked = onChooseFromPhotosClicked,
                            )

                        is CameraScreenState.PhotoCaptured -> if (state.crop != null && state.photo != null) {
                            PhotoCropper(
                                modifier = Modifier.padding(top = LexisSpacing.padding_16),
                                photo = state.photo,
                                state = state.crop,
                                onApply = { onCameraEvent(CameraEvent.CropApplied(it)) },
                                onCancel = { onCameraEvent(CameraEvent.CropCancelled) },
                            )
                        } else {
                            CapturedPhotoContent(
                                modifier = Modifier.padding(top = LexisSpacing.padding_16),
                                photo = state.photo,
                                prediction = state.prediction,
                                selectedPredictionIndex = state.selectedPredictionIndex,
                                onPredictionSelected = onPredictionSelected,
                                onTryAnotherImageClicked = { onCameraEvent(CameraEvent.PhotoCleared) },
                                readDurationMs = state.readDurationMs,
                                isAuthenticated = isAuthenticated,
                                isReading = state.isLoading,
                                onReadPageClicked = onRetryClicked,
                                onOpenSaved = onOpenSaved,
                                onSignInRequested = onSignInRequested,
                                onOpenVocabularyWord = onOpenVocabularyWord,
                                lineEdit = state.lineEdit,
                                onLineEditEvent = onLineEditEvent,
                                onCropClicked = { onCameraEvent(CameraEvent.CropRequested) },
                            )
                        }

                        is CameraScreenState.Error ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                ErrorState(
                                    errorState = cameraScreenState.error,
                                    onTakeNewPhotoClicked = onTakePhotoClicked,
                                    onChooseFromPhotosClicked = onChooseFromPhotosClicked,
                                    onRetryClicked = onRetryClicked,
                                )
                            }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun CameraScreenPreview(
    @PreviewParameter(CameraContractPreviewProvider::class) state: CameraContract,
) {
    MaterialTheme {
        CameraScreenContent(
            state = state,
            isAuthenticated = false,
            onOpenSaved = {},
            onSignInRequested = {},
            onOpenVocabularyWord = {},
            onTakePhotoClicked = {},
            onChooseFromPhotosClicked = {},
            onRetryClicked = {},
            onPredictionSelected = {},
            onModelSelected = {},
            onModelsReload = {}
        )
    }
}
