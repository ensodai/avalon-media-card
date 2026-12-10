package org.ensodai.avalonmediacard.core.player

import com.sun.jna.Callback
import com.sun.jna.Library
import com.sun.jna.Pointer
import com.sun.jna.Structure
import com.sun.jna.ptr.PointerByReference

@Suppress("FunctionNaming", "FunctionParameterNaming", "TooManyFunctions")
interface MpvNative : Library {

    companion object {
        const val MPV_FORMAT_NONE = 0
        const val MPV_FORMAT_STRING = 1
        const val MPV_FORMAT_OSD_STRING = 2
        const val MPV_FORMAT_FLAG = 3
        const val MPV_FORMAT_INT64 = 4
        const val MPV_FORMAT_DOUBLE = 5

        const val MPV_EVENT_NONE = 0
        const val MPV_EVENT_LOG_MESSAGE = 2
        const val MPV_EVENT_END_FILE = 7
        const val MPV_EVENT_FILE_LOADED = 8
        const val MPV_EVENT_PLAYBACK_RESTART = 21
        const val MPV_EVENT_PROPERTY_CHANGE = 22

        const val MPV_END_FILE_REASON_EOF = 0
        const val MPV_END_FILE_REASON_STOP = 2
        const val MPV_END_FILE_REASON_QUIT = 3
        const val MPV_END_FILE_REASON_ERROR = 4
        const val MPV_END_FILE_REASON_REDIRECT = 5

        const val MPV_RENDER_PARAM_INVALID = 0
        const val MPV_RENDER_PARAM_API_TYPE = 1
        const val MPV_RENDER_PARAM_SW_SIZE = 17
        const val MPV_RENDER_PARAM_SW_FORMAT = 18
        const val MPV_RENDER_PARAM_SW_STRIDE = 19
        const val MPV_RENDER_PARAM_SW_POINTER = 20

        const val MPV_RENDER_API_TYPE_SW = "sw"

        val INSTANCE: MpvNative by lazy { MpvNativeLoader.load() }

        fun initLocale() = MpvNativeLoader.LibC.initLocale()
    }

    @Structure.FieldOrder("type", "data")
    open class MpvRenderParam : Structure {
        constructor() : super()
        constructor(p: Pointer) : super(p) { read() }

        @JvmField var type: Int = 0
        @JvmField var data: Pointer? = null
    }

    @Structure.FieldOrder("name", "format", "data")
    open class MpvEventProperty : Structure {
        constructor() : super()
        constructor(p: Pointer) : super(p) { read() }

        @JvmField var name: String? = null
        @JvmField var format: Int = 0
        @JvmField var data: Pointer? = null
    }

    @Structure.FieldOrder("event_id", "error", "reply_userdata", "data")
    @Suppress("VariableNaming")
    open class MpvEvent : Structure {
        constructor() : super()
        constructor(p: Pointer) : super(p) { read() }

        class ByReference : MpvEvent, Structure.ByReference {
            constructor() : super()
            constructor(p: Pointer) : super(p)
        }

        @JvmField var event_id: Int = 0
        @JvmField var error: Int = 0
        @JvmField var reply_userdata: Long = 0L
        @JvmField var data: Pointer? = null
    }

    @Structure.FieldOrder("prefix", "level", "text", "log_level")
    @Suppress("VariableNaming")
    open class MpvEventLogMessage : Structure {
        constructor() : super()
        constructor(p: Pointer) : super(p) { read() }

        @JvmField var prefix: String? = null
        @JvmField var level: String? = null
        @JvmField var text: String? = null
        @JvmField var log_level: Int = 0
    }

    @Structure.FieldOrder(
        "reason",
        "error",
        "playlist_entry_id",
        "playlist_insert_id",
        "playlist_insert_num_entries"
    )
    @Suppress("VariableNaming")
    open class MpvEventEndFile : Structure {
        constructor() : super()
        constructor(p: Pointer) : super(p) { read() }

        @JvmField var reason: Int = 0
        @JvmField var error: Int = 0
        @JvmField var playlist_entry_id: Long = 0L
        @JvmField var playlist_insert_id: Long = 0L
        @JvmField var playlist_insert_num_entries: Int = 0
    }

    interface MpvRenderUpdateCallback : Callback {
        fun invoke(cb_ctx: Pointer?)
    }

    fun mpv_create(): Pointer?
    fun mpv_initialize(ctx: Pointer): Int
    fun mpv_destroy(ctx: Pointer)
    fun mpv_terminate_destroy(ctx: Pointer)
    fun mpv_error_string(error: Int): String?
    fun mpv_request_log_messages(ctx: Pointer, min_level: String): Int
    fun mpv_command(ctx: Pointer, args: Array<String?>): Int
    fun mpv_command_string(ctx: Pointer, args: String): Int
    fun mpv_set_option_string(ctx: Pointer, name: String, value: String): Int
    fun mpv_set_property_string(ctx: Pointer, name: String, value: String): Int
    fun mpv_get_property_string(ctx: Pointer, name: String): Pointer?
    fun mpv_free(data: Pointer)
    fun mpv_set_property(ctx: Pointer, name: String, format: Int, data: Pointer): Int
    fun mpv_get_property(ctx: Pointer, name: String, format: Int, data: Pointer): Int
    fun mpv_observe_property(ctx: Pointer, reply_userdata: Long, name: String, format: Int): Int
    fun mpv_unobserve_property(ctx: Pointer, registered_reply_userdata: Long): Int
    fun mpv_wait_event(ctx: Pointer, timeout: Double): MpvEvent.ByReference?

    fun mpv_render_context_create(res: PointerByReference, mpv: Pointer, params: Pointer?): Int
    fun mpv_render_context_set_update_callback(
        ctx: Pointer,
        callback: MpvRenderUpdateCallback?,
        cb_ctx: Pointer?
    )
    fun mpv_render_context_update(ctx: Pointer): Long
    fun mpv_render_context_render(ctx: Pointer, params: Pointer): Int
    fun mpv_render_context_report_swap(ctx: Pointer)
    fun mpv_render_context_free(ctx: Pointer)
}
