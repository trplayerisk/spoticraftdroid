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
`/sb get` bütün ayar adlarını ve değerlerini gösterir. Değerler config/spotifybridge.json dosyasına kaydedilir.

## Fontlar
`config/spotifybridge.json` içindeki `fonts` listesi. Dahili: Poppins Bold/Bold Italic, Anton, Archivo Black
(SIL OFL), DejaVu Serif Bold Italic ve Minecraft'ın kendi fontu. Lisanslar: `assets/spotifybridge/licenses/`.
Kendi fontunu eklemek için resource pack'te `assets/<ad>/font/<ad>.json` (ttf sağlayıcılı) yaz,
listeye `<ad>:<ad>` ekle.
