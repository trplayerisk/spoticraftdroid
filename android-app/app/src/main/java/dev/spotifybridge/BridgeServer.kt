package dev.spotifybridge

import android.util.Log
import org.java_websocket.WebSocket
import org.java_websocket.framing.CloseFrame
import org.java_websocket.handshake.ClientHandshake
import org.java_websocket.server.WebSocketServer
import org.json.JSONException
import org.json.JSONObject
import java.net.InetAddress
import java.net.InetSocketAddress
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit

/**
 * Yalnızca 127.0.0.1'e bağlanan WebSocket sunucusu.
 * Güvenlik: (1) loopback dışına açık değil, (2) tarayıcı kökenli (Origin başlıklı) bağlantılar reddedilir,
 * (3) ilk mesaj geçerli token'lı "hello" olmak zorunda, yoksa 5 sn sonra kapatılır.
 */
class BridgeServer(
    port: Int,
    private val token: String,
    private val callbacks: Callbacks,
) : WebSocketServer(InetSocketAddress(InetAddress.getByAddress(byteArrayOf(127, 0, 0, 1)), port)) {

    interface Callbacks {
        fun onAuthenticated(conn: WebSocket)
        fun onStateRequested(conn: WebSocket)
        fun onCommand(conn: WebSocket, id: String, action: String, positionMs: Long?)
    }

    private val authed: MutableSet<WebSocket> = ConcurrentHashMap.newKeySet<WebSocket>()
    private val authTimer: ScheduledExecutorService =
        Executors.newSingleThreadScheduledExecutor { r -> Thread(r, "bridge-auth").apply { isDaemon = true } }

    init {
        setReuseAddr(true)
    }

    override fun onStart() {
        setConnectionLostTimeout(30)
        BridgeStatus.running = true
        BridgeStatus.changed()
    }

    override fun onOpen(conn: WebSocket, handshake: ClientHandshake) {
        if (handshake.hasFieldValue("Origin")) {
            conn.close(CloseFrame.POLICY_VALIDATION, "origin_not_allowed")
            return
        }
        authTimer.schedule(
            Runnable {
                if (conn !in authed && conn.isOpen) conn.close(CloseFrame.POLICY_VALIDATION, "auth_timeout")
            },
            Protocol.AUTH_TIMEOUT_SECONDS,
            TimeUnit.SECONDS,
        )
    }

    override fun onClose(conn: WebSocket, code: Int, reason: String?, remote: Boolean) {
        authed.remove(conn)
        BridgeStatus.clientCount = authed.size
        BridgeStatus.changed()
    }

    override fun onMessage(conn: WebSocket, message: String) {
        val json = try {
            JSONObject(message)
        } catch (e: JSONException) {
            safeSend(conn, Msg.error("bad_json", "Geçersiz JSON"))
            return
        }
        val type = json.optString("type")

        if (conn !in authed) {
            handleHello(conn, json, type)
            return
        }

        when (type) {
            Protocol.T_COMMAND -> {
                val id = json.optString("id")
                val action = json.optString("action")
                val pos = if (json.has("positionMs")) json.optLong("positionMs", -1L) else null
                callbacks.onCommand(conn, id, action, pos)
            }
            Protocol.T_REQUEST_STATE -> callbacks.onStateRequested(conn)
            Protocol.T_PING -> safeSend(conn, Msg.pong(json.optLong("t", 0L)))
            else -> safeSend(conn, Msg.error("unknown_type", "Bilinmeyen mesaj: $type"))
        }
    }

    override fun onError(conn: WebSocket?, ex: Exception) {
        Log.e(TAG, "websocket hatası", ex)
        if (conn == null) { // sunucunun kendisi (ör. port dolu)
            BridgeStatus.running = false
            BridgeStatus.lastError = "Sunucu hatası: ${ex.message}"
            BridgeStatus.changed()
        }
    }

    private fun handleHello(conn: WebSocket, json: JSONObject, type: String) {
        if (type != Protocol.T_HELLO) return reject(conn, "unauthorized")
        if (json.optInt("v", 0) != Protocol.VERSION) return reject(conn, "unsupported_version")
        val given = json.optString("token").toByteArray(Charsets.UTF_8)
        if (!MessageDigest.isEqual(given, token.toByteArray(Charsets.UTF_8))) return reject(conn, "bad_token")

        authed.add(conn)
        BridgeStatus.clientCount = authed.size
        BridgeStatus.changed()
        safeSend(conn, Msg.helloOk())
        callbacks.onAuthenticated(conn)
    }

    private fun reject(conn: WebSocket, code: String) {
        safeSend(conn, Msg.error(code, code))
        conn.close(CloseFrame.POLICY_VALIDATION, code)
    }

    fun safeSend(conn: WebSocket, text: String) {
        try {
            if (conn.isOpen) conn.send(text)
        } catch (e: Exception) {
            Log.w(TAG, "gönderilemedi: ${e.message}")
        }
    }

    fun sendToAuthed(text: String) {
        for (c in authed) safeSend(c, text)
    }

    fun shutdown() {
        authTimer.shutdownNow()
        Thread {
            try {
                stop(500)
            } catch (e: Exception) {
                // yoksay
            }
        }.start()
    }

    companion object {
        private const val TAG = "BridgeServer"
    }
}
