package dev.spotifybridge.mod;

/**
 * Yazı / glow / kenarlık / arka plan renklerinin tek hesaplama yeri.
 * Dünyadaki sözler ve (Bölüm 2B'deki) menü önizlemesi AYNI fonksiyonları kullanır.
 */
public final class TextColors {
    private TextColors() {}

    /**
     * @param bright arka plan parlaklığı 0 (karanlık) .. 1 (aydınlık); yalnızca otomatik modda kullanılır
     * @param hue    RGB modunda kelimeler arası renk farkı
     */
    public static int text(Visual v, float bright, long nowMs, float hue) {
        return switch (v.colorMode) {
            case "rgb" -> Colors.hsv((float) ((nowMs / 1000.0 * v.rgbSpeed * 0.2 + hue) % 1.0), 0.65f, 1f);
            case "auto" -> {
                // aydınlık arka planda koyu, karanlıkta açık yazı; geçiş yumuşak
                float t = Colors.smoothstep(0.35f, 0.65f, bright);
                yield Colors.mix(Colors.parseHex(v.autoLight, 0xFFFFFF), Colors.parseHex(v.autoDark, 0x14141C), t);
            }
            default -> Colors.parseHex(v.textColor, 0xFFFFFF);
        };
    }

    public static int glow(Visual v, int textRgb, int accent) {
        return switch (v.glowColorMode) {
            case "text" -> textRgb;
            case "manual" -> Colors.parseHex(v.glowColor, 0x8A5CF6);
            default -> accent;
        };
    }

    public static float glowAlpha(Visual v) {
        return 0.10f + 0.45f * v.glowIntensity / 100f;
    }

    public static int border(Visual v, int textRgb) {
        return v.borderColor.equals("auto") ? Colors.contrast(textRgb) : Colors.parseHex(v.borderColor, 0x000000);
    }

    public static int backdrop(Visual v, int accent) {
        return switch (v.backdrop) {
            case "light" -> 0xFFFFFF;
            case "accent" -> accent;
            default -> 0x000000;
        };
    }
}
