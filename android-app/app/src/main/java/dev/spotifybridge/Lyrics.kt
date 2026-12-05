package dev.spotifybridge

import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.roundToInt

data class LyricLine(val t: Long, val text: String) // t = ms; düz metinde -1

/** status: synced | plain | instrumental | none | error */
data class Lyrics(val trackId: String, val status: String, val lines: List<LyricLine>) {
    /** posMs anında hangi satırın okunduğunu verir (son t <= posMs). Senkron değilse -1. */
    fun indexAt(posMs: Long): Int {
        if (status != "synced" || lines.isEmpty()) return -1
        var lo = 0
        var hi = lines.size - 1
        var ans = -1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (lines[mid].t <= posMs) {
                ans = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        return ans
    }
}

/** "[mm:ss.xx] söz" biçimini ayrıştırır. Bir satırda birden çok zaman etiketi olabilir. [offset:] desteklenmez. */
object LrcParser {
    private val timeTag = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?\]""")
    private val wordTag = Regex("""<\d{1,3}:\d{2}(?:[.:]\d{1,3})?>""")

    fun parse(lrc: String): List<LyricLine> {
        val out = ArrayList<LyricLine>()
        for (raw in lrc.lineSequence()) {
            val line = raw.trim()
            if (line.isEmpty()) continue
            val tags = timeTag.findAll(line).toList()
            if (tags.isEmpty()) continue // [ar:..], [ti:..] gibi üst bilgiler
            val text = wordTag.replace(timeTag.replace(line, ""), "").trim()
            for (m in tags) {
                val min = m.groupValues[1].toLong()
                val sec = m.groupValues[2].toLong()
                val frac = m.groupValues[3]
                val ms = if (frac.isEmpty()) 0L else frac.padEnd(3, '0').take(3).toLong()
                out.add(LyricLine((min * 60 + sec) * 1000 + ms, text))
            }
        }
        out.sortBy { it.t }
        return out
    }
}

/**
 * LRCLIB (https://lrclib.net) istemcisi. Ücretsiz, anahtar gerektirmez.
 * Sıra: 1) /api/get tam imza  2) /api/search  3) başlık temizlenerek /api/search
 * Ağ hatasında IOException fırlatır (çağıran "error" sayar); bulunamazsa status="none".
 */
object LyricsClient {
    private const val BASE = "https://lrclib.net/api"
    private const val UA = "SpotifyBridge/${Protocol.APP_VERSION} (Android local bridge)"

    fun fetch(track: TrackInfo): Lyrics {
        if (track.artist.isBlank()) return Lyrics(track.id, "none", emptyList())
        val durSec = if (track.durationMs > 0) (track.durationMs / 1000.0).roundToInt() else 0
        val artist = primaryArtist(track.artist)

        if (track.album.isNotBlank() && durSec > 0) {
            val q = "track_name=${enc(track.title)}&artist_name=${enc(track.artist)}" +
                "&album_name=${enc(track.album)}&duration=$durSec"
            val body = get("$BASE/get?$q")
            if (body != null) toLyrics(track.id, JSONObject(body))?.let { return it }
        }

        search(track.id, track.title, artist, durSec)?.let { return it }

        val cleaned = cleanTitle(track.title)
        if (cleaned.isNotBlank() && cleaned != track.title) {
            search(track.id, cleaned, artist, durSec)?.let { return it }
        }
        return Lyrics(track.id, "none", emptyList())
    }

    private fun search(id: String, title: String, artist: String, durSec: Int): Lyrics? {
        val body = get("$BASE/search?track_name=${enc(title)}&artist_name=${enc(artist)}") ?: return null
        val arr = JSONArray(body)
        var best: JSONObject? = null
        var bestDiff = Int.MAX_VALUE
        var bestSynced = false
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val hasSynced = o.str("syncedLyrics").isNotBlank()
            val hasAny = hasSynced || o.str("plainLyrics").isNotBlank() || o.optBoolean("instrumental", false)
            if (!hasAny) continue
            val diff = if (durSec > 0 && !o.isNull("duration")) {
                abs(o.optDouble("duration") - durSec).roundToInt()
            } else {
                0
            }
            if (durSec > 0 && diff > 3) continue // başka bir sürüm: senkron kayar, alma
            val better = best == null || (hasSynced && !bestSynced) || (hasSynced == bestSynced && diff < bestDiff)
            if (better) {
                best = o
                bestDiff = diff
                bestSynced = hasSynced
            }
        }
        return best?.let { toLyrics(id, it) }
    }

    private fun toLyrics(id: String, o: JSONObject): Lyrics? {
        if (o.optBoolean("instrumental", false)) return Lyrics(id, "instrumental", emptyList())
        val synced = o.str("syncedLyrics")
        if (synced.isNotBlank()) {
            val lines = LrcParser.parse(synced)
            if (lines.isNotEmpty()) return Lyrics(id, "synced", lines)
        }
        val plain = o.str("plainLyrics")
        if (plain.isNotBlank()) return Lyrics(id, "plain", plain.lines().map { LyricLine(-1L, it.trim()) })
        return null
    }

    /** 200 -> gövde, 404 -> null, diğer her şey -> IOException. */
    private fun get(url: String): String? {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 8_000
            c.readTimeout = 8_000
            c.setRequestProperty("User-Agent", UA)
            c.setRequestProperty("Accept", "application/json")
            val code = c.responseCode
            if (code == 404) return null
            if (code != 200) throw IOException("HTTP $code")
            return c.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            c.disconnect()
        }
    }

    private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")

    // org.json'da JSON null, optString'te "null" metnine dönüşür; bunu önlemek için:
    private fun JSONObject.str(name: String): String = if (isNull(name)) "" else optString(name, "")

    private fun primaryArtist(artist: String): String =
        artist.split(',', ';').first().trim().ifBlank { artist }

    /** "(feat. X)", "[Live]", " - Remastered 2011" gibi ekleri atar. Yalnızca yedek arama için. */
    private fun cleanTitle(title: String): String =
        title.replace(Regex("""\s*[\(\[].*?[\)\]]"""), "")
            .replace(Regex("""\s+-\s+.*$"""), "")
            .trim()
}

/** Şarkı başına tek sorgu: önbellek (son 30 şarkı) + aynı anda tek istek. Ağ işi ayrı thread'de. */
class LyricsRepository(private val onResult: (Lyrics) -> Unit) {
    private val executor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "bridge-lyrics").apply { isDaemon = true }
    }
    private val cache = object : LinkedHashMap<String, Lyrics>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Lyrics>?): Boolean = size > 30
    }
    private val inFlight = HashSet<String>()

    fun cached(trackId: String): Lyrics? = synchronized(this) { cache[trackId] }

    fun request(track: TrackInfo) {
        val (hit, start) = synchronized(this) {
            val h = cache[track.id]
            h to (h == null && inFlight.add(track.id))
        }
        if (hit != null) {
            onResult(hit)
            return
        }
        if (!start) return
        executor.execute {
            val result = try {
                LyricsClient.fetch(track)
            } catch (e: Exception) {
                Lyrics(track.id, "error", emptyList())
            }
            synchronized(this) {
                inFlight.remove(track.id)
                if (result.status != "error") cache[track.id] = result // hata önbelleğe girmez, sonra tekrar denenir
            }
            onResult(result)
        }
    }

    fun shutdown() {
        executor.shutdownNow()
    }
}
