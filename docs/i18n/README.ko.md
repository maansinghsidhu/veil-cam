# VeilCam

**오프라인 사진 및 MP4 동영상 프라이버시 편집 스튜디오 & EXIF/GPS 메타데이터 삭제 도구 — FOSS 빌드 기준 광고 제로, 추적기 제로, 인터넷 권한 제로로 얼굴, 번호판, QR 코드, 민감 정보를 가립니다.**

> **언어:** [English](../../README.md) | [Español](README.es.md) | [Português (Brasil)](README.pt-BR.md) | [Français](README.fr.md) | [Deutsch](README.de.md) | [Italiano](README.it.md) | [日本語](README.ja.md) | **한국어** | [简体中文](README.zh-CN.md) | [हिन्दी](README.hi.md) | [Bahasa Indonesia](README.id.md) | [Türkçe](README.tr.md) | [العربية](README.ar.md)

패키지 ID: `io.appfactory.veilcam` · 버전: `1.0.0` (`10000`) · 최소 SDK: `26` (Android 8.0) · 대상 SDK: `35` (Android 15) · 스택: Kotlin, Jetpack Compose, Material 3, Room, DataStore, Glance, ExifInterface, MediaCodec, ZXing, Tesseract 5

---

## 에디토리얼 암실 디자인 & 네이티브 안드로이드 기능

베일캠(VeilCam)은 **에디토리얼 암실 및 프라이버시 편집 스튜디오**([`docs/DESIGN_IDENTITY.md`](../../docs/DESIGN_IDENTITY.md))로 제작되었습니다. 차콜 암실 작업대(`#0F1115`), 앰버 조준선(`#F59E0B`), 크림슨 마스킹 테이프(`#DC2626`), 인화지 라이트 테마(`#F6F5F1`)를 제공합니다.

| 기능 | 베일캠 구현 |
| :--- | :--- |
| **지우고 전달 공유 대상** | `MainActivity`가 카메라, 갤러리, Signal, WhatsApp의 `ACTION_SEND` / `ACTION_SEND_MULTIPLE`을 직접 처리 |
| **빠른 설정 타일** | `ScrubLatestTileService`로 알림창에서 1탭 **사진 지우기** 실행 |
| **Glance 프라이버시 위젯** | `VeilCamGlanceWidget`이 누적 **GPS 차단**, **EXIF 삭제**, **정리 완료** 수치를 표시 |
| **정적 앱 바로가기** | `shortcuts.xml`로 **사진 지우기**, **일괄 삭제**, **동영상 가리기** 바로 실행 |
| **촉각 암실 작업대** | `DarkroomCanvas`가 스프링 프레임, 원본 확인 돋보기, 햅틱 및 **전후 메타데이터 비교** 제공 |
| **즉시 샘플 체험 랩** | `SampleDarkroomGenerator`가 GPS/EXIF, 얼굴, 번호판, QR, 개인정보 포함 샘플을 2초 만에 생성 |

---

## 무료 오프라인 코어 vs. Pro 스튜디오 도구

무료/Pro 이중 구조(`AppTier.FREE` / `AppTier.PRO`, `BuildConfig.BILLING_ENABLED = false`)를 제공하며 **설정**에서 언제든 로컬로 전환해 테스트할 수 있습니다.

| 기능 | 무료 오프라인 코어 | Pro 스튜디오 도구 |
| :--- | :---: | :---: |
| 되돌릴 수 없는 픽셀 가리기(**흐림**, **모자이크**, **검은 가림**, **노이즈**), 실행 취소/다시 실행, 원본 돋보기, 워터마크 없는 JPEG/PNG/WebP 내보내기 | 예 | 예 |
| 기기 내 **자동 얼굴 인식** 및 탭으로 켜고 끄는 마스크 칩 | 예 | 예 |
| 원탭 **완전 삭제**(EXIF/GPS/XMP/IPTC/MakerNote/썸네일) + **전후 비교 리포트** | 예 | 예 |
| 직접 공유(`지우고 전달`), Room **보관함** 프리셋, 감사 기록 및 오프라인 JSON 백업 | 예 | 예 |
| **자동차 번호판**, **QR/바코드**, **민감 PII 텍스트**(이메일, 전화, Luhn 카드, 신분증, 주소, API 토큰) 자동 감지 | — | 예 |
| **일괄 사진 삭제** (한 번에 최대 **50장**) | — | 예 |
| 세부 EXIF 정책: **중고거래 안전** 및 **완전 재인코딩** | — | 예 |
| **로컬 MP4 동영상 가리기**: 프레임별 얼굴·번호판 추적 및 컨테이너 GPS 삭제 | — | 예 |

---

## 듀얼 플레이버 아키텍처 (`foss` vs `play`) & 프라이버시 보장

- **`foss` (`app/src/foss/`)**: Apache 2.0 100% 오픈소스. **`INTERNET` 권한 제로**, Tesseract 5, ZXing, AOSP `FaceDetector`만 사용하며 GMS/Firebase가 없습니다.
- **`play` (`app/src/play/`)**: Google Play 빌드용으로 ML Kit 및 선택적 프리셋/통계 동기화(`/tenants/veil-cam/users/{uid}/...`, 원본 사진 업로드 없음)를 분리했습니다.

---

## 빌드 및 라이선스

**Apache License 2.0** ([`LICENSE`](../../LICENSE)). **JDK 17** 및 **Android SDK 35** 필요 (`./gradlew assembleFossDebug` / `./gradlew testFossDebugUnitTest`).
