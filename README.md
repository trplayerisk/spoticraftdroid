# Spotify Bridge (Aşama 2: Android uygulaması)

    android-app/   Kotlin Android uygulaması (Gradle projesi)
    protocol/      PROTOCOL.md — iki taraf arasındaki tek ortak şey (sözleşme, kod değil)

## Derleme
1. Android Studio'da `android-app/` klasörünü aç (JDK 17 veya Studio'nun gömülü JDK'sı). Gradle 8.13 / AGP 8.13.2 / Kotlin 2.3.21 ayarlı.
2. Eksik SDK Platform 36 istenirse kur. Sürüm uyuşmazlığı çıkarsa Studio'nun önerdiği sürümlere geç.
3. `Build > Build APK(s)` → `app/build/outputs/apk/debug/app-debug.apk`

## İlk çalıştırma (Redmi / HyperOS)
1. APK'yı kur, aç.
2. "Bildirim erişimini aç" → Spotify Bridge'i etkinleştir. Gri ise: Uygulama ayarları → ⋮ → "Kısıtlı ayarlara izin ver", sonra tekrar dene.
3. Uygulama ayarları → Otomatik başlatma: açık; Pil tasarrufu: "Kısıtlama yok".
4. "Köprüyü başlat". Spotify'dan bir şarkı çal; uygulamada "Şarkı:" satırı dolmalı.
5. Token'ı kopyala (mod tarafı daha sonra bunu kullanacak).
