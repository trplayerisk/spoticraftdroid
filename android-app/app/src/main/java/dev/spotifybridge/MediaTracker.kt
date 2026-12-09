package dev.spotifybridge

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import java.io.ByteArrayOutputStream
import kotlin.math.abs

/**
 * Spotify'ın Android MediaSession'ını dinler (Spotify hesabı/anahtarı gerekmez; Free'de de çalışır).
 * Tüm durum tek bir HandlerThread üzerinde değişir; dışarıya listener ile bildirilir.
 */
class MediaTracker(
    private val context: Context,
    private val listener: Listener,
) {
    interface Listener {
        fun onTrackChanged(track: TrackInfo?, playback: PlaybackInfo)
        fun onPlaybackChanged(trackId: String?, playback: PlaybackInfo)
        fun onArt(trackId: String, png: ByteArray, accent: Int)
    }

    private val thread = HandlerThread("bridge-media").apply { start() }
    private val handler = Handler(thread.looper)
    private val component = ComponentName(context, MediaListenerService::class.java)

    private var manager: MediaSessionManager? = null
    private var controller: MediaController? = null
    private var stopped = false
    private var lastTrack: TrackInfo? = null
    private var lastPlayback: PlaybackInfo? = null
    private var artTrackId: String? = null
    private var artPng: ByteArray? = null
    private var artAccent: Int = 0x8A5CF6

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { list ->
        attach(list.orEmpty())
    }

    private val callback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) {
            publish()
        }

        override fun onPlaybackStateChanged(state: PlaybackState?) {
            publish()
        }

        override fun onSessionDestroyed() {
            controller = null
            publish()
        }
    }

    fun start() {
        handler.post { tryRegister() }
    }

    fun stop() {
        handler.post {
            stopped = true
            handler.removeCallbacksAndMessages(null)
            try {
                manager?.removeOnActiveSessionsChangedListener(sessionsListener)
            } catch (e: Exception) {
                // yoksay
            }
            controller?.unregisterCallback(callback)
            controller = null
            thread.quitSafely()
        }
    }

    /** O anki durumun taze bir görüntüsünü ister (yeni bağlanan istemci için). */
    fun snapshot(cb: (TrackInfo?, PlaybackInfo, ByteArray?, Int) -> Unit) {
        handler.post {
            val c = controller
            val track = readTrack(c?.metadata)
            val playback = readPlayback(c?.playbackState)
            val art = if (track != null && track.id == artTrackId) artPng else null
            cb(track, playback, art, artAccent)
        }
    }

    /** Geri dönen değer "komut Spotify'a iletildi" demektir, "Spotify uyguladı" demek değildir. */
    fun execute(action: String, positionMs: Long?, done: (String?) -> Unit) {
        handler.post {
            val c = controller
            if (c == null) {
                done("no_session")
                return@post
            }
            val tc = c.transportControls
            val err: String? = try {
                when (action) {
                    "play" -> { tc.play(); null }
                    "pause" -> { tc.pause(); null }
                    "toggle" -> { if (lastPlayback?.state == "playing") tc.pause() else tc.play(); null }
                    "next" -> { tc.skipToNext(); null }
                    "previous" -> { tc.skipToPrevious(); null }
                    "seek" -> if (positionMs == null || positionMs < 0) "bad_args" else { tc.seekTo(positionMs); null }
                    else -> "unknown_action"
                }
            } catch (e: Exception) {
                "command_failed"
            }
            done(err)
        }
    }

    // ---- aşağısı yalnızca handler thread'inde çalışır ----

    private fun tryRegister() {
        if (stopped) return
        val m = manager ?: context.getSystemService(MediaSessionManager::class.java).also { manager = it }
        try {
            m.addOnActiveSessionsChangedListener(sessionsListener, component, handler)
            BridgeStatus.setError(null)
            attach(m.getActiveSessions(component))
        } catch (e: SecurityException) {
            BridgeStatus.setError("Bildirim erişimi verilmemiş (5 sn'de bir yeniden denenir)")
            handler.postDelayed({ tryRegister() }, 5_000)
        }
    }

    private fun attach(controllers: List<MediaController>) {
        val spotify = controllers.firstOrNull { it.packageName == Protocol.SPOTIFY_PACKAGE }
        if (spotify?.sessionToken != controller?.sessionToken) {
            controller?.unregisterCallback(callback)
            controller = spotify
            spotify?.registerCallback(callback, handler)
        }
        publish()
    }

    private fun publish() {
        val c = controller
        val md = c?.metadata
        val track = readTrack(md)
        val playback = readPlayback(c?.playbackState)

        if (track != lastTrack) {
            lastTrack = track
            lastPlayback = playback
            listener.onTrackChanged(track, playback)
        } else if (playbackChanged(lastPlayback, playback)) {
            lastPlayback = playback
            listener.onPlaybackChanged(track?.id, playback)
        }

        if (track != null && md != null && artTrackId != track.id) loadArt(md, track.id)
    }

    private fun readTrack(md: MediaMetadata?): TrackInfo? {
        if (md == null) return null
        val title = md.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty()
        if (title.isBlank()) return null
        val artist = md.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: md.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST).orEmpty()
        val album = md.getString(MediaMetadata.METADATA_KEY_ALBUM).orEmpty()
        val duration = md.getLong(MediaMetadata.METADATA_KEY_DURATION).coerceAtLeast(0L)
        val id = md.getString(MediaMetadata.METADATA_KEY_MEDIA_ID) ?: "$title|$artist|$album"
        return TrackInfo(id, title, artist, album, duration)
    }

    private fun readPlayback(ps: PlaybackState?): PlaybackInfo {
        val now = System.currentTimeMillis()
        if (ps == null) return PlaybackInfo("none", -1L, now, 0f, false, false, false)

        val state = when (ps.state) {
            PlaybackState.STATE_PLAYING,
            PlaybackState.STATE_FAST_FORWARDING,
            PlaybackState.STATE_REWINDING -> "playing"
            PlaybackState.STATE_PAUSED -> "paused"
            PlaybackState.STATE_BUFFERING,
            PlaybackState.STATE_CONNECTING,
            PlaybackState.STATE_SKIPPING_TO_NEXT,
            PlaybackState.STATE_SKIPPING_TO_PREVIOUS,
            PlaybackState.STATE_SKIPPING_TO_QUEUE_ITEM -> "buffering"
            PlaybackState.STATE_ERROR -> "error"
            else -> "stopped"
        }
        val speed = if (state == "playing") ps.playbackSpeed else 0f
        val position = when {
            ps.position < 0 -> -1L
            state == "playing" ->
                (ps.position + ((SystemClock.elapsedRealtime() - ps.lastPositionUpdateTime) * speed).toLong())
                    .coerceAtLeast(0L)
            else -> ps.position
        }
        val actions = ps.actions
        return PlaybackInfo(
            state = state,
            positionMs = position,
            timestampMs = now,
            speed = speed,
            canSeek = (actions and PlaybackState.ACTION_SEEK_TO) != 0L,
            canNext = (actions and PlaybackState.ACTION_SKIP_TO_NEXT) != 0L,
            canPrevious = (actions and PlaybackState.ACTION_SKIP_TO_PREVIOUS) != 0L,
        )
    }

    private fun playbackChanged(old: PlaybackInfo?, new: PlaybackInfo): Boolean {
        if (old == null) return true
        if (old.state != new.state || old.speed != new.speed ||
            old.canSeek != new.canSeek || old.canNext != new.canNext || old.canPrevious != new.canPrevious
        ) return true
        if ((old.positionMs < 0) != (new.positionMs < 0)) return true
        if (new.positionMs < 0) return false
        val predicted = old.positionMs + ((new.timestampMs - old.timestampMs) * old.speed).toLong()
        return abs(predicted - new.positionMs) > 500
    }

    private fun loadArt(md: MediaMetadata, trackId: String) {
        val bmp = md.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: md.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: md.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
            ?: return
        val png = encodePng(bmp) ?: return
        val accent = accentOf(bmp)
        artTrackId = trackId
        artPng = png
        artAccent = accent
        listener.onArt(trackId, png, accent)
    }

    /** Mod PNG'yi her sürümde güvenle okur; 256 px albüm kapağı için yeterli ve küçük. */
    private fun encodePng(src: Bitmap): ByteArray? = try {
        val maxSide = 256
        val longest = maxOf(src.width, src.height)
        val bmp = if (longest > maxSide) {
            val s = maxSide.toFloat() / longest
            Bitmap.createScaledBitmap(
                src,
                (src.width * s).toInt().coerceAtLeast(1),
                (src.height * s).toInt().coerceAtLeast(1),
                true,
            )
        } else {
            src
        }
        ByteArrayOutputStream().use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
            out.toByteArray()
        }
    } catch (e: Exception) {
        null
    }

    /** Doygun ve parlak pikselleri öne çıkaran ağırlıklı ortalama; moda vurgu rengi (0xRRGGBB). */
    private fun accentOf(src: Bitmap): Int = try {
        val n = 24
        val small = Bitmap.createScaledBitmap(src, n, n, true)
        var r = 0.0
        var g = 0.0
        var b = 0.0
        var wsum = 0.0
        for (y in 0 until n) {
            for (x in 0 until n) {
                val c = small.getPixel(x, y)
                val cr = Color.red(c)
                val cg = Color.green(c)
                val cb = Color.blue(c)
                val mx = maxOf(cr, cg, cb)
                val mn = minOf(cr, cg, cb)
                val sat = if (mx == 0) 0.0 else (mx - mn) / mx.toDouble()
                val w = sat * sat * (mx / 255.0) + 0.02
                r += cr * w
                g += cg * w
                b += cb * w
                wsum += w
            }
        }
        var rr = (r / wsum).toInt()
        var gg = (g / wsum).toInt()
        var bb = (b / wsum).toInt()
        // Koyu kapaklarda da okunur olsun: en parlak kanalı 230'a çek.
        val top = maxOf(rr, gg, bb).coerceAtLeast(1)
        val k = 230.0 / top
        rr = minOf(255, (rr * k).toInt())
        gg = minOf(255, (gg * k).toInt())
        bb = minOf(255, (bb * k).toInt())
        (rr shl 16) or (gg shl 8) or bb
    } catch (e: Exception) {
        0x8A5CF6
    }
}
