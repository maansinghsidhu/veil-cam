# VeilCam

**Estúdio offline de privacidade para fotos e vídeos MP4 e limpador de metadados EXIF/GPS — desfoque rostos, placas, códigos QR e dados PII com zero anúncios, zero rastreadores e zero permissão de internet em compilações FOSS.**

> **Idiomas:** [English](../../README.md) | [Español](README.es.md) | **Português (Brasil)** | [Français](README.fr.md) | [Deutsch](README.de.md) | [Italiano](README.it.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | [简体中文](README.zh-CN.md) | [हिन्दी](README.hi.md) | [Bahasa Indonesia](README.id.md) | [Türkçe](README.tr.md) | [العربية](README.ar.md)

ID do pacote: `io.appfactory.veilcam` · Versão: `1.0.0` (`10000`) · Min SDK: `26` (Android 8.0) · Target SDK: `35` (Android 15) · Stack: Kotlin, Jetpack Compose, Material 3, Room, DataStore, Glance, ExifInterface, MediaCodec, ZXing, Tesseract 5

---

## Design de Câmara Escura Editorial e Recursos Nativos do Android

O VéuCam foi criado como um **Estúdio de Câmara Escura e Ocultação** ([`docs/DESIGN_IDENTITY.md`](../../docs/DESIGN_IDENTITY.md)) — bancada carvão (`#0F1115`) com retículas âmbar (`#F59E0B`), tarja carmesim (`#DC2626`), selos limpos (`#10B981`) e tema claro em papel prata (`#F6F5F1`).

| Capacidade | Implementação no VéuCam |
| :--- | :--- |
| **Alvo de Compartilhamento Limpo** | `MainActivity` trata `ACTION_SEND` (`image/*`, `video/*`) e `ACTION_SEND_MULTIPLE` (`image/*`) direto da Câmera, Galeria, Signal ou WhatsApp |
| **Bloco de Configurações Rápidas** | `ScrubLatestTileService` adiciona o bloco **Limpar foto** com 1 toque para escolher e limpar uma foto imediatamente |
| **Widget Escudo de Privacidade Glance** | `VeilCamGlanceWidget` exibe contadores de **GPS bloqueado**, **EXIF removido** e **Limpas** com ações de 1 toque |
| **Atalhos Estáticos do App** | `shortcuts.xml` oferece atalhos para **Limpar foto**, **Em lote** e **Véu de vídeo** |
| **Bancada Tátil de Câmara Escura** | `DarkroomCanvas` renderiza retículas suaves, lupa para espiar o original, resposta tátil e comparação **Antes -> Depois** |
| **Laboratório de Amostra Instantâneo** | `SampleDarkroomGenerator` cria uma imagem sintética com GPS/EXIF, rosto, placa, QR e PII para testar tudo offline em 2 segundos |

---

## Núcleo Grátis Offline vs. Ferramentas Pro Studio

O VéuCam usa arquitetura sem cobrança em dois níveis (`AppTier.FREE` / `AppTier.PRO` com `BuildConfig.BILLING_ENABLED = false`). Ambos funcionam 100% offline e podem ser alternados nos **Ajustes**.

| Recurso | Núcleo Grátis Offline | Pro Studio Tools |
| :--- | :---: | :---: |
| Ocultação irreversível (**Desfoque**, **Mosaico**, **Tarja preta**, **Ruído**), desfazer/refazer, lupa original, sem marca d'água, exportação JPEG/PNG/WebP | Sim | Sim |
| Detecção automática de **Rostos** no aparelho com máscaras interativas | Sim | Sim |
| **Limpeza total** em 1 toque de EXIF/GPS/XMP/IPTC/MakerNote/miniaturas + **Relatório Antes -> Depois** | Sim | Sim |
| Compartilhamento direto (`Limpar e encaminhar`), predefinições no **Cofre**, histórico e backup JSON offline | Sim | Sim |
| Detecção automática de **Placas**, **QR/Códigos de barras** e **Texto PII sensível** (e-mails, telefones, cartões Luhn, documentos, endereços, tokens) | — | Sim |
| **Limpeza em lote** pelo seletor ou compartilhamento (até **50 fotos** por vez) | — | Sim |
| Políticas EXIF granulares: **Seguro para anúncios** e **Recodificação total** | — | Sim |
| **Véu de Vídeo Local (MP4)**: edição quadro a quadro com rastreamento de rostos e placas e remoção de GPS | — | Sim |

---

## Arquitetura Dual (`foss` vs `play`) e Garantia de Privacidade

- **`foss` (`app/src/foss/`)**: 100% código aberto (Apache 2.0) com **zero permissão `INTERNET`**, Tesseract 5, ZXing e `FaceDetector` AOSP, sem GMS ou Firebase.
- **`play` (`app/src/play/`)**: Compilação Google Play com ML Kit local e sincronização opcional de predefinições/contadores em `/tenants/veil-cam/users/{uid}/...` (nunca fotos brutas).

---

## Compilação e Licença

Licença **Apache 2.0** ([`LICENSE`](../../LICENSE)). Requer **JDK 17** e **Android SDK 35** (`./gradlew assembleFossDebug` / `./gradlew testFossDebugUnitTest`).
