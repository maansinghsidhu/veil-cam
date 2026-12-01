# Design Identity — VeilCam

- **Archetype**: **Editorial Darkroom & Redaction Studio** — a forensic safelight photography bench paired with precision cryptographic redaction tools. Dark-first by nature (analog film contact sheet & optical loupe framing), with an archival silver-halide paper light mode.
- **Brand Mood**: surgical, calm, zero-noise, reassuringly incorruptible. No generic AI purple gradients or glossy glassmorphism — every surface feels like anodized aluminum, matte photo tray, safety-amber safelight, and tactile crimson redaction tape.

## 1. Color System (Light & Dark Tokens)
Material You dynamic color is **opt-in** (disabled by default in Settings) so VeilCam's editorial darkroom identity stays unmistakable on first launch. Semantic threat/clean badges (Crimson Leak, Safety Amber, Phosphor Clean) remain fixed regardless of dynamic color.

| Role | Dark Mode (Editorial Darkroom) | Light Mode (Archival Silver Paper) |
| --- | --- | --- |
| Background (`background`) | `#0F1115` Obsidian Charcoal | `#F6F5F1` Archival Silver Paper |
| Primary Surface (`surface`) | `#161920` Shutter Slate | `#FFFFFF` Contact Sheet White |
| Container (`surfaceContainer`) | `#1E222B` Loupe Charcoal | `#ECEAE3` Warm Tray |
| Elevated Container (`surfaceContainerHigh`) | `#272D38` Anodized Graphite | `#E2DFD6` Mat Board |
| Primary Accent (`primary`) | `#F59E0B` Safety Amber (`onPrimary`: `#1E1300`) | `#B45309` Deep Safelight Amber (`onPrimary`: `#FFFFFF`) |
| Primary Container | `#3B2804` (`onPrimaryContainer`: `#FDE68A`) | `#FEF3C7` (`onPrimaryContainer`: `#78350F`) |
| Secondary / Redaction (`secondary`) | `#DC2626` Crimson Redaction Tape (`onSecondary`: `#FFFFFF`) | `#DC2626` Crimson Redaction Tape (`onSecondary`: `#FFFFFF`) |
| Secondary Container | `#450A0A` (`onSecondaryContainer`: `#FECACA`) | `#FEE2E2` (`onSecondaryContainer`: `#7F1D1D`) |
| Tertiary / Verified Clean (`tertiary`) | `#10B981` Phosphor Clean (`onTertiary`: `#022C22`) | `#047857` Archival Emerald (`onTertiary`: `#FFFFFF`) |
| Text Primary (`onSurface`) | `#F4F4F0` Warm Silver | `#111318` Carbon Ink |
| Text Muted (`onSurfaceVariant`) | `#9CA3AF` Slate Silver | `#4B5563` Graphite |
| Hairline Border (`outlineVariant`) | `#2E3440` | `#D8D5CC` |

## 2. Typography Pairing (Bundled SIL OFL, Zero Runtime Downloads)
- **Display & Studio Headers**: **Space Grotesk** (`Regular`, `Medium`, `Bold`) — geometric architectural authority with subtle darkroom stencil poise (`displayLarge`, `headlineMedium`, `titleLarge`).
- **UI Body & Controls**: **Instrument Sans** (`Regular`, `Medium`, `SemiBold`, `Bold`) — crisp technical legibility at small pill sizes (`bodyLarge`, `bodyMedium`, `labelLarge`).
- **EXIF Telemetry, GPS Coordinates & Counters**: **JetBrains Mono** (`Regular`, `Medium`) with `fontFeatureSettings = "tnum"` — strict tabular alignment for EXIF keys/values, pixel dimensions, timer progress, and diff counts.

## 3. Signature Micro-Interactions & Haptics
- **Spring-Snapped Redaction Reticles**: Detected and manual masks animate corner crosshair brackets into place via `spring(dampingRatio = 0.68f, stiffness = 420f)` and glow safety-amber while selected or crimson-striped while armed.
- **Shutter-Detent Haptics**:
  - `HapticFeedbackType.TextHandleMove` when toggling an individual face/plate/PII mask or switching redaction styles (`Blur`, `Pixel`, `Blackout`, `Noise`).
  - `HapticFeedbackType.LongPress` when drawing a manual mask box or holding the **"Peek Original"** loupe button.
  - Crisp feedback pulse on **EXIF Wipe / Export Complete** alongside an animated Before -> After leak counter transition (`AnimatedContent`).
- **Hold-to-Peek Loupe**: Holding the Loupe button smoothly cross-fades masks away so users verify every redacted face/plate/PII detail before exporting.

## 4. Native Android Superpowers
1. **Direct Android Share Target (`ACTION_SEND` / `ACTION_SEND_MULTIPLE`)**: "Clean & Forward" interceptor from Camera, Gallery, Signal, or WhatsApp directly into the Studio or 50-photo Batch Scrubber.
2. **Quick Settings Tile (`ScrubLatestTileService`)**: 1-tap system shade tile launching VeilCam directly into instant photo scrub / picker flow with zero broad storage permissions.
3. **Jetpack Glance Home Screen Widget (`VeilCamGlanceWidget`)**: Darkroom telemetry widget displaying cumulative **GPS Leaks Blocked**, **EXIF Tags Stripped**, and **Photos Scrubbed** with 1-tap `Scrub Photo` & `Batch` actions.
4. **Static App Shortcuts (`shortcuts.xml`)**: `Scrub Photo`, `Batch Scrub`, and `Video Veil`.

## 5. Adaptive Layout, Accessibility & Zero-Login-Wall Guarantee
- **Edge-to-Edge**: `enableEdgeToEdge()` with strict `WindowInsets` (`safeDrawing` / `navigationBars` / `ime`) handling so zero controls clip under status or gesture bars.
- **Instant Value**: Opens directly onto the Darkroom Workbench with **Pick Photo**, **Take Photo**, and a 1-tap **Sample Photo Lab** (synthetic photo containing realistic embedded EXIF GPS + camera serial + detectable face/plate/QR/PII regions) so anyone can test every flow offline in 2 seconds with zero sign-up wall.
- **Adaptive Chrome**: Bottom Navigation Bar on compact widths (`< 600dp`), Navigation Rail on medium/expanded tablet & landscape widths (`>= 600dp`).
- **Accessibility**: `>= 48dp` interactive targets, descriptive `contentDescription` on every icon and canvas mask action (plus accessible list-chip toggle controls for every detected region so TalkBack/Switch Access users never rely exclusively on touch-dragging on the image!), `>= 4.5:1` contrast, and font scaling support up to `1.5x`.
