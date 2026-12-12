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
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Random;

/**
 * Sözleri dünyada havada uçan kelimeler olarak çizer (SCATTER: kelime kelime, STACK: büyüyen sıralar).
 * Zaman şarkı konumuna bağlıdır: duraklatınca donar, geri sarınca yeniden oynar.
 *
 * GLOW / KENARLIK TASARIMI (siyah çizgi hatasının kalıcı çözümü):
 * Vanilla'nın "outline" parametresi (8 kopyayı ana yazının üstüne/altına sıralamaya bırakıyordu) kullanılmıyor.
 * Bunun yerine glow ve kenarlık, ana yazıyla AYNI dönüşüm matrisinde, yazı düzleminde küçük kaymalarla
 * çizilen kopyalardır ve çizim sırası sabittir: glow -> kenarlık -> ana yazı. Katmanlar derinlik testine
 * bağlı olmasın diye (yarı saydam kenar pikselleri derinlik yazıp arkadaki glow'u kesiyordu) bu modda
 * SEE_THROUGH kullanılır; böylece sıralama yalnızca gönderim sırasına bağlıdır ve kamera açısıyla değişmez.
 */
public final class LyricStage {
    private static final long FADE_IN_MS = 240L;
    private static final long FADE_OUT_MS = 520L;
    private static final double BASE = 0.045; // font pikseli başına blok
    private static final int FULL_BRIGHT = 0xF000F0;
    // 0-3: eksen yönleri, 4-7: köşegenler
    private static final double[] DX = {1, -1, 0, 0, 0.7071, -0.7071, 0.7071, -0.7071};
    private static final double[] DY = {0, 0, 1, -1, 0.7071, 0.7071, -0.7071, -0.7071};

    private static final class Chunk {
        double ax, ay, az;   // grup çıpası (dünya)
        float ox, oy;        // çıpaya göre yerel kayma (blok)
        float roll;          // derece
        float seed;
        float hue;           // RGB modunda kelimeler arası renk farkı
        float sizeMul;
        float widthPx;
        boolean left;        // true: x=0'dan sola dayalı, false: ortalı
        Component comp;
        long appear, disappear;
    }

    private static final Map<Integer, List<Chunk>> PLANS = new HashMap<>();
    private static String planKey = "";
    private static int planRev = -1;

    private LyricStage() {}

    public static void render(WorldRenderContext ctx) {
        Config cfg = Config.get();
        Visual v = cfg.v;
        Minecraft mc = Minecraft.getInstance();
        if (!v.worldLyrics || mc.player == null || mc.level == null || !BridgeState.live()) return;

        Models.Track t = BridgeState.track();
        Models.Lyrics ly = BridgeState.lyrics();
        long pos = BridgeState.lyricPositionMs();
        if (t == null || ly == null || !ly.trackId().equals(t.id()) || !ly.synced() || pos < 0) {
            PLANS.clear();
            return;
        }
        String key = t.id() + (Demo.active() ? "#demo" : "");
        if (!key.equals(planKey) || planRev != Config.layoutRev()) {
            PLANS.clear();
            planKey = key;
            planRev = Config.layoutRev();
        }

        final int cur = ly.indexAt(pos);
        if (cur >= 0 && !PLANS.containsKey(cur)) PLANS.put(cur, plan(cur, t, ly, mc, v));
        PLANS.keySet().removeIf(k -> k < cur - 2 || k > cur + 1);
        limitWords(v.maxWords, cur);
        if (PLANS.isEmpty()) return;

        var queue = ctx.commandQueue();
        var cam = ctx.worldState().cameraRenderState.pos;
        double cx = cam.x;
        double cy = cam.y;
        double cz = cam.z;

        boolean layered = !v.lowPower && (v.glow || v.border);
        Font.DisplayMode mode = (v.seeThrough || layered) ? Font.DisplayMode.SEE_THROUGH : Font.DisplayMode.NORMAL;
        boolean useBackdrop = !v.lowPower && !v.backdrop.equals("off");
        boolean high = v.glowQuality.equals("high");

        double speed = v.animSpeed;
        long fadeIn = Math.max(60L, (long) (FADE_IN_MS / speed));
        long fadeOut = Math.max(80L, (long) (FADE_OUT_MS / speed));

        int manual = Colors.parseHex(v.textColor, 0xFFFFFF);
        int glowManual = Colors.parseHex(v.glowColor, 0x8A5CF6);
        int accent = BridgeState.accent();
        int backdropRgb = switch (v.backdrop) {
            case "light" -> 0xFFFFFF;
            case "accent" -> accent;
            default -> 0x000000;
        };
        boolean borderAuto = v.borderColor.equals("auto");
        int borderManual = Colors.parseHex(v.borderColor, 0x000000);

        PoseStack pose = new PoseStack();
        long now = System.currentTimeMillis();

        for (List<Chunk> list : PLANS.values()) {
            for (Chunk ch : list) {
                if (pos < ch.appear) continue;
                long age = pos - ch.appear;
                long left = ch.disappear - pos;
                if (left < -fadeOut) continue;

                float in = clamp01(age / (float) fadeIn);
                float out = left >= 0 ? 1f : clamp01(1f + left / (float) fadeOut);
                float baseA = in * out * (v.opacity / 100f);
                if (baseA * 255f < 8f) continue; // vanilla çok düşük alfayı opak sayar; çizme

                float pop = v.animPop && !v.lowPower ? 0.55f + 0.45f * easeOutBack(in) : 1f;
                double bob = 0.0;
                if (v.animFloat && !v.lowPower) bob += Math.sin(now / 850.0 * speed + ch.seed) * 0.12;
                if (v.animPop && !v.lowPower) bob += (1f - in) * -0.3;
                if (out < 1f) bob += (1f - out) * 0.8;

                float yaw = (float) Math.atan2(cx - ch.ax, cz - ch.az);
                float s = (float) (BASE * v.scale * ch.sizeMul * pop);

                // renkler
                int textRgb = v.colorMode.equals("rgb")
                    ? Colors.hsv((float) ((now / 1000.0 * v.rgbSpeed * 0.2 + ch.hue) % 1.0), 0.65f, 1f)
                    : manual;

                pose.pushPose();
                pose.translate(ch.ax - cx, ch.ay + bob - cy, ch.az - cz);
                pose.mulPose(Axis.YP.rotation(yaw));
                pose.mulPose(Axis.ZP.rotationDegrees(ch.roll));
                pose.translate(ch.ox, ch.oy, 0.0);
                pose.scale(s, -s, s);

                float x = ch.left ? 0f : -ch.widthPx / 2f;
                float y = -5f;
                var seq = ch.comp.getVisualOrderText();

                if (layered) {
                    if (v.glow) {
                        int glowRgb = switch (v.glowColorMode) {
                            case "text" -> textRgb;
                            case "manual" -> glowManual;
                            default -> accent;
                        };
                        float ga = baseA * (0.10f + 0.45f * v.glowIntensity / 100f);
                        int gcol = Colors.argb(ga, glowRgb);
                        if ((gcol >>> 24) >= 8) {
                            for (int k = high ? 0 : 4; k < 8; k++) {
                                queue.submitText(pose, x + (float) (DX[k] * v.glowSize), y + (float) (DY[k] * v.glowSize),
                                    seq, false, mode, FULL_BRIGHT, gcol, 0, 0);
                            }
                        }
                    }
                    if (v.border) {
                        int brgb = borderAuto ? Colors.contrast(textRgb) : borderManual;
                        int bcol = Colors.argb(baseA, brgb);
                        for (int k = 0; k < 8; k++) {
                            queue.submitText(pose, x + (float) (DX[k] * v.borderWidth), y + (float) (DY[k] * v.borderWidth),
                                seq, false, mode, FULL_BRIGHT, bcol, 0, 0);
                        }
                    }
                }

                int bg = useBackdrop ? Colors.argb(baseA * v.backdropOpacity / 100f, backdropRgb) : 0;
                queue.submitText(pose, x, y, seq, false, mode, FULL_BRIGHT, Colors.argb(baseA, textRgb), bg, 0);
                pose.popPose();
            }
        }
    }

    /** Toplam kelime sayısı sınırı aşılırsa en eski satırların planını at (performans). */
    private static void limitWords(int max, int cur) {
        int total = 0;
        for (List<Chunk> l : PLANS.values()) total += l.size();
        if (total <= max) return;
        List<Integer> keys = new ArrayList<>(PLANS.keySet());
        Collections.sort(keys);
        for (Integer k : keys) {
            if (total <= max || k == cur) break;
            total -= PLANS.remove(k).size();
        }
    }

    // ---- yerleşim planı ----

    private static List<Chunk> plan(int idx, Models.Track tr, Models.Lyrics ly, Minecraft mc, Visual v) {
        Models.Line line = ly.lines().get(idx);
        String raw = line.text().trim();
        if (raw.isEmpty()) return List.of();

        String text = raw;
        if (v.uppercase) {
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

        boolean stack = v.layout.equals("stack")
            || (v.layout.equals("auto") && words.length >= 3 && words.length <= 7 && rng.nextInt(100) < 40);

        List<Chunk> existing = new ArrayList<>();
        for (List<Chunk> l : PLANS.values()) existing.addAll(l);
        List<Chunk> out = new ArrayList<>();

        if (stack) {
            planStack(out, existing, words, start, span, font, eye, baseYaw, v, rng);
        } else {
            planScatter(out, existing, words, start, end, span, totalChars, font, eye, baseYaw, v, rng);
        }
        return out;
    }

    private static void planScatter(List<Chunk> out, List<Chunk> existing, String[] words, long start, long end,
                                    long span, int totalChars, Font font, Vec3 eye, double baseYaw,
                                    Visual v, Random rng) {
        int longest = 0;
        for (int k = 1; k < words.length; k++) if (words[k].length() > words[longest].length()) longest = k;

        int cum = 0;
        for (int k = 0; k < words.length; k++) {
            String w = words[k];
            Component comp = Component.literal(w).withStyle(pickStyle(v, rng));
            float widthPx = font.width(comp);

            float mul = 0.85f + rng.nextFloat() * 0.55f;
            if (k == 0) mul *= 1.2f;
            if (k == longest) mul *= 1.15f;
            if (w.length() <= 2) mul *= 0.85f;
            mul = Math.min(mul, 1.9f);

            double wBlocks = widthPx * BASE * v.scale * mul;
            double[] a = pickAnchor(eye, baseYaw, v, rng, wBlocks, existing, out);

            Chunk c = new Chunk();
            c.ax = a[0];
            c.ay = a[1];
            c.az = a[2];
            c.roll = (rng.nextFloat() * 2f - 1f) * 6f;
            c.seed = rng.nextFloat() * 6.28f;
            c.hue = rng.nextFloat() * 0.6f;
            c.sizeMul = mul;
            c.widthPx = widthPx;
            c.left = false;
            c.comp = comp;
            c.appear = LyricTiming.wordStart(start, end, cum, totalChars);
            c.disappear = Math.max(start + span, c.appear + 1500L) + 350L;
            out.add(c);
            cum += w.length() + 1;
        }
    }

    private static void planStack(List<Chunk> out, List<Chunk> existing, String[] words, long start, long span,
                                  Font font, Vec3 eye, double baseYaw, Visual v, Random rng) {
        int rows = Math.min(3, (words.length + 1) / 2);
        String[] rowText = splitRows(words, rows);
        float[] preset = rows == 3 ? new float[]{0.9f, 1.15f, 1.55f}
            : rows == 2 ? new float[]{1.0f, 1.45f} : new float[]{1.5f};

        Style style = pickStyle(v, rng); // tüm sıralar aynı fontta
        int n = rowText.length;
        Component[] comps = new Component[n];
        float[] widthPx = new float[n];
        double[] rowH = new double[n];
        double maxW = 0;
        double totalH = 0;
        for (int i = 0; i < n; i++) {
            comps[i] = Component.literal(rowText[i]).withStyle(style);
            widthPx[i] = font.width(comps[i]);
            double k = BASE * v.scale * preset[Math.min(i, preset.length - 1)];
            maxW = Math.max(maxW, widthPx[i] * k);
            rowH[i] = 12.0 * k * 1.12;
            totalH += rowH[i];
        }

        double[] a = pickAnchor(eye, baseYaw, v, rng, maxW, existing, out);
        float roll = (rng.nextFloat() * 2f - 1f) * 3f;
        float seed = rng.nextFloat() * 6.28f;
        float hue = rng.nextFloat() * 0.6f;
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
            c.hue = hue + i * 0.08f;
            c.sizeMul = preset[Math.min(i, preset.length - 1)];
            c.widthPx = widthPx[i];
            c.left = true;
            c.comp = comps[i];
            c.appear = start + (long) (span * 0.8 * i / n);
            c.disappear = Math.max(groupEnd, c.appear + 1500L);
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

    /** Oyuncunun önünde/yanında, önceki kelimelerle çakışmayan bir nokta seçer. */
    private static double[] pickAnchor(Vec3 eye, double baseYaw, Visual v, Random rng, double widthBlocks,
                                       List<Chunk> existing, List<Chunk> mine) {
        double[] best = null;
        double bestScore = -1.0;
        for (int attempt = 0; attempt < 20; attempt++) {
            double yaw = baseYaw + Math.toRadians((rng.nextDouble() * 2 - 1) * v.spread);
            double elevDeg = v.heightDeg + (rng.nextDouble() * 2 - 1) * 20.0;
            double elev = Math.toRadians(Math.max(-35.0, Math.min(65.0, elevDeg)));
            double dist = v.distance * (0.75 + rng.nextDouble() * 0.5);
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
                    double need = (0.5 * (widthBlocks + o.widthPx * BASE * v.scale * o.sizeMul) + 0.7) * v.spacing;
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

    private static Style pickStyle(Visual v, Random rng) {
        Config cfg = Config.get();
        String spec = v.font.equals("mixed") ? cfg.fonts.get(rng.nextInt(cfg.fonts.size())) : v.font;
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
        boolean bold = false;
        boolean italic = false;
        for (int i = 1; i < parts.length; i++) {
            String flag = parts[i].trim();
            if (flag.equalsIgnoreCase("bold")) bold = true;
            else if (flag.equalsIgnoreCase("italic")) italic = true;
        }
        if (v.weight.equals("bold")) bold = true;
        if (v.weight.equals("normal")) bold = false;
        if (bold) st = st.withBold(true);
        if (italic) st = st.withItalic(true);
        return st;
    }

    // ---- küçük yardımcılar ----

    private static float clamp01(float x) {
        return x < 0f ? 0f : Math.min(x, 1f);
    }

    private static float easeOutBack(float x) {
        float c1 = 1.70158f;
        float c3 = c1 + 1f;
        float t = x - 1f;
        return 1f + c3 * t * t * t + c1 * t * t;
    }
}
