# VeloCam — Política de Privacidad

**Última actualización:** 2026-12-03 · **ID de paquete:** `io.appfactory.veilcam`

> **Idiomas:** [English](../../PRIVACY_POLICY.md) | **Español** | [Português (Brasil)](PRIVACY_POLICY.pt-BR.md) | [Français](PRIVACY_POLICY.fr.md) | [Deutsch](PRIVACY_POLICY.de.md) | [Italiano](PRIVACY_POLICY.it.md) | [日本語](PRIVACY_POLICY.ja.md) | [한국어](PRIVACY_POLICY.ko.md) | [简体中文](PRIVACY_POLICY.zh-CN.md) | [हिन्दी](PRIVACY_POLICY.hi.md) | [Bahasa Indonesia](PRIVACY_POLICY.id.md) | [Türkçe](PRIVACY_POLICY.tr.md) | [العربية](PRIVACY_POLICY.ar.md)

## 1. Redacción y Borrado EXIF en el Dispositivo Primero
La detección de rostros, matrículas, texto PII y códigos QR/barras, el desenfoque/mosaico/tachado/ruido, el borrado de metadatos EXIF/GPS/XMP/IPTC/miniaturas y la redacción de video MP4 se ejecutan **100 % en tu dispositivo**. Tus fotos, videos y píxeles sin censura nunca salen de tu teléfono.

## 2. Cero Anuncios y Cero Rastreadores
VeloCam no contiene **ningún SDK publicitario**, **ninguna analítica de comportamiento** ni **ninguna biblioteca de rastreo de terceros**.

## 3. Modo Sin Conexión de Código Abierto (Variante `foss`)
La compilación de código abierto `foss` (distribuida en F-Droid, IzzyOnDroid y GitHub Releases) declara **cero permisos `INTERNET` o `ACCESS_NETWORK_STATE`**. Los preajustes de redacción, el registro local de auditoría y las copias JSON de la Bóveda permanecen exclusivamente en el almacenamiento local.

## 4. Sincronización Opcional de Preajustes y Telemetría (Variante `play`)
El inicio de sesión con Google es estrictamente opcional. Si eliges iniciar sesión en la versión de Google Play, solo tus preajustes de redacción y los contadores agregados de limpieza se sincronizan con tu espacio aislado (`/tenants/veil-cam/users/{uid}/...`). Nunca se suben fotos crudas, videos ni datos PII.

## 5. Control de Almacenamiento Local y Portabilidad de Datos
Mantienes el control total sobre tus datos en todo momento:
- Exporta e importa tus preajustes y registro de limpieza en JSON directamente desde la **Bóveda de Auditoría**.
- Elimina registros individuales o borra todo tu historial en un toque.
- Cierra sesión cuando quieras o cambia entre Gratis y Vista Previa Pro localmente en **Ajustes**.
