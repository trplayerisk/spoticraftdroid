package dev.spotifybridge.mod;

/** Ağ thread'inin yazdığı, render thread'inin okuduğu anlık durum. */
public final class BridgeState {
    private BridgeState() {}

    public static volatile Models.Track track;
    public static volatile Models.Playback playback = Models.Playback.NONE;
    public static volatile Models.Lyrics lyrics;
    /** Albüm kapağından hesaplanan vurgu rengi (RGB). */
    public static volatile int accent = 0x8A5CF6;
    public static volatile boolean connected;
    public static volatile String status = "bağlı değil";

    public static long positionMs() {
        return playback.positionNow(System.currentTimeMillis());
    }

    /** Sözler için konum: gerçek konum + kullanıcının ayarladığı kaydırma. */
    public static long lyricPositionMs() {
        long p = positionMs();
        return p < 0 ? -1L : p + Config.get().offsetMs;
    }
}
