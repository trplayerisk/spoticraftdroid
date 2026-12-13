package dev.spotifybridge.mod;

/** Gökyüzü rengi ve arka plan parlaklığı hesapları (saf Java, test edilebilir). */
public final class SkyMath {
    private SkyMath() {}

    /** Ayarlara göre yeni gökyüzü rengi; kapalıysa veya Overworld değilse aynı renk. */
    public static int tint(int origRgb, Visual v, boolean overworld) {
        if (!v.sky || !overworld || v.skyStrength <= 0) return origRgb & 0xFFFFFF;
        float dayT = Colors.smoothstep(0.15f, 0.55f, (float) Colors.luminance(origRgb));
        int day = Colors.parseHex(v.skyDay, 0x6FB7FF);
        int night = Colors.parseHex(v.skyNight, 0x0B1030);
        int target = v.skyAuto ? Colors.mix(night, day, dayT) : day;
        return Colors.mix(origRgb & 0xFFFFFF, target, v.skyStrength / 100.0);
    }

    /**
     * 0 (karanlık) .. 1 (aydınlık). Görünen gökyüzü renginin parlaklığı, oyuncunun bulunduğu yerdeki
     * gök ışığıyla çarpılır: mağarada, Nether'da ve End'de arka plan karanlık sayılır.
     */
    public static float brightness(int shownRgb, int skyLight, boolean overworld) {
        float norm = Colors.smoothstep(0.15f, 0.55f, (float) Colors.luminance(shownRgb));
        float light = overworld ? Colors.smoothstep(3f, 11f, skyLight) : 0f;
        return norm * light;
    }

    /** Üstel yumuşatma (zaman sabiti 0.7 sn); kare hızından bağımsız. */
    public static float smooth(float current, float target, double dtSec) {
        double k = 1.0 - Math.exp(-Math.max(0.0, dtSec) / 0.7);
        return (float) (current + (target - current) * k);
    }
}
