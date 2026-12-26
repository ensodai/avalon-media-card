package org.ensodai.avalonmediacard.core.player

import com.sun.jna.Pointer
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.ImageInfo
import java.util.concurrent.atomic.AtomicBoolean

private const val BUFFER_COUNT = 3
private const val BYTES_PER_PIXEL_BGRA = 4

class TripleBufferPool(val width: Int, val height: Int) {
    val bytesPerPixel = BYTES_PER_PIXEL_BGRA
    val stride = width * bytesPerPixel
    val bufferSize = (stride * height).toLong()

    val bitmaps: Array<Bitmap> = Array(BUFFER_COUNT) {
        val bmp = Bitmap()
        bmp.allocPixels(ImageInfo(width, height, ColorType.BGRA_8888, ColorAlphaType.OPAQUE))
        bmp
    }

    val nativePointers: Array<Pointer> = Array(BUFFER_COUNT) { index ->
        val pixmap = bitmaps[index].peekPixels()
            ?: throw BufferAllocationException("Failed to peek pixels for buffer $index")
        Pointer(pixmap.addr)
    }

    // Three buffers:
    // back: currently being rendered into by libmpv
    // middle: latest fully rendered frame from libmpv
    // front: currently being displayed by Compose Canvas
    private var backIndex = 0
    private var middleIndex = 1
    private var frontIndex = 2

    private val newFrameAvailable = AtomicBoolean(false)
    private val swapLock = Any()

    @Volatile
    var isReleased = false
        private set

    fun getBackNativePointer(): Pointer = nativePointers[backIndex]

    fun swapAfterWrite() {
        if (isReleased) return
        bitmaps[backIndex].notifyPixelsChanged()
        synchronized(swapLock) {
            val temp = backIndex
            backIndex = middleIndex
            middleIndex = temp
            newFrameAvailable.set(true)
        }
    }

    fun swapBeforeRead(): Int {
        if (newFrameAvailable.compareAndSet(true, false)) {
            synchronized(swapLock) {
                val temp = frontIndex
                frontIndex = middleIndex
                middleIndex = temp
            }
        }
        return frontIndex
    }

    fun release() {
        if (isReleased) return
        isReleased = true
        synchronized(swapLock) {
            bitmaps.forEach { bitmap ->
                try {
                    bitmap.close()
                } catch (_: RuntimeException) {
                    // Best-effort native bitmap cleanup on teardown.
                }
            }
        }
    }
}

class BufferAllocationException(message: String) : RuntimeException(message)
