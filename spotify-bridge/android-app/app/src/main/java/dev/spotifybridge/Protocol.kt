package dev.spotifybridge

import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject

object Protocol {
    const val VERSION = 1
    const val APP_VERSION = "0.1.0"
    const val DEFAULT_PORT = 38765
    const val SPOTIFY_PACKAGE = "com.spotify.music"
    const val AUTH_TIMEOUT_SECONDS = 5L

    // istemci -> sunucu
    const val T_HELLO = "hello"
    const val T_COMMAND = "command"
    const val T_REQUEST_STATE = "request_state"
    const val T_PING = "ping"
}

data class TrackInfo(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
)

/**
 * positionMs, timestampMs (epoch ms) anındaki konumdur. İstemci şu an için konumu şöyle hesaplar:
 * positionMs + (now - timestampMs) * speed   (speed paused/stopped iken 0)
 * Uygulama ve mod aynı cihazda çalıştığı için saat ortaktır.
 */
data class PlaybackInfo(
    val state: String, // playing | paused | buffering | stopped | error | none
    val positionMs: Long, // -1 = bilinmiyor
    val timestampMs: Long,
    val speed: Float,
    val canSeek: Boolean,
    val canNext: Boolean,
    val canPrevious: Boolean,
)

/** Sunucu -> istemci mesajlarının JSON üreticileri. Şema: protocol/PROTOCOL.md */
object Msg {
    private fun base(type: String): JSONObject =
        JSONObject().put("v", Protocol.VERSION).put("type", type)

    private fun trackJson(t: TrackInfo?): Any =
        if (t == null) JSONObject.NULL
        else JSONObject()
            .put("id", t.id)
            .put("title", t.title)
            .put("artist", t.artist)
            .put("album", t.album)
            .put("durationMs", t.durationMs)

    private fun playbackJson(p: PlaybackInfo): JSONObject =
        JSONObject()
            .put("state", p.state)
            .put("positionMs", p.positionMs)
            .put("timestampMs", p.timestampMs)
            .put("speed", p.speed.toDouble())
            .put("canSeek", p.canSeek)
            .put("canNext", p.canNext)
            .put("canPrevious", p.canPrevious)

    fun helloOk(): String =
        base("hello_ok").put("app", "spotify-bridge").put("appVersion", Protocol.APP_VERSION).toString()

    fun state(t: TrackInfo?, p: PlaybackInfo): String =
        base("state").put("track", trackJson(t)).put("playback", playbackJson(p)).toString()

    fun trackUpdate(t: TrackInfo?, p: PlaybackInfo): String =
        base("track_update").put("track", trackJson(t)).put("playback", playbackJson(p)).toString()

    fun playbackUpdate(trackId: String?, p: PlaybackInfo): String =
        base("playback_update").put("trackId", trackId ?: JSONObject.NULL).put("playback", playbackJson(p)).toString()

    fun art(trackId: String, png: ByteArray, accent: Int): String =
        base("art")
            .put("trackId", trackId)
            .put("mime", "image/png")
            .put("accent", accent) // 0xRRGGBB: kapaktan hesaplanan vurgu rengi
            .put("data", Base64.encodeToString(png, Base64.NO_WRAP))
            .toString()

    fun lyrics(l: Lyrics): String {
        val arr = JSONArray()
        for (line in l.lines) arr.put(JSONObject().put("t", line.t).put("text", line.text))
        return base("lyrics")
            .put("trackId", l.trackId)
            .put("status", l.status)
            .put("source", "lrclib")
            .put("lines", arr)
            .toString()
    }

    fun commandAck(id: String, error: String?): String {
        val o = base("command_ack").put("id", id).put("ok", error == null)
        if (error != null) o.put("error", error)
        return o.toString()
    }

    fun pong(t: Long): String = base("pong").put("t", t).toString()

    fun error(code: String, message: String): String =
        base("error").put("code", code).put("message", message).toString()
}
