# VeilCam (`com.veilcam` / `io.appfactory.veilcam`) — Complete Button, Feature & Screen Audit Matrix

**Audit Scope**: Every screen, navigation item, top-bar action, chip, slider, switch, dialog, bottom sheet, and native Android integration across `Studio`, `Batch & Video`, `Vault`, `Settings`, and Android OS surfaces.

---

## 1. Adaptive Navigation (`AppRoot.kt`)

| Control / Element | Location | Expected Real Function | Code Status |
| :--- | :--- | :--- | :--- |
| **Studio** tab | `NavigationBar` / `NavigationRail` | Switches to `StudioScreen` (Contact Tray or Active Workbench) | Verified |
| **Batch & Video** tab | `NavigationBar` / `NavigationRail` | Switches to `PipelineScreen` (Batch Scrub & MP4 Video Veil) | Verified |
| **Vault** tab | `NavigationBar` / `NavigationRail` | Switches to `VaultScreen` (Privacy Ledger, Presets & History) | Verified |
| **Settings** tab | `NavigationBar` / `NavigationRail` | Switches to `SettingsScreen` (Tier Preview, Appearance, Language, Defaults, Sync, Privacy) | Verified |
| System **Back** button | `BackHandler` | Returns to `Studio` tab when on another tab | Verified |

---

## 2. Studio — Empty Contact Tray (`StudioEmptyTray.kt`)

| Control / Element | Expected Real Function | Code Status |
| :--- | :--- | :--- |
| **Pick Photo from Device** (`Button`) | Launches `ActivityResultContracts.PickVisualMedia(ImageOnly)` and loads selected photo into Workbench | Verified |
| **Camera** (`OutlinedButton`) | Creates temp `FileProvider` URI and launches `ActivityResultContracts.TakePicture` | Verified (added overflow wrapping safety) |
| **Sample Lab** (`OutlinedButton`) | Generates synthetic JPEG (`SampleDarkroomGenerator`) with GPS, camera serials, XMP, 2 faces, license plate, QR code, and PII card; opens Workbench | Verified (added overflow wrapping safety) |
| **Telemetry Banner** (`GPS Blocked`, `EXIF Stripped`, `Cleaned`) | Displays live cumulative counts from DataStore | Verified (balanced 3-column weights & center alignment) |
| **Edition Badge** (`FREE EDITION` / `PRO PREVIEW`) | Reflects live `EntitlementRepository.tier` | Verified |

---

## 3. Studio — Active Redaction Workbench (`StudioScreen.kt` + `DarkroomCanvas.kt` + `MetadataDiffSheet.kt`)

| Control / Element | Expected Real Function | Code Status |
| :--- | :--- | :--- |
| **Close photo** (`IconButton`) | Clears active photo, cancels pending jobs, returns to Empty Contact Tray with updated telemetry | Verified |
| **EXIF Leaks / Clean · Diff** (`ExifDiffPill`) | Opens `MetadataDiffSheet` showing Before -> After EXIF/GPS/XMP/Thumbnail inspection | Verified (fixed `weight(1f)` + ellipsis + localized all EXIF labels/categories/values) |
| **Undo** (`IconButton`) | Pops previous mask list from `undoStack`, pushes current to `redoStack`, re-renders preview | Verified |
| **Redo** (`IconButton`) | Restores next mask list from `redoStack`, pushes current to `undoStack`, re-renders preview | Verified |
| **Loupe Peek** (`LoupePeekButton`) | Hold-to-peek / accessibility-tap toggles original unredacted bitmap with haptic detent | Verified |
| **Darkroom Canvas** (Tap / Drag / Pinch) | Tap mask to toggle on/off (inspect mode); drag to create manual mask (draw mode); pinch/pan to zoom 1x–4x | Verified |
| **Mask Chip** (Tap) | Toggles individual mask on/off and triggers preview re-render | Verified (localized `Face #N`, `Plate #N`, and PII prefixes) |
| **Mask Chip Remove (`X`)** (`IconButton`) | Deletes mask from list, records undo step, re-renders | Verified |
| **Faces** (`FilterChip`) | Runs AOSP + fallback face detector and merges non-duplicate face masks | Verified |
| **Plates / Plates · PRO** (`FilterChip`) | Free: opens `ProPreviewSheet`. Pro: runs OCR + Sobel edge license plate detector | Verified |
| **PII & QR / PII & QR · PRO** (`FilterChip`) | Free: opens `ProPreviewSheet`. Pro: runs Tesseract/ML Kit OCR PII classifier + ZXing/ML Kit QR/Barcode scanner | Verified |
| **+ Draw Box / Drawing Box** (`FilterChip`) | Toggles manual rectangle drag-drawing mode on `DarkroomCanvas` | Verified |
| **Blur / Mosaic / Blackout / Noise** (`RedactionStyleRow`) | Switches style of selected mask (or all masks) and re-renders preview | Verified |
| **Strength** (`Slider`, 10%–100%) | Adjusts blur/pixelate/noise intensity (hidden for `Blackout`) and debounced re-render | Verified |
| **Save Clean** (`OutlinedButton`) | Renders full-res redacted image, strips EXIF/GPS per policy, saves to `Pictures/VeilCam` via MediaStore, logs to Vault & updates Glance Widget | Verified (added 2-line wrapping safety) |
| **Clean & Forward** (`Button`) | Renders full-res redacted image, strips EXIF/GPS, logs to Vault, opens Android Share Sheet chooser | Verified (added 2-line wrapping safety) |

### 3a. Metadata Diff Bottom Sheet (`MetadataDiffSheet.kt`)

| Control / Element | Expected Real Function | Code Status |
| :--- | :--- | :--- |
| **Full Wipe** row | Applies full EXIF/GPS/XMP/serials/timestamp wipe and updates diff count | Verified |
| **Marketplace Safe** row | Free: opens `ProPreviewSheet`. Pro: retains calendar date (midnight-zeroed) & orientation while wiping GPS/serials/XMP | Verified |
| **Lockdown Re-encode** row | Free: opens `ProPreviewSheet`. Pro: re-encodes raw pixels with zero metadata segments | Verified |

### 3b. Pro Preview Sheet (`ProPreviewSheet.kt`)

| Control / Element | Expected Real Function | Code Status |
| :--- | :--- | :--- |
| **Enable Pro Preview (Free QA Mode)** (`Button`) | Sets `AppTier.PRO` via `EntitlementRepository` and dismisses sheet | Verified |
| **Continue with Free Tier** (`OutlinedButton`) | Dismisses sheet without changing tier | Verified |

---

## 4. Batch & Video Pipeline (`PipelineScreen.kt`)

| Control / Element | Expected Real Function | Code Status |
| :--- | :--- | :--- |
| **Batch (Up to 50) / MP4 Video Veil** (`DarkroomSegmentedControl`) | Switches between `BATCH_PHOTOS` and `MP4_VIDEO` pipeline modes | Verified |
| **Pick Up to 50 Photos / Replace Queue** (`OutlinedButton`) | Launches `PickMultipleVisualMedia(50)` and populates batch queue | Verified |
| **Faces / Plates / PII & QR** (`FilterChip`s) | Toggles auto-detection classes for batch scrubbing | Verified |
| **Blur / Mosaic / Blackout / Noise** (`FilterChip`s) | Selects redaction style for batch scrubbing | Verified |
| **Full Wipe / Marketplace Safe / Lockdown Re-encode** (`FilterChip`s) | Selects EXIF scrub policy for batch scrubbing | Verified |
| **Save copies to Pictures/VeilCam** (`Switch`) | Toggles saving batch outputs to MediaStore gallery | Verified |
| **Scrub Queue Offline / Unlock Batch Scrub** (`Button`) | Free: opens `ProPreviewSheet`. Pro (with photos): executes `BatchScrubPipeline`, updates progress, records Vault audit | Verified |
| **Cancel** (`OutlinedButton`, during batch run) | Cancels active batch coroutine cleanly | Verified |
| **Share All N Cleaned Photos** (`Button`, after batch) | Opens `ACTION_SEND_MULTIPLE` share chooser for cleaned outputs | Verified |
| **Pick Local MP4 Video** (`OutlinedButton`) | Launches `PickVisualMedia(VideoOnly)` and inspects video duration, dimensions, GPS tag, and timeline frames | Verified |
| **Timeline Slider** (`Slider`, when video loaded) | Debounces and extracts preview frame at selected timestamp | Verified |
| **Scan Frame** (`OutlinedButton`, when video loaded) | Scans current video frame for faces & plates | Verified (added horizontal scroll safety for long locales) |
| **Track Faces / Plates** (`FilterChip`s, when video loaded) | Toggles per-frame face and plate tracking during MP4 export | Verified |
| **Export Clean MP4 / Unlock Video Veil** (`Button`, when video loaded) | Free: opens `ProPreviewSheet`. Pro: runs `VideoRedactionPipeline` H.264 re-encode + metadata strip + Vault record | Verified |
| **Share Clean MP4** (`Button`, after export) | Opens `ACTION_SEND` share chooser with `video/mp4` FileProvider URI | Verified |

---

## 5. Audit Vault (`VaultScreen.kt`)

| Control / Element | Expected Real Function | Code Status |
| :--- | :--- | :--- |
| **Export JSON** (`OutlinedButton`) | Serializes presets, history & telemetry to JSON file and launches `ACTION_SEND` chooser | Verified (added 2-line wrapping safety) |
| **Import JSON** (`OutlinedButton`) | Launches `OpenDocument` picker, validates schema v1 JSON, imports presets & history safely | Verified (added 2-line wrapping safety) |
| **New Preset** (`TextButton`) | Opens `CreatePresetDialog` | Verified |
| **Create Preset Dialog: Name, Style chips, 3 Switches, Save Preset, Cancel** | Validates and persists new `RedactionPreset` to Room, activates it, or cancels | Verified |
| **Preset Card** (Tap) | Activates preset in preferences & applies style/intensity/EXIF policy to Studio, jumping to Studio tab | Verified (localized built-in preset display names) |
| **Preset Delete (`Trash`)** (`IconButton`, custom presets) | Deletes user-created preset from Room | Verified |
| **Clear All** (`TextButton`, when history non-empty) | Clears all `scrub_history` rows in Room | Verified |
| **History Row Delete (`Trash`)** (`IconButton`) | Deletes individual `scrub_history` row in Room | Verified |

---

## 6. Studio Settings (`SettingsScreen.kt`)

| Control / Element | Expected Real Function | Code Status |
| :--- | :--- | :--- |
| **Free Tier / Pro Preview** (`DarkroomSegmentedControl`) | Switches `AppTier` live at runtime (`DEBUG` and `foss` builds) | Verified |
| **Darkroom / Silver Paper / System** (`DarkroomSegmentedControl`) | Persists `ThemeMode` in DataStore and updates `VeilCamTheme` + system bar styles | Verified |
| **Material You Dynamic Color** (`Switch`) | Toggles Android 12+ dynamic wallpaper color scheme | Verified |
| **Shutter-Detent Haptics** (`Switch`) | Toggles haptic feedback across canvas/controls | Verified |
| **Language Card** -> **LanguagePickerDialog** | Lists `System Default` + all 13 locales; applies `LocaleManager` (API 33+) or `SharedPreferences` + `recreate()` | Verified |
| **Default Style Chips** (`Blur / Mosaic / Blackout / Noise`) | Persists default redaction style in DataStore | Verified |
| **Default Format Chips** (`JPEG / PNG / WEBP`) | Persists default export format in DataStore | Verified |
| **Export Quality Slider** (50%–100%) | Persists JPEG/WEBP quality in DataStore | Verified |
| **Auto-Scan Faces on Photo Load** (`Switch`) | Toggles automatic face bracketing on load | Verified |
| **Play Sync Controls** (`Sign in with Google`, `Sync Presets`, `Sign Out`, `Delete Account`, `Delete Account Portal`) | Play flavor only: executes Credential Manager + Firebase Auth / Local Preview fallback, Firestore `/tenants/veil-cam/users/{uid}` sync, and account deletion | Verified (FOSS cleanly shows offline note) |
| **Privacy Policy** (`OutlinedButton`) | Opens `PrivacyPolicyDialog` with full offline/Play summary and web link | Verified |
| **Web Privacy Policy** (`TextButton`) | Opens external browser to privacy policy URL with graceful fallback message | Verified |
| **Privacy Policy Dialog: Web Privacy Policy / Cancel** | Opens external browser or closes dialog | Verified |

---

## 7. Native Android Superpowers

| Integration | Component | Expected Real Function | Code Status |
| :--- | :--- | :--- | :--- |
| **Home Screen Glance Widget** | `VeilCamGlanceWidget` + `VeilCamWidgetReceiver` | Displays blocked GPS & stripped EXIF metrics; 1-tap `Scrub Photo` & `Batch` action intents | Verified |
| **Quick Settings Tile** | `ScrubLatestTileService` | Launches `MainActivity` with `ACTION_QUICK_SCRUB` to open Studio Photo Picker | Verified |
| **App Shortcuts** | `res/xml/shortcuts.xml` (FOSS & Play) | 3 launcher shortcuts: `Scrub Photo`, `Batch Scrub`, `Video Veil` | Verified |
| **Android Share Target** | `AndroidManifest.xml` (`SEND` image/video, `SEND_MULTIPLE` images) | Routes shared photos, videos, or batches directly into Studio or Pipeline | Verified |
