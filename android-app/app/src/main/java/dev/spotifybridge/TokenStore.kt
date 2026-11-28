package dev.spotifybridge

import android.content.Context
import android.util.Base64
import java.security.SecureRandom

/** Eşleştirme token'ı: uygulamaya özel SharedPreferences'ta tutulur, moda bir kez elle girilir. */
object TokenStore {
    private const val PREFS = "bridge"
    private const val KEY = "token"

    fun get(ctx: Context): String {
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return prefs.getString(KEY, null) ?: regenerate(ctx)
    }

    fun regenerate(ctx: Context): String {
        val bytes = ByteArray(24)
        SecureRandom().nextBytes(bytes)
        val token = Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, token).commit()
        return token
    }
}
