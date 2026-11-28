package dev.spotifybridge

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import org.java_websocket.WebSocket

/** Foreground service: WebSocket sunucusunu ve MediaTracker'ı ayakta tutar. */
class BridgeService : Service(), MediaTracker.Listener, BridgeServer.Callbacks {

    @Volatile private var server: BridgeServer? = null
    @Volatile private var tracker: MediaTracker? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        try {
            startInForeground()
        } catch (e: Exception) {
            BridgeStatus.setError("Ön plan servisi başlatılamadı: ${e.message}")
            stopSelf()
            return START_NOT_STICKY
        }
        if (server == null) startBridge()
        return START_STICKY
    }

    override fun onDestroy() {
        tracker?.stop()
        server?.shutdown()
        tracker = null
        server = null
        BridgeStatus.running = false
        BridgeStatus.clientCount = 0
        BridgeStatus.changed()
        super.onDestroy()
    }

    private fun startBridge() {
        val s = BridgeServer(Protocol.DEFAULT_PORT, TokenStore.get(this), this)
        server = s
        s.start()
        val t = MediaTracker(applicationContext, this)
        tracker = t
        t.start()
    }

    private fun startInForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Köprü durumu", NotificationManager.IMPORTANCE_LOW)
        )
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val notification = Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("Spotify Bridge çalışıyor")
            .setContentText("127.0.0.1:${Protocol.DEFAULT_PORT}")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentIntent(open)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    // ---- MediaTracker.Listener (handler thread) ----

    override fun onTrackChanged(track: TrackInfo?, playback: PlaybackInfo) {
        BridgeStatus.trackLabel = track?.let { "${it.artist} — ${it.title}" } ?: "—"
        BridgeStatus.changed()
        server?.sendToAuthed(Msg.trackUpdate(track, playback))
    }

    override fun onPlaybackChanged(trackId: String?, playback: PlaybackInfo) {
        server?.sendToAuthed(Msg.playbackUpdate(trackId, playback))
    }

    override fun onArt(trackId: String, jpeg: ByteArray) {
        server?.sendToAuthed(Msg.art(trackId, jpeg))
    }

    // ---- BridgeServer.Callbacks (sunucu thread'leri) ----

    override fun onAuthenticated(conn: WebSocket) = sendSnapshot(conn)

    override fun onStateRequested(conn: WebSocket) = sendSnapshot(conn)

    override fun onCommand(conn: WebSocket, id: String, action: String, positionMs: Long?) {
        val t = tracker
        if (t == null) {
            server?.safeSend(conn, Msg.commandAck(id, "bridge_not_ready"))
            return
        }
        t.execute(action, positionMs) { err -> server?.safeSend(conn, Msg.commandAck(id, err)) }
    }

    private fun sendSnapshot(conn: WebSocket) {
        val t = tracker
        if (t == null) {
            server?.safeSend(conn, Msg.error("bridge_not_ready", "Medya izleyici hazır değil"))
            return
        }
        t.snapshot { track, playback, art ->
            val s = server ?: return@snapshot
            s.safeSend(conn, Msg.state(track, playback))
            if (track != null && art != null) s.safeSend(conn, Msg.art(track.id, art))
        }
    }

    companion object {
        private const val CHANNEL_ID = "bridge"
        private const val NOTIF_ID = 1
    }
}
