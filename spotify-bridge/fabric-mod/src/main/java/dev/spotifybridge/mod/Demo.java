package dev.spotifybridge.mod;

import java.util.ArrayList;
import java.util.List;

/**
 * Demo / önizleme verisi. Gerçek bağlantı verisine (BridgeState.real*) HİÇ dokunmaz:
 * gösterim katmanı demo aktifken bu sınıftan okur, kapanınca gerçek veriye döner.
 */
public final class Demo {
    public static final long DURATION_MS = 36_000L;
    private static final long STEP_MS = 3_000L;

    private static volatile long until;
    private static volatile long startMs;
    private static volatile Models.Lyrics lyrics;
    private static final Models.Track TRACK =
        new Models.Track("demo", "Demo", "Demo", "Demo", DURATION_MS);

    private Demo() {}

    public static boolean active() {
        long u = until;
        if (u == 0L) return false;
        if (u != Long.MAX_VALUE && System.currentTimeMillis() > u) {
            until = 0L;
            return false;
        }
        return true;
    }

    /** forMs <= 0: kapatılana kadar. */
    public static void start(long forMs) {
        List<Models.Line> lines = new ArrayList<>();
        for (int i = 0; i < 12; i++) lines.add(new Models.Line(i * STEP_MS, Lang.t("demo." + i)));
        lyrics = new Models.Lyrics("demo", "synced", lines);
        long now = System.currentTimeMillis();
        startMs = now;
        until = forMs <= 0 ? Long.MAX_VALUE : now + forMs;
    }

    /** Süresiz demo açıksa sınırlı süreye çevirir (menü kapanınca birkaç sn daha göster). */
    public static void limit(long ms) {
        if (until == Long.MAX_VALUE) until = System.currentTimeMillis() + ms;
    }

    public static void stop() {
        until = 0L;
    }

    public static Models.Track track() {
        return TRACK;
    }

    public static Models.Lyrics lyrics() {
        return lyrics;
    }

    public static Models.Playback playback() {
        return new Models.Playback("playing", positionMs(), System.currentTimeMillis(), 1.0, false, false, false);
    }

    public static long positionMs() {
        return Math.max(0L, (System.currentTimeMillis() - startMs) % DURATION_MS);
    }
}
