# 隐纱相机 — 隐私政策

**最后更新：** 2026-12-03 · **包名：** `io.appfactory.veilcam`

> **语言:** [English](../../PRIVACY_POLICY.md) | [Español](PRIVACY_POLICY.es.md) | [Português (Brasil)](PRIVACY_POLICY.pt-BR.md) | [Français](PRIVACY_POLICY.fr.md) | [Deutsch](PRIVACY_POLICY.de.md) | [Italiano](PRIVACY_POLICY.it.md) | [日本語](PRIVACY_POLICY.ja.md) | [한국어](PRIVACY_POLICY.ko.md) | **简体中文** | [हिन्दी](PRIVACY_POLICY.hi.md) | [Bahasa Indonesia](PRIVACY_POLICY.id.md) | [Türkçe](PRIVACY_POLICY.tr.md) | [العربية](PRIVACY_POLICY.ar.md)

## 1. 本地优先的图像脱敏与 EXIF 擦除
人脸、车牌、敏感 PII 文本与二维码/条码识别，模糊/马赛克/黑条遮盖/加密噪点处理，EXIF/GPS/XMP/IPTC/内嵌缩略图擦除，以及 MP4 视频脱敏均 **100% 在您的设备本地** 运行。您的照片、视频与未脱敏像素永远不会离开手机。

## 2. 零广告、零追踪器
隐纱相机不包含任何 **广告 SDK**、**行为分析工具** 或 **第三方追踪库**。

## 3. 开源离线模式（`foss` 变体）
在 F-Droid、IzzyOnDroid 与 GitHub Releases 发布的开源 `foss` 版本**完全不声明 `INTERNET` 或 `ACCESS_NETWORK_STATE` 权限**。脱敏预设、本地审计账本与 JSON 备份文件仅保存在您的本地设备存储中。

## 4. 可选预设与统计同步（`play` 变体）
Google 登录完全可选。如果您在 Google Play 版本中选择登录，仅您的脱敏预设与汇总统计计数会同步至隔离的云端空间（`/tenants/veil-cam/users/{uid}/...`）。原始照片、视频与任何 PII 数据绝不会上传。

## 5. 本地存储控制与数据可携性
您始终对自己的数据拥有完全控制权：
- 直接在**审计保险库**中以 JSON 格式导出或导入预设与清理账本。
- 一键删除单条记录或清空全部清理历史。
- 随时在**设置**中退出登录或在免费版与 Pro 预览版之间切换。
