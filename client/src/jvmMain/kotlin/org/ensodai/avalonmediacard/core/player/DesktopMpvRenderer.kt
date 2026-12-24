package org.ensodai.avalonmediacard.core.player

import org.ensodai.avalonmediacard.contract.logging.AppLogging

import com.sun.jna.Memory
import com.sun.jna.Pointer
import com.sun.jna.Structure
import com.sun.jna.ptr.PointerByReference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

private val mpvLogger = AppLogging.logger("DesktopMpvRenderer")

internal class DesktopMpvRenderer(
    private val mpv: MpvNative,
    private val scope: CoroutineScope
) {
    private val renderLock = ReentrantLock()
    var bufferPool: TripleBufferPool? = null
        private set

    private var renderContext: Pointer? = null
    private val sizeMem = Memory(PARAM_MEMORY_BYTES)
    private val formatMem = Memory(PARAM_MEMORY_BYTES).apply { setString(0, "bgr0") }
    private val strideMem = Memory(PARAM_MEMORY_BYTES)
    private var renderParams: Array<MpvNative.MpvRenderParam>? = null

    private val mutableFrameCount = MutableStateFlow(0L)
    val frameCount: StateFlow<Long> = mutableFrameCount.asStateFlow()

    private var videoWidth = DEFAULT_VIDEO_WIDTH
    private var videoHeight = DEFAULT_VIDEO_HEIGHT
    private var renderJob: Job? = null
    private var isDisposed = false

    private val renderSignal = Channel<Unit>(Channel.CONFLATED)
    private val renderCallback = object : MpvNative.MpvRenderUpdateCallback {
        override fun invoke(cb_ctx: Pointer?) {
            renderSignal.trySend(Unit)
        }
    }

    fun initializeAndStartLoop(handle: Pointer) {
        val apiTypeMem = Memory(PARAM_MEMORY_BYTES).apply {
            setString(0, MpvNative.MPV_RENDER_API_TYPE_SW)
        }
        val params = createRenderParamArray(apiTypeMem)
        val renderCtxRef = PointerByReference()
        val createRes = mpv.mpv_render_context_create(renderCtxRef, handle, params[0].pointer)
        if (createRes < 0) {
            mpvLogger.d { "[MPV] mpv_render_context_create failed: $createRes" }
            return
        }
        val ctx = renderCtxRef.value
        renderContext = ctx

        val pool = TripleBufferPool(videoWidth, videoHeight)
        bufferPool = pool
        sizeMem.setInt(0, pool.width)
        sizeMem.setInt(HEIGHT_OFFSET_BYTES, pool.height)
        strideMem.setLong(0, pool.stride.toLong())
        renderParams = buildSwRenderParams()
        mpv.mpv_render_context_set_update_callback(ctx, renderCallback, null)

        renderJob = scope.launch { runRenderLoop() }
    }

    private fun createRenderParamArray(apiTypeMem: Memory): Array<MpvNative.MpvRenderParam> {
        val params = MpvNative.MpvRenderParam().toArrayTyped(INIT_PARAM_COUNT).apply {
            this[0].type = MpvNative.MPV_RENDER_PARAM_API_TYPE
            this[0].data = apiTypeMem
            this[1].type = MpvNative.MPV_RENDER_PARAM_INVALID
            this[1].data = null
        }
        params[0].write()
        params[1].write()
        return params
    }

    private fun buildSwRenderParams(): Array<MpvNative.MpvRenderParam> {
        val rParams = MpvNative.MpvRenderParam().toArrayTyped(SW_PARAM_COUNT).apply {
            this[0].type = MpvNative.MPV_RENDER_PARAM_SW_SIZE
            this[0].data = sizeMem
            this[1].type = MpvNative.MPV_RENDER_PARAM_SW_FORMAT
            this[1].data = formatMem
            this[2].type = MpvNative.MPV_RENDER_PARAM_SW_STRIDE
            this[2].data = strideMem
            this[3].type = MpvNative.MPV_RENDER_PARAM_SW_POINTER
            this[3].data = null
            this[4].type = MpvNative.MPV_RENDER_PARAM_INVALID
            this[4].data = null
        }
        for (p in rParams) p.write()
        return rParams
    }

    @Suppress("UNCHECKED_CAST")
    private inline fun <reified T : Structure> T.toArrayTyped(size: Int): Array<T> =
        toArray(size) as Array<T>

    private suspend fun runRenderLoop() {
        try {
            while (scope.isActive && !isDisposed) {
                renderSignal.receive()
                renderContext?.let { ctx ->
                    val flags = mpv.mpv_render_context_update(ctx)
                    if (flags != 0L) {
                        renderFrame(ctx)
                        mpv.mpv_render_context_report_swap(ctx)
                    }
                }
            }
        } catch (_: CancellationException) {
            // Normal shutdown during disposal
        }
    }

    private fun renderFrame(ctx: Pointer) {
        renderLock.withLock {
            val pool = bufferPool ?: return
            val params = renderParams ?: return
            params[SW_POINTER_INDEX].data = pool.getBackNativePointer()
            params[SW_POINTER_INDEX].write()

            val res = mpv.mpv_render_context_render(ctx, params[0].pointer)
            val current = mutableFrameCount.value
            if (res < 0) {
                val errStr = mpv.mpv_error_string(res) ?: res.toString()
                mpvLogger.d { "[MPV Render ERROR] mpv_render_context_render code=$res ($errStr)" }
            } else {
                pool.swapAfterWrite()
                mutableFrameCount.value = current + 1
            }
        }
    }

    fun updateVideoDimension(width: Int? = null, height: Int? = null) {
        val nextWidth = width?.takeIf { it > 0 } ?: videoWidth
        val nextHeight = height?.takeIf { it > 0 } ?: videoHeight
        val isValidChange =
            (nextWidth != videoWidth || nextHeight != videoHeight) &&
                nextWidth > 0 &&
                nextHeight > 0
        if (!isValidChange) return
        videoWidth = nextWidth
        videoHeight = nextHeight

        renderLock.withLock {
            val currentPool = bufferPool
            val samePoolSize =
                currentPool?.width == videoWidth && currentPool.height == videoHeight
            if (samePoolSize) return
            mpvLogger.d { "[MPV] Updating buffer pool dimensions to ${videoWidth}x$videoHeight" }
            val newPool = TripleBufferPool(videoWidth, videoHeight)
            bufferPool = newPool
            sizeMem.setInt(0, newPool.width)
            sizeMem.setInt(HEIGHT_OFFSET_BYTES, newPool.height)
            strideMem.setLong(0, newPool.stride.toLong())
            renderParams?.let { params ->
                params[0].write()
                params[2].write()
            }
            currentPool?.release()
        }
    }

    fun requestImmediateRedraw() {
        renderSignal.trySend(Unit)
    }

    fun release() {
        isDisposed = true
        renderSignal.close()
        renderJob?.cancel()
        renderContext?.let { ctx ->
            mpv.mpv_render_context_set_update_callback(ctx, null, null)
            mpv.mpv_render_context_free(ctx)
            renderContext = null
        }
        renderLock.withLock {
            bufferPool?.release()
            bufferPool = null
            renderParams = null
        }
    }

    private companion object {
        const val PARAM_MEMORY_BYTES = 8L
        const val HEIGHT_OFFSET_BYTES = 4L
        const val DEFAULT_VIDEO_WIDTH = 1920
        const val DEFAULT_VIDEO_HEIGHT = 1080
        const val INIT_PARAM_COUNT = 2
        const val SW_PARAM_COUNT = 5
        const val SW_POINTER_INDEX = 3
    }
}
