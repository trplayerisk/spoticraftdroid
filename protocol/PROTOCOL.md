# Spotify Bridge protokolü — v1

Taşıma: WebSocket, `ws://127.0.0.1:38765` (`localhost` değil, **127.0.0.1**: localhost bazı cihazlarda `::1`'e çözülür).
Her mesaj UTF-8 JSON ve `{"v":1,"type":"..."}` ile başlar. Bilinmeyen alanlar yok sayılmalı (ileri uyumluluk).

## Bağlantı akışı
1. İstemci bağlanır ve **5 sn içinde** `hello` gönderir. Aksi halde sunucu bağlantıyı kapatır.
2. Sunucu `hello_ok` döner, hemen ardından `state` (varsa `art`) yollar.
3. Sonrasında değişiklikler `track_update` / `playback_update` / `art` ile gelir.
4. Koptuğunda istemci yeniden bağlanır: 1 s, 2 s, 4 s, 8 s, sonra 10 s aralıkla (küçük rastgele sapma ekle).
5. `Origin` başlığı olan (tarayıcı kökenli) bağlantılar reddedilir. Mod başlık göndermemeli.

## İstemci → Sunucu
```json
{"v":1,"type":"hello","token":"<uygulamada gösterilen>","client":"fabric-mod","clientVersion":"0.1.0"}
{"v":1,"type":"command","id":"c1","action":"play"}
{"v":1,"type":"command","id":"c2","action":"seek","positionMs":45000}
{"v":1,"type":"request_state"}
{"v":1,"type":"ping","t":123}
```
`action`: `play` | `pause` | `toggle` | `next` | `previous` | `seek` (`positionMs` zorunlu).

## Sunucu → İstemci
```json
{"v":1,"type":"hello_ok","app":"spotify-bridge","appVersion":"0.1.0"}

{"v":1,"type":"state","track":{"id":"spotify:track:...","title":"...","artist":"...","album":"...","durationMs":210000},
 "playback":{"state":"playing","positionMs":45000,"timestampMs":1764300000000,"speed":1.0,
             "canSeek":true,"canNext":true,"canPrevious":true}}

{"v":1,"type":"track_update","track":{...},"playback":{...}}       // şarkı değişti (track null olabilir)
{"v":1,"type":"playback_update","trackId":"...","playback":{...}}   // durum/konum değişti
{"v":1,"type":"art","trackId":"...","mime":"image/png","accent":9132278,"data":"<base64>"}
{"v":1,"type":"lyrics","trackId":"...","status":"synced","source":"lrclib",
 "lines":[{"t":12340,"text":"ilk satır"},{"t":15800,"text":""},{"t":18020,"text":"ikinci satır"}]}
{"v":1,"type":"command_ack","id":"c1","ok":true}
{"v":1,"type":"command_ack","id":"c2","ok":false,"error":"no_session"}
{"v":1,"type":"pong","t":123}
{"v":1,"type":"error","code":"bad_token","message":"bad_token"}
```
`playback.state`: `playing` | `paused` | `buffering` | `stopped` | `error` | `none` (Spotify oturumu yok).

## Konum hesabı (önemli)
Sunucu konumu sürekli yayınlamaz. Mod şu anki konumu kendisi hesaplar (aynı cihaz, aynı saat):

    pos = positionMs + (System.currentTimeMillis() - timestampMs) * speed      // speed: playing=1.0, diğerleri 0
    pos = clamp(pos, 0, durationMs)

`positionMs = -1` konumun bilinmediği anlamına gelir.

## Şarkı sözleri (`lyrics`)
Android uygulaması sözleri LRCLIB'den çeker; mod yalnızca gösterir. Her şarkı için bir kez, bulunduğunda gelir
(şarkı değişiminden 0.2–3 sn sonra). Yeni bağlanan istemciye, söz önbellekteyse `state`'ten hemen sonra yollanır.
- `status`: `synced` (satırlarda `t` = ms) | `plain` (düz metin, `t` = -1) | `instrumental` | `none` (bulunamadı) | `error` (ağ hatası, sonraki şarkıda yeniden denenir)
- `text` boş olabilir: enstrümantal ara, ekrandaki sözü temizle.
- **Şu anki satır:** `t <= pos` koşulunu sağlayan son satır (`pos` yukarıdaki formülle hesaplanır). Satırlar `t`'ye göre sıralı gelir.
- `trackId` şu anki şarkıyla eşleşmiyorsa mesajı yok say.
- Süre farkı ±3 sn'den büyük sürümler alınmaz (senkron kayar).
- Kelime düzeyinde senkron yok, yalnızca satır düzeyinde.

## Hata kodları
`bad_json`, `unauthorized`, `bad_token`, `unsupported_version`, `unknown_type`, `unknown_action`,
`bad_args`, `no_session`, `command_failed`, `bridge_not_ready`.

`command_ack ok:true` yalnızca komutun Spotify'a iletildiğini söyler; Spotify'ın uyguladığını garanti etmez
(Free hesaptaki atlama sınırı, reklam sırasında seek vb. Spotify tarafından belirlenir). Gerçek sonuç `playback_update` ile gelir.

## Notlar
- `track.id`: Spotify `MEDIA_ID` verirse o, vermezse `başlık|sanatçı|albüm`.
- Albüm kapağı ayrı `art` mesajıdır (en uzun kenar ≤ 256 px, **PNG**). `accent` kapaktan hesaplanan vurgu rengidir (0xRRGGBB, tamsayı). Her şarkı için bir kez, kapak geç gelirse sonradan gönderilir.
- Şarkı sözleri bu protokolün parçası değil; LRCLIB sorgusu için `title`, `artist`, `album`, `durationMs` yeterli.
