package dev.spotifybridge.mod;

/**
 * Ağ thread'inin yazdığı, render thread'inin okuduğu anlık durum.
 * real* alanları yalnızca gerçek bağlantı yazar. Gösterim katmanı track()/lyrics()/... ile okur:
 * demo aktifken demo verisi döner, gerçek veriye dokunulmaz.
 */
public final class BridgeState {
    private BridgeState() {}

    public static volatile Models.Track realTrack;
    public static volatile Models.Playback realPlayback = Models.Playback.NONE;
    public static volatile Models.Lyrics realLyrics;
    /** Albüm kapağından hesaplanan vurgu rengi (0xRRGGBB). */
    public static volatile int realAccent = 0x8A5CF6;
    public static volatile boolean connected;
    public static volatile String testResult = "";

    private static volatile String statusKey = "st.off";
    private static volatile String statusArg = "";

    public static void status(String key) {
        status(key, "");
    }

    public static void status(String key, String arg) {
        statusKey = key;
        statusArg = arg == null ? "" : arg;
    }

    public static String statusText() {
        String s = Lang.t(statusKey);
        return statusArg.isEmpty() ? s : s + ": " + statusArg;
    }

    // ---- gösterim için okuma ----

    public static boolean live() {
        return Demo.active() || connected;
    }

    public static Models.Track track() {
        return Demo.active() ? Demo.track() : realTrack;
    }

    public static Models.Lyrics lyrics() {
        return Demo.active() ? Demo.lyrics() : realLyrics;
    }

    public static Models.Playback playback() {
        return Demo.active() ? Demo.playback() : realPlayback;
    }

    public static int accent() {
        return realAccent;
    }

    public static boolean artReady() {
        return !Demo.active() && ArtTexture.ready;
    }

    public static long positionMs() {
        if (Demo.active()) return Demo.positionMs();
        return realPlayback.positionNow(System.currentTimeMillis());
    }

    /** Sözler için konum: gerçek konum + kullanıcının ayarladığı kaydırma. */
    public static long lyricPositionMs() {
        long p = positionMs();
        return p < 0 ? -1L : p + Config.get().offsetMs;
    }

    /** Söz durumunun metin anahtarı (HUD ve menüde gösterilir). */
    public static String syncKey() {
        Models.Track t = track();
        if (t == null) return "";
        Models.Lyrics l = lyrics();
        if (l == null || !l.trackId().equals(t.id())) return "sync.search";
        return switch (l.status()) {
            case "synced" -> "sync.synced";
            case "plain" -> "sync.plain";
            case "instrumental" -> "sync.instr";
            case "none" -> "sync.none";
            default -> "sync.error";
        };
    }
}
