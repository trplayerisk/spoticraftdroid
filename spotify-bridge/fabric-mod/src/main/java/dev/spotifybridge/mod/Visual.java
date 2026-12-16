package dev.spotifybridge.mod;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Görünümle ilgili bütün ayarlar. Profiller bu sınıfın kopyasıdır. */
public final class Visual {
    // yerleşim ve konum
    public String hud = "both";
    public boolean worldLyrics = true;
    public String layout = "auto";
    public double distance = 9.0;
    public int spread = 62;
    public int heightDeg = 16;
    public double spacing = 1.0;

    // yazı
    public String font = "mixed";
    public String weight = "auto";
    public double scale = 1.0;
    public int opacity = 100;
    public boolean uppercase = true;
    public double animSpeed = 1.0;
    public boolean animPop = true;
    public boolean animFloat = true;

    // renk
    /** auto: arka plan parlaklığına göre açık/koyu, manual: textColor, rgb: gökkuşağı. */
    public String colorMode = "auto";
    public String textColor = "FFFFFF";
    /** Otomatik modda karanlık arka planda kullanılan renk. */
    public String autoLight = "FFFFFF";
    /** Otomatik modda aydınlık arka planda kullanılan renk. */
    public String autoDark = "14141C";
    public double rgbSpeed = 1.0;

    // efektler
    public boolean seeThrough = true;
    public boolean glow = false;
    public int glowIntensity = 50;
    public double glowSize = 1.6;
    public String glowColorMode = "accent";
    public String glowColor = "8A5CF6";
    public String glowQuality = "low";
    public boolean border = false;
    public double borderWidth = 1.0;
    public String borderColor = "auto";
    public String backdrop = "off";
    public int backdropOpacity = 40;

    // gökyüzü
    public boolean sky = false;
    public int skyStrength = 60;
    /** true: gündüz/gece renkleri arasında yumuşak geçiş; false: hep skyDay. */
    public boolean skyAuto = true;
    public String skyDay = "6FB7FF";
    public String skyNight = "0B1030";

    // performans
    public int maxWords = 40;
    public boolean lowPower = false;

    /** Metin değerli ayarların izinli değerleri. */
    public static final Map<String, List<String>> CHOICES = Map.of(
        "hud", List.of("off", "card", "pill", "both"),
        "layout", List.of("auto", "scatter", "stack"),
        "weight", List.of("auto", "normal", "bold"),
        "colorMode", List.of("auto", "manual", "rgb"),
        "glowColorMode", List.of("accent", "text", "manual"),
        "glowQuality", List.of("low", "high"),
        "backdrop", List.of("off", "dark", "light", "accent")
    );

    /** Onaltılık renk alan ayarlar (borderColor ayrıca "auto" olabilir). */
    public static final Set<String> HEX_KEYS = Set.of("textColor", "glowColor", "borderColor", "autoLight", "autoDark", "skyDay", "skyNight");

    /** Değişince kelime yerleşimini yeniden planlamayı gerektiren ayarlar. */
    public static final Set<String> LAYOUT_KEYS = Set.of(
        "worldLyrics", "layout", "distance", "spread", "heightDeg", "spacing",
        "font", "weight", "scale", "uppercase", "maxWords");

    public Visual copy() {
        Visual c = new Visual();
        try {
            for (Field f : Visual.class.getFields()) {
                if (Modifier.isStatic(f.getModifiers())) continue;
                f.set(c, f.get(this));
            }
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
        return c;
    }

    /** Aralık dışı veya geçersiz değerleri düzeltir (bozuk config dosyasına karşı). */
    public Visual clamp() {
        Visual d = new Visual();
        for (Map.Entry<String, List<String>> e : CHOICES.entrySet()) {
            try {
                Field f = Visual.class.getField(e.getKey());
                String cur = (String) f.get(this);
                if (cur == null || !e.getValue().contains(cur)) f.set(this, f.get(d));
            } catch (ReflectiveOperationException ex) {
                throw new IllegalStateException(ex);
            }
        }
        if (font == null || font.isBlank()) font = "mixed";
        if (!Colors.isHex(textColor)) textColor = d.textColor;
        if (!Colors.isHex(glowColor)) glowColor = d.glowColor;
        if (!Colors.isHex(autoLight)) autoLight = d.autoLight;
        if (!Colors.isHex(autoDark)) autoDark = d.autoDark;
        if (!Colors.isHex(skyDay)) skyDay = d.skyDay;
        if (!Colors.isHex(skyNight)) skyNight = d.skyNight;
        if (!"auto".equals(borderColor) && !Colors.isHex(borderColor)) borderColor = "auto";

        distance = range(distance, 4.0, 24.0);
        spread = (int) range(spread, 15, 90);
        heightDeg = (int) range(heightDeg, -10, 40);
        spacing = range(spacing, 0.6, 2.0);
        scale = range(scale, 0.4, 3.0);
        opacity = (int) range(opacity, 20, 100);
        animSpeed = range(animSpeed, 0.3, 3.0);
        rgbSpeed = range(rgbSpeed, 0.2, 4.0);
        glowIntensity = (int) range(glowIntensity, 0, 100);
        glowSize = range(glowSize, 0.5, 4.0);
        borderWidth = range(borderWidth, 0.5, 2.0);
        backdropOpacity = (int) range(backdropOpacity, 0, 80);
        skyStrength = (int) range(skyStrength, 0, 100);
        maxWords = (int) range(maxWords, 8, 80);
        return this;
    }

    private static double range(double v, double lo, double hi) {
        if (Double.isNaN(v)) return lo;
        return Math.max(lo, Math.min(hi, v));
    }
}
