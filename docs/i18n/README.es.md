# VeilCam

**Estudio de redacción de privacidad para fotos y videos MP4 sin conexión y limpiador de metadatos EXIF/GPS — difumina rostros, matrículas, códigos QR y datos PII con cero anuncios, cero rastreadores y cero permisos de internet en compilaciones FOSS.**

> **Idiomas:** [English](../../README.md) | **Español** | [Português (Brasil)](README.pt-BR.md) | [Français](README.fr.md) | [Deutsch](README.de.md) | [Italiano](README.it.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | [简体中文](README.zh-CN.md) | [हिन्दी](README.hi.md) | [Bahasa Indonesia](README.id.md) | [Türkçe](README.tr.md) | [العربية](README.ar.md)

ID de paquete: `io.appfactory.veilcam` · Versión: `1.0.0` (`10000`) · Min SDK: `26` (Android 8.0) · Target SDK: `35` (Android 15) · Stack: Kotlin, Jetpack Compose, Material 3, Room, DataStore, Glance, ExifInterface, MediaCodec, ZXing, Tesseract 5

---

## Diseño de Cuarto Oscuro Editorial y Superpoderes Nativos de Android

VeloCam está diseñado como un **Estudio de Cuarto Oscuro y Redacción** ([`docs/DESIGN_IDENTITY.md`](../../docs/DESIGN_IDENTITY.md)) — un banco carbón obsidiana (`#0F1115`) con retículas ámbar (`#F59E0B`), cinta carmesí (`#DC2626`), insignias limpias (`#10B981`) y un tema claro de papel plata (`#F6F5F1`).

| Capacidad | Implementación en VeloCam |
| :--- | :--- |
| **Destino de Compartir Limpiar y Reenviar** | `MainActivity` maneja `ACTION_SEND` (`image/*`, `video/*`) y `ACTION_SEND_MULTIPLE` (`image/*`) directo desde Cámara, Galería, Signal o WhatsApp |
| **Mosaico de Ajustes Rápidos** | `ScrubLatestTileService` añade un mosaico **Limpiar foto** en 1 toque para elegir y limpiar una foto al instante |
| **Widget Escudo de Privacidad Glance** | `VeilCamGlanceWidget` muestra contadores acumulados de **GPS bloqueado**, **EXIF borrado** y **Limpias** con acciones de 1 toque |
| **Accesos Directos Estáticos** | `shortcuts.xml` ofrece accesos directos para **Limpiar foto**, **Por lotes** y **Velo de video** |
| **Mesa Táctil de Cuarto Oscuro** | `DarkroomCanvas` renderiza retículas con física de resorte, lupa para ver el original, háptica de obturador y comparativa **Antes -> Después** |
| **Laboratorio de Muestra Instantáneo** | `SampleDarkroomGenerator` genera una imagen de prueba con etiquetas EXIF/GPS, rostro, matrícula, QR y PII para verificar todo offline en 2 segundos |

---

## Núcleo Gratis Offline vs. Herramientas Pro Studio

VeloCam usa una arquitectura sin cobros de dos niveles (`AppTier.FREE` / `AppTier.PRO` con `BuildConfig.BILLING_ENABLED = false`). Ambos niveles funcionan 100 % offline y se alternan en **Ajustes**.

| Función | Núcleo Gratis Offline | Pro Studio Tools |
| :--- | :---: | :---: |
| Redacción de píxeles irreversible (**Desenfoque**, **Mosaico**, **Tachado**, **Ruido**), deshacer/rehacer, lupa original, sin marcas de agua, exportación JPEG/PNG/WebP | Sí | Sí |
| Detección automática de **Rostros** en el dispositivo con máscaras interactivas | Sí | Sí |
| **Borrado total** en 1 toque de EXIF/GPS/XMP/IPTC/MakerNote/miniaturas + **Comparativa Antes -> Después** | Sí | Sí |
| Destino de compartir (`Limpiar y reenviar`), preajustes en Room **Bóveda**, historial y respaldo JSON offline | Sí | Sí |
| Detección automática de **Matrículas**, **QR/Códigos de barras** y **Texto PII sensible** (correos, teléfonos, tarjetas Luhn, documentos, direcciones, tokens API) | — | Sí |
| **Limpieza por lotes** desde hoja de compartir o selector (hasta **50 fotos** por pasada) | — | Sí |
| Políticas EXIF granulares: **Seguro para venta** y **Recodificación total** | — | Sí |
| **Velo de Video Local (MP4)**: redacción cuadro a cuadro con seguimiento de rostros y matrículas y borrado de GPS | — | Sí |

---

## Arquitectura Dual (`foss` vs `play`) y Garantía de Privacidad

- **`foss` (`app/src/foss/`)**: 100 % código abierto (Apache 2.0) con **cero permisos `INTERNET`**, Tesseract 5, ZXing y `FaceDetector` AOSP, sin GMS ni Firebase.
- **`play` (`app/src/play/`)**: Compilación Google Play con ML Kit local y sincronización opcional de preajustes/estadísticas en `/tenants/veil-cam/users/{uid}/...` (nunca fotos crudas).

---

## Compilación y Licencia

Licencia **Apache 2.0** ([`LICENSE`](../../LICENSE)). Requiere **JDK 17** y **Android SDK 35** (`./gradlew assembleFossDebug` / `./gradlew testFossDebugUnitTest`).
