package dev.spotifybridge.mod;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.network.chat.Component;

import java.util.Locale;

/** /sbridge (kısa: /sb) komutları. Token'ı oyun içinden girmek için. */
final class Commands {
    private Commands() {}

    static void register(CommandDispatcher<FabricClientCommandSource> d) {
        for (String root : new String[]{"sbridge", "sb"}) {
            d.register(ClientCommandManager.literal(root)
                .executes(c -> {
                    reply(c.getSource(), help());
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
            case "status" -> {
                Models.Track t = BridgeState.track;
                Models.Lyrics l = BridgeState.lyrics;
                reply(src, "Durum: " + BridgeState.status
                    + (t != null ? "\nŞarkı: " + t.artist() + " — " + t.title() : "")
                    + (l != null ? "\nSöz: " + l.status() + " (" + l.lines().size() + " satır)" : ""));
            }
            case "connect" -> {
                BridgeClient.start();
                reply(src, "Bağlanılıyor…");
            }
            case "disconnect" -> {
                BridgeClient.stop();
                reply(src, "Bağlantı kapatıldı.");
            }
            case "token" -> {
                if (arg.isEmpty()) {
                    reply(src, "Kullanım: /sbridge token <uygulamadaki token>");
                    return;
                }
                cfg.token = arg;
                cfg.save();
                BridgeClient.start();
                reply(src, "Token kaydedildi, bağlanılıyor…");
            }
            case "port" -> {
                Integer p = parseInt(arg);
                if (p == null || p < 1 || p > 65535) {
                    reply(src, "Kullanım: /sbridge port <1-65535>");
                    return;
                }
                cfg.port = p;
                cfg.save();
                reply(src, "Port " + p + " (yeniden bağlanmak için /sbridge connect).");
            }
            case "play", "pause", "toggle", "next" -> control(src, cmd, -1);
            case "prev", "previous" -> control(src, "previous", -1);
            case "seek" -> {
                Double sec = parseDouble(arg);
                if (sec == null || sec < 0) {
                    reply(src, "Kullanım: /sbridge seek <saniye>");
                    return;
                }
                control(src, "seek", (long) (sec * 1000));
            }
            case "hud" -> setChoice(src, arg, new String[]{"off", "card", "pill", "both"}, v -> cfg.hud = v, "hud");
            case "layout" -> setChoice(src, arg, new String[]{"auto", "scatter", "stack"}, v -> cfg.layout = v, "layout");
            case "lyrics" -> cfg.worldLyrics = toggle(src, arg, "Havada söz", cfg.worldLyrics, cfg);
            case "glow" -> cfg.glow = toggle(src, arg, "Parlama", cfg.glow, cfg);
            case "seethrough" -> cfg.seeThrough = toggle(src, arg, "Duvar ardından görünme", cfg.seeThrough, cfg);
            case "caps" -> cfg.uppercase = toggle(src, arg, "BÜYÜK HARF", cfg.uppercase, cfg);
            case "scale" -> {
                Double v = parseDouble(arg);
                if (v == null) {
                    reply(src, "Kullanım: /sbridge scale <0.3-4>");
                    return;
                }
                cfg.scale = Math.max(0.3, Math.min(4.0, v));
                cfg.save();
                reply(src, "Boyut: " + cfg.scale);
            }
            case "dist" -> {
                Double v = parseDouble(arg);
                if (v == null) {
                    reply(src, "Kullanım: /sbridge dist <3-40>");
                    return;
                }
                cfg.distance = Math.max(3.0, Math.min(40.0, v));
                cfg.save();
                reply(src, "Uzaklık: " + cfg.distance);
            }
            case "offset" -> {
                Integer v = parseInt(arg);
                if (v == null) {
                    reply(src, "Kullanım: /sbridge offset <ms> (+ erkene alır, - geciktirir)");
                    return;
                }
                cfg.offsetMs = v;
                cfg.save();
                reply(src, "Söz kaydırma: " + v + " ms");
            }
            case "fonts" -> reply(src, "Fontlar:\n" + String.join("\n", cfg.fonts)
                + "\n(config/spotifybridge.json içinde düzenle; kendi fontunu resource pack ile ekleyebilirsin)");
            default -> reply(src, help());
        }
    }

    private static void control(FabricClientCommandSource src, String action, long posMs) {
        if (!BridgeClient.sendCommand(action, posMs)) {
            reply(src, "Bağlı değil. Durum: " + BridgeState.status);
        }
    }

    private static void setChoice(FabricClientCommandSource src, String arg, String[] allowed,
                                  java.util.function.Consumer<String> setter, String name) {
        String v = arg.toLowerCase(Locale.ROOT);
        for (String s : allowed) {
            if (s.equals(v)) {
                setter.accept(v);
                Config.get().save();
                reply(src, name + ": " + v);
                return;
            }
        }
        reply(src, "Kullanım: /sbridge " + name + " " + String.join("|", allowed));
    }

    private static boolean toggle(FabricClientCommandSource src, String arg, String label, boolean current, Config cfg) {
        boolean v = switch (arg.toLowerCase(Locale.ROOT)) {
            case "on", "aç", "ac", "1", "true" -> true;
            case "off", "kapat", "0", "false" -> false;
            default -> !current;
        };
        cfg.save();
        reply(src, label + ": " + (v ? "açık" : "kapalı"));
        return v;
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

    private static String help() {
        return "Spotify Bridge: /sb token <t> | connect | disconnect | status | play | pause | next | prev | seek <sn>\n"
            + "Görünüm: hud <off|card|pill|both> | layout <auto|scatter|stack> | lyrics | glow | seethrough | caps\n"
            + "Ayar: scale <x> | dist <x> | offset <ms> | fonts";
    }
}
