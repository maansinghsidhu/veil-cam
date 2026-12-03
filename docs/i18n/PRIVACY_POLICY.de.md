# VeilCam — Datenschutzerklärung

**Zuletzt aktualisiert:** 2026-12-03 · **Paket-ID:** `io.appfactory.veilcam`

> **Sprachen:** [English](../../PRIVACY_POLICY.md) | [Español](PRIVACY_POLICY.es.md) | [Português (Brasil)](PRIVACY_POLICY.pt-BR.md) | [Français](PRIVACY_POLICY.fr.md) | **Deutsch** | [Italiano](PRIVACY_POLICY.it.md) | [日本語](PRIVACY_POLICY.ja.md) | [한국어](PRIVACY_POLICY.ko.md) | [简体中文](PRIVACY_POLICY.zh-CN.md) | [हिन्दी](PRIVACY_POLICY.hi.md) | [Bahasa Indonesia](PRIVACY_POLICY.id.md) | [Türkçe](PRIVACY_POLICY.tr.md) | [العربية](PRIVACY_POLICY.ar.md)

## 1. Schwärzung & EXIF-Bereinigung zuerst auf dem Gerät
Gesichts-, Kennzeichen-, PII-Text- und QR-/Barcode-Erkennung, Weichzeichner/Mosaik/Schwärzung/Rauschen, EXIF-/GPS-/XMP-/IPTC-/Thumbnail-Löschung sowie MP4-Videoschwärzung laufen **zu 100 % auf deinem Gerät**. Fotos, Videos und ungeschwärzte Pixel verlassen niemals dein Smartphone.

## 2. Keine Werbung & Keine Tracker
VeilCam enthält **keine Werbe-SDKs**, **keine Verhaltensanalyse** und **keine Tracking-Bibliotheken von Drittanbietern**.

## 3. Open-Source-Offline-Modus (`foss`-Variante)
Der Open-Source-Build `foss` (über F-Droid, IzzyOnDroid und GitHub Releases) deklariert **keinerlei `INTERNET`- oder `ACCESS_NETWORK_STATE`-Berechtigungen**. Vorlagen, das lokale Prüfprotokoll und JSON-Tresor-Backups verbleiben ausschließlich im lokalen Gerätespeicher.

## 4. Optionale Synchronisation (`play`-Variante)
Die Google-Anmeldung ist rein optional. Wenn du dich in der Google-Play-Version anmeldest, werden ausschließlich Schwärzungsvorlagen und aggregierte Zähler in deinem isolierten Bereich (`/tenants/veil-cam/users/{uid}/...`) synchronisiert. Rohfotos, Videos oder PII-Daten werden niemals hochgeladen.

## 5. Lokale Datenkontrolle & Portabilität
Du behältst jederzeit volle Kontrolle über deine Daten:
- Exportiere und importiere Vorlagen und Protokolle als JSON direkt im **Prüftresor**.
- Lösche einzelne Einträge oder den gesamten Verlauf mit einem Tipp.
- Melde dich jederzeit ab oder wechsle in den **Einstellungen** zwischen Gratis und Pro-Vorschau.
