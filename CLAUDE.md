# Müzik Depom: çalışma notları

Android müzik uygulaması (Kotlin, Jetpack Compose, Media3). Sahibi Türkçe konuşur; arayüz metinleri, commit mesajları ve yorumlar Türkçe yazılır. PR açtırma: işi bitir, testler geçince `main`'e birleştir.

## Akış

- `main` dışındaki dala itince `Deneme` iş akışı çalışır: derler, birim testlerini koşar, kaynakları canlı sınar, APK'yı emülatörde açıp dener (`araclar/emulator_denemesi.py`). Ekran görüntüleri ve rapor `deneme-goruntuleri-<api>` dallarına yazılır.
- YouTube, bulut sunucularına video vermez ("robot olmadığını doğrula", oynatıcı hatası 150). Bu yüzden `deneme` derlemesinde taklit oynatıcı var (`app/src/deneme/assets/sahte-oynatici.html`); gerçek YouTube yalnızca telefonda sınanabilir.
- `main`'e itince `APK` iş akışı derler ve Releases'teki `son-surum`a `MuzikDepom.apk` koyar.
- Çalışma alanında Android SDK yok; derleme GitHub Actions'ta yapılır. `gh run view <id> --log` ile günlük okunur.

## Yapı (`app/src/main/java/com/mehmetalisahin/muzikdepom/`)

- `data/`: kaynaklar (`Audius`, `Openverse` = Jamendo, `Archive`, `RadioBrowser`, `Charts`, `YouTube`), `RadioGenre` (Türk radyolarını adına ve etiketine göre türlere ayırır), `Library` (beğenilenler, listeler, geçmiş; `depo.json`), `QueueStore` (son sıra), `Kept` (ana sayfa raflarının önbelleği). Android'e bağımlı değil, düz JVM testleriyle sınanır.
- `player/`: `PlaybackService` (arka plan servisi, bildirim, kilit ekranı), `QueuePlayer` (tek sıra, iki oynatıcı), `YouTubeStage` (resmî YouTube IFrame oynatıcısı), `YouTubeApps` (parçayı YouTube Music / YouTube uygulamasına devretme), `PlayerHub` (arayüz köprüsü).
- `ui/`: ekranlar. Renkler ve yazı `Theme.kt`'de; renk kaynağı, biçim türü anlatır (kare = parça, daire = radyo, yatay = YouTube).

## Değişmeyecek kurallar

- **YouTube:** uygulamanın içinde yalnızca resmî gömülü oynatıcı, yalnızca ekranda görünürken. Akış adresi çıkarma, sesi ayırma, ekran kapalıyken çalma, reklam engelleme eklenmez (YouTube API Developer Policies III.E.1, III.I.5-9). Ekran kapanınca `QueuePlayer` sıradaki YouTube dışı parçaya geçer.
- **YouTube Premium:** sahibinin Premium üyeliği var. Arka planda çalma hakkı yalnızca YouTube'un kendi uygulamalarında geçer; bu yüzden parçalar `YouTubeApps` ile oraya devredilir (`Settings.youtubePlace`). Birden çok parça `watch_videos?video_ids=` ile geçici listeye çevrilir (en çok 50).
- Oynatıcının üstüne hiçbir şey çizilmez; en az 200×200 dp olur.
- Müzik diske indirilmez.
- YouTube API anahtarı kullanıcınındır, yalnızca telefonda durur; depoya yazılmaz.
- `imza/muzikdepom.keystore` değişirse telefondaki uygulama güncellenemez. Depo herkese açık olduğu için bu anahtar gizli değildir; Play Store için kullanılmaz.
- `depo.json` alanları geriye uyumlu kalmalı: yeni alanlara varsayılan değer ver.
