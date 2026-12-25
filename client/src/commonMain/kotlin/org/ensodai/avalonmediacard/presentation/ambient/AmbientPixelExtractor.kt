package org.ensodai.avalonmediacard.presentation.ambient

import coil3.Image
import coil3.request.ImageRequest

expect fun ImageRequest.Builder.configureAmbientDecode(): ImageRequest.Builder

expect fun extractAmbientPixels(image: Image): IntArray?
