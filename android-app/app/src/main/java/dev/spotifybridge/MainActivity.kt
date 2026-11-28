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
import android.os.PowerManager
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var tokenView: TextView
    private val onChange: () -> Unit = { refresh() }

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
        root.addView(status)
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
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    override fun onStop() {
        BridgeStatus.removeListener(onChange)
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
}
