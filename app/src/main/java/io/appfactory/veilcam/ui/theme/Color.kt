package io.appfactory.veilcam.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// Editorial Darkroom & Redaction Studio Palette
val DarkroomObsidian = Color(0xFF0F1115)
val ShutterSlate = Color(0xFF161920)
val LoupeCharcoal = Color(0xFF1E222B)
val AnodizedGraphite = Color(0xFF272D38)
val DarkroomBorder = Color(0xFF2E3440)
val WarmSilverText = Color(0xFFF4F4F0)
val SlateSilverMuted = Color(0xFF9CA3AF)

val SafetyAmber = Color(0xFFF59E0B)
val OnSafetyAmber = Color(0xFF1E1300)
val SafetyAmberContainer = Color(0xFF3B2804)
val OnSafetyAmberContainer = Color(0xFFFDE68A)

val CrimsonTape = Color(0xFFF87171)
val OnCrimsonTape = Color(0xFF450A0A)
val CrimsonContainerDark = Color(0xFF450A0A)
val OnCrimsonContainerDark = Color(0xFFFECACA)

val PhosphorClean = Color(0xFF10B981)
val OnPhosphorClean = Color(0xFF022C22)
val PhosphorContainerDark = Color(0xFF064E3B)
val OnPhosphorContainerDark = Color(0xFFA7F3D0)

// Archival Silver-Paper Light Mode
val SilverPaper = Color(0xFFF6F5F1)
val ContactSheetWhite = Color(0xFFFFFFFF)
val WarmTray = Color(0xFFECEAE3)
val MatBoard = Color(0xFFE2DFD6)
val SilverBorder = Color(0xFFD8D5CC)
val CarbonInk = Color(0xFF111318)
val GraphiteMuted = Color(0xFF4B5563)

val DeepSafelightAmber = Color(0xFF92400E)
val AmberWashLight = Color(0xFFFEF3C7)
val OnAmberWashLight = Color(0xFF78350F)

val CrimsonTapeLight = Color(0xFFB91C1C)
val OnCrimsonTapeLight = Color(0xFFFFFFFF)
val CrimsonContainerLight = Color(0xFFFEE2E2)
val OnCrimsonContainerLight = Color(0xFF7F1D1D)

val ArchivalEmerald = Color(0xFF047857)
val EmeraldContainerLight = Color(0xFFD1FAE5)
val OnEmeraldContainerLight = Color(0xFF064E3B)

val VeilCamDarkColors =
    darkColorScheme(
        primary = SafetyAmber,
        onPrimary = OnSafetyAmber,
        primaryContainer = SafetyAmberContainer,
        onPrimaryContainer = OnSafetyAmberContainer,
        secondary = CrimsonTape,
        onSecondary = OnCrimsonTape,
        secondaryContainer = CrimsonContainerDark,
        onSecondaryContainer = OnCrimsonContainerDark,
        tertiary = PhosphorClean,
        onTertiary = OnPhosphorClean,
        tertiaryContainer = PhosphorContainerDark,
        onTertiaryContainer = OnPhosphorContainerDark,
        background = DarkroomObsidian,
        onBackground = WarmSilverText,
        surface = ShutterSlate,
        onSurface = WarmSilverText,
        surfaceVariant = LoupeCharcoal,
        onSurfaceVariant = SlateSilverMuted,
        surfaceContainerLowest = DarkroomObsidian,
        surfaceContainerLow = ShutterSlate,
        surfaceContainer = LoupeCharcoal,
        surfaceContainerHigh = AnodizedGraphite,
        surfaceContainerHighest = Color(0xFF313846),
        outline = Color(0xFF4B5563),
        outlineVariant = DarkroomBorder,
        error = CrimsonTape,
        onError = OnCrimsonTape,
    )

val VeilCamLightColors =
    lightColorScheme(
        primary = DeepSafelightAmber,
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = AmberWashLight,
        onPrimaryContainer = OnAmberWashLight,
        secondary = CrimsonTapeLight,
        onSecondary = OnCrimsonTapeLight,
        secondaryContainer = CrimsonContainerLight,
        onSecondaryContainer = OnCrimsonContainerLight,
        tertiary = ArchivalEmerald,
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = EmeraldContainerLight,
        onTertiaryContainer = OnEmeraldContainerLight,
        background = SilverPaper,
        onBackground = CarbonInk,
        surface = ContactSheetWhite,
        onSurface = CarbonInk,
        surfaceVariant = WarmTray,
        onSurfaceVariant = GraphiteMuted,
        surfaceContainerLowest = ContactSheetWhite,
        surfaceContainerLow = SilverPaper,
        surfaceContainer = WarmTray,
        surfaceContainerHigh = MatBoard,
        surfaceContainerHighest = Color(0xFFD7D3C8),
        outline = Color(0xFF71717A),
        outlineVariant = SilverBorder,
        error = CrimsonTapeLight,
        onError = OnCrimsonTapeLight,
    )
