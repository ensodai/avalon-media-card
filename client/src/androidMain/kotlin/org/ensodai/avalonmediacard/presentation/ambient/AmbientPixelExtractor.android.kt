package org.ensodai.avalonmediacard.presentation.ambient

import android.graphics.Bitmap
import coil3.Image
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap

actual fun ImageRequest.Builder.configureAmbientDecode(): ImageRequest.Builder =
    allowHardware(false)

actual fun extractAmbientPixels(image: Image): IntArray? {
    val rawBitmap = image.toBitmap()
    val width = rawBitmap.width
    val height = rawBitmap.height
    if (width <= 0 || height <= 0) return null

    val softwareBitmap = if (rawBitmap.config == Bitmap.Config.HARDWARE) {
        rawBitmap.copy(Bitmap.Config.ARGB_8888, false) ?: return null
    } else {
        rawBitmap
    }
    val pixels = IntArray(width * height)
    softwareBitmap.getPixels(pixels, 0, width, 0, 0, width, height)
    if (softwareBitmap !== rawBitmap) {
        softwareBitmap.recycle()
    }
    return pixels
}
