# VeilCam

**Çevrimdışı fotoğraf ve MP4 gizlilik düzenleme stüdyosu ve EXIF/GPS meta veri temizleyici — FOSS sürümlerinde sıfır reklam, sıfır izleyici ve sıfır internet izniyle yüzleri, plakaları, QR kodları ve hassas kişisel verileri gizleyin.**

> **Diller:** [English](../../README.md) | [Español](README.es.md) | [Português (Brasil)](README.pt-BR.md) | [Français](README.fr.md) | [Deutsch](README.de.md) | [Italiano](README.it.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | [简体中文](README.zh-CN.md) | [हिन्दी](README.hi.md) | [Bahasa Indonesia](README.id.md) | **Türkçe** | [العربية](README.ar.md)

Paket Kimliği: `io.appfactory.veilcam` · Sürüm: `1.0.0` (`10000`) · Min SDK: `26` (Android 8.0) · Hedef SDK: `35` (Android 15) · Yığın: Kotlin, Jetpack Compose, Material 3, Room, DataStore, Glance, ExifInterface, MediaCodec, ZXing, Tesseract 5

---

## Editoryal Karanlık Oda Tasarımı ve Yerel Android Güçleri

VeilCam, bir **Editoryal Karanlık Oda ve Gizleme Stüdyosu** ([`docs/DESIGN_IDENTITY.md`](../../docs/DESIGN_IDENTITY.md)) olarak tasarlandı — kehribar nişangahlı (`#F59E0B`) obsidyen kömür tezgah (`#0F1115`), kızıl gizleme şeridi (`#DC2626`), doğrulama rozetleri (`#10B981`) ve gümüş kağıt açık teması (`#F6F5F1`).

| Yetenek | VeilCam Uygulaması |
| :--- | :--- |
| **Temizle ve İlet Paylaşım Hedefi** | `MainActivity`, Kamera, Galeri, Signal veya WhatsApp'tan gelen `ACTION_SEND` / `ACTION_SEND_MULTIPLE` paylaşımlarını doğrudan karşılar |
| **Hızlı Ayarlar Karesi** | `ScrubLatestTileService` tek dokunuşla **Fotoğrafı Temizle** karesini ekler |
| **Glance Gizlilik Kalkanı Widget'ı** | `VeilCamGlanceWidget` **Engellenen GPS**, **Silinen EXIF** ve **Temizlenen** sayaçlarını gösterir |
| **Statik Uygulama Kısayolları** | `shortcuts.xml` ile **Fotoğraf Temizle**, **Toplu İşlem** ve **Video Perdesi** kısayolları sunar |
| **Dokunsal Karanlık Oda Tuvali** | `DarkroomCanvas` yaylı çerçeveler, orijinal büyüteç, dokunsal geri bildirim ve **Önce -> Sonra Fark Raporu** sunar |
| **Anında Örnek Lab** | `SampleDarkroomGenerator` 2 saniyede GPS/EXIF, yüz, plaka, QR ve PII içeren örnek görsel üretir |

---

## Ücretsiz Çevrimdışı Çekirdek vs. Pro Stüdyo Araçları

VeilCam faturalandırmasız iki katmanlı mimari (`AppTier.FREE` / `AppTier.PRO`, `BuildConfig.BILLING_ENABLED = false`) kullanır ve **Ayarlar**'dan istenildiği zaman değiştirilebilir.

| Özellik | Ücretsiz Çevrimdışı Çekirdek | Pro Stüdyo Araçları |
| :--- | :---: | :---: |
| Geri döndürülemez piksel gizleme (**Bulanıklaştır**, **Mozaik**, **Karart**, **Gürültü**), geri al/yinele, orijinal büyüteç, filigransız JPEG/PNG/WebP | Evet | Evet |
| Cihaz üzerinde **Otomatik Yüz** algılama ve etkileşimli maske çipleri | Evet | Evet |
| Tek dokunuşta **Tam Silme** (EXIF/GPS/XMP/IPTC/MakerNote/küçük resimler) + **Önce -> Sonra Fark Raporu** | Evet | Evet |
| Doğrudan paylaşım (`Temizle ve İlet`), Room **Kasa** ön ayarları, denetim kaydı ve çevrimdışı JSON yedekleme | Evet | Evet |
| Otomatik **Plaka**, **QR/Barkod** ve **Hassas PII Metni** algılama (e-posta, telefon, Luhn kartlar, kimlik, adres, API belirteci) | — | Evet |
| **Toplu Temizlik** (tek seferde **50 fotoğrafa** kadar) | — | Evet |
| Ayrıntılı EXIF ilkeleri: **İlan İçin Güvenli** & **Sıkı Yeniden Kodlama** | — | Evet |
| **Yerel MP4 Video Perdesi**: kare kare yüz/plaka takibi ve GPS temizliği | — | Evet |

---

## Çift Sürüm Mimarisi (`foss` vs `play`) ve Gizlilik Garantisi

- **`foss` (`app/src/foss/`)**: Apache 2.0 ile %100 açık kaynak, **sıfır `INTERNET` izni**, Tesseract 5, ZXing ve AOSP `FaceDetector` kullanır; GMS veya Firebase içermez.
- **`play` (`app/src/play/`)**: Yerel ML Kit ve `/tenants/veil-cam/users/{uid}/...` altında isteğe bağlı ön ayar eşitlemesi (ham fotoğraf yüklenmez).

---

## Derleme ve Lisans

**Apache License 2.0** ([`LICENSE`](../../LICENSE)). **JDK 17** ve **Android SDK 35** gerektirir (`./gradlew assembleFossDebug` / `./gradlew testFossDebugUnitTest`).
