package dev.spotifybridge.mod;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** config/spotifybridge.json: bağlantı ayarları + görünüm ayarları (Visual) + özel profil slotları. */
public final class Config {
    public String token = "";
    public int port = 38765;
    public boolean autoConnect = true;
    /** Uygulamadan gelen profil/dil mesajlarını uygula (Bölüm 5'te kullanılacak). */
    public boolean syncFromApp = false;
    /** "tr" veya "en". */
    public String language = defaultLanguage();
    /** Sözlerin zamanlaması: pozitif değer sözleri erkene alır. */
    public int offsetMs = 0;
    /** Son uygulanan profilin adı ("custom" = elle değiştirilmiş). */
    public String profile = "custom";
    public Visual v = new Visual();
    /** Kullanıcının kendi kaydettiği 3 profil (boş slot = null). */
    public Visual[] slots = new Visual[3];
    /** "ad_alani:font" veya "ad_alani:font|bold|italic". Karışık modda bunlardan rastgele seçilir. */
    public List<String> fonts = defaultFonts();

    private static Config instance;
    private static volatile int layoutRev;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static List<String> defaultFonts() {
        return new ArrayList<>(List.of(
            "spotifybridge:poppins_bold_italic",
            "spotifybridge:poppins_bold",
            "spotifybridge:anton",
            "spotifybridge:archivo_black",
            "spotifybridge:serif_bold_italic",
            "minecraft:default|bold"
        ));
    }

    public static String defaultLanguage() {
        return Locale.getDefault().getLanguage().equals("tr") ? "tr" : "en";
    }

    public static synchronized Config get() {
        if (instance == null) {
            instance = load();
            Lang.set(instance.language);
        }
        return instance;
    }

    /** Yerleşimi etkileyen bir ayar değişti: kelime planları yeniden kurulsun. */
    public static void touchLayout() {
        layoutRev++;
    }

    public static int layoutRev() {
        return layoutRev;
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("spotifybridge.json");
    }

    private static Config load() {
        Path p = file();
        if (Files.exists(p)) {
            try (Reader r = Files.newBufferedReader(p, StandardCharsets.UTF_8)) {
                Config c = GSON.fromJson(r, Config.class);
                if (c != null) {
                    c.sanitize();
                    return c;
                }
            } catch (Exception ignored) {
                // bozuk dosya: varsayılana dön
            }
        }
        Config c = new Config();
        c.save();
        return c;
    }

    public synchronized void save() {
        try (Writer w = Files.newBufferedWriter(file(), StandardCharsets.UTF_8)) {
            GSON.toJson(this, w);
        } catch (IOException ignored) {
            // yazılamadıysa bellekteki değerlerle devam
        }
    }

    /** Görünüm ayarlarını verilen profille değiştirir. */
    public synchronized void applyVisual(Visual nv, String name) {
        v = nv.copy().clamp();
        profile = name;
        touchLayout();
        save();
    }

    public synchronized void resetVisual() {
        applyVisual(new Visual(), "custom");
    }

    public synchronized void setLanguage(String lang) {
        language = "tr".equalsIgnoreCase(lang) ? "tr" : "en";
        Lang.set(language);
        save();
    }

    private void sanitize() {
        if (token == null) token = "";
        if (port < 1 || port > 65535) port = 38765;
        if (v == null) v = new Visual();
        v.clamp();
        if (slots == null || slots.length != 3) {
            Visual[] n = new Visual[3];
            if (slots != null) System.arraycopy(slots, 0, n, 0, Math.min(3, slots.length));
            slots = n;
        }
        for (Visual s : slots) if (s != null) s.clamp();
        if (fonts == null || fonts.isEmpty()) fonts = defaultFonts();
        if (language == null || !(language.equals("tr") || language.equals("en"))) language = defaultLanguage();
        if (profile == null) profile = "custom";
        offsetMs = Math.max(-5000, Math.min(5000, offsetMs));
    }
}
