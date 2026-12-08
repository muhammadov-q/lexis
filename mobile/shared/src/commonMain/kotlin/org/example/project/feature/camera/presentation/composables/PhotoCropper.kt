package org.example.project.feature.camera.presentation.composables

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import lexis.shared.generated.resources.Res
import lexis.shared.generated.resources.crop_apply
import lexis.shared.generated.resources.crop_applying
import lexis.shared.generated.resources.crop_cancel
import lexis.shared.generated.resources.crop_hint
import lexis.shared.generated.resources.crop_photo_description
import lexis.shared.generated.resources.crop_title
import org.example.project.common.presentation.ui.composables.buttons.LexisButton
import org.example.project.common.presentation.ui.composables.buttons.LexisButtonStyle
import org.example.project.common.presentation.ui.composables.reading.ReadingCard
import org.example.project.common.presentation.ui.helpers.UiText
import org.example.project.common.presentation.ui.helpers.asString
import org.example.project.common.presentation.ui.preview.previewPage
import org.example.project.common.presentation.ui.theme.LexisColors
import org.example.project.common.presentation.ui.theme.LexisSpacing
import org.example.project.common.presentation.ui.theme.LexisTheme
import org.example.project.common.presentation.ui.theme.LexisTypography
import org.example.project.feature.camera.presentation.PhotoCropState
import org.example.project.feature.camera.presentation.helpers.CropArea
import org.example.project.feature.camera.presentation.helpers.CropEdges
import org.example.project.feature.camera.presentation.helpers.decodePhoto
import org.example.project.feature.camera.presentation.helpers.dragged
import org.example.project.feature.camera.presentation.helpers.edgesAt
import org.jetbrains.compose.resources.stringResource

private val TouchSize = 24.dp
private val HandleLength = 18.dp

@Composable
internal fun PhotoCropper(
    photo: ByteArray,
    state: PhotoCropState,
    onApply: (CropArea) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val image = remember(photo) { decodePhoto(photo) }
    PhotoCropperContent(image, state, onApply, onCancel, modifier)
}

@Composable
private fun PhotoCropperContent(
    image: ImageBitmap?,
    state: PhotoCropState,
    onApply: (CropArea) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var area by remember(image) { mutableStateOf(CropArea.Initial) }

    ReadingCard(modifier = modifier) {
        if (image != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .heightIn(max = 480.dp)
                    .aspectRatio(image.width.toFloat() / image.height),
            ) {
                Image(
                    bitmap = image,
                    contentDescription = stringResource(Res.string.crop_photo_description),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.matchParentSize(),
                )
                CropFrame(
                    area = area,
                    enabled = !state.isApplying,
                    onAreaChange = { area = it },
                    modifier = Modifier.matchParentSize(),
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(LexisSpacing.padding_4)) {
            Text(
                text = stringResource(Res.string.crop_title),
                style = LexisTypography.Subtitle,
                color = LexisColors.Text,
            )
            Text(
                text = stringResource(Res.string.crop_hint),
                style = LexisTypography.BodySmall,
                color = LexisColors.Subtext,
            )
        }

        state.error?.let {
            Text(
                text = it.asString(),
                style = LexisTypography.BodySmall,
                color = LexisColors.Text,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(LexisSpacing.padding_8)) {
            LexisButton(
                text = stringResource(Res.string.crop_cancel),
                onClick = onCancel,
                buttonStyle = LexisButtonStyle.Secondary,
                enabled = !state.isApplying,
                modifier = Modifier.weight(1f),
            )
            LexisButton(
                text = stringResource(if (state.isApplying) Res.string.crop_applying else Res.string.crop_apply),
                onClick = { onApply(area) },
                buttonStyle = LexisButtonStyle.Primary,
                enabled = image != null && !state.isApplying,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun CropFrame(
    area: CropArea,
    enabled: Boolean,
    onAreaChange: (CropArea) -> Unit,
    modifier: Modifier = Modifier,
) {
    val latestArea by rememberUpdatedState(area)
    val accent = LexisColors.Accent

    Canvas(
        modifier = modifier.pointerInput(enabled) {
            if (!enabled) return@pointerInput
            var edges: CropEdges? = null
            var dragging = latestArea
            detectDragGestures(
                onDragStart = { start ->
                    val touch = TouchSize.toPx()
                    dragging = latestArea
                    edges = dragging.edgesAt(
                        x = start.x / size.width,
                        y = start.y / size.height,
                        touchX = touch / size.width,
                        touchY = touch / size.height,
                    )
                },
                onDragEnd = { edges = null },
                onDragCancel = { edges = null },
            ) { change, drag ->
                val moving = edges ?: return@detectDragGestures
                change.consume()
                dragging = dragging.dragged(moving, drag.x / size.width, drag.y / size.height)
                onAreaChange(dragging)
            }
        },
    ) {
        drawCropFrame(area, accent, HandleLength.toPx(), 2.dp.toPx())
    }
}

private fun DrawScope.drawCropFrame(area: CropArea, accent: Color, handle: Float, stroke: Float) {
    val left = area.left * size.width
    val top = area.top * size.height
    val right = area.right * size.width
    val bottom = area.bottom * size.height
    val shade = Color.Black.copy(alpha = 0.5f)

    drawRect(shade, Offset.Zero, Size(size.width, top))
    drawRect(shade, Offset(0f, bottom), Size(size.width, size.height - bottom))
    drawRect(shade, Offset(0f, top), Size(left, bottom - top))
    drawRect(shade, Offset(right, top), Size(size.width - right, bottom - top))
    drawRect(Color.White, Offset(left, top), Size(right - left, bottom - top), style = Stroke(stroke))

    val corners = listOf(
        Offset(left, top) to Offset(1f, 1f),
        Offset(right, top) to Offset(-1f, 1f),
        Offset(left, bottom) to Offset(1f, -1f),
        Offset(right, bottom) to Offset(-1f, -1f),
    )
    corners.forEach { (corner, inward) ->
        drawLine(accent, corner, corner + Offset(inward.x * handle, 0f), strokeWidth = stroke * 2)
        drawLine(accent, corner, corner + Offset(0f, inward.y * handle), strokeWidth = stroke * 2)
    }
}

@Preview(showBackground = true)
@Composable
private fun PhotoCropperPreview() {
    LexisTheme {
        PhotoCropperContent(image = previewPage(), state = PhotoCropState(), onApply = {}, onCancel = {})
    }
}

@Preview(showBackground = true)
@Composable
private fun PhotoCropperErrorPreview() {
    LexisTheme {
        PhotoCropperContent(
            image = previewPage(),
            state = PhotoCropState(error = UiText.Plain("Could not crop the image. Try again.")),
            onApply = {},
            onCancel = {},
        )
    }
}
