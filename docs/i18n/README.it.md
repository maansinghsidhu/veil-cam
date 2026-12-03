# VeilCam

**Studio offline di oscuramento per foto e video MP4 e rimozione metadati EXIF/GPS — sfoca volti, targhe, codici QR e dati PII con zero pubblicità, zero tracker e nessun permesso di rete nelle build FOSS.**

> **Lingue:** [English](../../README.md) | [Español](README.es.md) | [Português (Brasil)](README.pt-BR.md) | [Français](README.fr.md) | [Deutsch](README.de.md) | **Italiano** | [日本語](README.ja.md) | [한국어](README.ko.md) | [简体中文](README.zh-CN.md) | [हिन्दी](README.hi.md) | [Bahasa Indonesia](README.id.md) | [Türkçe](README.tr.md) | [العربية](README.ar.md)

ID pacchetto: `io.appfactory.veilcam` · Versione: `1.0.0` (`10000`) · Min SDK: `26` (Android 8.0) · Target SDK: `35` (Android 15) · Stack: Kotlin, Jetpack Compose, Material 3, Room, DataStore, Glance, ExifInterface, MediaCodec, ZXing, Tesseract 5

---

## Design Camera Oscura Editoriale e Superpoteri Android Nativi

VeloCam è progettato come una **Camera Oscura e Studio di Oscuramento** ([`docs/DESIGN_IDENTITY.md`](../../docs/DESIGN_IDENTITY.md)) — banco antracite (`#0F1115`) con mirini ambra (`#F59E0B`), nastro cremisi (`#DC2626`), badge di verifica (`#10B981`) e tema chiaro carta argento (`#F6F5F1`).

| Funzionalità | Implementazione in VeloCam |
| :--- | :--- |
| **Destinazione Pulisci e Inoltra** | `MainActivity` gestisce `ACTION_SEND` (`image/*`, `video/*`) e `ACTION_SEND_MULTIPLE` (`image/*`) da Fotocamera, Galleria, Signal o WhatsApp |
| **Riquadro Impostazioni Rapide** | `ScrubLatestTileService` aggiunge il riquadro **Pulisci foto** a 1 tocco |
| **Widget Scudo Privacy Glance** | `VeilCamGlanceWidget` mostra **GPS bloccati**, **EXIF rimossi** e **Pulite** con azioni rapide |
| **Scorciatoie Statiche** | `shortcuts.xml` offre scorciatoie per **Pulisci foto**, **Pulizia batch** e **Velo video** |
| **Banco Tattile Camera Oscura** | `DarkroomCanvas` offre mirini fluidi, lente sull'originale, feedback aptico e report **Prima -> Dopo** |
| **Laboratorio Foto di Prova** | `SampleDarkroomGenerator` crea un'immagine con GPS/EXIF, volto, targa, QR e PII per testare tutto offline in 2 secondi |

---

## Nucleo Gratuito Offline vs. Strumenti Pro Studio

VeloCam adotta un'architettura a due livelli senza pagamenti attivi (`AppTier.FREE` / `AppTier.PRO`, `BuildConfig.BILLING_ENABLED = false`), commutabile in **Impostazioni**.

| Funzionalità | Nucleo Gratuito Offline | Pro Studio Tools |
| :--- | :---: | :---: |
| Oscuramento irreversibile (**Sfocatura**, **Mosaico**, **Oscura**, **Rumore**), annulla/ripeti, lente originale, zero filigrane, export JPEG/PNG/WebP | Sì | Sì |
| Rilevamento automatico **Volti** sul dispositivo con chip interattivi | Sì | Sì |
| **Pulizia totale** in 1 tocco di EXIF/GPS/XMP/IPTC/MakerNote/miniature + **Confronto Prima -> Dopo** | Sì | Sì |
| Condivisione diretta (`Pulisci e inoltra`), profili in **Cassaforte**, cronologia e backup JSON offline | Sì | Sì |
| Rilevamento automatico di **Targhe**, **QR/Codici a barre** e **Testi PII sensibili** (email, telefoni, carte Luhn, documenti, indirizzi, token API) | — | Sì |
| **Pulizia batch** (fino a **50 foto** per passaggio) | — | Sì |
| Profili EXIF granulari: **Sicuro per annunci** e **Ricodifica totale** | — | Sì |
| **Velo Video Locale (MP4)**: oscuramento fotogramma per fotogramma con tracciamento volti/targhe e rimozione GPS | — | Sì |

---

## Architettura Dual-Flavor (`foss` vs `play`) e Garanzia Privacy

- **`foss` (`app/src/foss/`)**: 100% open source (Apache 2.0) con **zero permessi `INTERNET`**, Tesseract 5, ZXing e `FaceDetector` AOSP, senza GMS né Firebase.
- **`play` (`app/src/play/`)**: Build Google Play con ML Kit locale e sincronizzazione opzionale dei profili/statistiche su `/tenants/veil-cam/users/{uid}/...` (mai foto originali).

---

## Compilazione e Licenza

Licenza **Apache 2.0** ([`LICENSE`](../../LICENSE)). Richiede **JDK 17** e **Android SDK 35** (`./gradlew assembleFossDebug` / `./gradlew testFossDebugUnitTest`).
