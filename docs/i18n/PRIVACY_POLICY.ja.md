# ベールカム — プライバシーポリシー

**最終更新日:** 2026-12-03 · **パッケージ ID:** `io.appfactory.veilcam`

> **言語:** [English](../../PRIVACY_POLICY.md) | [Español](PRIVACY_POLICY.es.md) | [Português (Brasil)](PRIVACY_POLICY.pt-BR.md) | [Français](PRIVACY_POLICY.fr.md) | [Deutsch](PRIVACY_POLICY.de.md) | [Italiano](PRIVACY_POLICY.it.md) | **日本語** | [한국어](PRIVACY_POLICY.ko.md) | [简体中文](PRIVACY_POLICY.zh-CN.md) | [हिन्दी](PRIVACY_POLICY.hi.md) | [Bahasa Indonesia](PRIVACY_POLICY.id.md) | [Türkçe](PRIVACY_POLICY.tr.md) | [العربية](PRIVACY_POLICY.ar.md)

## 1. 端末内でのマスク処理と EXIF 削除を最優先
顔・ナンバープレート・個人情報テキスト・QR/バーコード検出、ぼかし/モザイク/黒塗り/ノイズ処理、EXIF/GPS/XMP/IPTC/サムネイル削除、および MP4 動画マスクはすべて **100% お使いの端末内** で実行されます。写真や動画、加工前のピクセルが端末外へ送信されることはありません。

## 2. 広告ゼロ・トラッカーゼロ
ベールカムには **広告 SDK**、**行動分析**、**サードパーティの追跡ライブラリ** が一切含まれていません。

## 3. オープンソースの完全オフラインモード（`foss` 版）
F-Droid、IzzyOnDroid、GitHub Releases で配布されるオープンソースの `foss` ビルドは、**`INTERNET` および `ACCESS_NETWORK_STATE` 権限を一切宣言していません**。プリセット、ローカル監査台帳、JSON バックアップはすべて端末内ストレージにのみ保存されます。

## 4. 任意のプリセット同期（`play` 版）
Google ログインは完全に任意です。Google Play 版でログインを選択した場合でも、分離された領域（`/tenants/veil-cam/users/{uid}/...`）に同期されるのはプリセット設定と集計カウントのみです。元の写真、動画、個人情報がアップロードされることはありません。

## 5. ローカル管理とデータ可搬性
データはいつでもご自身で完全に管理できます：
- **監査保管庫** からプリセットと台帳を JSON 形式で直接エクスポート/インポートできます。
- 履歴の個別削除や一括消去が 1 タップで行えます。
- **設定** からいつでもログアウトや無料版／Pro プレビューの切り替えが可能です。
