package org.ensodai.avalonmediacard.presentation.ambient

import coil3.Image
import coil3.request.ImageRequest
import coil3.toBitmap

actual fun ImageRequest.Builder.configureAmbientDecode(): ImageRequest.Builder = this

actual fun extractAmbientPixels(image: Image): IntArray? {
    val bitmap = image.toBitmap()
    val width = bitmap.width
    val height = bitmap.height
    if (width <= 0 || height <= 0) return null

    val pixels = IntArray(width * height)
    var index = 0
    for (y in 0 until height) {
        for (x in 0 until width) {
            pixels[index++] = bitmap.getColor(x, y)
        }
    }
    return pixels
}
