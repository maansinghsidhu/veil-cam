# VeilCam

**オフライン写真・MP4 プライバシー編集＆EXIF/GPS メタデータ削除スタジオ — 広告ゼロ、トラッカーゼロ、FOSS ビルドではインターネット権限ゼロで、顔・ナンバープレート・QR コード・個人情報を自動マスク。**

> **言語:** [English](../../README.md) | [Español](README.es.md) | [Português (Brasil)](README.pt-BR.md) | [Français](README.fr.md) | [Deutsch](README.de.md) | [Italiano](README.it.md) | **日本語** | [한국어](README.ko.md) | [简体中文](README.zh-CN.md) | [हिन्दी](README.hi.md) | [Bahasa Indonesia](README.id.md) | [Türkçe](README.tr.md) | [العربية](README.ar.md)

パッケージ ID: `io.appfactory.veilcam` · バージョン: `1.0.0` (`10000`) · Min SDK: `26` (Android 8.0) · Target SDK: `35` (Android 15) · 技術スタック: Kotlin, Jetpack Compose, Material 3, Room, DataStore, Glance, ExifInterface, MediaCodec, ZXing, Tesseract 5

---

## エディトリアル暗室デザインと Android ネイティブ機能

ベールカム（VeilCam）は**暗室・プライバシー編集スタジオ**として設計されています（[`docs/DESIGN_IDENTITY.md`](../../docs/DESIGN_IDENTITY.md)）。漆黒の作業台（`#0F1115`）にセーフティアンバー（`#F59E0B`）の照準枠、クリムゾンレッドのマスク（`#DC2626`）、印画紙ライトテーマ（`#F6F5F1`）を備えています。

| 機能 | ベールカムでの実装 |
| :--- | :--- |
| **「消去して共有」ターゲット** | `MainActivity` がカメラ・ギャラリー・Signal・WhatsApp からの `ACTION_SEND` / `ACTION_SEND_MULTIPLE` を直接受信 |
| **クイック設定タイル** | `ScrubLatestTileService` により通知シェードから 1 タップで **写真を消去** |
| **Glance プライバシーウィジェット** | `VeilCamGlanceWidget` が **GPS遮断**・**EXIF削除**・**消去済み** 件数と 1 タップボタンを表示 |
| **静的アプリアイコンショートカット** | `shortcuts.xml` から **写真を消去**・**一括処理**・**動画マスク** に直接起動 |
| **触覚暗室ワークベンチ** | `DarkroomCanvas` がスプリング付き枠・元画像ルーペ・触覚フィードバック・**消去前後差分レポート** を提供 |
| **サンプル体験ラボ** | `SampleDarkroomGenerator` が GPS/EXIF・顔・ナンバー・QR・個人情報入りサンプルを 2 秒で生成 |

---

## 無料オフライン機能 vs Pro スタジオツール

課金無効の 2 層アーキテクチャ（`AppTier.FREE` / `AppTier.PRO`、`BuildConfig.BILLING_ENABLED = false`）を採用し、**設定** からいつでもオフラインのまま切り替えられます。

| 機能 | 無料オフラインコア | Pro スタジオツール |
| :--- | :---: | :---: |
| 復元不能なピクセル加工（**ぼかし**・**モザイク**・**黒塗り**・**ノイズ**）、元に戻す/やり直し、元画像ルーペ、透かしなしフル解像度保存 | はい | はい |
| 端末内での **自動顔検出** とインタラクティブなマスクチップ切替 | はい | はい |
| ワンタップ **完全消去**（EXIF/GPS/XMP/IPTC/MakerNote/サムネイル）＋ **消去前後差分レポート** | はい | はい |
| 共有ターゲット（`消去して共有`）、Room **保管庫** プリセット、監査ログ、JSON バックアップ | はい | はい |
| **ナンバープレート**・**QR/バーコード**・**個人情報テキスト**（メール・電話・Luhn カード番号・ID・住所・API トークン）自動検出 | — | はい |
| **一括写真消去**（1 回あたり最大 **50 枚**） | — | はい |
| 詳細 EXIF ポリシー：**フリマ出品向け** ＆ **厳格再エンコード** | — | はい |
| **ローカル MP4 動画マスク**：フレーム単位の再エンコード・顔/ナンバー追跡・GPS 削除 | — | はい |

---

## デュアルフレーバー構成（`foss` vs `play`）とプライバシー保証

- **`foss` (`app/src/foss/`)**: Apache 2.0 完全オープンソース。**`INTERNET` 権限ゼロ**、Tesseract 5・ZXing・AOSP `FaceDetector` を使用し、GMS/Firebase を一切含みません。
- **`play` (`app/src/play/`)**: Google Play 版。ML Kit と任意のプリセット・統計同期（`/tenants/veil-cam/users/{uid}/...`、生画像は送信しません）を `app/src/play/` に分離。

---

## ビルドとライセンス

**Apache License 2.0**（[`LICENSE`](../../LICENSE)）。**JDK 17** と **Android SDK 35** が必要です（`./gradlew assembleFossDebug` / `./gradlew testFossDebugUnitTest`）。
