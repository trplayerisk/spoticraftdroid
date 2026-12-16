package dev.spotifybridge

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.util.Locale

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var tokenView: TextView
    private lateinit var live: TextView
    private val onChange: () -> Unit = { refresh() }
    private val ui = Handler(Looper.getMainLooper())
    private val ticker = object : Runnable {
        override fun run() {
            tick()
            ui.postDelayed(this, 300)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = (16 * resources.displayMetrics.density).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }
        status = TextView(this).apply { textSize = 16f }
        tokenView = TextView(this).apply {
            textSize = 14f
            setTextIsSelectable(true)
        }
        live = TextView(this).apply {
            textSize = 15f
            setPadding(0, pad / 2, 0, pad / 2)
        }
        root.addView(status)
        root.addView(live)
        root.addView(tokenView)

        fun button(label: String, onClick: () -> Unit) {
            root.addView(Button(this).apply {
                text = label
                setOnClickListener { onClick() }
            })
        }

        button("1) Bildirim erişimini aç") {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
        button("2) Pil kısıtlamasını kaldır") {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
        button("3) Köprüyü başlat") { startBridge() }
        button("Köprüyü durdur") { stopService(Intent(this, BridgeService::class.java)) }
        button("Token'ı kopyala") {
            getSystemService(ClipboardManager::class.java)
                .setPrimaryClip(ClipData.newPlainText("token", TokenStore.get(this)))
            Toast.makeText(this, "Token kopyalandı", Toast.LENGTH_SHORT).show()
        }
        button("Token'ı yenile") {
            TokenStore.regenerate(this)
            refresh()
        }
        button("Uygulama ayarları (Otomatik başlatma / Kısıtlı ayarlar)") {
            startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
            )
        }

        setContentView(ScrollView(this).apply { addView(root) })
    }

    override fun onStart() {
        super.onStart()
        BridgeStatus.addListener(onChange)
        refresh()
        ui.post(ticker)
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    override fun onStop() {
        BridgeStatus.removeListener(onChange)
        ui.removeCallbacks(ticker)
        super.onStop()
    }

    private fun startBridge() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        startForegroundService(Intent(this, BridgeService::class.java))
    }

    private fun refresh() {
        val listenerOk = getSystemService(NotificationManager::class.java)
            .isNotificationListenerAccessGranted(ComponentName(this, MediaListenerService::class.java))
        val batteryOk = getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)

        status.text = buildString {
            appendLine("Bildirim erişimi: " + if (listenerOk) "✔" else "✘ (gerekli)")
            appendLine("Pil kısıtlaması kaldırıldı: " + if (batteryOk) "✔" else "✘ (önerilir)")
            appendLine("Köprü: " + if (BridgeStatus.running) "çalışıyor, 127.0.0.1:${Protocol.DEFAULT_PORT}" else "durdu")
            appendLine("Bağlı istemci: ${BridgeStatus.clientCount}")
            appendLine("Şarkı: ${BridgeStatus.trackLabel}")
            BridgeStatus.lastError?.let { appendLine("Hata: $it") }
        }
        tokenView.text = "Token:\n" + TokenStore.get(this)
    }

    /** Canlı kısım: süre/konum ve o an okunan söz satırı (modun göreceğiyle aynı hesap). */
    private fun tick() {
        val t = BridgeStatus.track
        val p = BridgeStatus.playback
        if (t == null || p == null || p.state == "none") {
            live.text = "Çalan şarkı yok"
            return
        }
        val now = System.currentTimeMillis()
        val raw = if (p.positionMs < 0) -1L else p.positionMs + ((now - p.timestampMs) * p.speed).toLong()
        val pos = if (raw < 0) -1L else if (t.durationMs > 0) raw.coerceIn(0L, t.durationMs) else raw

        val l = BridgeStatus.lyrics
        val lyricText = when {
            l == null -> "aranıyor…"
            l.status == "synced" -> {
                val i = l.indexAt(pos)
                "senkron (${l.lines.size} satır)\n" + if (i >= 0) l.lines[i].text.ifBlank { "♪" } else "—"
            }
            l.status == "plain" -> "yalnızca düz metin var (senkron yok)"
            l.status == "instrumental" -> "enstrümantal"
            l.status == "none" -> "bulunamadı"
            else -> "alınamadı (internet?)"
        }
        live.text = "${t.title}\n${t.artist} · ${t.album}\n" +
            "${fmt(pos)} / ${fmt(t.durationMs)}  (${p.state})\nSöz: $lyricText"
    }

    private fun fmt(ms: Long): String {
        if (ms < 0) return "?:??"
        val s = ms / 1000
        return String.format(Locale.US, "%d:%02d", s / 60, s % 60)
    }
}
