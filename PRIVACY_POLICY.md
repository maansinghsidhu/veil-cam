# VeilCam — Privacy Policy

**Last Updated:** 2026-12-03 · **Package IDs:** `com.veilcam` (Google Play) · `io.appfactory.veilcam` (FOSS)

> **Languages:** English | [Español](docs/i18n/PRIVACY_POLICY.es.md) | [Português (Brasil)](docs/i18n/PRIVACY_POLICY.pt-BR.md) | [Français](docs/i18n/PRIVACY_POLICY.fr.md) | [Deutsch](docs/i18n/PRIVACY_POLICY.de.md) | [Italiano](docs/i18n/PRIVACY_POLICY.it.md) | [日本語](docs/i18n/PRIVACY_POLICY.ja.md) | [한국어](docs/i18n/PRIVACY_POLICY.ko.md) | [简体中文](docs/i18n/PRIVACY_POLICY.zh-CN.md) | [हिन्दी](docs/i18n/PRIVACY_POLICY.hi.md) | [Bahasa Indonesia](docs/i18n/PRIVACY_POLICY.id.md) | [Türkçe](docs/i18n/PRIVACY_POLICY.tr.md) | [العربية](docs/i18n/PRIVACY_POLICY.ar.md)

## 1. On-Device Redaction & EXIF Scrubbing First
Face, license plate, PII text, and QR/barcode detection, pixel blurring/pixelation/blackout/noise masking, EXIF/GPS/XMP/IPTC/thumbnail scrubbing, and MP4 video redaction run **100% on your device**. Photos, videos, and unredacted pixels never leave your phone.

## 2. Zero Ads & Zero Trackers
VeilCam contains **no advertising SDKs**, **no behavioral analytics**, and **no third-party tracking libraries**.

## 3. Open-Source Offline Mode (`foss` Flavor)
The open-source `foss` build (distributed on F-Droid, IzzyOnDroid, and GitHub Releases) declares **zero `INTERNET` or `ACCESS_NETWORK_STATE` permissions**. Redaction presets, the local audit ledger, and JSON Vault backups stay exclusively in local device storage.

## 4. Optional Preset & Telemetry Sync (`play` Flavor)
Google sign-in is strictly optional. If you choose to sign in with Google in the Google Play build, only your redaction presets and aggregate scrub telemetry counts are synced to your tenant-isolated workspace (`/tenants/veil-cam/users/{uid}/...`). Raw photos, videos, and PII are never uploaded.

## 5. Local Storage Control & Data Portability
You remain in full control of your data at all times:
- Export and import your redaction presets and scrub ledger as JSON directly from the **Audit Vault**.
- Delete individual audit records or clear your entire scrub history with one tap.
- Sign out anytime or switch between Free and Pro Preview locally in **Settings**.
