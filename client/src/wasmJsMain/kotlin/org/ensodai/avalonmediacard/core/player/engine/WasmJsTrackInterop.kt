@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package org.ensodai.avalonmediacard.core.player.engine

import kotlin.js.JsAny

@JsFun("(arr) => (arr && arr.length !== undefined) ? arr.length : 0")
internal external fun getArrayLengthWasm(arr: JsAny): Int

@JsFun("(arr, index) => arr[index]")
internal external fun getArrayElementWasm(arr: JsAny, index: Int): JsAny

@JsFun("(obj) => obj.lang || obj.language || null")
internal external fun getTrackLanguageWasm(obj: JsAny): String?

@JsFun("(obj) => obj.name || obj.label || null")
internal external fun getTrackNameWasm(obj: JsAny): String?

@JsFun(
    "(obj) => { if (obj.channels) { " +
        "const c = parseInt(obj.channels); return isNaN(c) ? 0 : c; } return 0; }"
)
internal external fun getTrackChannelsWasm(obj: JsAny): Int
