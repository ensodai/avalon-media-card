@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package org.ensodai.avalonmediacard.core.player.engine

import kotlin.js.JsAny

@JsFun("(hls, url) => { if (hls && hls.loadSource) hls.loadSource(url); }")
internal external fun hlsLoadSourceWasm(hls: JsAny, url: String)

@JsFun("(data) => !!(data && data.fatal)")
internal external fun isHlsErrorFatalWasm(data: JsAny): Boolean

@JsFun("(data) => (data && data.type) ? String(data.type) : ''")
internal external fun getHlsErrorTypeWasm(data: JsAny): String

@JsFun("(hls) => { if (hls && hls.stopLoad) hls.stopLoad(); }")
internal external fun hlsStopLoadWasm(hls: JsAny)

@JsFun("(data) => (data && data.details) ? String(data.details) : ''")
internal external fun getHlsErrorDetailsWasm(data: JsAny): String

@JsFun("(data) => (data && data.response && data.response.code) ? parseInt(data.response.code) : 0")
internal external fun getHlsHttpResponseCodeWasm(data: JsAny): Int

@JsFun(
    "(data) => (data && data.url) ? String(data.url) : " +
        "((data && data.context && data.context.url) ? String(data.context.url) : '')"
)
internal external fun getHlsErrorUrlWasm(data: JsAny): String

@JsFun("(msg) => console.warn(msg)")
internal external fun consoleWarnWasm(msg: String)
