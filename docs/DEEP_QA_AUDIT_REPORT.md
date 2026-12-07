# VeilCam (`io.appfactory.veilcam` / `com.veilcam`) — Deep QA, Button, Screenshot & 13-Language Visual Audit Report

## 1. Executive Summary

- **Application**: VeilCam (Offline Photo EXIF Scrubber, Face/Plate/PII/QR Veil Studio, Batch & MP4 Video Veil, Audit Vault)
- **Repository**: `https://github.com/maansinghsidhu/veil-cam`
- **Pull Request / Branch**: PR `#2` (`feat/deep-qa-button-i18n-audit` -> `main`)
- **Verified Code & E2E CI Run**: [`47722187237`](https://github.com/maansinghsidhu/veil-cam/actions/runs/47722187237) (commit `307198c`) — **100% GREEN**
  - **Stage 1 (`spotlessCheck`, `detekt`, `lintFossDebug`, `testFossDebugUnitTest`, `testPlayDebugUnitTest`)**: **PASSED** (`3m33s`, 41 tests per flavor, 0 failures)
  - **Stage 2 (Dual-flavor R8 Release APKs + FOSS Binary Purity Check + KVM API 33 `pixel_6` Maestro E2E + Logcat 0-Crash Gate + 13-Language Visual Sweep)**: **PASSED** (`12m46s`)
  - **Maestro E2E Suite (`maestro-report.xml`)**: **4 / 4 flows passed (`198.299s`, 0 failures)** — `01_launch_and_core` (`78.916s`), `04_vault_presets_and_history` (`46.221s`), `03_settings_and_theme` (`43.645s`), `02_tabs_navigation` (`29.474s`)
  - **Logcat Crash Audit (`logcat.txt` & `i18n_logcat.txt`)**: **0 `FATAL EXCEPTION` entries**
  - **i18n Validation (`scripts/validate_i18n.py veil-cam`)**: **PASSED** across all 13 target locales (`en, es, pt-BR, fr, de, it, ja, ko, zh-CN, hi, id, tr, ar`)

---

## 2. Button, Feature & Control Verification (`maestro-artifacts/buttons/` — 26 Screenshots)

Every interactive control inventoried in `docs/BUTTON_AUDIT_MATRIX.md` was exercised on the compiled `foss` debug APK on a KVM API 33 emulator and verified visually via `buttons_contact_sheet.png` and individual PNG captures:

| # | Screenshot Filename | Screen / Flow | Button / Control Exercised | Observed Functional Result |
|---|---|---|---|---|
| 01 | `01_studio_empty_tray.png` | Studio Empty Tray | Cold app launch | Renders `FREE EDITION`, zeroed telemetry cards (`0` GPS Blocked / `0` EXIF Stripped / `0` Cleaned), and action buttons (`Pick Photo from Device`, `Camera`, `Sample Lab`). |
| 02 | `02_studio_sample_loaded.png` | Studio Workbench | `Sample Lab` button | Generates `1080×1440` sample street/receipt photo (`Sample_Street_Receipt.jpg`), detects 11 EXIF leaks (`11 EXIF LEAKS · DIFF`), and auto-masks `Face #1` and `Face #2`. |
| 03 | `03_metadata_diff_sheet.png` | Metadata Diff Sheet | `11 EXIF LEAKS · DIFF` pill | Opens modal sheet showing `11 STRIPPED`, `Full Wipe` selected, PRO badges on `Marketplace Safe` / `Lockdown Re-encode`, GPS `37.77493°, -122.41942° -> [STRIPPED]`, `Camera Make`, `Camera Model`, `Body Serial #`, `Lens Model`, and `Owner Name`. |
| 04 | `04_pro_preview_sheet.png` | Pro Preview Sheet | Locked `Marketplace Safe` pill | Opens `VeilCam Pro Studio` sheet (`Requested: Marketplace Safe`, `Enable Pro Preview (Free QA Mode)`, `Continue with Free Tier`). |
| 05 | `05_studio_style_noise.png` | Studio Workbench | Style chips (`Blur` -> `Blackout` -> `Noise`) | Switches redaction style across masks (`Face #1 Noise`, `Face #2 Noise`), displays `STRENGTH 68%`, and enables `Undo`. |
| 06 | `06_studio_undo_redo.png` | Studio Workbench | `Undo redaction` & `Redo redaction` | Undoes the style change and cleanly restores `Noise` styling upon Redo. |
| 07 | `07_studio_manual_draw_box.png` | Studio Workbench | `Enable Pro Preview` + `+ Draw Box` + canvas drag | Unlocks `Plates` & `PII & QR`, activates `Drawing Box` mode, creates manual `Box #1` over the license plate on canvas drag, and confirms `"Added manual redaction box."`. |
| 08 | `08_studio_mask_removed.png` | Studio Workbench | `Box #1` chip + `Remove Box #1 mask` | Toggles `Unmasked` preview, reveals removal control, removes `Box #1`, and displays `"Removed redaction mask."`. |
| 09 | `09_studio_pro_plates.png` | Studio Workbench | `Plates` detector button | Runs offline plate detection, masks plate `7XKP-492` with `Noise` (`Plate #1`), and reports `"Added 2 auto-detected region(s)."`. |
| 10 | `10_studio_pro_pii_qr.png` | Studio Workbench | `PII & QR` detector button | Runs offline ZXing QR + PII detector, masks the delivery slip QR code, and reports `"Added 1 auto-detected region(s)."`. |
| 11 | `11_studio_save_clean.png` | Studio Workbench | `Faces` + `Save Clean` button | Executes EXIF scrubbing + mask burn-in and confirms `"Scrubbed 11 EXIF tag(s), 5 mask(s) • Saved to Pictures/VeilCam"`. |
| 12 | `12_studio_closed_telemetry.png` | Studio Empty Tray | `Close photo` icon button | Closes active workbench and returns to Empty Tray showing `PRO PREVIEW` badge and persisted telemetry (`1` GPS Blocked, `11` EXIF Stripped, `1` Cleaned). |
| 13 | `13_pipeline_batch_free.png` | Batch & Video Veil | Bottom nav tab `Batch & Video` (Free Tier) | Renders `Batch (Up to 50)`, `0 / 50` queue counter, and Pro gate button `Unlock Batch Scrub (Pro Preview)`. |
| 14 | `14_pipeline_batch_options.png` | Batch & Video Veil | `Faces`, `Plates`, `PII & QR`, `Blackout`, `Marketplace Safe`, `Save copies to Pictures/VeilCam` | Updates batch detector chips, style, EXIF preset, and destination switch cleanly with no button clipping. |
| 15 | `15_pipeline_batch_pro_unlocked.png` | Batch & Video Veil | `Unlock Batch Scrub` -> `Enable Pro Preview` | Unlocks Pro Preview and updates primary CTA to `Scrub Queue Offline` (properly disabled while queue is `0 / 50`). |
| 16 | `16_pipeline_video_mode.png` | Batch & Video Veil | Mode segment `MP4 Video Veil` | Switches cleanly to `Local MP4 Frame Redaction` panel with `Pick Local MP4 Video` action. |
| 17 | `17_vault_with_history.png` | Audit Vault | Bottom nav tab `Audit Vault` | Displays cumulative ledger (`1` GPS Blocked, `11` EXIF Stripped, `2` Regions Veiled, `1` Files), 3 seeded presets, and `Sample_Street_Receipt.jpg` (`11 EXIF · 2 masks · GPS BLOCKED`). |
| 18 | `18_vault_custom_preset_created.png` | Audit Vault | `New Preset` dialog -> create `"QA Field"` | Persists `"QA Field"` preset, marks it active, and displays `"Saved preset 'QA Field'."`. |
| 19 | `19_vault_preset_deleted.png` | Audit Vault | Activate preset -> delete `"QA Field"` | Applying preset navigates to Studio; returning and tapping delete removes `"QA Field"` and displays `"Deleted preset."`. |
| 20 | `20_vault_history_cleared.png` | Audit Vault | `Clear All` audit history button | Clears audit ledger rows, restores empty history placeholder, and confirms `"Audit history cleared."`. |
| 21 | `21_settings_top.png` | Studio Settings | Bottom nav tab `Settings` | Renders `Tier & Pro Preview`, `Darkroom Appearance`, `Language`, and `Redaction & Export Defaults`. |
| 22 | `22_settings_silver_paper.png` | Studio Settings | `Silver Paper` theme option | Applies high-contrast light darkroom-paper palette immediately across cards, typography, and bottom navigation bar. |
| 23 | `23_settings_switches.png` | Studio Settings | `Darkroom` theme + `Material You Dynamic Color` + `Shutter-Detent Haptics` | Restores `Darkroom` dark palette and updates both toggle switches cleanly. |
| 24 | `24_settings_language_dialog.png` | Studio Settings | `Language` selector row | Opens `Choose Language` dialog listing `System Default` and all 13 native-script locale entries. |
| 25 | `25_settings_defaults.png` | Studio Settings | `Blur`, `PNG`, `Auto-Scan Faces on Photo Load` | Persists default style/format choices, toggles face auto-scan switch, and displays the offline FOSS sync status card. |
| 26 | `26_settings_privacy_dialog.png` | Studio Settings | `Privacy Policy` button | Opens `VeilCam Privacy Policy` dialog with local privacy notice, `Web Privacy Policy`, and `Cancel`. |

In addition to Maestro E2E flows, expanded Robolectric Compose UI tests in `AppRootUiTest.kt` (`studioWorkbenchButtonsExecuteRealRedactionProUnlockAndSaveClean`, `vaultNewPresetDialogCreatesActivatesAndDeletesCustomPreset`) verify end-to-end ViewModel state transitions across Studio and Vault in JVM unit tests.

---

## 3. All 13 Languages Visual, RTL & Overflow Audit (`maestro-artifacts/i18n/` — 26 Screenshots)

Per-app locale switching on KVM API 33 (`adb shell cmd locale set-app-locales io.appfactory.veilcam --locales "$LOCALE"`) was captured across Home (`_01_home.png`) and Settings (`_02_settings.png`), compiled into `i18n_contact_sheet.png`, and inspected across every locale:

| Locale | Home (`_01_home.png`) | Settings (`_02_settings.png`) | RTL / Script / Overflow Verdict |
|---|---|---|---|
| `en` | `en_01_home.png` | `en_02_settings.png` | PASS — Baseline English copy, zero clipping, balanced 3-card telemetry and 3 action buttons. |
| `es` | `es_01_home.png` | `es_02_settings.png` | PASS — Full Spanish localization, wrapped CTAs cleanly aligned, zero English leftovers. |
| `pt-BR` | `pt-BR_01_home.png` | `pt-BR_02_settings.png` | PASS — Full Brazilian Portuguese localization, zero truncation in bottom bar or Settings rows. |
| `fr` | `fr_01_home.png` | `fr_02_settings.png` | PASS — Full French localization, multi-line CTA labels stay centered without overflow. |
| `de` | `de_01_home.png` | `de_02_settings.png` | PASS — Full German localization; bottom navigation label shortened to `Stapel/Video` eliminates prior ellipsis (`Stapel & Vid...`). |
| `it` | `it_01_home.png` | `it_02_settings.png` | PASS — Full Italian localization (fixed leftover untranslated strings; zero English strings remain). |
| `ja` | `ja_01_home.png` | `ja_02_settings.png` | PASS — Crisp Japanese rendering, balanced button proportions, zero clipping. |
| `ko` | `ko_01_home.png` | `ko_02_settings.png` | PASS — Crisp Korean Hangul rendering, clean spacing across telemetry & Settings cards. |
| `zh-CN` | `zh-CN_01_home.png` | `zh-CN_02_settings.png` | PASS — Crisp Simplified Chinese glyphs, clean bottom navigation and header layout. |
| `hi` | `hi_01_home.png` | `hi_02_settings.png` | PASS — Devanagari matras/conjuncts render cleanly with sufficient line height and zero clipping. |
| `id` | `id_01_home.png` | `id_02_settings.png` | PASS — Full Indonesian localization; bottom navigation label `Massal/Video` renders cleanly without ellipsis (`Massal & Vid...`). |
| `tr` | `tr_01_home.png` | `tr_02_settings.png` | PASS — Full Turkish localization; bottom navigation label `Toplu/Video` renders cleanly without ellipsis (`Toplu ve Vid...`). |
| `ar` | `ar_01_home.png` | `ar_02_settings.png` | PASS — Full RTL layout mirroring verified on Home and Settings, crisp Arabic script, zero overlap or leftover LTR bias. |

---

## 4. Defects Found & Fixed During This Audit

1. **Hardcoded UI/Domain English Strings (`8ea5e48`)**:
   - Built-in preset names (`Social Share`, `Marketplace Safe`, `Lockdown`), mask chip prefixes (`Face #`, `Plate #`, `Street Address`), and `MetadataDiffSheet` EXIF tag labels/categories/`[STRIPPED]`/packet strings previously rendered hardcoded English across non-English locales.
   - Added `LocalizedLabels.kt` (`@Composable` resource resolvers) plus 38 localized string keys across all 13 `values*/strings.xml` files, and replaced hardcoded `"MP4 Video Veil"` in `PipelineViewModel.kt` with `R.string.pipeline_mode_video`.
2. **Untranslated Italian Strings (`8ea5e48`)**:
   - Replaced untranslated English strings in `values-it/strings.xml` (`widget_btn_batch` -> `Lotto`, `settings_btn_privacy_policy` -> `Informativa privacy`).
3. **Long-Locale Layout Truncation & Overflow (`bf01fbf` and layout hardening commits)**:
   - Fixed bottom navigation ellipsis caught visually in `de` (`Stapel & Vid...` -> `Stapel/Video`), `id` (`Massal & Vid...` -> `Massal/Video`), and `tr` (`Toplu ve Vid...` -> `Toplu/Video`).
   - Added weight/ellipsis safety to `WorkbenchTelemetryTopBar` and `ExifDiffPill` in `StudioScreen.kt`, horizontal scroll on `VideoExportControls` in `PipelineScreen.kt`, balanced 3-column `TelemetryMetric` layout + 2-line wrapping buttons in `StudioEmptyTray.kt`, and 2-line wrapping buttons in `VaultScreen.kt` and `SettingsScreen.kt`.
4. **Formatting Compliance (`922dc0e`)**:
   - Fixed spotless wrapping in `RedactionModels.kt` (`toExifPolicy`).
5. **E2E & Unit Test Coverage (`4ded5bc` and Maestro CI scripts)**:
   - Added real Studio redaction + Pro unlock + Save Clean and Vault custom preset CRUD Robolectric UI tests in `AppRootUiTest.kt`.
   - Expanded `.maestro/` (`01_launch_and_core.yaml`, `02_tabs_navigation.yaml`, `03_settings_and_theme.yaml`, `04_vault_presets_and_history.yaml`), updated `.github/scripts/run-maestro-e2e.sh`, and added `.github/scripts/capture_i18n_and_sheets.py` for full 26-button + 13-locale verification and Pillow contact sheet generation in CI.
