# 베일캠 — 개인정보 처리방침

**최종 업데이트:** 2026-12-03 · **패키지 ID:** `io.appfactory.veilcam`

> **언어:** [English](../../PRIVACY_POLICY.md) | [Español](PRIVACY_POLICY.es.md) | [Português (Brasil)](PRIVACY_POLICY.pt-BR.md) | [Français](PRIVACY_POLICY.fr.md) | [Deutsch](PRIVACY_POLICY.de.md) | [Italiano](PRIVACY_POLICY.it.md) | [日本語](PRIVACY_POLICY.ja.md) | **한국어** | [简体中文](PRIVACY_POLICY.zh-CN.md) | [हिन्दी](PRIVACY_POLICY.hi.md) | [Bahasa Indonesia](PRIVACY_POLICY.id.md) | [Türkçe](PRIVACY_POLICY.tr.md) | [العربية](PRIVACY_POLICY.ar.md)

## 1. 온디바이스 가리기 및 EXIF 삭제 우선
얼굴, 번호판, 개인정보 텍스트, QR/바코드 감지, 흐림/모자이크/검은 가림/노이즈 처리, EXIF/GPS/XMP/IPTC/썸네일 제거, MP4 동영상 가리기는 모두 **100% 기기 내에서** 실행됩니다. 원본 사진, 동영상, 가리지 않은 픽셀은 절대 휴대전화 밖으로 전송되지 않습니다.

## 2. 광고 제로 및 추적기 제로
베일캠에는 **광고 SDK**, **행동 분석**, **서드파티 추적 라이브러리**가 전혀 포함되어 있지 않습니다.

## 3. 오픈소스 오프라인 모드 (`foss` 버전)
F-Droid, IzzyOnDroid, GitHub Releases에 배포되는 오픈소스 `foss` 빌드는 **`INTERNET` 및 `ACCESS_NETWORK_STATE` 권한이 전혀 없습니다**. 가리기 프리셋, 로컬 감사 원장, JSON 백업 파일은 기기 내부 저장소에만 보관됩니다.

## 4. 선택적 프리셋 동기화 (`play` 버전)
Google 로그인은 전적으로 선택 사항입니다. Google Play 버전에서 로그인하더라도 격리된 공간(`/tenants/veil-cam/users/{uid}/...`)에는 프리셋과 집계된 통계 수치만 동기화됩니다. 원본 사진, 동영상, 개인정보는 절대 업로드되지 않습니다.

## 5. 로컬 데이터 제어 및 이동성
사용자는 언제든 자신의 데이터를 완전히 제어할 수 있습니다:
- **감사 보관함**에서 프리셋과 기록을 JSON으로 직접 내보내거나 가져올 수 있습니다.
- 탭 한 번으로 개별 기록 또는 전체 기록을 삭제할 수 있습니다.
- **설정**에서 언제든 로그아웃하거나 무료 / Pro 미리보기를 전환할 수 있습니다.
