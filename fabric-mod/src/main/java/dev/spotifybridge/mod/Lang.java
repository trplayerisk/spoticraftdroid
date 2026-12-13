package dev.spotifybridge.mod;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Türkçe / İngilizce metinler. Dil Config.language ile seçilir ("tr" veya "en"). */
public final class Lang {
    private static final Map<String, String[]> T = new HashMap<>();
    private static volatile boolean tr = true;

    private Lang() {}

    public static void set(String lang) {
        tr = "tr".equalsIgnoreCase(lang);
    }

    public static String current() {
        return tr ? "tr" : "en";
    }

    public static String t(String key) {
        String[] e = T.get(key);
        if (e == null) return key;
        return tr ? e[0] : e[1];
    }

    public static String f(String key, Object... args) {
        return String.format(Locale.ROOT, t(key), args);
    }

    public static Iterable<String> keys() {
        return T.keySet();
    }

    public static boolean complete(String key) {
        String[] e = T.get(key);
        return e != null && e.length == 2 && !e[0].isBlank() && !e[1].isBlank();
    }

    private static void a(String key, String trText, String enText) {
        T.put(key, new String[]{trText, enText});
    }

    static {
        // bağlantı durumu
        a("st.off", "bağlı değil", "not connected");
        a("st.connecting", "bağlanıyor…", "connecting…");
        a("st.auth", "kimlik doğrulanıyor…", "authenticating…");
        a("st.connected", "bağlandı", "connected");
        a("st.lost", "bağlantı koptu, yeniden denenecek", "connection lost, retrying");
        a("st.notoken", "token yok: /sb token <token>", "no token: /sb token <token>");
        a("st.rejected", "kimlik reddedildi: /sb token ile düzelt", "token rejected: fix it with /sb token");
        a("st.server", "sunucu hatası", "server error");
        a("st.error", "hata", "error");

        // söz senkron durumu
        a("sync.synced", "senkron", "synced");
        a("sync.search", "aranıyor…", "searching…");
        a("sync.plain", "düz metin", "plain text");
        a("sync.none", "söz yok", "no lyrics");
        a("sync.instr", "enstrümantal", "instrumental");
        a("sync.error", "söz alınamadı", "lyrics failed");

        // test
        a("test.ok", "Uygulama yanıt verdi: %d ms", "App responded: %d ms");
        a("test.off", "Bağlı değil, test edilemez", "Not connected, cannot test");
        a("test.wait", "Test ediliyor…", "Testing…");
        a("test.timeout", "Uygulama yanıt vermedi", "App did not respond");

        // komutlar
        a("c.connecting", "Bağlanılıyor…", "Connecting…");
        a("c.disconnected", "Bağlantı kapatıldı.", "Disconnected.");
        a("c.token_usage", "Kullanım: /sb token <uygulamadaki token>", "Usage: /sb token <token from the app>");
        a("c.token_saved", "Token kaydedildi, bağlanılıyor…", "Token saved, connecting…");
        a("c.port_usage", "Kullanım: /sb port <1-65535>", "Usage: /sb port <1-65535>");
        a("c.port_saved", "Port %d kaydedildi (/sb connect ile yeniden bağlan).", "Port %d saved (reconnect with /sb connect).");
        a("c.notconn", "Bağlı değil. Durum: %s", "Not connected. Status: %s");
        a("c.seek_usage", "Kullanım: /sb seek <saniye>", "Usage: /sb seek <seconds>");
        a("c.set_usage", "Kullanım: /sb set <ayar> <değer>   (liste: /sb get)", "Usage: /sb set <setting> <value>   (list: /sb get)");
        a("c.set_ok", "%s = %s", "%s = %s");
        a("c.set_bad", "Geçersiz değer: %s", "Invalid value: %s");
        a("c.set_choices", "İzinli değerler: %s", "Allowed values: %s");
        a("c.unknown_key", "Bilinmeyen ayar: %s", "Unknown setting: %s");
        a("c.profile_applied", "Profil uygulandı: %s", "Profile applied: %s");
        a("c.profile_bad", "Profil: minimal | rgb | cinematic | classic | 1 | 2 | 3", "Profile: minimal | rgb | cinematic | classic | 1 | 2 | 3");
        a("c.slot_saved", "Mevcut ayarlar %d. özel profile kaydedildi.", "Current settings saved to custom slot %d.");
        a("c.slot_empty", "%d. özel profil boş.", "Custom slot %d is empty.");
        a("c.slot_usage", "Kullanım: /sb save <1-3>", "Usage: /sb save <1-3>");
        a("c.reset_done", "Görünüm ayarları varsayılana döndü.", "Visual settings were reset to defaults.");
        a("c.demo_on", "Demo açık (%d sn). Sözler gerçek bağlantıdan bağımsız gösterilir.", "Demo on (%d s). Lyrics shown independently of the real connection.");
        a("c.demo_off", "Demo kapalı.", "Demo off.");
        a("c.lang_set", "Dil: Türkçe", "Language: English");
        a("c.lang_usage", "Kullanım: /sb lang <tr|en>", "Usage: /sb lang <tr|en>");
        a("c.offset_usage", "Kullanım: /sb offset <ms> (+ sözü erkene alır)", "Usage: /sb offset <ms> (+ shows lyrics earlier)");
        a("c.offset_set", "Söz kaydırma: %d ms", "Lyric offset: %d ms");
        a("c.status", "Durum: %s", "Status: %s");
        a("c.status_track", "Şarkı: %s — %s", "Track: %s — %s");
        a("c.status_lyrics", "Söz: %s (%d satır)", "Lyrics: %s (%d lines)");
        a("c.fonts", "Fontlar (/sb set font <ad> veya mixed):", "Fonts (/sb set font <name> or mixed):");
        a("c.brightness", "Arka plan parlaklığı: %d%%  →  otomatik yazı: %s", "Background brightness: %d%%  →  auto text: %s");
        a("c.auto_light", "açık", "light");
        a("c.auto_dark", "koyu", "dark");
        a("c.sky_state", "Gökyüzü rengi: %s (güç %d%%)", "Sky color: %s (strength %d%%)");
        a("c.sky_on", "açık", "on");
        a("c.sky_off", "kapalı", "off");
        a("c.help",
            "/sb token <t> | connect | disconnect | status | test\n"
                + "/sb play | pause | next | prev | seek <sn>\n"
                + "/sb set <ayar> <değer> | get [ayar] | profile <ad|1-3> | save <1-3> | reset\n"
                + "/sb demo [sn|off] | lang <tr|en> | offset <ms> | fonts\n"
                + "renk: /sb set colorMode <auto|manual|rgb> | textColor <hex> | autoLight <hex> | autoDark <hex>\n"
                + "gökyüzü: /sb set sky true | skyStrength <0-100> | skyAuto <true|false> | skyDay <hex> | skyNight <hex>",
            "/sb token <t> | connect | disconnect | status | test\n"
                + "/sb play | pause | next | prev | seek <s>\n"
                + "/sb set <setting> <value> | get [setting] | profile <name|1-3> | save <1-3> | reset\n"
                + "/sb demo [s|off] | lang <tr|en> | offset <ms> | fonts\n"
                + "color: /sb set colorMode <auto|manual|rgb> | textColor <hex> | autoLight <hex> | autoDark <hex>\n"
                + "sky: /sb set sky true | skyStrength <0-100> | skyAuto <true|false> | skyDay <hex> | skyNight <hex>");

        // demo söz satırları (12 satır)
        String[] dtr = {"Önizlemeye hoş geldin", "Sözler etrafında havada uçuşur", "Font, renk ve parlama seç",
            "Her şey canlı güncellenir", "Başka bir profil dene", "Sinematik ya da sade",
            "Kendi tarzını yarat", "Yazıyı istediğin gibi şekillendir", "Müzikle birlikte söyle",
            "Ayarları istediğin zaman değiştir", "Denediğin için teşekkürler", "Keyfini çıkar"};
        String[] den = {"Welcome to the preview", "Words float in the air around you", "Pick fonts, colors and glow",
            "Everything updates live", "Try a different profile", "Cinematic or minimal",
            "Make it your own", "Shape the text any way you like", "Sing along with the music",
            "Change the settings any time", "Thanks for trying it", "Enjoy the show"};
        for (int i = 0; i < dtr.length; i++) a("demo." + i, dtr[i], den[i]);
    }
}
