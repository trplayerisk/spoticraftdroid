package dev.spotifybridge.mod;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** /sb (uzun: /sbridge) komutları. Menü gelene kadar bütün ayarlar buradan yapılır. */
final class Commands {
    private Commands() {}

    static void register(CommandDispatcher<FabricClientCommandSource> d) {
        for (String root : new String[]{"sbridge", "sb"}) {
            d.register(ClientCommandManager.literal(root)
                .executes(c -> {
                    reply(c.getSource(), Lang.t("c.help"));
                    return 1;
                })
                .then(ClientCommandManager.argument("args", StringArgumentType.greedyString())
                    .executes(c -> {
                        run(c.getSource(), StringArgumentType.getString(c, "args"));
                        return 1;
                    })));
        }
    }

    private static void run(FabricClientCommandSource src, String line) {
        String[] a = line.trim().split("\\s+", 2);
        String cmd = a[0].toLowerCase(Locale.ROOT);
        String arg = a.length > 1 ? a[1].trim() : "";
        Config cfg = Config.get();

        switch (cmd) {
            case "status" -> status(src);
            case "connect" -> {
                BridgeClient.start();
                reply(src, Lang.t("c.connecting"));
            }
            case "disconnect" -> {
                BridgeClient.stop();
                reply(src, Lang.t("c.disconnected"));
            }
            case "menu" -> {
                reply(src, Lang.t("c.menu"));
                Minecraft mc = Minecraft.getInstance();
                // sohbet ekranı kapandıktan sonra aç
                mc.execute(() -> mc.setScreen(new SettingsScreen(null)));
            }
            case "test" -> {
                BridgeClient.test();
                reply(src, Lang.t("test.wait"));
            }
            case "token" -> {
                if (arg.isEmpty()) {
                    reply(src, Lang.t("c.token_usage"));
                    return;
                }
                cfg.token = arg;
                cfg.save();
                BridgeClient.start();
                reply(src, Lang.t("c.token_saved"));
            }
            case "port" -> {
                Integer p = parseInt(arg);
                if (p == null || p < 1 || p > 65535) {
                    reply(src, Lang.t("c.port_usage"));
                    return;
                }
                cfg.port = p;
                cfg.save();
                reply(src, Lang.f("c.port_saved", p));
            }
            case "play", "pause", "toggle", "next" -> control(src, cmd, -1);
            case "prev", "previous" -> control(src, "previous", -1);
            case "seek" -> {
                Double sec = parseDouble(arg);
                if (sec == null || sec < 0) {
                    reply(src, Lang.t("c.seek_usage"));
                    return;
                }
                control(src, "seek", (long) (sec * 1000));
            }
            case "set" -> set(src, arg);
            case "get" -> get(src, arg);
            case "profile" -> profile(src, arg);
            case "save" -> saveSlot(src, arg);
            case "reset" -> {
                cfg.resetVisual();
                reply(src, Lang.t("c.reset_done"));
            }
            case "demo" -> demo(src, arg);
            case "lang" -> {
                if (!arg.equalsIgnoreCase("tr") && !arg.equalsIgnoreCase("en")) {
                    reply(src, Lang.t("c.lang_usage"));
                    return;
                }
                cfg.setLanguage(arg);
                reply(src, Lang.t("c.lang_set"));
            }
            case "offset" -> {
                Integer ms = parseInt(arg);
                if (ms == null) {
                    reply(src, Lang.t("c.offset_usage"));
                    return;
                }
                cfg.offsetMs = Math.max(-5000, Math.min(5000, ms));
                cfg.save();
                reply(src, Lang.f("c.offset_set", cfg.offsetMs));
            }
            case "fonts" -> reply(src, Lang.t("c.fonts") + "\nmixed\n" + String.join("\n", cfg.fonts));
            default -> reply(src, Lang.t("c.help"));
        }
    }

    // ---- durum / kontrol ----

    private static void status(FabricClientCommandSource src) {
        StringBuilder sb = new StringBuilder(Lang.f("c.status", BridgeState.statusText()));
        Models.Track t = BridgeState.realTrack;
        Models.Lyrics l = BridgeState.realLyrics;
        if (t != null) sb.append('\n').append(Lang.f("c.status_track", t.artist(), t.title()));
        if (l != null) sb.append('\n').append(Lang.f("c.status_lyrics", l.status(), l.lines().size()));
        if (!BridgeState.testResult.isEmpty()) sb.append('\n').append(BridgeState.testResult);
        Visual v = Config.get().v;
        int pct = Math.round(SkyProbe.brightness() * 100f);
        boolean darkText = Colors.luminance(TextColors.text(v, SkyProbe.brightness(), 0L, 0f)) < 0.5;
        if (v.colorMode.equals("auto")) {
            sb.append('\n').append(Lang.f("c.brightness", pct, Lang.t(darkText ? "c.auto_dark" : "c.auto_light")));
        }
        sb.append('\n').append(Lang.f("c.sky_state", Lang.t(v.sky ? "c.sky_on" : "c.sky_off"), v.skyStrength));
        reply(src, sb.toString());
    }

    private static void control(FabricClientCommandSource src, String action, long posMs) {
        if (!BridgeClient.sendCommand(action, posMs)) {
            reply(src, Lang.f("c.notconn", BridgeState.statusText()));
        }
    }

    // ---- ayarlar: /sb set, /sb get ----

    private static Field field(String name) {
        for (Field f : Visual.class.getFields()) {
            if (!Modifier.isStatic(f.getModifiers()) && f.getName().equalsIgnoreCase(name)) return f;
        }
        return null;
    }

    private static void set(FabricClientCommandSource src, String arg) {
        String[] p = arg.split("\\s+", 2);
        if (p.length < 2 || p[0].isEmpty() || p[1].isBlank()) {
            reply(src, Lang.t("c.set_usage"));
            return;
        }
        Field f = field(p[0]);
        if (f == null) {
            reply(src, Lang.f("c.unknown_key", p[0]));
            return;
        }
        String key = f.getName();
        String val = p[1].trim();
        Config cfg = Config.get();
        Visual v = cfg.v;
        try {
            Class<?> type = f.getType();
            if (type == boolean.class) {
                Boolean b = parseBool(val);
                if (b == null) {
                    reply(src, Lang.f("c.set_bad", val));
                    return;
                }
                f.setBoolean(v, b);
            } else if (type == int.class) {
                Integer n = parseInt(val);
                if (n == null) {
                    reply(src, Lang.f("c.set_bad", val));
                    return;
                }
                f.setInt(v, n);
            } else if (type == double.class) {
                Double d = parseDouble(val);
                if (d == null) {
                    reply(src, Lang.f("c.set_bad", val));
                    return;
                }
                f.setDouble(v, d);
            } else {
                String s = val;
                List<String> choices = Visual.CHOICES.get(key);
                if (choices != null) {
                    s = s.toLowerCase(Locale.ROOT);
                    if (!choices.contains(s)) {
                        reply(src, Lang.f("c.set_choices", String.join(", ", choices)));
                        return;
                    }
                } else if (Visual.HEX_KEYS.contains(key)) {
                    boolean autoOk = key.equals("borderColor") && s.equalsIgnoreCase("auto");
                    if (autoOk) {
                        s = "auto";
                    } else if (Colors.isHex(s)) {
                        s = Colors.hex(Colors.parseHex(s, 0));
                    } else {
                        reply(src, Lang.f("c.set_bad", val));
                        return;
                    }
                }
                f.set(v, s);
            }
        } catch (IllegalAccessException e) {
            reply(src, Lang.f("c.set_bad", val));
            return;
        }
        v.clamp();
        cfg.profile = "custom";
        if (Visual.LAYOUT_KEYS.contains(key)) Config.touchLayout();
        cfg.save();
        reply(src, Lang.f("c.set_ok", key, valueOf(f, v)));
    }

    private static void get(FabricClientCommandSource src, String arg) {
        Visual v = Config.get().v;
        if (!arg.isEmpty()) {
            Field f = field(arg);
            if (f == null) {
                reply(src, Lang.f("c.unknown_key", arg));
                return;
            }
            reply(src, Lang.f("c.set_ok", f.getName(), valueOf(f, v)));
            return;
        }
        List<String> parts = new ArrayList<>();
        for (Field f : Visual.class.getFields()) {
            if (!Modifier.isStatic(f.getModifiers())) parts.add(f.getName() + "=" + valueOf(f, v));
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.size(); i++) {
            sb.append(parts.get(i)).append(i % 3 == 2 ? "\n" : "  ");
        }
        reply(src, sb.toString().trim());
    }

    private static String valueOf(Field f, Visual v) {
        try {
            return String.valueOf(f.get(v));
        } catch (IllegalAccessException e) {
            return "?";
        }
    }

    // ---- profiller ----

    private static void profile(FabricClientCommandSource src, String arg) {
        Config cfg = Config.get();
        String name = arg.toLowerCase(Locale.ROOT);
        Visual nv = Profiles.builtin(name);
        String shown = name;
        if (nv == null && name.matches("[1-3]")) {
            int slot = Integer.parseInt(name);
            Visual sv = cfg.slots[slot - 1];
            if (sv == null) {
                reply(src, Lang.f("c.slot_empty", slot));
                return;
            }
            nv = sv;
            shown = "custom " + slot;
        }
        if (nv == null) {
            reply(src, Lang.t("c.profile_bad"));
            return;
        }
        cfg.applyVisual(nv, name);
        reply(src, Lang.f("c.profile_applied", shown));
    }

    private static void saveSlot(FabricClientCommandSource src, String arg) {
        if (!arg.matches("[1-3]")) {
            reply(src, Lang.t("c.slot_usage"));
            return;
        }
        int slot = Integer.parseInt(arg);
        Config cfg = Config.get();
        cfg.slots[slot - 1] = cfg.v.copy();
        cfg.save();
        reply(src, Lang.f("c.slot_saved", slot));
    }

    // ---- demo ----

    private static void demo(FabricClientCommandSource src, String arg) {
        if (arg.equalsIgnoreCase("off") || (Demo.active() && arg.isEmpty())) {
            Demo.stop();
            reply(src, Lang.t("c.demo_off"));
            return;
        }
        Integer sec = arg.isEmpty() ? Integer.valueOf(60) : parseInt(arg);
        if (sec == null || sec < 5) sec = 60;
        Demo.start(sec * 1000L);
        reply(src, Lang.f("c.demo_on", sec));
    }

    // ---- ayrıştırma ----

    private static Boolean parseBool(String s) {
        return switch (s.toLowerCase(Locale.ROOT)) {
            case "true", "on", "1", "yes", "aç", "ac", "evet" -> Boolean.TRUE;
            case "false", "off", "0", "no", "kapat", "hayır", "hayir" -> Boolean.FALSE;
            default -> null;
        };
    }

    private static Integer parseInt(String s) {
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static Double parseDouble(String s) {
        try {
            return Double.parseDouble(s.trim().replace(',', '.'));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static void reply(FabricClientCommandSource src, String msg) {
        src.sendFeedback(Component.literal(msg));
    }
}
