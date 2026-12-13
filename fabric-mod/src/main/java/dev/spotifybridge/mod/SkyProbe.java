package dev.spotifybridge.mod;

import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;

/**
 * Her karede, çizim durumu çıkarıldıktan sonra (END_EXTRACTION) çağrılır:
 *  1) isteniyorsa gökyüzü rengini değiştirir (mixin yok: çizim durumundaki skyColor alanı),
 *  2) görünen arka planın parlaklığını ölçüp yumuşatır; otomatik yazı rengi bunu kullanır.
 */
public final class SkyProbe {
    private static volatile float bright = 0f;
    private static volatile int shownRgb = 0x78A7FF;
    private static long lastNs;

    private SkyProbe() {}

    /** 0 karanlık .. 1 aydınlık (yumuşatılmış). */
    public static float brightness() {
        return bright;
    }

    /** Ekranda görünen gökyüzü rengi. */
    public static int shownSky() {
        return shownRgb;
    }

    /** Orijinal ARGB gökyüzü rengini alır, uygulanacak ARGB rengi döndürür (alfa korunur). */
    public static int process(int skyColor) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return skyColor;

        Visual v = Config.get().v;
        boolean overworld = mc.level.dimension() == Level.OVERWORLD;
        int shown = SkyMath.tint(skyColor & 0xFFFFFF, v, overworld);

        int skyLight = mc.level.getBrightness(LightLayer.SKY, mc.player.blockPosition());
        float target = SkyMath.brightness(shown, skyLight, overworld);
        long now = System.nanoTime();
        double dt = lastNs == 0L ? 0.016 : Math.min(0.25, (now - lastNs) / 1e9);
        lastNs = now;
        bright = SkyMath.smooth(bright, target, dt);
        shownRgb = shown;

        return (skyColor & 0xFF000000) | shown;
    }
}
