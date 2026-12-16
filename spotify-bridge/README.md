# Spotify Bridge

    android-app/   Kotlin Android uygulaması: Spotify MediaSession'ını okur, sözleri LRCLIB'den çeker,
                   127.0.0.1'de WebSocket sunucusu açar.
    fabric-mod/    Minecraft 1.21.11 Fabric modu (yalnızca istemci): HUD kartı + havada uçan sözler.
    protocol/      PROTOCOL.md: iki taraf arasındaki sözleşme.

Kodlar birbirinden bağımsızdır; ortak olan tek şey protokol belgesidir.

## Derleme (GitHub Actions)
Repoya push edince `Actions > build` çalışır, iki dosya üretir:
- `spotify-bridge-apk` → `app-debug.apk`
- `spotify-bridge-mod-jar` → `spotify-bridge-mod-0.1.0.jar`

## Kurulum
1. APK'yı kur (eski sürüm varsa önce kaldır: debug imzası her derlemede değişir).
   Uygulamada: Bildirim erişimi → aç, Pil kısıtlaması → kaldır, Köprüyü başlat. Token'ı kopyala.
2. Jar'ı Pojav'daki Minecraft 1.21.11 Fabric profilinin `mods` klasörüne at (Fabric API de gerekli).
3. Oyunda sohbete yaz: `/sb token <kopyaladığın token>`
4. Spotify'dan şarkı çal. `/sb status` ile durumu gör.

## Ayarlar menüsü (2B-1)
Oyunda sohbete `/sb menu` yaz. (Duraklatma menüsü düğmesi ve Mod Menu ile açma 2B-2'de gelecek.)
- **8 sekme:** Bağlantı, Görünüm, Yazı, Renk, Efekt, Gökyüzü, Profil, Sistem. Her ayarın altında ne işe yaradığı yazar.
- **Canlı önizleme şeridi** (üstte): yazı, renk, glow, kenarlık ve plaka ayarlarının sonucunu anında gösterir; Gündüz/Gece düğmesiyle otomatik rengi dene.
- **Renk sekmesi:** Otomatik / Manuel / RGB modu, düzenlenen renk seçimi (yazı, otomatik açık/koyu, glow, kenarlık, gökyüzü gündüz/gece), R-G-B kaydırıcıları, HEX kutusu, hazır renkler.
- **Menü açıkken** örnek sözler (demo) dünyada gösterilir; gerçek bağlantı verisine dokunulmaz. Menüyü kapattıktan sonra 15 sn daha görünür.
- **Kaydırma:** içerik sığmazsa sağdaki ▲ ▼ düğmeleri (dokunmatik dostu).
- Değişiklikler anında uygulanır, diske kaydedilir.

## Mod komutları (/sb ...)  [menü Bölüm 3'te gelecek, o zamana kadar ayarlar komutla]
- Bağlantı: `token <t>`, `connect`, `disconnect`, `status`, `test`
- Kontrol: `play`, `pause`, `next`, `prev`, `seek <sn>`
- Ayar: `set <ayar> <değer>`, `get [ayar]`, `offset <ms>`, `lang <tr|en>`, `reset`
- Profil: `profile <minimal|rgb|cinematic|classic|1|2|3>`, `save <1-3>` (kendi profilin)
- Önizleme: `demo [sn|off]` (gerçek bağlantıdan bağımsız örnek sözler)

Örnekler:
```
/sb set glow true
/sb set glowIntensity 70
/sb set glowColorMode manual
/sb set glowColor FF3B7A
/sb set textColor 101018
/sb set colorMode rgb
/sb set border true
/sb set backdrop dark
/sb profile cinematic
```
### Yazı rengi: otomatik / manuel / RGB
```
/sb set colorMode auto        # arka plan parlaklığına göre açık/koyu (varsayılan)
/sb set colorMode manual      # her zaman textColor
/sb set colorMode rgb         # gökkuşağı
/sb set textColor FF4D4D      # manuel renk (HEX)
/sb set autoLight FFFFFF      # otomatik modda karanlık arka planda kullanılan renk
/sb set autoDark 14141C       # otomatik modda aydınlık arka planda kullanılan renk
/sb set glowColorMode manual  # glow rengi yazıdan ayrı: accent | text | manual
/sb set glowColor FF3B7A
/sb set borderColor 000000    # veya auto
```
Otomatik mod, ekranda görünen gökyüzü renginin parlaklığını ölçer (gündüz/gece/hava durumu/biyom), oyuncu
mağaradaysa veya Nether/End'deyse arka planı karanlık sayar. Geçişler yumuşaktır. `/sb status` anlık değeri gösterir.

### Gökyüzü rengi
```
/sb set sky true              # aç
/sb set skyStrength 70        # 0-100: orijinal ile hedef renk arasındaki karışım
/sb set skyAuto true          # gündüz/gece renkleri arasında yumuşak geçiş
/sb set skyDay 6FB7FF
/sb set skyNight 0B1030
```
Yalnızca Overworld'de çalışır. Gökyüzü kubbesinin rengini değiştirir; ufuktaki sis rengi vanilla kalır.

`/sb get` bütün ayar adlarını ve değerlerini gösterir. Değerler config/spotifybridge.json dosyasına kaydedilir.

## Fontlar
`config/spotifybridge.json` içindeki `fonts` listesi. Dahili: Poppins Bold/Bold Italic, Anton, Archivo Black
(SIL OFL), DejaVu Serif Bold Italic ve Minecraft'ın kendi fontu. Lisanslar: `assets/spotifybridge/licenses/`.
Kendi fontunu eklemek için resource pack'te `assets/<ad>/font/<ad>.json` (ttf sağlayıcılı) yaz,
listeye `<ad>:<ad>` ekle.
