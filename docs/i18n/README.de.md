# VeilCam

**Offline-Studio für Foto- und MP4-Datenschutzschwärzung sowie EXIF/GPS-Metadaten-Bereinigung — verpixele Gesichter, Kennzeichen, QR-Codes und PII ohne Werbung, ohne Tracker und ohne Internetberechtigung in FOSS-Builds.**

> **Sprachen:** [English](../../README.md) | [Español](README.es.md) | [Português (Brasil)](README.pt-BR.md) | [Français](README.fr.md) | **Deutsch** | [Italiano](README.it.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | [简体中文](README.zh-CN.md) | [हिन्दी](README.hi.md) | [Bahasa Indonesia](README.id.md) | [Türkçe](README.tr.md) | [العربية](README.ar.md)

Paket-ID: `io.appfactory.veilcam` · Version: `1.0.0` (`10000`) · Min SDK: `26` (Android 8.0) · Target SDK: `35` (Android 15) · Stack: Kotlin, Jetpack Compose, Material 3, Room, DataStore, Glance, ExifInterface, MediaCodec, ZXing, Tesseract 5

---

## Editorial-Dunkelkammer-Design & Native Android-Superkräfte

VeilCam ist als **Dunkelkammer- & Schwärzungsstudio** gestaltet ([`docs/DESIGN_IDENTITY.md`](../../docs/DESIGN_IDENTITY.md)) — tiefschwarze Arbeitsfläche (`#0F1115`) mit Amber-Markierungen (`#F59E0B`), rotem Sperrband (`#DC2626`), Verifizierungsabzeichen (`#10B981`) und hellem Silberpapier-Theme (`#F6F5F1`).

| Funktion | VeilCam-Umsetzung |
| :--- | :--- |
| **Bereinigen-&-Teilen-Ziel** | `MainActivity` verarbeitet `ACTION_SEND` (`image/*`, `video/*`) und `ACTION_SEND_MULTIPLE` (`image/*`) direkt aus Kamera, Galerie, Signal oder WhatsApp |
| **Schnelleinstellungs-Kachel** | `ScrubLatestTileService` ergänzt eine 1-Tipp-Kachel **Foto bereinigen** |
| **Glance-Datenschutz-Widget** | `VeilCamGlanceWidget` zeigt **GPS blockiert**, **EXIF entfernt** und **Bereinigt** mit 1-Tipp-Aktionen |
| **Statische App-Shortcuts** | `shortcuts.xml` bietet Schnellzugriffe auf **Foto bereinigen**, **Stapel-Lauf** und **Video-Schleier** |
| **Taktile Dunkelkammer-Werkbank** | `DarkroomCanvas` bietet federnde Rahmen, Original-Lupe, Haptik und **Vorher -> Nachher Metadaten-Diff** |
| **Sofort-Testlabor** | `SampleDarkroomGenerator` erzeugt in 2 Sekunden ein Musterbild mit GPS/EXIF, Gesicht, Kennzeichen, QR und PII |

---

## Kostenloser Offline-Kern vs. Pro Studio Tools

VeilCam bietet zwei Stufen ohne Abrechnung (`AppTier.FREE` / `AppTier.PRO`, `BuildConfig.BILLING_ENABLED = false`), jederzeit umschaltbar in den **Einstellungen**.

| Funktion | Kostenloser Offline-Kern | Pro Studio Tools |
| :--- | :---: | :---: |
| Unumkehrbare Schwärzung (**Weichzeichner**, **Mosaik**, **Schwärzen**, **Rauschen**), Undo/Redo, Original-Lupe, ohne Wasserzeichen, JPEG/PNG/WebP | Ja | Ja |
| Lokale **Auto-Gesichtserkennung** mit interaktiven Masken-Chips | Ja | Ja |
| **Vollständige Löschung** von EXIF/GPS/XMP/IPTC/MakerNote/Thumbnails + **Vorher -> Nachher Diff** | Ja | Ja |
| Teilen-Ziel (`Bereinigen & teilen`), Raum-**Tresor**-Vorlagen, Protokoll & JSON-Backup | Ja | Ja |
| Lokale Erkennung von **Kennzeichen**, **QR/Barcodes** und **sensiblem PII-Text** (E-Mail, Telefon, Luhn-Karten, Ausweise, Adressen, API-Tokens) | — | Ja |
| **Stapel-Bereinigung** (bis zu **50 Fotos** pro Durchgang) | — | Ja |
| Granulare EXIF-Profile: **Marktplatz-sicher** & **Lockdown-Neukodierung** | — | Ja |
| **Lokaler Video-Schleier (MP4)**: Einzelbild-Schwärzung mit Gesichts-/Kennzeichenverfolgung & GPS-Entfernung | — | Ja |

---

## Dual-Flavor-Architektur (`foss` vs `play`) & Datenschutzgarantie

- **`foss` (`app/src/foss/`)**: 100 % Open Source (Apache 2.0) mit **null `INTERNET`-Berechtigung**, Tesseract 5, ZXing & AOSP `FaceDetector`, ohne GMS oder Firebase.
- **`play` (`app/src/play/`)**: Google-Play-Build mit lokalem ML Kit und optionalem Vorlagen-/Statistik-Sync unter `/tenants/veil-cam/users/{uid}/...` (niemals Rohfotos).

---

## Build & Lizenz

**Apache License 2.0** ([`LICENSE`](../../LICENSE)). Erfordert **JDK 17** und **Android SDK 35** (`./gradlew assembleFossDebug` / `./gradlew testFossDebugUnitTest`).
