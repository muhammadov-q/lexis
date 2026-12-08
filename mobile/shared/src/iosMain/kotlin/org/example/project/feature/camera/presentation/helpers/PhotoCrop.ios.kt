package org.example.project.feature.camera.presentation.helpers

import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface

private const val JPEG_QUALITY = 92

actual fun cropPhoto(photo: ByteArray, area: CropArea): ByteArray {
    val image = Image.makeFromEncoded(photo)
    val pixels = area.toPixels(image.width, image.height)
    val surface = Surface.makeRasterN32Premul(pixels.width, pixels.height)
    surface.canvas.drawImageRect(
        image,
        Rect.makeXYWH(pixels.x.toFloat(), pixels.y.toFloat(), pixels.width.toFloat(), pixels.height.toFloat()),
        Rect.makeWH(pixels.width.toFloat(), pixels.height.toFloat()),
    )
    val data = surface.makeImageSnapshot().encodeToData(EncodedImageFormat.JPEG, JPEG_QUALITY)
        ?: error("The crop can't be saved.")
    return data.bytes
}
