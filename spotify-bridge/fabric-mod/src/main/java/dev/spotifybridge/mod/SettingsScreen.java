package dev.spotifybridge.mod;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;
import java.util.function.DoubleSupplier;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Oyun içi ayarlar menüsü: 8 sekme, her ayarın altında açıklaması, canlı önizleme şeridi.
 * Kaydırma için ▲ ▼ düğmeleri var (dokunmatik/Pojav dostu). Ayarlar değiştikçe anında uygulanır,
 * diske yavaşça (700 ms'de bir) ve menü kapanırken kaydedilir.
 */
public final class SettingsScreen extends Screen {
    private static final String[] TAB_KEYS = {
        "tab.conn", "tab.view", "tab.text", "tab.color", "tab.fx", "tab.sky", "tab.prof", "tab.sys"};
    private static final int TAB_COLOR = 3;
    private static final String[] TARGETS = {"text", "autoLight", "autoDark", "glow", "border", "skyDay", "skyNight"};
    private static final int[] PALETTE = {
        0xFFFFFF, 0x14141C, 0xFF4D4D, 0xFF9F43, 0xFFD84D, 0x4DDB7A,
        0x38D9F5, 0x4D8BFF, 0x8A5CF6, 0xF054C8, 0xFF6FA5, 0xA0A8B8};
    private static final double[] DX = {1, -1, 0, 0, 0.7071, -0.7071, 0.7071, -0.7071};
    private static final double[] DY = {0, 0, 1, -1, 0.7071, 0.7071, -0.7071, -0.7071};

    private final Screen parent;
    private int tab;
    private int scroll;
    private int target;
    private boolean previewNight = true;
    private boolean dirty;
    private boolean colorSync;
    private long lastSave;

    private final List<Row> rows = new ArrayList<>();
    private int left;
    private int contentW;
    private int top;
    private int bottom;
    private int previewY;
    private static final int PREVIEW_H = 36;

    private Slider sR;
    private Slider sG;
    private Slider sB;
    private EditBox hexBox;
    private Button scrollUp;
    private Button scrollDown;

    public SettingsScreen(Screen parent) {
        super(Component.literal(Lang.t("menu.title")));
        this.parent = parent;
    }

    // ------------------------------------------------------------------ yaşam döngüsü

    @Override
    protected void init() {
        rows.clear();
        sR = null;
        sG = null;
        sB = null;
        hexBox = null;
        if (!Demo.active()) Demo.start(0); // menü açıkken örnek sözler gösterilir (gerçek veriye dokunmaz)

        contentW = Math.min(width - 40, 340);
        left = (width - contentW) / 2;
        int perRow = Math.max(2, Math.min(TAB_KEYS.length, (width - 8) / 62));
        int tabRows = (TAB_KEYS.length + perRow - 1) / perRow;
        int tabW = (width - 8) / perRow;
        for (int i = 0; i < TAB_KEYS.length; i++) {
            final int idx = i;
            Button b = Button.builder(Component.literal(Lang.t(TAB_KEYS[i])), btn -> {
                tab = idx;
                scroll = 0;
                rebuildWidgets();
            }).bounds(4 + (i % perRow) * tabW, 4 + (i / perRow) * 20, tabW - 2, 18).build();
            b.active = i != tab;
            addRenderableWidget(b);
        }
        int tabBottom = 4 + tabRows * 20;
        previewY = tabBottom + 2;
        top = previewY + PREVIEW_H + 6;
        bottom = height - 28;

        Button dayNight = Button.builder(Component.literal(Lang.t(previewNight ? "pv.night" : "pv.day")), btn -> {
            previewNight = !previewNight;
            btn.setMessage(Component.literal(Lang.t(previewNight ? "pv.night" : "pv.day")));
        }).bounds(left + contentW - 58, previewY + 2, 56, 16).build();
        addRenderableWidget(dayNight);

        buildRows();
        for (Row r : rows) {
            for (AbstractWidget w : r.widgets) addRenderableWidget(w);
        }

        scrollUp = Button.builder(Component.literal("▲"), b -> {
            scroll = Math.max(0, scroll - 60);
            layoutRows();
        }).bounds(left + contentW + 3, top, 16, 16).build();
        scrollDown = Button.builder(Component.literal("▼"), b -> {
            scroll += 60;
            layoutRows();
        }).bounds(left + contentW + 3, bottom - 16, 16, 16).build();
        addRenderableWidget(scrollUp);
        addRenderableWidget(scrollDown);

        addRenderableWidget(Button.builder(Component.literal(Lang.t("done")), b -> onClose())
            .bounds(width / 2 - 60, height - 24, 120, 20).build());
        layoutRows();
    }

    @Override
    public void onClose() {
        Config.get().save();
        Demo.limit(15_000L); // menü kapanınca ayarları dünyada görmek için birkaç sn daha göster
        Minecraft.getInstance().setScreen(parent);
    }

    // ------------------------------------------------------------------ yerleşim

    private void layoutRows() {
        int total = 0;
        for (Row r : rows) total += r.height;
        int maxScroll = Math.max(0, total - (bottom - top));
        scroll = Math.max(0, Math.min(scroll, maxScroll));

        int y = top - scroll;
        for (Row r : rows) {
            r.y = y;
            boolean vis = y >= top && y + r.ctrlH <= bottom;
            for (int i = 0; i < r.widgets.size(); i++) {
                AbstractWidget w = r.widgets.get(i);
                w.setX(left + r.dx.get(i));
                w.setY(y);
                w.visible = vis;
                w.active = vis && r.baseActive.get(i);
            }
            y += r.height;
        }
        if (scrollUp != null) scrollUp.active = scroll > 0;
        if (scrollDown != null) scrollDown.active = scroll < maxScroll;
    }

    // ------------------------------------------------------------------ çizim

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.render(g, mouseX, mouseY, delta);
        drawPreview(g);
        for (Row r : rows) {
            if (r.y + r.height < top || r.y > bottom) continue;
            boolean controlsVisible = r.y >= top && r.y + r.ctrlH <= bottom;
            if (r.info != null && r.y >= top && r.y + 9 <= bottom) {
                g.drawString(font, font.plainSubstrByWidth(r.info.get(), contentW), left, r.y, 0xFFE6E9EF, false);
            }
            if (!r.desc.isEmpty()) {
                int ly = r.y + r.ctrlH + (r.ctrlH > 0 ? 2 : 0);
                for (var line : font.split(Component.literal(r.desc), contentW)) {
                    if (ly + 9 > bottom) break;
                    if (ly >= top) g.drawString(font, line, left, ly, 0xFF9AA3B2, false);
                    ly += 9;
                }
            }
            if (r.extra != null && controlsVisible) r.extra.accept(g, r.y);
        }
        if (dirty && System.currentTimeMillis() - lastSave > 700L) {
            Config.get().save();
            dirty = false;
            lastSave = System.currentTimeMillis();
        }
    }

    /** Canlı önizleme: gerçek sözlerle aynı renk/glow/kenarlık/plaka mantığı (TextColors). */
    private void drawPreview(GuiGraphics g) {
        Visual v = Config.get().v;
        int x = left;
        int y = previewY;
        int w = contentW;
        int bg = previewNight ? 0x0B1030 : 0x6FB7FF;
        if (v.sky) bg = Colors.parseHex(previewNight ? v.skyNight : v.skyDay, bg);
        g.fill(x, y, x + w, y + PREVIEW_H, 0xFF000000 | bg);
        g.renderOutline(x, y, w, PREVIEW_H, 0x55FFFFFF);

        float bright = previewNight ? 0f : 1f;
        int accent = BridgeState.accent();
        long now = System.currentTimeMillis();
        String[] words = {Lang.t("pv.w1"), Lang.t("pv.w2"), Lang.t("pv.w3")};
        Component[] comps = new Component[words.length];
        int[] ws = new int[words.length];
        int gap = 8;
        int total = gap * (words.length - 1);
        for (int i = 0; i < words.length; i++) {
            comps[i] = Component.literal(words[i]).withStyle(FontStyles.sample(v, i));
            ws[i] = font.width(comps[i]);
            total += ws[i];
        }
        int px = x + Math.max(4, (w - 62 - total) / 2);
        int py = y + (PREVIEW_H - 9) / 2;
        boolean layered = !v.lowPower && (v.glow || v.border);
        for (int i = 0; i < words.length; i++) {
            int textRgb = TextColors.text(v, bright, now, i * 0.2f);
            float a = v.opacity / 100f;
            if (!v.lowPower && !v.backdrop.equals("off")) {
                int bd = Colors.argb(v.backdropOpacity / 100f, TextColors.backdrop(v, accent));
                g.fill(px - 2, py - 2, px + ws[i] + 2, py + 10, bd);
            }
            if (layered && v.glow) {
                int gcol = Colors.argb(a * TextColors.glowAlpha(v), TextColors.glow(v, textRgb, accent));
                for (int k = v.glowQuality.equals("high") ? 0 : 4; k < 8; k++) {
                    g.drawString(font, comps[i], px + (int) Math.round(DX[k] * v.glowSize),
                        py + (int) Math.round(DY[k] * v.glowSize), gcol, false);
                }
            }
            if (layered && v.border) {
                int bcol = Colors.argb(a, TextColors.border(v, textRgb));
                for (int k = 0; k < 8; k++) {
                    g.drawString(font, comps[i], px + (int) Math.round(DX[k] * v.borderWidth),
                        py + (int) Math.round(DY[k] * v.borderWidth), bcol, false);
                }
            }
            g.drawString(font, comps[i], px, py, Colors.argb(a, textRgb), false);
            px += ws[i] + gap;
        }
    }

    // ------------------------------------------------------------------ satır modeli

    private static final class Row {
        final List<AbstractWidget> widgets = new ArrayList<>();
        final List<Integer> dx = new ArrayList<>();
        final List<Boolean> baseActive = new ArrayList<>();
        String desc = "";
        Supplier<String> info;
        BiConsumer<GuiGraphics, Integer> extra;
        int ctrlH;
        int height;
        int y;

        void add(AbstractWidget w, int offsetX) {
            widgets.add(w);
            dx.add(offsetX);
            baseActive.add(w.active);
        }
    }

    private Row finish(Row r) {
        r.ctrlH = r.widgets.isEmpty() ? 0 : 20;
        int descLines = r.desc.isEmpty() ? 0 : font.split(Component.literal(r.desc), contentW).size();
        int infoLines = r.info == null ? 0 : 1;
        r.height = r.ctrlH + (r.ctrlH > 0 ? 2 : 0) + (descLines + infoLines) * 9 + 6;
        rows.add(r);
        return r;
    }

    // ------------------------------------------------------------------ Visual alanlarına bağlı yardımcılar

    private static Field vf(String name) {
        try {
            return Visual.class.getField(name);
        } catch (NoSuchFieldException e) {
            throw new IllegalStateException("Visual." + name, e);
        }
    }

    private static boolean getB(String f) {
        try {
            return vf(f).getBoolean(Config.get().v);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void setB(String f, boolean b) {
        try {
            vf(f).setBoolean(Config.get().v, b);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String getS(String f) {
        try {
            return (String) vf(f).get(Config.get().v);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void setS(String f, String s) {
        try {
            vf(f).set(Config.get().v, s);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    private static double getD(String f) {
        try {
            Field fld = vf(f);
            Object o = fld.get(Config.get().v);
            return o instanceof Integer i ? i.doubleValue() : (Double) o;
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void setD(String f, double d) {
        try {
            Field fld = vf(f);
            if (fld.getType() == int.class) fld.setInt(Config.get().v, (int) Math.round(d));
            else fld.setDouble(Config.get().v, d);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Bir görünüm ayarı değişti. */
    private void changed(String key) {
        Config cfg = Config.get();
        cfg.profile = "custom";
        cfg.v.clamp();
        if (Visual.LAYOUT_KEYS.contains(key)) Config.touchLayout();
        dirty = true;
    }

    // ------------------------------------------------------------------ satır üreticileri

    private Row tgl(String labelKey, String descKey, BooleanSupplier get, Consumer<Boolean> set) {
        Row r = new Row();
        r.desc = Lang.t(descKey);
        Button b = Button.builder(Component.empty(), btn -> {
            boolean nv = !get.getAsBoolean();
            set.accept(nv);
            btn.setMessage(Component.literal(Lang.t(labelKey) + ": " + Lang.t(nv ? "on" : "off")));
        }).bounds(0, 0, contentW, 20).build();
        b.setMessage(Component.literal(Lang.t(labelKey) + ": " + Lang.t(get.getAsBoolean() ? "on" : "off")));
        r.add(b, 0);
        return finish(r);
    }

    private Row tglV(String field, String labelKey) {
        return tgl(labelKey, labelKey + ".d", () -> getB(field), nv -> {
            setB(field, nv);
            changed(field);
        });
    }

    private Row cyc(String labelKey, String descText, List<String> values, Supplier<String> get,
                    Consumer<String> set, Function<String, String> shown, Runnable after) {
        Row r = new Row();
        r.desc = descText;
        Button b = Button.builder(Component.empty(), btn -> {
            int i = values.indexOf(get.get());
            String nv = values.get((i + 1) % values.size());
            set.accept(nv);
            btn.setMessage(Component.literal(Lang.t(labelKey) + ": " + shown.apply(nv)));
            if (after != null) after.run();
        }).bounds(0, 0, contentW, 20).build();
        b.setMessage(Component.literal(Lang.t(labelKey) + ": " + shown.apply(get.get())));
        r.add(b, 0);
        return finish(r);
    }

    /** Visual içindeki metin ayarı için döngü düğmesi; izinli değerler Visual.CHOICES'tan gelir. */
    private Row cycV(String field, String labelKey, String namePrefix, Runnable after) {
        return cyc(labelKey, Lang.t(labelKey + ".d"), Visual.CHOICES.get(field), () -> getS(field), nv -> {
            setS(field, nv);
            changed(field);
        }, val -> Lang.t(namePrefix + "." + val), after);
    }

    private Row sld(String labelKey, String descKey, double min, double max, double step,
                    DoubleSupplier get, DoubleConsumer set, DoubleFunction<String> fmt) {
        Row r = new Row();
        r.desc = Lang.t(descKey);
        r.add(new Slider(contentW, min, max, step, get.getAsDouble(),
            val -> Lang.t(labelKey) + ": " + fmt.apply(val), set), 0);
        return finish(r);
    }

    private Row sldV(String field, String labelKey, double min, double max, double step, DoubleFunction<String> fmt) {
        return sld(labelKey, labelKey + ".d", min, max, step, () -> getD(field), val -> {
            setD(field, val);
            changed(field);
        }, fmt);
    }

    private Row act(String labelKey, String descKey, Runnable action) {
        Row r = new Row();
        r.desc = descKey == null ? "" : Lang.t(descKey);
        r.add(Button.builder(Component.literal(Lang.t(labelKey)), btn -> action.run())
            .bounds(0, 0, contentW, 20).build(), 0);
        return finish(r);
    }

    private Row info(Supplier<String> text) {
        Row r = new Row();
        r.info = text;
        return finish(r);
    }

    private static String num(double v, String unit) {
        return String.format(Locale.ROOT, "%.1f%s", v, unit);
    }

    private static String whole(double v, String unit) {
        return String.format(Locale.ROOT, "%d%s", Math.round(v), unit);
    }

    // ------------------------------------------------------------------ sekmeler

    private void buildRows() {
        switch (tab) {
            case 0 -> buildConn();
            case 1 -> buildView();
            case 2 -> buildText();
            case 3 -> buildColor();
            case 4 -> buildFx();
            case 5 -> buildSky();
            case 6 -> buildProfiles();
            default -> buildSystem();
        }
    }

    private void buildConn() {
        Config cfg = Config.get();
        info(() -> Lang.t("conn.status") + ": " + BridgeState.statusText()
            + (BridgeState.testResult.isEmpty() ? "" : "  |  " + BridgeState.testResult));
        info(() -> {
            Models.Track t = BridgeState.realTrack;
            if (t == null) return Lang.t("conn.notrack");
            Models.Lyrics l = BridgeState.realLyrics;
            String sync = l == null ? Lang.t("sync.search") : switch (l.status()) {
                case "synced" -> Lang.t("sync.synced");
                case "plain" -> Lang.t("sync.plain");
                case "instrumental" -> Lang.t("sync.instr");
                case "none" -> Lang.t("sync.none");
                default -> Lang.t("sync.error");
            };
            return Lang.f("conn.track", t.artist(), t.title(), sync);
        });

        Row tokenRow = new Row();
        tokenRow.desc = Lang.t("conn.token.d");
        EditBox tokenBox = new EditBox(font, 0, 0, contentW, 20, Component.literal(Lang.t("conn.token")));
        tokenBox.setMaxLength(128);
        tokenBox.setValue(cfg.token);
        tokenBox.setResponder(s -> {
            cfg.token = s.trim();
            dirty = true;
        });
        tokenRow.add(tokenBox, 0);
        finish(tokenRow);

        Row btns = new Row();
        btns.desc = Lang.t("conn.btn.d");
        int w3 = (contentW - 8) / 3;
        btns.add(Button.builder(Component.literal(Lang.t("conn.connect")), b -> {
            cfg.token = tokenBox.getValue().trim();
            cfg.save();
            BridgeClient.start();
        }).bounds(0, 0, w3, 20).build(), 0);
        btns.add(Button.builder(Component.literal(Lang.t("conn.disconnect")), b -> BridgeClient.stop())
            .bounds(0, 0, w3, 20).build(), w3 + 4);
        btns.add(Button.builder(Component.literal(Lang.t("conn.test")), b -> BridgeClient.test())
            .bounds(0, 0, w3, 20).build(), 2 * (w3 + 4));
        finish(btns);

        tgl("conn.auto", "conn.auto.d", () -> cfg.autoConnect, nv -> {
            cfg.autoConnect = nv;
            dirty = true;
        });

        Row ctrl = new Row();
        ctrl.desc = Lang.t("conn.ctrl.d");
        ctrl.add(Button.builder(Component.literal(Lang.t("conn.ctrl.prev")), b -> BridgeClient.sendCommand("previous", -1))
            .bounds(0, 0, w3, 20).build(), 0);
        ctrl.add(Button.builder(Component.literal(Lang.t("conn.ctrl.play")), b -> BridgeClient.sendCommand("toggle", -1))
            .bounds(0, 0, w3, 20).build(), w3 + 4);
        ctrl.add(Button.builder(Component.literal(Lang.t("conn.ctrl.next")), b -> BridgeClient.sendCommand("next", -1))
            .bounds(0, 0, w3, 20).build(), 2 * (w3 + 4));
        finish(ctrl);

        sld("conn.offset", "conn.offset.d", -3000, 3000, 50, () -> cfg.offsetMs, val -> {
            cfg.offsetMs = (int) Math.round(val);
            dirty = true;
        }, val -> String.format(Locale.ROOT, "%+d ms", Math.round(val)));
    }

    private void buildView() {
        cycV("hud", "view.hud", "hud", null);
        tglV("worldLyrics", "view.world");
        cycV("layout", "view.layout", "layout", null);
        sldV("distance", "view.distance", 4, 24, 0.5, val -> num(val, " m"));
        sldV("spread", "view.spread", 15, 90, 1, val -> whole(val, "°"));
        sldV("heightDeg", "view.height", -10, 40, 1, val -> whole(val, "°"));
        sldV("spacing", "view.spacing", 0.6, 2.0, 0.05, val -> String.format(Locale.ROOT, "%.2fx", val));
    }

    private static String fontName(String spec) {
        if (spec.equals("mixed")) return Lang.t("font.mixed");
        String base = spec.split("\\|")[0].trim();
        return switch (base) {
            case "spotifybridge:poppins_bold_italic" -> "Poppins Bold Italic";
            case "spotifybridge:poppins_bold" -> "Poppins Bold";
            case "spotifybridge:anton" -> "Anton";
            case "spotifybridge:archivo_black" -> "Archivo Black";
            case "spotifybridge:serif_bold_italic" -> "Serif Bold Italic";
            case "minecraft:default" -> "Minecraft";
            default -> base;
        };
    }

    private void buildText() {
        Config cfg = Config.get();
        List<String> fonts = new ArrayList<>();
        fonts.add("mixed");
        fonts.addAll(cfg.fonts);
        if (!fonts.contains(cfg.v.font)) fonts.add(cfg.v.font);
        cyc("text.font", Lang.t("text.font.d"), fonts, () -> cfg.v.font, nv -> {
            cfg.v.font = nv;
            changed("font");
        }, SettingsScreen::fontName, null);

        Row custom = new Row();
        custom.desc = Lang.t("text.custom.d");
        EditBox box = new EditBox(font, 0, 0, contentW, 20, Component.literal(Lang.t("text.custom")));
        box.setMaxLength(80);
        box.setValue(cfg.v.font.equals("mixed") || cfg.fonts.contains(cfg.v.font) ? "" : cfg.v.font);
        box.setResponder(s -> {
            String t = s.trim();
            if (t.matches("[a-z0-9_.-]+:[a-z0-9_./-]+(\\|[a-z]+)*")) {
                cfg.v.font = t;
                changed("font");
            }
        });
        custom.add(box, 0);
        finish(custom);

        cycV("weight", "text.weight", "weight", null);
        sldV("scale", "text.scale", 0.4, 3.0, 0.05, val -> String.format(Locale.ROOT, "%.2fx", val));
        sldV("opacity", "text.opacity", 20, 100, 1, val -> whole(val, "%"));
        tglV("uppercase", "text.caps");
        sldV("animSpeed", "text.animspeed", 0.3, 3.0, 0.05, val -> String.format(Locale.ROOT, "%.2fx", val));
        tglV("animPop", "text.pop");
        tglV("animFloat", "text.float");
    }

    // ---- renk sekmesi ----

    private int targetRgb() {
        Visual v = Config.get().v;
        String s = switch (TARGETS[target]) {
            case "text" -> v.textColor;
            case "autoLight" -> v.autoLight;
            case "autoDark" -> v.autoDark;
            case "glow" -> v.glowColor;
            case "border" -> v.borderColor.equals("auto") ? "000000" : v.borderColor;
            case "skyDay" -> v.skyDay;
            default -> v.skyNight;
        };
        return Colors.parseHex(s, 0xFFFFFF);
    }

    private void applyTargetColor(int rgb) {
        Visual v = Config.get().v;
        String h = Colors.hex(rgb);
        switch (TARGETS[target]) {
            case "text" -> v.textColor = h;
            case "autoLight" -> v.autoLight = h;
            case "autoDark" -> v.autoDark = h;
            case "glow" -> {
                v.glowColor = h;
                v.glowColorMode = "manual"; // rengi elle seçen, onu görmek ister
            }
            case "border" -> v.borderColor = h;
            case "skyDay" -> v.skyDay = h;
            default -> v.skyNight = h;
        }
        changed("color");
    }

    private void syncColorWidgets(int rgb, boolean updateSliders) {
        colorSync = true;
        if (updateSliders) {
            if (sR != null) sR.setRaw((rgb >> 16) & 255);
            if (sG != null) sG.setRaw((rgb >> 8) & 255);
            if (sB != null) sB.setRaw(rgb & 255);
        }
        if (hexBox != null) hexBox.setValue(Colors.hex(rgb));
        colorSync = false;
    }

    private Slider channelSlider(int w, String letter, int shift) {
        return new Slider(w, 0, 255, 1, (targetRgb() >> shift) & 255,
            val -> letter + ": " + Math.round(val), val -> {
                int rgb = (targetRgb() & ~(0xFF << shift)) | ((int) Math.round(val) << shift);
                applyTargetColor(rgb);
                syncColorWidgets(rgb, false);
            });
    }

    private void buildColor() {
        Config cfg = Config.get();
        Visual v = cfg.v;
        cyc("color.mode", Lang.t("color.mode.d." + v.colorMode), Visual.CHOICES.get("colorMode"),
            () -> cfg.v.colorMode, nv -> {
                cfg.v.colorMode = nv;
                changed("colorMode");
            }, val -> Lang.t("cmode." + val), this::rebuildWidgets);

        if (v.colorMode.equals("auto")) {
            info(() -> {
                float b = SkyProbe.brightness();
                boolean dark = Colors.luminance(TextColors.text(Config.get().v, b, 0L, 0f)) < 0.5;
                return Lang.f("c.brightness", Math.round(b * 100f), Lang.t(dark ? "c.auto_dark" : "c.auto_light"));
            });
        }
        if (v.colorMode.equals("rgb")) {
            sldV("rgbSpeed", "color.rgbspeed", 0.2, 4.0, 0.1, val -> String.format(Locale.ROOT, "%.1fx", val));
        }

        List<String> names = new ArrayList<>(List.of(TARGETS));
        cyc("color.target", Lang.t("color.target.d"), names, () -> TARGETS[target], nv -> target = names.indexOf(nv),
            val -> Lang.t("target." + val), this::rebuildWidgets);

        int w3 = (contentW - 8) / 3;
        Row sliders = new Row();
        sR = channelSlider(w3, "R", 16);
        sG = channelSlider(w3, "G", 8);
        sB = channelSlider(w3, "B", 0);
        sliders.add(sR, 0);
        sliders.add(sG, w3 + 4);
        sliders.add(sB, 2 * (w3 + 4));
        finish(sliders);

        Row hexRow = new Row();
        hexRow.desc = Lang.t("color.hex.d");
        hexBox = new EditBox(font, 0, 0, 100, 20, Component.literal("HEX"));
        hexBox.setMaxLength(7);
        hexBox.setValue(Colors.hex(targetRgb()));
        hexBox.setResponder(s -> {
            if (colorSync) return;
            String h = s.trim();
            if (h.startsWith("#")) h = h.substring(1);
            if (h.length() == 6 && Colors.isHex(h)) {
                int rgb = Colors.parseHex(h, 0);
                applyTargetColor(rgb);
                syncColorWidgets(rgb, true);
            }
        });
        hexRow.add(hexBox, 0);
        hexRow.extra = (g, y) -> {
            g.fill(left + 106, y, left + 146, y + 20, 0xFF000000 | targetRgb());
            g.renderOutline(left + 106, y, 40, 20, 0xAAFFFFFF);
        };
        finish(hexRow);

        Row pal = new Row();
        pal.desc = Lang.t("color.palette.d");
        int sw = Math.max(14, (contentW - 2 * (PALETTE.length - 1)) / PALETTE.length);
        List<Button> swatches = new ArrayList<>();
        for (int i = 0; i < PALETTE.length; i++) {
            final int color = PALETTE[i];
            Button b = Button.builder(Component.empty(), btn -> {
                applyTargetColor(color);
                syncColorWidgets(color, true);
            }).bounds(0, 0, sw, 20).build();
            swatches.add(b);
            pal.add(b, i * (sw + 2));
        }
        pal.extra = (g, y) -> {
            for (int i = 0; i < swatches.size(); i++) {
                Button b = swatches.get(i);
                g.fill(b.getX() + 2, b.getY() + 2, b.getX() + b.getWidth() - 2, b.getY() + b.getHeight() - 2,
                    0xFF000000 | PALETTE[i]);
            }
        };
        finish(pal);
    }

    private void buildFx() {
        Config cfg = Config.get();
        tglV("seeThrough", "fx.seethrough");
        tglV("glow", "fx.glow");
        sldV("glowIntensity", "fx.glowint", 0, 100, 1, val -> whole(val, "%"));
        sldV("glowSize", "fx.glowsize", 0.5, 4.0, 0.1, val -> num(val, " px"));
        cycV("glowColorMode", "fx.glowmode", "gmode", null);
        cycV("glowQuality", "fx.glowq", "q", null);
        tglV("border", "fx.border");
        sldV("borderWidth", "fx.borderw", 0.5, 2.0, 0.1, val -> num(val, " px"));
        cyc("fx.bordercolor", Lang.t("fx.bordercolor.d"), List.of("auto", "manual"),
            () -> cfg.v.borderColor.equals("auto") ? "auto" : "manual", nv -> {
                cfg.v.borderColor = nv.equals("auto") ? "auto" : "000000";
                changed("borderColor");
            }, val -> Lang.t("bcol." + val), null);
        cycV("backdrop", "fx.backdrop", "bd", null);
        sldV("backdropOpacity", "fx.backdropop", 0, 80, 1, val -> whole(val, "%"));
    }

    private void buildSky() {
        tglV("sky", "sky.enable");
        tglV("skyAuto", "sky.auto");
        sldV("skyStrength", "sky.strength", 0, 100, 1, val -> whole(val, "%"));
        act("sky.day", "sky.day.d", () -> editColor("skyDay"));
        act("sky.night", "sky.night.d", () -> editColor("skyNight"));
        info(() -> Lang.f("c.brightness", Math.round(SkyProbe.brightness() * 100f),
            Lang.t(Colors.luminance(TextColors.text(Config.get().v, SkyProbe.brightness(), 0L, 0f)) < 0.5
                ? "c.auto_dark" : "c.auto_light")));
    }

    private void editColor(String targetName) {
        for (int i = 0; i < TARGETS.length; i++) if (TARGETS[i].equals(targetName)) target = i;
        tab = TAB_COLOR;
        scroll = 0;
        rebuildWidgets();
    }

    private void buildProfiles() {
        Config cfg = Config.get();
        info(() -> Lang.f("prof.cur", Config.get().profile));

        String[] names = Profiles.BUILTIN;
        for (int i = 0; i < names.length; i += 2) {
            Row r = new Row();
            if (i == 0) r.desc = Lang.t("prof.builtin.d");
            int w2 = (contentW - 4) / 2;
            for (int k = 0; k < 2 && i + k < names.length; k++) {
                final String n = names[i + k];
                r.add(Button.builder(Component.literal(Lang.t("prof." + n)), b -> {
                    cfg.applyVisual(Profiles.builtin(n), n);
                    rebuildWidgets();
                }).bounds(0, 0, w2, 20).build(), k * (w2 + 4));
            }
            finish(r);
        }

        for (int slot = 0; slot < 3; slot++) {
            final int idx = slot;
            Row r = new Row();
            if (slot == 0) r.desc = Lang.t("prof.slot.d");
            int w2 = (contentW - 4) / 2;
            r.add(Button.builder(Component.literal(Lang.f("prof.save", slot + 1)), b -> {
                cfg.slots[idx] = cfg.v.copy();
                cfg.save();
                rebuildWidgets();
            }).bounds(0, 0, w2, 20).build(), 0);
            Button load = Button.builder(Component.literal(Lang.f("prof.load", slot + 1)), b -> {
                if (cfg.slots[idx] != null) {
                    cfg.applyVisual(cfg.slots[idx], "custom " + (idx + 1));
                    rebuildWidgets();
                }
            }).bounds(0, 0, w2, 20).build();
            load.active = cfg.slots[slot] != null;
            r.add(load, w2 + 4);
            finish(r);
        }

        act("prof.reset", "prof.reset.d", () -> {
            cfg.resetVisual();
            rebuildWidgets();
        });
        tgl("prof.demo", "prof.demo.d", Demo::active, nv -> {
            if (nv) Demo.start(0);
            else Demo.stop();
        });
    }

    private void buildSystem() {
        Config cfg = Config.get();
        cyc("sys.lang", Lang.t("sys.lang.d"), List.of("tr", "en"), () -> cfg.language, nv -> cfg.setLanguage(nv),
            val -> Lang.t("lang." + val), this::rebuildWidgets);
        tglV("lowPower", "sys.lowpower");
        sldV("maxWords", "sys.maxwords", 8, 80, 1, val -> whole(val, ""));
        info(() -> Lang.t("sys.about"));
    }

    // ------------------------------------------------------------------ kaydırıcı

    private static final class Slider extends AbstractSliderButton {
        private final double min;
        private final double max;
        private final double step;
        private final DoubleFunction<String> label;
        private final DoubleConsumer onChange;

        Slider(int w, double min, double max, double step, double cur,
               DoubleFunction<String> label, DoubleConsumer onChange) {
            super(0, 0, w, 20, Component.empty(), max > min ? (cur - min) / (max - min) : 0.0);
            this.min = min;
            this.max = max;
            this.step = step;
            this.label = label;
            this.onChange = onChange;
            updateMessage();
        }

        private double current() {
            double v = min + value * (max - min);
            if (step > 0) v = Math.round(v / step) * step;
            return Math.max(min, Math.min(max, v));
        }

        @Override
        protected void updateMessage() {
            if (label == null) return; // üst sınıf kurucusu erken çağırırsa
            setMessage(Component.literal(label.apply(current())));
        }

        @Override
        protected void applyValue() {
            onChange.accept(current());
        }

        void setRaw(double cur) {
            value = max > min ? Math.max(0.0, Math.min(1.0, (cur - min) / (max - min))) : 0.0;
            updateMessage();
        }
    }
}
