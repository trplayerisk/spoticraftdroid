package dev.spotifybridge.mod;

/**
 * LRCLIB satır düzeyinde zaman verir; kelime zamanını satır süresine karakter sayısıyla orantılı dağıtırız.
 * Kelimeler satır süresinin ilk %88'inde sırayla başlar (satır bitmeden son kelime görünsün).
 */
final class LyricTiming {
    private static final double FILL = 0.88;

    private LyricTiming() {}

    /** Bir satırın kelimelere dağıtılan süresi: çok uzun boşluklarda 7 sn ile sınırlı. */
    static long span(long start, long end) {
        return Math.max(700L, Math.min(end - start, 7000L));
    }

    static int totalChars(String[] words) {
        int total = 0;
        for (String w : words) total += w.length() + 1;
        return Math.max(1, total);
    }

    /** Verilen konumda "okunan" kelimenin indeksi. */
    static int wordIndex(String[] words, long start, long end, long pos) {
        double rel = (pos - start) / (double) span(start, end);
        int total = totalChars(words);
        int[] cum = new int[words.length];
        int acc = 0;
        for (int k = 0; k < words.length; k++) {
            cum[k] = acc;
            acc += words[k].length() + 1;
        }
        for (int k = words.length - 1; k >= 0; k--) {
            if (rel >= FILL * cum[k] / total) return k;
        }
        return 0;
    }

    static long wordStart(long start, long end, int cumChars, int totalChars) {
        return start + (long) (span(start, end) * FILL * cumChars / totalChars);
    }
}
