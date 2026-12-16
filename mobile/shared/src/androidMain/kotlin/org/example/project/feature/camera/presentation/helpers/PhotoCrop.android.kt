package org.example.project.feature.camera.presentation.helpers

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.Rect
import android.os.Build
import java.io.ByteArrayOutputStream

private const val JPEG_QUALITY = 92

// Only the cropped region is decoded, so a full-size camera photo never has to fit in memory.
actual fun cropPhoto(photo: ByteArray, area: CropArea): ByteArray {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(photo, 0, photo.size, bounds)
    require(bounds.outWidth > 0 && bounds.outHeight > 0) { "The photo can't be decoded." }

    val pixels = area.toPixels(bounds.outWidth, bounds.outHeight)
    val decoder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        BitmapRegionDecoder.newInstance(photo, 0, photo.size)
    } else {
        @Suppress("DEPRECATION")
        BitmapRegionDecoder.newInstance(photo, 0, photo.size, false)
    } ?: error("The photo can't be decoded.")

    val bitmap = try {
        decoder.decodeRegion(
            Rect(pixels.x, pixels.y, pixels.x + pixels.width, pixels.y + pixels.height),
            null,
        )
    } finally {
        decoder.recycle()
    } ?: error("The photo can't be cropped.")

    return try {
        ByteArrayOutputStream().use { out ->
            check(bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)) { "The crop can't be saved." }
            out.toByteArray()
        }
    } finally {
        bitmap.recycle()
    }
}
