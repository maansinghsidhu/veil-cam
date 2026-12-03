# VeilCam

![VeilCam Feature Graphic](fastlane/metadata/android/en-US/images/featureGraphic.png)

<!-- SCREENSHOTS:START -->
## Screenshots

| Screen 1 | Screen 2 | Screen 3 | Screen 4 |
| :---: | :---: | :---: | :---: |
| <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.png" width="210" alt="veil-cam screenshot 1" /> | <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2.png" width="210" alt="veil-cam screenshot 2" /> | <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3.png" width="210" alt="veil-cam screenshot 3" /> | <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/4.png" width="210" alt="veil-cam screenshot 4" /> |
<!-- SCREENSHOTS:END -->

**Offline photo & MP4 privacy redaction studio and EXIF/GPS metadata scrubber — blur faces, license plates, QR codes, and sensitive PII with zero ads, zero trackers, and zero internet permission in FOSS builds.**

> **Product Page:** [Northfield Software — VeilCam](https://maansinghsidhu.github.io/northfield-software-ltd/apps/veil-cam.html) · **Downloads:** [GitHub Releases](https://github.com/maansinghsidhu/veil-cam/releases)
> **Languages:** English | [Español](docs/i18n/README.es.md) | [Português (Brasil)](docs/i18n/README.pt-BR.md) | [Français](docs/i18n/README.fr.md) | [Deutsch](docs/i18n/README.de.md) | [Italiano](docs/i18n/README.it.md) | [日本語](docs/i18n/README.ja.md) | [한국어](docs/i18n/README.ko.md) | [简体中文](docs/i18n/README.zh-CN.md) | [हिन्दी](docs/i18n/README.hi.md) | [Bahasa Indonesia](docs/i18n/README.id.md) | [Türkçe](docs/i18n/README.tr.md) | [العربية](docs/i18n/README.ar.md)

[![Product Page](https://img.shields.io/badge/Website-VeilCam-0F1115?style=flat)](https://maansinghsidhu.github.io/northfield-software-ltd/apps/veil-cam.html)
[![Google Play](https://img.shields.io/badge/Google%20Play-VeilCam-047857?logo=googleplay&logoColor=white)](https://play.google.com/store/apps/details?id=io.appfactory.veilcam)
[![F-Droid](https://img.shields.io/badge/F--Droid-FOSS%20Build-1976D2?logo=fdroid&logoColor=white)](https://f-droid.org/packages/io.appfactory.veilcam/)
[![IzzyOnDroid](https://img.shields.io/badge/IzzyOnDroid-FOSS%20APK-B45309?logo=android&logoColor=white)](https://apt.izzysoft.de/fdroid/index/apk/io.appfactory.veilcam)
[![GitHub Releases](https://img.shields.io/badge/GitHub%20Releases-Signed%20FOSS%20APK-181715?logo=github&logoColor=white)](https://github.com/maansinghsidhu/veil-cam/releases)
[![License](https://img.shields.io/badge/License-Apache%202.0-D97706.svg)](LICENSE)

Package ID: `io.appfactory.veilcam` · Version: `1.0.0` (`10000`) · Min SDK: `26` (Android 8.0) · Target SDK: `35` (Android 15) · Stack: Kotlin, Jetpack Compose, Material 3, Room, DataStore, Glance, ExifInterface, MediaCodec, ZXing, Tesseract 5

---

## Editorial Darkroom Design & Native Android Superpowers

VeilCam is crafted as an **Editorial Darkroom & Redaction Studio** ([`docs/DESIGN_IDENTITY.md`](docs/DESIGN_IDENTITY.md))—an obsidian charcoal safelight bench (`#0F1115`) with safety-amber (`#F59E0B`) reticles, crimson redaction tape (`#DC2626`), phosphor-clean verification badges (`#10B981`), and an archival silver-paper light theme (`#F6F5F1`).

| Capability | VeilCam Implementation |
| :--- | :--- |
| **Clean & Forward Share Target** | `MainActivity` handles `ACTION_SEND` (`image/*`, `video/*`) and `ACTION_SEND_MULTIPLE` (`image/*`) directly from Camera, Gallery, Signal, or WhatsApp into the Studio or Batch Scrubber |
| **Quick Settings Tile** | `ScrubLatestTileService` adds a 1-tap **Scrub Photo** tile to the Android Quick Settings shade to pick and scrub a photo immediately |
| **Glance Privacy Shield Widget** | `VeilCamGlanceWidget` / `VeilCamWidgetReceiver` displays cumulative **GPS Blocked**, **EXIF Stripped**, and **Photos Scrubbed** counters with 1-tap **Scrub** and **Batch** actions |
| **Static App Shortcuts** | `shortcuts.xml` provides launcher shortcuts for **Scrub Photo**, **Batch Scrub**, and **Video Veil** |
| **Tactile Darkroom Workbench** | `DarkroomCanvas` renders spring-snapped reticles, Hold-to-Peek original loupe, shutter-detent haptics, accessible mask chip toggles, and a **Before -> After Metadata Diff Report** |
| **Instant Sample Photo Lab** | `SampleDarkroomGenerator` synthesizes a realistic sample image with embedded GPS/camera EXIF tags plus face, plate, QR, and PII regions so you can verify everything offline in 2 seconds |

---

## Free Offline Core vs. Pro Studio Tools

VeilCam ships a zero-billing two-tier architecture (`AppTier.FREE` / `AppTier.PRO` via `EntitlementRepository` and `LocalPreviewEntitlementRepository`, with `BuildConfig.BILLING_ENABLED = false`). Both tiers run 100% offline and can be switched anytime in **Settings** via the runtime **Free ↔ Pro Preview** switcher.

| Feature | Free Offline Core | Pro Studio Tools |
| :--- | :---: | :---: |
| Irreversible pixel redaction (**Blur**, **Mosaic**, **Blackout**, **Cryptographic Noise**), undo/redo, Hold-to-Peek loupe, zero watermarks, full-res JPEG/PNG/WebP export | Yes | Yes |
| On-device **Auto-Face** detection (AOSP `FaceDetector` + skin/eye fallback) with interactive tap-to-toggle masks | Yes | Yes |
| One-tap **Full Wipe** EXIF/GPS/XMP/IPTC/MakerNote/thumbnail scrubbing (`ExifScrubberEngine`) + **Before -> After Metadata Diff Report** | Yes | Yes |
| Direct Share Target (`Clean & Forward`), local Room **Vault** presets, scrub audit log, and offline JSON Vault backup export/import | Yes | Yes |
| On-device **License Plate** (OCR + Sobel edge), **QR/Barcode** (ZXing / ML Kit), and **Sensitive PII Text** redaction (emails, phones, Luhn-checked payment cards, Gov IDs, addresses, API tokens) | — | Yes |
| **Batch Share-Sheet & Picker Scrubbing** (up to **50 photos** per sequential memory-safe pass via `BatchScrubPipeline`) | — | Yes |
| Granular EXIF Policy Presets: **Marketplace Safe** (keeps capture date & orientation, strips GPS/serials/XMP/thumbnails) & **Lockdown Re-encode** (pixel-level clean container) | — | Yes |
| **Local Video Veil (MP4)**: `MediaMetadataRetriever` + `MediaCodec` H.264 + `MediaMuxer` frame-by-frame redaction with per-frame face/plate tracking & container GPS stripping | — | Yes |

---

## Dual-Flavor Architecture & Privacy Guarantee (`foss` vs `play`)

VeilCam enforces strict separation along the `distribution` product flavor dimension in [`app/build.gradle.kts`](app/build.gradle.kts):

| Guarantee | `foss` Flavor (`app/src/foss/`) | `play` Flavor (`app/src/play/`) |
| :--- | :--- | :--- |
| **Network Permissions** | **Zero `INTERNET` or `ACCESS_NETWORK_STATE` permissions** — explicitly removed in `app/src/foss/AndroidManifest.xml` via `tools:node="remove"` | Internet access used only for optional user-initiated Google sign-in and preset/telemetry cloud sync |
| **On-Device Vision Stack** | **100% Open Source (Apache 2.0)**: Tesseract 5 (`tesseract4android` + bundled `eng.traineddata`), ZXing `core`, AOSP `FaceDetector`, pure-Kotlin Sobel plate & PII classifiers | Bundled on-device **ML Kit** Text Recognition & Barcode Scanning + ZXing/AOSP fallback |
| **Proprietary SDKs & Ads** | **Zero GMS, zero Firebase, zero ads, zero trackers** | **Zero ads**; Credential Manager Google OAuth + Firebase Auth & Firestore isolated under `app/src/play/` |
| **Account & Cloud Sync** | No sign-up wall; local Room + DataStore + JSON Vault backup only | Optional sign-in only; tenant-isolated Firestore path `/tenants/veil-cam/users/{uid}/...` syncing presets & telemetry counts only (never raw photos/PII), with automatic **Local Preview** fallback when unprovisioned |
| **Reproducible F-Droid Hygiene** | `dependenciesInfo { includeInApk = false; includeInBundle = false }`; `com.google.gms.google-services` plugin skipped on FOSS tasks | Google Services plugin applied only when `app/src/play/google-services.json` exists and Play/check tasks run |

---

## Build & Verification

Requires **JDK 17** and **Android SDK Platform 35** (`compileSdk = 35`, `minSdk = 26`).

From `apps/veil-cam/`:

```bash
# Build the 100% open-source FOSS debug APK (zero GMS/Firebase/INTERNET)
./gradlew assembleFossDebug

# Run JVM unit & Robolectric Compose UI tests for the FOSS flavor
./gradlew testFossDebugUnitTest

# Run full formatting, static analysis, lint, tests, and FOSS debug build
./gradlew spotlessCheck detekt lintFossDebug testFossDebugUnitTest assembleFossDebug

# Build the reproducible FOSS release APK
./gradlew assembleFossRelease
```

From the App Factory repository root:

```powershell
.\scripts\verify-app.ps1 -AppSlug veil-cam
```

---

## License & Credits

- **License**: Apache License, Version 2.0 — see [`LICENSE`](LICENSE).
- **Bundled Typography (SIL OFL 1.1)**: Stored locally in `app/src/main/res/font/` with zero runtime font downloads:
  - **Space Grotesk** (`Regular`, `Medium`, `Bold`) — studio headers and reticle titles
  - **Instrument Sans** (`Regular`, `Medium`, `SemiBold`, `Bold`) — UI controls and labels
  - **JetBrains Mono** (`Regular`, `Medium`) — tabular (`tnum`) EXIF telemetry, GPS coordinates, and diff counters
