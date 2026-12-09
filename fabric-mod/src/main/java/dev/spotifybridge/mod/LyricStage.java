package dev.spotifybridge.mod;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Random;

/**
 * Sözleri dünyada havada uçan kelimeler olarak çizer.
 *  - SCATTER: her kelime ayrı boyut/font/konumda, oyuncunun önünde ve etrafında belirir.
 *  - STACK:   satır 2-3 sıraya bölünür, sıralar büyüyerek üst üste dizilir.
 * Zaman şarkı konumuna bağlıdır (duraklatınca donar, geri sarınca tekrar oynar).
 */
public final class LyricStage {
    private static final long FADE_IN_MS = 240L;
    private static final long FADE_OUT_MS = 520L;
    private static final double BASE = 0.045; // font pikseli başına blok
    private static final int FULL_BRIGHT = 0xF000F0;

    private static final class Chunk {
        double ax, ay, az;   // grup çıpası (dünya)
        float ox, oy;        // çıpaya göre yerel kayma (blok)
        float roll;          // derece
        float seed;
        float sizeMul;
        float widthPx;
        boolean left;        // true: x=0'dan sola dayalı, false: ortalı
        Component comp;
        long appear, disappear;
        int color;           // RGB
        int outline;         // RGB, -1 = yok
    }

    private static final Map<Integer, List<Chunk>> PLANS = new HashMap<>();
    private static String planTrack = "";

    private LyricStage() {}

    public static void render(WorldRenderContext ctx) {
        Config cfg = Config.get();
        Minecraft mc = Minecraft.getInstance();
        if (!cfg.worldLyrics || mc.player == null || mc.level == null) return;

        Models.Track t = BridgeState.track;
        Models.Lyrics ly = BridgeState.lyrics;
        long pos = BridgeState.lyricPositionMs();
        if (t == null || ly == null || !ly.trackId().equals(t.id()) || !ly.synced() || pos < 0) {
            PLANS.clear();
            return;
        }
        if (!t.id().equals(planTrack)) {
            PLANS.clear();
            planTrack = t.id();
        }

        final int cur = ly.indexAt(pos);
        if (cur >= 0 && !PLANS.containsKey(cur)) PLANS.put(cur, plan(cur, t, ly, mc, cfg));
        PLANS.keySet().removeIf(k -> k < cur - 2 || k > cur + 1);
        if (PLANS.isEmpty()) return;

        var queue = ctx.commandQueue();
        var cam = ctx.worldState().cameraRenderState.pos;
        double cx = cam.x;
        double cy = cam.y;
        double cz = cam.z;

        Font.DisplayMode mode = cfg.seeThrough ? Font.DisplayMode.SEE_THROUGH : Font.DisplayMode.NORMAL;
        PoseStack pose = new PoseStack();
        long now = System.currentTimeMillis();

        for (List<Chunk> list : PLANS.values()) {
            for (Chunk ch : list) {
                if (pos < ch.appear) continue;
                long age = pos - ch.appear;
                long left = ch.disappear - pos;
                if (left < -FADE_OUT_MS) continue;

                float in = clamp01(age / (float) FADE_IN_MS);
                float out = left >= 0 ? 1f : clamp01(1f + left / (float) FADE_OUT_MS);
                float alpha = in * out;
                if (alpha * 255f < 8f) continue; // çok düşük alfa vanilla'da opak sayılır, çizme

                float pop = 0.55f + 0.45f * easeOutBack(in);
                double bob = Math.sin(now / 850.0 + ch.seed) * 0.12
                    + (1f - in) * -0.3 + (out < 1f ? (1f - out) * 0.8 : 0.0);

                float yaw = (float) Math.atan2(cx - ch.ax, cz - ch.az);
                float s = (float) (BASE * cfg.scale * ch.sizeMul * pop);

                pose.pushPose();
                pose.translate(ch.ax - cx, ch.ay + bob - cy, ch.az - cz);
                pose.mulPose(Axis.YP.rotation(yaw));
                pose.mulPose(Axis.ZP.rotationDegrees(ch.roll));
                pose.translate(ch.ox, ch.oy, 0.0);
                pose.scale(s, -s, s);

                float x = ch.left ? 0f : -ch.widthPx / 2f;
                int color = argb(alpha, ch.color);
                int outline = ch.outline >= 0 && cfg.glow ? argb(alpha, ch.outline) : 0;
                queue.submitText(pose, x, -5f, ch.comp.getVisualOrderText(), false, mode,
                    FULL_BRIGHT, color, 0, outline);
                pose.popPose();
            }
        }
    }

    // ---- yerleşim planı ----

    private static List<Chunk> plan(int idx, Models.Track tr, Models.Lyrics ly, Minecraft mc, Config cfg) {
        Models.Line line = ly.lines().get(idx);
        String raw = line.text().trim();
        if (raw.isEmpty()) return List.of();

        String text = raw;
        if (cfg.uppercase) {
            boolean turkish = raw.matches(".*[ğĞşŞıİ].*");
            text = raw.toUpperCase(turkish ? Locale.forLanguageTag("tr") : Locale.ROOT);
        }
        String[] words = text.split("\\s+");
        long start = line.t();
        long end = ly.endOf(idx, tr.durationMs());
        long span = LyricTiming.span(start, end);
        int totalChars = LyricTiming.totalChars(words);

        Random rng = new Random(Objects.hash(tr.id(), idx));
        Font font = mc.font;
        Vec3 eye = mc.player.getEyePosition();
        double baseYaw = Math.toRadians(mc.player.getYRot());
        int accent = BridgeState.accent & 0xFFFFFF;

        boolean stack = cfg.layout.equals("stack")
            || (cfg.layout.equals("auto") && words.length >= 3 && words.length <= 7 && rng.nextInt(100) < 40);

        List<Chunk> existing = new ArrayList<>();
        for (List<Chunk> l : PLANS.values()) existing.addAll(l);
        List<Chunk> out = new ArrayList<>();

        if (stack) {
            planStack(out, existing, words, start, span, totalChars, font, eye, baseYaw, accent, cfg, rng);
        } else {
            planScatter(out, existing, words, start, end, span, totalChars, font, eye, baseYaw, accent, cfg, rng);
        }
        return out;
    }

    private static void planScatter(List<Chunk> out, List<Chunk> existing, String[] words, long start, long end,
                                    long span, int totalChars, Font font, Vec3 eye, double baseYaw, int accent,
                                    Config cfg, Random rng) {
        int longest = 0;
        for (int k = 1; k < words.length; k++) if (words[k].length() > words[longest].length()) longest = k;

        int cum = 0;
        for (int k = 0; k < words.length; k++) {
            String w = words[k];
            Component comp = Component.literal(w).withStyle(pickStyle(cfg, rng));
            float widthPx = font.width(comp);

            float mul = 0.85f + rng.nextFloat() * 0.55f;
            if (k == 0) mul *= 1.2f;
            if (k == longest) mul *= 1.15f;
            if (w.length() <= 2) mul *= 0.85f;
            mul = Math.min(mul, 1.9f);

            double wBlocks = widthPx * BASE * cfg.scale * mul;
            double[] a = pickAnchor(eye, baseYaw, cfg, rng, wBlocks, existing, out);

            Chunk c = new Chunk();
            c.ax = a[0];
            c.ay = a[1];
            c.az = a[2];
            c.roll = (rng.nextFloat() * 2f - 1f) * 6f;
            c.seed = rng.nextFloat() * 6.28f;
            c.sizeMul = mul;
            c.widthPx = widthPx;
            c.left = false;
            c.comp = comp;
            c.appear = LyricTiming.wordStart(start, end, cum, totalChars);
            c.disappear = Math.max(start + span, c.appear + 1800L) + 350L;
            c.color = rng.nextInt(100) < 22 ? mix(accent, 0xFFFFFF, 0.35) : 0xFFFFFF;
            c.outline = accent;
            out.add(c);
            cum += w.length() + 1;
        }
    }

    private static void planStack(List<Chunk> out, List<Chunk> existing, String[] words, long start, long span,
                                  int totalChars, Font font, Vec3 eye, double baseYaw, int accent,
                                  Config cfg, Random rng) {
        int rows = Math.min(3, (words.length + 1) / 2);
        String[] rowText = splitRows(words, rows);
        float[] preset = rows == 3 ? new float[]{0.9f, 1.15f, 1.55f}
            : rows == 2 ? new float[]{1.0f, 1.45f} : new float[]{1.5f};

        Style style = pickStyle(cfg, rng); // tüm sıralar aynı fontta
        int n = rowText.length;
        Component[] comps = new Component[n];
        float[] widthPx = new float[n];
        double[] rowH = new double[n];
        double maxW = 0;
        double totalH = 0;
        for (int i = 0; i < n; i++) {
            comps[i] = Component.literal(rowText[i]).withStyle(style);
            widthPx[i] = font.width(comps[i]);
            double k = BASE * cfg.scale * preset[Math.min(i, preset.length - 1)];
            maxW = Math.max(maxW, widthPx[i] * k);
            rowH[i] = 12.0 * k * 1.12;
            totalH += rowH[i];
        }

        double[] a = pickAnchor(eye, baseYaw, cfg, rng, maxW, existing, out);
        float roll = (rng.nextFloat() * 2f - 1f) * 3f;
        float seed = rng.nextFloat() * 6.28f;
        long groupEnd = start + span + 300L;

        double yCursor = totalH / 2.0;
        for (int i = 0; i < n; i++) {
            Chunk c = new Chunk();
            c.ax = a[0];
            c.ay = a[1];
            c.az = a[2];
            c.ox = (float) (-maxW / 2.0);
            c.oy = (float) (yCursor - rowH[i] / 2.0);
            yCursor -= rowH[i];
            c.roll = roll;
            c.seed = seed;
            c.sizeMul = preset[Math.min(i, preset.length - 1)];
            c.widthPx = widthPx[i];
            c.left = true;
            c.comp = comps[i];
            c.appear = start + (long) (span * 0.8 * i / n);
            c.disappear = Math.max(groupEnd, c.appear + 1800L);
            c.color = mix(accent, 0xFFFFFF, 0.12);
            c.outline = 0x0A0A0A;
            out.add(c);
        }
    }

    private static String[] splitRows(String[] words, int rows) {
        int total = 0;
        for (String w : words) total += w.length() + 1;
        double target = total / (double) rows;
        List<String> res = new ArrayList<>();
        StringBuilder sb = new StringBuilder();
        int acc = 0;
        for (int i = 0; i < words.length; i++) {
            if (sb.length() > 0) sb.append(' ');
            sb.append(words[i]);
            acc += words[i].length() + 1;
            int rowsDone = res.size();
            boolean last = i == words.length - 1;
            int wordsLeft = words.length - 1 - i;
            int rowsLeft = rows - 1 - rowsDone;
            if (!last && rowsDone < rows - 1 && (acc >= target * (rowsDone + 1) || wordsLeft == rowsLeft)) {
                res.add(sb.toString());
                sb.setLength(0);
            }
        }
        if (sb.length() > 0) res.add(sb.toString());
        return res.toArray(new String[0]);
    }

    /** Oyuncunun önünde/yanında, daha önceki kelimelerle çakışmayan bir nokta seçer. */
    private static double[] pickAnchor(Vec3 eye, double baseYaw, Config cfg, Random rng, double widthBlocks,
                                       List<Chunk> existing, List<Chunk> mine) {
        double[] best = null;
        double bestScore = -1.0;
        for (int attempt = 0; attempt < 14; attempt++) {
            double yaw = baseYaw + Math.toRadians((rng.nextDouble() * 2 - 1) * 62);
            double elev = Math.toRadians(-4 + rng.nextDouble() * 40);
            double dist = cfg.distance * (0.75 + rng.nextDouble() * 0.5);
            // Minecraft'ta yaw 0 = +Z, pozitif yaw -X yönüne döner.
            double ax = eye.x + (-Math.sin(yaw)) * Math.cos(elev) * dist;
            double ay = eye.y + Math.sin(elev) * dist;
            double az = eye.z + Math.cos(yaw) * Math.cos(elev) * dist;

            double score = Double.MAX_VALUE;
            for (List<Chunk> src : List.of(existing, mine)) {
                for (Chunk o : src) {
                    double dx = ax - o.ax;
                    double dy = ay - o.ay;
                    double dz = az - o.az;
                    double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
                    double need = 0.5 * (widthBlocks + o.widthPx * BASE * cfg.scale * o.sizeMul) + 0.7;
                    score = Math.min(score, d / need);
                }
            }
            if (score >= 1.0) return new double[]{ax, ay, az};
            if (score > bestScore) {
                bestScore = score;
                best = new double[]{ax, ay, az};
            }
        }
        return best;
    }

    private static Style pickStyle(Config cfg, Random rng) {
        String spec = cfg.fonts.get(rng.nextInt(cfg.fonts.size()));
        String[] parts = spec.split("\\|");
        String id = parts[0].trim();
        int colon = id.indexOf(':');
        String ns = colon > 0 ? id.substring(0, colon) : "minecraft";
        String path = colon > 0 ? id.substring(colon + 1) : id;
        Style st;
        try {
            st = Style.EMPTY.withFont(new FontDescription.Resource(Identifier.fromNamespaceAndPath(ns, path)));
        } catch (RuntimeException e) {
            st = Style.EMPTY; // geçersiz font adı: varsayılan font
        }
        for (int i = 1; i < parts.length; i++) {
            String flag = parts[i].trim();
            if (flag.equalsIgnoreCase("bold")) st = st.withBold(true);
            else if (flag.equalsIgnoreCase("italic")) st = st.withItalic(true);
        }
        return st;
    }

    // ---- küçük yardımcılar ----

    private static float clamp01(float v) {
        return v < 0f ? 0f : Math.min(v, 1f);
    }

    private static float easeOutBack(float x) {
        float c1 = 1.70158f;
        float c3 = c1 + 1f;
        float t = x - 1f;
        return 1f + c3 * t * t * t + c1 * t * t;
    }

    private static int argb(float alpha, int rgb) {
        int a = Math.round(clamp01(alpha) * 255f);
        return (a << 24) | (rgb & 0xFFFFFF);
    }

    private static int mix(int a, int b, double t) {
        int r = (int) (((a >> 16) & 0xFF) * (1 - t) + ((b >> 16) & 0xFF) * t);
        int g = (int) (((a >> 8) & 0xFF) * (1 - t) + ((b >> 8) & 0xFF) * t);
        int bl = (int) ((a & 0xFF) * (1 - t) + (b & 0xFF) * t);
        return (r << 16) | (g << 8) | bl;
    }
}
