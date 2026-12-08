package org.example.project.feature.camera.presentation.helpers

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

/** Part of a photo, as fractions of its width and height from the top left corner. */
data class CropArea(val left: Float, val top: Float, val width: Float, val height: Float) {
    val right: Float get() = left + width
    val bottom: Float get() = top + height

    companion object {
        val Initial = CropArea(left = 0.1f, top = 0.1f, width = 0.8f, height = 0.8f)
        const val MIN_SIZE = 0.05f
    }
}

data class CropEdges(
    val left: Boolean = false,
    val top: Boolean = false,
    val right: Boolean = false,
    val bottom: Boolean = false,
) {
    val isMove: Boolean get() = !left && !top && !right && !bottom

    companion object {
        val Move = CropEdges()
    }
}

/** The edges a drag from ([x], [y]) moves, [CropEdges.Move] inside the area, or null outside it. */
internal fun CropArea.edgesAt(x: Float, y: Float, touchX: Float, touchY: Float): CropEdges? {
    val withinRows = y in (top - touchY)..(bottom + touchY)
    val withinColumns = x in (left - touchX)..(right + touchX)
    val edges = CropEdges(
        left = withinRows && abs(x - left) <= touchX,
        top = withinColumns && abs(y - top) <= touchY,
        right = withinRows && abs(x - right) <= touchX,
        bottom = withinColumns && abs(y - bottom) <= touchY,
    )
    return when {
        !edges.isMove -> edges
        x in left..right && y in top..bottom -> CropEdges.Move
        else -> null
    }
}

internal fun CropArea.dragged(
    edges: CropEdges,
    dx: Float,
    dy: Float,
    minSize: Float = CropArea.MIN_SIZE,
): CropArea {
    if (edges.isMove) {
        return copy(
            left = (left + dx).coerceIn(0f, 1f - width),
            top = (top + dy).coerceIn(0f, 1f - height),
        )
    }
    var newLeft = left
    var newTop = top
    var newRight = right
    var newBottom = bottom
    if (edges.left) newLeft = (left + dx).coerceIn(0f, newRight - minSize)
    if (edges.right) newRight = (right + dx).coerceIn(newLeft + minSize, 1f)
    if (edges.top) newTop = (top + dy).coerceIn(0f, newBottom - minSize)
    if (edges.bottom) newBottom = (bottom + dy).coerceIn(newTop + minSize, 1f)
    return CropArea(newLeft, newTop, newRight - newLeft, newBottom - newTop)
}

data class PixelRect(val x: Int, val y: Int, val width: Int, val height: Int)

internal fun CropArea.toPixels(imageWidth: Int, imageHeight: Int): PixelRect {
    val x = (left * imageWidth).roundToInt().coerceIn(0, imageWidth - 1)
    val y = (top * imageHeight).roundToInt().coerceIn(0, imageHeight - 1)
    val width = (width * imageWidth).roundToInt().coerceIn(1, imageWidth - x)
    val height = (height * imageHeight).roundToInt().coerceIn(1, imageHeight - y)
    return PixelRect(x, y, width, height)
}

/** Cuts [area] out of an encoded photo and returns it as a JPEG. */
expect fun cropPhoto(photo: ByteArray, area: CropArea): ByteArray

fun interface PhotoCropper {
    suspend fun crop(photo: ByteArray, area: CropArea): ByteArray
}

object PlatformPhotoCropper : PhotoCropper {
    override suspend fun crop(photo: ByteArray, area: CropArea): ByteArray =
        withContext(Dispatchers.Default) { cropPhoto(photo, area) }
}
