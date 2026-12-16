package dev.spotifybridge

import android.os.Handler
import android.os.Looper
import java.util.concurrent.CopyOnWriteArraySet

/** Servis ile arayüz arasındaki basit, süreç içi durum köprüsü. */
object BridgeStatus {
    @Volatile var running = false
    @Volatile var clientCount = 0
    @Volatile var trackLabel = "—"
    @Volatile var track: TrackInfo? = null
    @Volatile var playback: PlaybackInfo? = null
    @Volatile var lyrics: Lyrics? = null // null = aranıyor / şarkı yok
    @Volatile var lastError: String? = null

    private val main = Handler(Looper.getMainLooper())
    private val listeners = CopyOnWriteArraySet<() -> Unit>()

    fun addListener(l: () -> Unit) {
        listeners.add(l)
    }

    fun removeListener(l: () -> Unit) {
        listeners.remove(l)
    }

    fun setError(msg: String?) {
        lastError = msg
        changed()
    }

    fun changed() {
        main.post { listeners.forEach { it() } }
    }
}
