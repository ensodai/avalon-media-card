@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package org.ensodai.avalonmediacard.core.player.engine

import kotlin.js.JsAny

@JsFun("(hls, event, callback) => hls.on(event, (e, data) => callback(data))")
internal external fun onHlsEventWasm(hls: JsAny, event: String, callback: (JsAny) -> Unit)

@JsFun("(data) => data.audioTracks || []")
internal external fun getHlsAudioTracksWasm(data: JsAny): JsAny

@JsFun("(data) => data.subtitleTracks || []")
internal external fun getHlsSubtitleTracksWasm(data: JsAny): JsAny

@JsFun("(obj) => obj.id !== undefined ? obj.id : -1")
internal external fun getHlsTrackIdWasm(obj: JsAny): Int

@JsFun("(obj) => obj.url || null")
internal external fun getHlsTrackUrlWasm(obj: JsAny): String?

@JsFun("(obj) => !!obj.default")
internal external fun getHlsTrackDefaultWasm(obj: JsAny): Boolean

@JsFun("(hls, trackId) => { hls.audioTrack = trackId; }")
internal external fun setHlsAudioTrackWasm(hls: JsAny, trackId: Int)

@JsFun("(hls, trackId) => { hls.subtitleTrack = trackId; }")
internal external fun setHlsSubtitleTrackWasm(hls: JsAny, trackId: Int)

@JsFun("(hls) => { if (hls && hls.startLoad) hls.startLoad(); }")
internal external fun hlsStartLoadWasm(hls: JsAny)

@JsFun("(hls, pos) => { if (hls && hls.startLoad) hls.startLoad(pos); }")
internal external fun hlsStartLoadAtWasm(hls: JsAny, pos: Double)

@JsFun("(hls) => { if (hls && hls.recoverMediaError) hls.recoverMediaError(); }")
internal external fun hlsRecoverMediaErrorWasm(hls: JsAny)
