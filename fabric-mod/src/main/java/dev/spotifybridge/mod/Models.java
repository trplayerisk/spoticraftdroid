package dev.spotifybridge.mod;

import java.util.List;

/** Köprüden gelen verinin değişmez (immutable) modelleri. Şema: protocol/PROTOCOL.md */
public final class Models {
    private Models() {}

    public record Track(String id, String title, String artist, String album, long durationMs) {}

    public record Playback(String state, long positionMs, long timestampMs, double speed,
                           boolean canSeek, boolean canNext, boolean canPrevious) {
        public static final Playback NONE = new Playback("none", -1L, 0L, 0.0, false, false, false);

        public boolean playing() {
            return "playing".equals(state);
        }

        /** Şu anki konum (ms): positionMs + (şimdi - timestampMs) * speed. Bilinmiyorsa -1. */
        public long positionNow(long nowMs) {
            if (positionMs < 0) return -1L;
            return Math.max(0L, positionMs + (long) ((nowMs - timestampMs) * speed));
        }
    }

    public record Line(long t, String text) {}

    public record Lyrics(String trackId, String status, List<Line> lines) {
        public boolean synced() {
            return "synced".equals(status) && !lines.isEmpty();
        }

        /** posMs anında okunan satırın indeksi (t <= posMs olan son satır); yoksa -1. */
        public int indexAt(long posMs) {
            int lo = 0;
            int hi = lines.size() - 1;
            int ans = -1;
            while (lo <= hi) {
                int mid = (lo + hi) >>> 1;
                if (lines.get(mid).t() <= posMs) {
                    ans = mid;
                    lo = mid + 1;
                } else {
                    hi = mid - 1;
                }
            }
            return ans;
        }

        /** Satırın bitişi: sonraki satırın başlangıcı; son satırsa 5 sn sonrası (şarkı süresini aşmaz). */
        public long endOf(int i, long durationMs) {
            if (i + 1 < lines.size()) return lines.get(i + 1).t();
            long e = lines.get(i).t() + 5000L;
            return durationMs > 0 ? Math.min(e, durationMs) : e;
        }
    }
}
