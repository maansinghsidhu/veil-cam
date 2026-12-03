# VeilCam

**离线照片与 MP4 视频隐私脱敏工作室及 EXIF/GPS 元数据擦除器 — 零广告、零追踪器、FOSS 版本零网络权限，一键为人脸、车牌、二维码与敏感信息打码。**

> **语言:** [English](../../README.md) | [Español](README.es.md) | [Português (Brasil)](README.pt-BR.md) | [Français](README.fr.md) | [Deutsch](README.de.md) | [Italiano](README.it.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | **简体中文** | [हिन्दी](README.hi.md) | [Bahasa Indonesia](README.id.md) | [Türkçe](README.tr.md) | [العربية](README.ar.md)

包名：`io.appfactory.veilcam` · 版本：`1.0.0` (`10000`) · 最低 SDK：`26` (Android 8.0) · 目标 SDK：`35` (Android 15) · 技术栈：Kotlin, Jetpack Compose, Material 3, Room, DataStore, Glance, ExifInterface, MediaCodec, ZXing, Tesseract 5

---

## 暗房编辑设计美学与原生 Android 能力

隐纱相机（VeilCam）以**暗房与隐私脱敏工作室**为设计理念（[`docs/DESIGN_IDENTITY.md`](../../docs/DESIGN_IDENTITY.md)）——炭黑暗房工作台（`#0F1115`）搭配安全琥珀准星（`#F59E0B`）、绯红遮罩条（`#DC2626`）、校验徽章（`#10B981`）与银盐浅色主题（`#F6F5F1`）。

| 能力 | 隐纱相机实现 |
| :--- | :--- |
| **清理并转发分享目标** | `MainActivity` 直接接收相机、相册、Signal 或 WhatsApp 的 `ACTION_SEND` / `ACTION_SEND_MULTIPLE` 分享 |
| **快捷设置磁贴** | `ScrubLatestTileService` 在下拉快捷面板添加一键**擦除照片**磁贴 |
| **Glance 隐私护盾小组件** | `VeilCamGlanceWidget` 实时展示**已拦截 GPS**、**已擦除 EXIF** 与**已清理**统计及一键操作 |
| **静态应用快捷方式** | `shortcuts.xml` 提供**擦除照片**、**批量清理**与**视频打码**直达入口 |
| **触感暗房工作台** | `DarkroomCanvas` 提供弹性准星框、长按查看原图放大镜、快门触感反馈与**清理前后对比报告** |
| **即时示例实验室** | `SampleDarkroomGenerator` 2 秒生成包含 GPS/EXIF、人脸、车牌、二维码与 PII 的测试图 |

---

## 免费离线核心 vs. Pro 专业工具

采用零计费双层架构（`AppTier.FREE` / `AppTier.PRO`，`BuildConfig.BILLING_ENABLED = false`），可在**设置**中随时本地切换体验。

| 功能 | 免费离线核心 | Pro 专业工具 |
| :--- | :---: | :---: |
| 不可逆像素脱敏（**模糊**、**马赛克**、**黑条遮盖**、**加密噪点**）、撤销/重做、原图对比、无水印 JPEG/PNG/WebP 导出 | 是 | 是 |
| 本地**自动人脸识别**与可交互开关遮罩标签 | 是 | 是 |
| 一键**彻底抹除** EXIF/GPS/XMP/IPTC/MakerNote/缩略图 + **清理前后对比报告** | 是 | 是 |
| 系统分享目标（`清理并转发`）、Room **保险库**预设、审计日志与离线 JSON 备份 | 是 | 是 |
| 自动识别**车牌**、**二维码/条码**与**敏感 PII 文本**（邮箱、电话、Luhn 银行卡、证件号、地址、API 密钥） | — | 是 |
| **批量清理**（单次最多 **50 张照片**） | — | 是 |
| 精细 EXIF 策略预设：**二手交易安全**与**锁定重编码** | — | 是 |
| **本地 MP4 视频遮罩**：逐帧 H.264 重编码、动态人脸/车牌追踪与容器 GPS 清除 | — | 是 |

---

## 双变体架构（`foss` vs `play`）与隐私承诺

- **`foss` (`app/src/foss/`)**：100% 开源（Apache 2.0），**零 `INTERNET` 权限**，采用 Tesseract 5、ZXing 与 AOSP `FaceDetector`，无 GMS 或 Firebase。
- **`play` (`app/src/play/`)**：Google Play 构建使用本地 ML Kit，并支持在 `/tenants/veil-cam/users/{uid}/...` 可选同步预设与汇总计数（绝不上传原图）。

---

## 构建与开源许可

采用 **Apache License 2.0**（[`LICENSE`](../../LICENSE)）。需 **JDK 17** 与 **Android SDK 35**（`./gradlew assembleFossDebug` / `./gradlew testFossDebugUnitTest`）。
