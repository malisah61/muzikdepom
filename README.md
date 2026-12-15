# Müzik Depom

Bulutta çalan müzik uygulaması (Android). Müzik indirmez, reklam göstermez, üyelik istemez.

**[APK'yı indir](https://github.com/malisah61/muzikdepom/releases/download/son-surum/MuzikDepom.apk)** (Android 8 ve üstü)

| Arama | Depom |
|---|---|
| ![Arama](docs/arama.png) | ![Depom](docs/depom.png) |

## Neler var?

- **Ekran kapalıyken çalar.** Kilit ekranından, bildirimden ve kulaklıktan yönetilir.
- **Türkçe müzik:** 650'den fazla Türk radyosu türlerine ayrılmış hâlde (pop, arabesk, türkü, sanat müziği, slow, 90'lar, Karadeniz, oyun havası, ilahi, Kürtçe) ve 150 Türkçe taş plak.
- **Türkiye'de en çok dinlenenler** listesi; şarkıya dokun, YouTube'da bulup çal.
- **Arama:** şarkı, sanatçı, radyo, albüm. Hepsi tek kutuda.
- **Depom:** beğenilenler, çalma listeleri, son çalınanlar, yedek alma.
- **Uyku zamanlayıcısı,** karışık çalma, tekrar, sıra, kaldığı yerden devam.

## YouTube

YouTube şarkıları üç yoldan eklenir:

1. **Uygulama içi YouTube:** Ara sekmesinden aç, videoya dokun.
2. **Paylaş:** YouTube uygulamasında Paylaş'a bas, Müzik Depom'u seç.
3. **Kendi API anahtarın (isteğe bağlı):** Ayarlar'a eklersen sonuçlar doğrudan aramada listelenir, YouTube listelerini de linkiyle aktarabilirsin.

Nerede çalacağını sen seçersin (Ayarlar):

| Yer | Ekran kapalıyken | Not |
|---|---|---|
| YouTube Music ya da YouTube uygulaması | Çalar | YouTube Premium gerekir. Listedeki ilk 50 YouTube şarkısı art arda çalar. |
| Müzik Depom'un içi | Çalmaz | YouTube'un kendi oynatıcısıdır. Başka uygulamaya geçince küçük pencerede sürer, "Karart" düğmesi ekranı siyaha indirir. |

Ekran kapalıyken çalma, YouTube'un [yalnızca kendi uygulamalarında](https://support.google.com/youtube/answer/7437614) ve Premium ile verdiği bir hak. Oynatıcısının gizlice çalıştırılmasını ve sesin videodan ayrılmasını [yasaklıyor](https://developers.google.com/youtube/terms/developer-policies).

## Müzik nereden geliyor?

| Kaynak | Ne var? | Ekran kapalıyken |
|---|---|---|
| [Radio Browser](https://www.radio-browser.info) | Canlı radyolar | Çalar |
| [Internet Archive](https://archive.org/details/audio) | Taş plaklar, konser kayıtları | Çalar |
| [Audius](https://audius.co) | Sanatçıların yüklediği parçalar | Çalar |
| [Jamendo](https://www.jamendo.com) ([Openverse](https://openverse.org) ile) | Creative Commons lisanslı parçalar | Çalar |
| [YouTube](https://www.youtube.com) | Geri kalan her şey | Premium'la, kendi uygulamasında |

En çok dinlenenler listesinin adları ve kapakları Apple Music'in herkese açık listesinden gelir.

## Geliştirme

`main`'e gelen her değişiklik GitHub Actions'ta derlenir, APK [Releases](https://github.com/malisah61/muzikdepom/releases/tag/son-surum) sayfasına konur. Ayrıntılar [CLAUDE.md](CLAUDE.md) içinde.

Yazı tipleri: [Fira Sans](lisanslar/FiraSans-OFL.txt) (OFL) ve [TeX Gyre Adventor](lisanslar/TeXGyreAdventor-GUST.txt) (GUST).
