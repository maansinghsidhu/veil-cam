# VeilCam

**Studio sensor privasi foto & video MP4 offline serta penghapus metadata EXIF/GPS — buramkan wajah, pelat nomor, kode QR, dan data PII tanpa iklan, tanpa pelacak, dan tanpa izin internet pada build FOSS.**

> **Bahasa:** [English](../../README.md) | [Español](README.es.md) | [Português (Brasil)](README.pt-BR.md) | [Français](README.fr.md) | [Deutsch](README.de.md) | [Italiano](README.it.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | [简体中文](README.zh-CN.md) | [हिन्दी](README.hi.md) | **Bahasa Indonesia** | [Türkçe](README.tr.md) | [العربية](README.ar.md)

ID Paket: `io.appfactory.veilcam` · Versi: `1.0.0` (`10000`) · Min SDK: `26` (Android 8.0) · Target SDK: `35` (Android 15) · Stack: Kotlin, Jetpack Compose, Material 3, Room, DataStore, Glance, ExifInterface, MediaCodec, ZXing, Tesseract 5

---

## Desain Kamar Gelap Editorial & Fitur Asli Android

VeilCam dirancang sebagai **Studio Kamar Gelap & Sensor Editorial** ([`docs/DESIGN_IDENTITY.md`](../../docs/DESIGN_IDENTITY.md)) — meja kerja arang obsidian (`#0F1115`) dengan garis bidik kuning (`#F59E0B`), pita merah (`#DC2626`), lencana bersih (`#10B981`), dan tema terang kertas perak (`#F6F5F1`).

| Kemampuan | Implementasi VeilCam |
| :--- | :--- |
| **Target Berbagi Bersihkan & Teruskan** | `MainActivity` menangani `ACTION_SEND` (`image/*`, `video/*`) dan `ACTION_SEND_MULTIPLE` (`image/*`) langsung dari Kamera, Galeri, Signal, atau WhatsApp |
| **Tile Pengaturan Cepat** | `ScrubLatestTileService` menambahkan tile 1-ketuk **Bersihkan Foto** |
| **Widget Perisai Privasi Glance** | `VeilCamGlanceWidget` menampilkan total **GPS Diblokir**, **EXIF Dihapus**, dan **Dibersihkan** dengan tombol 1-ketuk |
| **Pintasan Aplikasi Statis** | `shortcuts.xml` menyediakan pintasan untuk **Bersihkan Foto**, **Proses Massal**, dan **Sensor Video** |
| **Meja Kerja Kamar Gelap Taktil** | `DarkroomCanvas` menghadirkan kotak pegas, kaca pembesar asli, umpan balik haptik, dan laporan **Sebelum -> Sesudah** |
| **Lab Sampel Instan** | `SampleDarkroomGenerator` membuat gambar uji lengkap dengan GPS/EXIF, wajah, pelat, QR, dan PII secara offline dalam 2 detik |

---

## Inti Gratis Offline vs. Alat Pro Studio

VeilCam memakai arsitektur dua tingkat tanpa penagihan (`AppTier.FREE` / `AppTier.PRO`, `BuildConfig.BILLING_ENABLED = false`) yang dapat diganti kapan saja di **Setelan**.

| Fitur | Inti Gratis Offline | Alat Pro Studio |
| :--- | :---: | :---: |
| Sensor piksel permanen (**Buram**, **Mosaik**, **Hitamkan**, **Derau**), undo/redo, intip asli, tanpa watermark, ekspor JPEG/PNG/WebP penuh | Ya | Ya |
| Deteksi **Wajah Otomatis** di perangkat dengan chip interaktif | Ya | Ya |
| **Hapus Total** EXIF/GPS/XMP/IPTC/MakerNote/thumbnail 1-ketuk + **Laporan Sebelum -> Sesudah** | Ya | Ya |
| Target Berbagi (`Bersihkan & Teruskan`), preset **Brankas** Room, log audit & cadangan JSON offline | Ya | Ya |
| Deteksi otomatis **Pelat Nomor**, **QR/Barcode**, dan **Teks PII Sensitif** (email, telepon, kartu Luhn, KTP, alamat, token API) | — | Ya |
| **Pembersihan Massal** (hingga **50 foto** per proses) | — | Ya |
| Preset EXIF Granular: **Aman Jual Beli** & **Enkode Ulang Ketat** | — | Ya |
| **Sensor Video Lokal (MP4)**: sensor bingkai demi bingkai dengan pelacakan wajah/pelat & penghapusan GPS | — | Ya |

---

## Arsitektur Dual-Flavor (`foss` vs `play`) & Jaminan Privasi

- **`foss` (`app/src/foss/`)**: 100% open source (Apache 2.0) dengan **nol izin `INTERNET`**, Tesseract 5, ZXing & `FaceDetector` AOSP, tanpa GMS maupun Firebase.
- **`play` (`app/src/play/`)**: Build Google Play dengan ML Kit lokal serta sinkronisasi preset/telemetri opsional di `/tenants/veil-cam/users/{uid}/...` (tidak pernah mengunggah foto mentah).

---

## Build & Lisensi

**Apache License 2.0** ([`LICENSE`](../../LICENSE)). Memerlukan **JDK 17** dan **Android SDK 35** (`./gradlew assembleFossDebug` / `./gradlew testFossDebugUnitTest`).
