# VeilCam

**Studio hors ligne de masquage photo & vidéo MP4 et nettoyeur de métadonnées EXIF/GPS — floutez visages, plaques d'immatriculation, QR codes et données PII avec zéro pub, zéro traceur et zéro permission réseau dans les builds FOSS.**

> **Langues:** [English](../../README.md) | [Español](README.es.md) | [Português (Brasil)](README.pt-BR.md) | **Français** | [Deutsch](README.de.md) | [Italiano](README.it.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | [简体中文](README.zh-CN.md) | [हिन्दी](README.hi.md) | [Bahasa Indonesia](README.id.md) | [Türkçe](README.tr.md) | [العربية](README.ar.md)

ID du paquet : `io.appfactory.veilcam` · Version : `1.0.0` (`10000`) · Min SDK : `26` (Android 8.0) · Target SDK : `35` (Android 15) · Stack : Kotlin, Jetpack Compose, Material 3, Room, DataStore, Glance, ExifInterface, MediaCodec, ZXing, Tesseract 5

---

## Design Chambre Noire Éditoriale & Superpouvoirs Android Natifs

VoileCam est conçu comme un **Studio Chambre Noire et Masquage** ([`docs/DESIGN_IDENTITY.md`](../../docs/DESIGN_IDENTITY.md)) — un banc charbon (`#0F1115`) avec réticules ambre (`#F59E0B`), ruban cramoisi (`#DC2626`), badges vérifiés (`#10B981`) et thème clair papier argent (`#F6F5F1`).

| Capacité | Implémentation VoileCam |
| :--- | :--- |
| **Cible de Partage Nettoyer & Transférer** | `MainActivity` gère `ACTION_SEND` (`image/*`, `video/*`) et `ACTION_SEND_MULTIPLE` (`image/*`) depuis Appareil photo, Galerie, Signal ou WhatsApp |
| **Tuile Paramètres Rapides** | `ScrubLatestTileService` ajoute la tuile **Nettoyer photo** en 1 appui |
| **Widget Bouclier Glance** | `VeilCamGlanceWidget` affiche **GPS bloqués**, **EXIF effacés** et **Nettoyées** avec actions rapides |
| **Raccourcis d'Application** | `shortcuts.xml` donne accès à **Nettoyer photo**, **Par lot** et **Voile vidéo** |
| **Banc Tactile Chambre Noire** | `DarkroomCanvas` offre réticules à ressort, loupe d'origine, retour haptique et rapport **Avant -> Après** |
| **Labo Échantillon Instantané** | `SampleDarkroomGenerator` génère une image test avec GPS/EXIF, visage, plaque, QR et PII en 2 secondes hors ligne |

---

## Cœur Gratuit Hors Ligne vs. Outils Pro Studio

VoileCam embarque une architecture à deux niveaux sans facturation (`AppTier.FREE` / `AppTier.PRO`, `BuildConfig.BILLING_ENABLED = false`), basculable à chaud dans **Paramètres**.

| Fonctionnalité | Cœur Gratuit Hors Ligne | Outils Pro Studio |
| :--- | :---: | :---: |
| Masquage irréversible (**Flou**, **Mosaïque**, **Noircir**, **Bruit**), annuler/rétablir, loupe originale, zéro filigrane, export JPEG/PNG/WebP | Oui | Oui |
| Détection auto des **Visages** sur l'appareil avec puces interactives | Oui | Oui |
| **Effacement complet** EXIF/GPS/XMP/IPTC/MakerNote/vignettes + **Comparaison Avant -> Après** | Oui | Oui |
| Cible de partage (`Nettoyer & transférer`), préréglages dans le **Coffre**, historique et sauvegarde JSON | Oui | Oui |
| Détection auto des **Plaques**, **QR/Codes-barres** et **Textes PII sensibles** (e-mails, téléphones, cartes Luhn, identités, adresses, jetons API) | — | Oui |
| **Nettoyage par lot** (jusqu'à **50 photos** par passe) | — | Oui |
| Profils EXIF précis : **Sûr pour annonces** et **Réencodage strict** | — | Oui |
| **Voile Vidéo Local (MP4)** : masquage image par image avec suivi des visages/plaques et suppression GPS | — | Oui |

---

## Architecture Double (`foss` vs `play`) & Garantie de Confidentialité

- **`foss` (`app/src/foss/`)** : 100 % open source (Apache 2.0) avec **zéro permission `INTERNET`**, Tesseract 5, ZXing et `FaceDetector` AOSP, sans GMS ni Firebase.
- **`play` (`app/src/play/`)** : Build Google Play avec ML Kit local et synchronisation optionnelle des préréglages/statistiques dans `/tenants/veil-cam/users/{uid}/...` (jamais de photos brutes).

---

## Compilation & Licence

Licence **Apache 2.0** ([`LICENSE`](../../LICENSE)). Nécessite **JDK 17** et **Android SDK 35** (`./gradlew assembleFossDebug` / `./gradlew testFossDebugUnitTest`).
