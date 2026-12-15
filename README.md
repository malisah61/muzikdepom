# Müzik Depom

Bulutta çalan müzik uygulaması (Android). Hiçbir şey indirmez, reklam göstermez, üyelik istemez.

**[APK'yı indir](https://github.com/malisah61/muzikdepom/releases/download/son-surum/MuzikDepom.apk)** (Android 8 ve üstü)

| Ana sayfa | Oynatıcı | Depom | Arama |
|---|---|---|---|
| ![Ana sayfa](docs/ana-sayfa.png) | ![Oynatıcı](docs/oynatici.png) | ![Depom](docs/depom.png) | ![Arama](docs/arama.png) |

## Neler var?

- **Ekran kapalıyken çalar.** Kilit ekranından, bildirimden ve kulaklıktan yönetilir.
- **Arama:** şarkı, sanatçı, radyo, albüm. Hepsi tek kutuda.
- **Türkiye radyoları:** Kral, PowerTürk, Joy Türk ve diğerleri. O an çalan şarkının adını gösterir (yayın gönderiyorsa).
- **Türkiye'de en çok dinlenenler** listesi; şarkıya dokun, YouTube'da bul.
- **Depom:** beğenilenler, çalma listeleri, son çalınanlar, yedek alma.
- **Uyku zamanlayıcısı,** karışık çalma, tekrar, sıra, kaldığı yerden devam.

## YouTube

YouTube şarkıları uygulamanın içinde, YouTube'un kendi oynatıcısında çalar. Üç yoldan eklenir:

1. **Uygulama içi YouTube:** Ara sekmesinden aç, videoya dokun.
2. **Paylaş:** YouTube uygulamasında Paylaş'a bas, Müzik Depom'u seç.
3. **Kendi API anahtarın (isteğe bağlı):** Ayarlar'a eklersen sonuçlar doğrudan aramada listelenir, YouTube listelerini de linkiyle aktarabilirsin.

YouTube, oynatıcısının ekran kapalıyken çalmasını ve sesin videodan ayrılmasını [yasaklıyor](https://developers.google.com/youtube/terms/developer-policies). Bu yüzden YouTube şarkıları ekran açıkken çalar; başka uygulamaya geçince küçük pencerede sürer. Ekran kapanırsa sıradaki YouTube dışı parçaya geçilir.

## Müzik nereden geliyor?

| Kaynak | Ne var? | Ekran kapalıyken |
|---|---|---|
| [Radio Browser](https://www.radio-browser.info) | Canlı radyolar | Çalar |
| [Audius](https://audius.co) | Sanatçıların kendi yüklediği parçalar | Çalar |
| [Jamendo](https://www.jamendo.com) ([Openverse](https://openverse.org) ile) | Creative Commons lisanslı parçalar | Çalar |
| [Internet Archive](https://archive.org/details/audio) | Taş plaklar, konser kayıtları | Çalar |
| [YouTube](https://www.youtube.com) | Geri kalan her şey | Çalmaz |

En çok dinlenenler listesinin adları ve kapakları Apple Music'in herkese açık listesinden gelir.

## Geliştirme

`main`'e gelen her değişiklik GitHub Actions'ta derlenir, APK [Releases](https://github.com/malisah61/muzikdepom/releases/tag/son-surum) sayfasına konur. Ayrıntılar [CLAUDE.md](CLAUDE.md) içinde.

Yazı tipleri: [Fira Sans](lisanslar/FiraSans-OFL.txt) (OFL) ve [TeX Gyre Adventor](lisanslar/TeXGyreAdventor-GUST.txt) (GUST).
