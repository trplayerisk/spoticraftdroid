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
            "/sb menu | token <t> | connect | disconnect | status | test\n"
                + "/sb play | pause | next | prev | seek <sn>\n"
                + "/sb set <ayar> <değer> | get [ayar] | profile <ad|1-3> | save <1-3> | reset\n"
                + "/sb demo [sn|off] | lang <tr|en> | offset <ms> | fonts\n"
                + "renk: /sb set colorMode <auto|manual|rgb> | textColor <hex> | autoLight <hex> | autoDark <hex>\n"
                + "gökyüzü: /sb set sky true | skyStrength <0-100> | skyAuto <true|false> | skyDay <hex> | skyNight <hex>",
            "/sb menu | token <t> | connect | disconnect | status | test\n"
                + "/sb play | pause | next | prev | seek <s>\n"
                + "/sb set <setting> <value> | get [setting] | profile <name|1-3> | save <1-3> | reset\n"
                + "/sb demo [s|off] | lang <tr|en> | offset <ms> | fonts\n"
                + "color: /sb set colorMode <auto|manual|rgb> | textColor <hex> | autoLight <hex> | autoDark <hex>\n"
                + "sky: /sb set sky true | skyStrength <0-100> | skyAuto <true|false> | skyDay <hex> | skyNight <hex>");


        // ---- ayarlar menüsü (2B-1) ----
        a("on", "Açık", "On");
        a("off", "Kapalı", "Off");
        a("done", "Bitti", "Done");
        a("menu.title", "Söz Ayarları", "Lyric Settings");
        a("tab.conn", "Bağlantı", "Link");
        a("tab.view", "Görünüm", "Display");
        a("tab.text", "Yazı", "Text");
        a("tab.color", "Renk", "Color");
        a("tab.fx", "Efekt", "Effects");
        a("tab.sky", "Gökyüzü", "Sky");
        a("tab.prof", "Profil", "Profiles");
        a("tab.sys", "Sistem", "System");
        a("pv.w1", "Örnek", "Sample");
        a("pv.w2", "söz", "lyric");
        a("pv.w3", "Ağşıİ", "Aa Gg");
        a("pv.day", "Gündüz", "Day");
        a("pv.night", "Gece", "Night");

        a("conn.status", "Durum", "Status");
        a("conn.track", "Şarkı: %s — %s  [%s]", "Track: %s — %s  [%s]");
        a("conn.notrack", "Şarkı yok", "No track");
        a("conn.token", "Token", "Token");
        a("conn.token.d", "Uygulamada gösterilen token'ı buraya yapıştır, sonra Bağlan'a bas.", "Paste the token shown in the app here, then press Connect.");
        a("conn.connect", "Bağlan", "Connect");
        a("conn.disconnect", "Kes", "Disconnect");
        a("conn.test", "Test", "Test");
        a("conn.btn.d", "Bağlan: token ile uygulamaya bağlanır. Test: uygulamaya ping atar ve süreyi ölçer.", "Connect: links to the app using the token. Test: pings the app and measures the delay.");
        a("conn.auto", "Otomatik bağlan", "Auto connect");
        a("conn.auto.d", "Oyun açılınca token kayıtlıysa kendiliğinden bağlanır.", "Connects by itself when the game starts if a token is saved.");
        a("conn.ctrl.prev", "Önceki", "Prev");
        a("conn.ctrl.play", "Oynat/Duraklat", "Play/Pause");
        a("conn.ctrl.next", "Sonraki", "Next");
        a("conn.ctrl.d", "Telefondaki müziği oyundan kontrol eder (bağlıyken).", "Controls the music on your phone from the game (while connected).");
        a("conn.offset", "Söz kaydırma", "Lyric offset");
        a("conn.offset.d", "Sözler şarkıdan geç kalıyorsa + , erken geliyorsa - değer ver (milisaniye).", "Use + if lyrics are late, - if they come too early (milliseconds).");

        a("view.hud", "HUD", "HUD");
        a("view.hud.d", "Üstte gösterilen şarkı kartı ve söz çubuğu.", "The song card and lyric bar shown at the top.");
        a("hud.off", "Kapalı", "Off");
        a("hud.card", "Kart", "Card");
        a("hud.pill", "Söz çubuğu", "Lyric bar");
        a("hud.both", "Kart + çubuk", "Card + bar");
        a("view.world", "Havada sözler", "Floating lyrics");
        a("view.world.d", "Sözleri dünyada kelime kelime havada gösterir.", "Shows lyrics word by word floating in the world.");
        a("view.layout", "Yerleşim", "Layout");
        a("view.layout.d", "Dağınık: tek tek kelimeler. Sıralı: satır büyüyen sıralara bölünür. Otomatik: karışık.", "Scattered: single words. Stacked: the line is split into growing rows. Auto: mixed.");
        a("layout.auto", "Otomatik", "Auto");
        a("layout.scatter", "Dağınık", "Scattered");
        a("layout.stack", "Sıralı", "Stacked");
        a("view.distance", "Mesafe", "Distance");
        a("view.distance.d", "Sözlerin sana ne kadar uzakta belireceği (blok).", "How far from you the words appear (blocks).");
        a("view.spread", "Yatay yayılma", "Spread");
        a("view.spread.d", "Sözlerin sağa-sola ne kadar dağılacağı (derece).", "How widely words spread left and right (degrees).");
        a("view.height", "Yükseklik", "Height");
        a("view.height.d", "Sözlerin bakış hizasının ne kadar üstünde duracağı (derece).", "How far above eye level the words appear (degrees).");
        a("view.spacing", "Kelime aralığı", "Word spacing");
        a("view.spacing.d", "Kelimelerin birbirinden uzaklığı; büyütürsen üst üste binme azalır.", "Distance between words; raise it to reduce overlapping.");

        a("text.font", "Font", "Font");
        a("text.font.d", "Yazı tipi. Karışık: her kelimede farklı font kullanılır.", "Typeface. Mixed: a different font for each word.");
        a("font.mixed", "Karışık", "Mixed");
        a("text.custom", "Özel font", "Custom font");
        a("text.custom.d", "Resource pack'ten ad:font yaz (örn. mypack:fancy). Geçerliyse anında uygulanır.", "Type namespace:font from a resource pack (e.g. mypack:fancy). Applied instantly when valid.");
        a("text.weight", "Kalınlık", "Weight");
        a("text.weight.d", "Otomatik: fontun kendi kalınlığı. Kalın: ek kalınlaştırma. Normal: kalınlaştırma yok.", "Auto: the font's own weight. Bold: extra thickness. Normal: no extra thickness.");
        a("weight.auto", "Otomatik", "Auto");
        a("weight.normal", "Normal", "Normal");
        a("weight.bold", "Kalın", "Bold");
        a("text.scale", "Boyut", "Size");
        a("text.scale.d", "Yazıların genel büyüklüğü.", "Overall size of the text.");
        a("text.opacity", "Şeffaflık", "Opacity");
        a("text.opacity.d", "Yazının görünürlüğü; düşürürsen daha saydam olur.", "Text visibility; lower values are more transparent.");
        a("text.caps", "BÜYÜK HARF", "UPPERCASE");
        a("text.caps.d", "Sözleri büyük harfle gösterir.", "Shows lyrics in capital letters.");
        a("text.animspeed", "Animasyon hızı", "Animation speed");
        a("text.animspeed.d", "Belirme, kaybolma ve süzülme hızı.", "Speed of appearing, fading and floating.");
        a("text.pop", "Belirme efekti", "Pop-in effect");
        a("text.pop.d", "Kelimeler belirirken küçükten büyüğe zıplar.", "Words bounce from small to full size as they appear.");
        a("text.float", "Süzülme", "Floating");
        a("text.float.d", "Kelimeler havada hafifçe yukarı aşağı sallanır.", "Words gently bob up and down.");

        a("color.mode", "Renk modu", "Color mode");
        a("cmode.auto", "Otomatik", "Auto");
        a("cmode.manual", "Manuel", "Manual");
        a("cmode.rgb", "RGB", "RGB");
        a("color.mode.d.auto", "Arka plan parlaklığına göre: aydınlıkta koyu, karanlıkta açık yazı. Renkleri aşağıdan seçebilirsin.", "Follows the background: dark text on bright, light text on dark. Pick the colors below.");
        a("color.mode.d.manual", "Her zaman senin seçtiğin tek renk (hedef: Yazı).", "Always the single color you pick (target: Text).");
        a("color.mode.d.rgb", "Renkler gökkuşağı gibi akar.", "Colors flow like a rainbow.");
        a("color.rgbspeed", "RGB hızı", "RGB speed");
        a("color.rgbspeed.d", "Gökkuşağı renk akışının hızı.", "Speed of the rainbow color flow.");
        a("color.target", "Düzenlenen renk", "Editing color");
        a("color.target.d", "Hangi rengin düzenleneceğini seç. Kaydırıcılar, HEX ve hazır renkler bu hedefe uygulanır.", "Choose which color to edit. Sliders, HEX and presets apply to this target.");
        a("target.text", "Yazı (manuel mod)", "Text (manual mode)");
        a("target.autoLight", "Otomatik: açık yazı", "Auto: light text");
        a("target.autoDark", "Otomatik: koyu yazı", "Auto: dark text");
        a("target.glow", "Glow", "Glow");
        a("target.border", "Kenarlık", "Border");
        a("target.skyDay", "Gökyüzü: gündüz", "Sky: day");
        a("target.skyNight", "Gökyüzü: gece", "Sky: night");
        a("color.hex.d", "RRGGBB biçiminde yaz, örn. FF4D4D. Glow rengini düzenlersen glow modu Manuel olur.", "Type RRGGBB, e.g. FF4D4D. Editing the glow color switches glow to Manual.");
        a("color.palette.d", "Hazır renklere dokun.", "Tap a preset color.");

        a("fx.seethrough", "İçinden görünme", "See-through");
        a("fx.seethrough.d", "Sözler arazinin ardında da görünür. Glow veya kenarlık açıksa otomatik açık kalır.", "Words stay visible behind terrain. Always on while glow or border is on.");
        a("fx.glow", "Glow", "Glow");
        a("fx.glow.d", "Yazının ARKASINDA renkli ışıma. Yazının üstüne çizilmez, siyah çizgi yapmaz.", "A colored halo BEHIND the text. Never drawn over it, no black lines.");
        a("fx.glowint", "Glow yoğunluğu", "Glow intensity");
        a("fx.glowint.d", "Işımanın ne kadar belirgin olacağı.", "How strong the halo looks.");
        a("fx.glowsize", "Glow boyutu", "Glow size");
        a("fx.glowsize.d", "Işımanın ne kadar yayılacağı.", "How far the halo spreads.");
        a("fx.glowmode", "Glow rengi", "Glow color");
        a("fx.glowmode.d", "Albüm: kapaktan. Yazı: yazıyla aynı. Manuel: Renk sekmesinden seç.", "Album: from the cover. Text: same as text. Manual: pick it in the Color tab.");
        a("gmode.accent", "Albüm rengi", "Album color");
        a("gmode.text", "Yazı rengi", "Text color");
        a("gmode.manual", "Manuel", "Manual");
        a("fx.glowq", "Glow kalitesi", "Glow quality");
        a("fx.glowq.d", "Düşük: 4 katman (hızlı). Yüksek: 8 katman (daha yumuşak, daha yavaş).", "Low: 4 layers (fast). High: 8 layers (smoother, slower).");
        a("q.low", "Düşük", "Low");
        a("q.high", "Yüksek", "High");
        a("fx.border", "Kenarlık", "Border");
        a("fx.border.d", "Yazının çevresinde ince çizgi; zor okunan arka planda işe yarar.", "A thin outline around the text; helps on hard-to-read backgrounds.");
        a("fx.borderw", "Kenarlık kalınlığı", "Border width");
        a("fx.borderw.d", "Kenarlık çizgisinin kalınlığı.", "Thickness of the border line.");
        a("fx.bordercolor", "Kenarlık rengi", "Border color");
        a("fx.bordercolor.d", "Otomatik: yazının zıt rengi. Manuel: Renk sekmesinde Kenarlık hedefini düzenle.", "Auto: opposite of the text. Manual: edit the Border target in the Color tab.");
        a("bcol.auto", "Otomatik", "Auto");
        a("bcol.manual", "Manuel", "Manual");
        a("fx.backdrop", "Arka plan plakası", "Backdrop plate");
        a("fx.backdrop.d", "Her kelimenin arkasına yarı saydam plaka koyar; açık havada okunurluğu artırır.", "Puts a translucent plate behind each word; improves readability in bright scenes.");
        a("bd.off", "Kapalı", "Off");
        a("bd.dark", "Koyu", "Dark");
        a("bd.light", "Açık", "Light");
        a("bd.accent", "Albüm rengi", "Album color");
        a("fx.backdropop", "Plaka opaklığı", "Plate opacity");
        a("fx.backdropop.d", "Arka plan plakasının ne kadar belirgin olacağı.", "How visible the backdrop plate is.");

        a("sky.enable", "Gökyüzü rengi", "Sky color");
        a("sky.enable.d", "Gökyüzü kubbesinin rengini değiştirir. Yalnızca Overworld; ufuktaki sis rengi vanilla kalır.", "Changes the sky dome color. Overworld only; horizon fog stays vanilla.");
        a("sky.auto", "Gündüz/gece profili", "Day/night profile");
        a("sky.auto.d", "Açık: gündüz ve gece renkleri arasında yumuşak geçiş. Kapalı: hep gündüz rengi.", "On: smooth blend between day and night colors. Off: always the day color.");
        a("sky.strength", "Güç", "Strength");
        a("sky.strength.d", "Orijinal gökyüzü ile seçtiğin renk arasındaki karışım oranı.", "Mix between the original sky and your chosen color.");
        a("sky.day", "Gündüz rengini düzenle", "Edit day color");
        a("sky.day.d", "Renk sekmesine geçer ve gündüz gökyüzü rengini düzenlemeye hazırlar.", "Opens the Color tab ready to edit the day sky color.");
        a("sky.night", "Gece rengini düzenle", "Edit night color");
        a("sky.night.d", "Renk sekmesine geçer ve gece gökyüzü rengini düzenlemeye hazırlar.", "Opens the Color tab ready to edit the night sky color.");

        a("prof.minimal", "Minimal", "Minimal");
        a("prof.rgb", "RGB", "RGB");
        a("prof.cinematic", "Sinematik", "Cinematic");
        a("prof.classic", "Klasik", "Classic");
        a("prof.builtin.d", "Hazır profiller: bütün görünüm ayarlarını tek dokunuşta değiştirir.", "Built-in profiles: change all visual settings with one tap.");
        a("prof.save", "Kaydet %d", "Save %d");
        a("prof.load", "Yükle %d", "Load %d");
        a("prof.slot.d", "Kendi ayarlarını 3 özel profil yuvasına kaydet, sonra geri yükle.", "Save your own settings into 3 custom slots and load them later.");
        a("prof.reset", "Varsayılana dön", "Reset to defaults");
        a("prof.reset.d", "Tüm görünüm ayarlarını fabrika değerine döndürür (token ve bağlantı korunur).", "Resets all visual settings to factory values (token and link are kept).");
        a("prof.demo", "Önizleme (demo)", "Preview (demo)");
        a("prof.demo.d", "Örnek sözleri gerçek bağlantıdan bağımsız gösterir; ayarları anında görürsün.", "Shows sample lyrics independent of the real connection; see changes instantly.");
        a("prof.cur", "Aktif profil: %s", "Active profile: %s");

        a("sys.lang", "Dil", "Language");
        a("sys.lang.d", "Menü ve mesajların dili.", "Language of the menu and messages.");
        a("lang.tr", "Türkçe", "Türkçe");
        a("lang.en", "English", "English");
        a("sys.lowpower", "Düşük güç modu", "Low power mode");
        a("sys.lowpower.d", "Glow, kenarlık, plaka ve animasyonları kapatır; zayıf telefonlarda FPS kazandırır.", "Turns off glow, border, plate and animations; saves FPS on weak phones.");
        a("sys.maxwords", "En çok kelime", "Max words");
        a("sys.maxwords.d", "Aynı anda çizilecek en fazla kelime sayısı.", "Most words drawn at the same time.");
        a("sys.about", "Sürüm 0.2.0 · Proje adı henüz kesin değil", "Version 0.2.0 · The project name is not final");
        a("c.menu", "Menü açılıyor…", "Opening menu…");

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
