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

/** config/spotifybridge.json. Oyun içinden /sbridge komutlarıyla da değiştirilebilir. */
public final class Config {
    public String token = "";
    public int port = 38765;
    public boolean autoConnect = true;

    /** off | card | pill | both */
    public String hud = "both";
    public boolean worldLyrics = true;
    /** auto | scatter | stack */
    public String layout = "auto";
    public double scale = 1.0;
    public double distance = 9.0;
    public boolean seeThrough = true;
    public boolean glow = true;
    public boolean uppercase = true;
    /** Pozitif değer sözleri erkene alır, negatif geciktirir. */
    public int offsetMs = 0;
    /** "ad_alani:font" veya "ad_alani:font|bold|italic". Kendi fontunu resource pack ile ekleyebilirsin. */
    public List<String> fonts = defaultFonts();

    private static Config instance;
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

    public static synchronized Config get() {
        if (instance == null) instance = load();
        return instance;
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

    private void sanitize() {
        if (token == null) token = "";
        if (hud == null) hud = "both";
        if (layout == null) layout = "auto";
        if (fonts == null || fonts.isEmpty()) fonts = defaultFonts();
        scale = Math.max(0.3, Math.min(4.0, scale));
        distance = Math.max(3.0, Math.min(40.0, distance));
        if (port < 1 || port > 65535) port = 38765;
    }
}
