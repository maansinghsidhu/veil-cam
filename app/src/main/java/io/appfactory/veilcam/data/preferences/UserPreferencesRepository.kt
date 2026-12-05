package io.appfactory.veilcam.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.appfactory.veilcam.domain.model.ExportFormat
import io.appfactory.veilcam.domain.model.PrivacyTelemetry
import io.appfactory.veilcam.domain.model.RedactionStyle
import io.appfactory.veilcam.domain.model.ThemeMode
import io.appfactory.veilcam.domain.model.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.File
import java.io.IOException

private val Context.userPrefsDataStore by preferencesDataStore(
    name = "veilcam_prefs",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

private const val MIN_INTENSITY = 1
private const val MAX_INTENSITY = 100
private const val MIN_EXPORT_QUALITY = 50
private const val MAX_EXPORT_QUALITY = 100

private object PrefKeys {
    val THEME_MODE = stringPreferencesKey("theme_mode")
    val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
    val DEFAULT_STYLE = stringPreferencesKey("default_style")
    val DEFAULT_INTENSITY = intPreferencesKey("default_intensity")
    val DEFAULT_FORMAT = stringPreferencesKey("default_format")
    val EXPORT_QUALITY = intPreferencesKey("export_quality")
    val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
    val ACTIVE_PRESET_ID = stringPreferencesKey("active_preset_id")
    val AUTO_SCAN_FACES_ON_LOAD = booleanPreferencesKey("auto_scan_faces_on_load")

    val TOTAL_PHOTOS_SCRUBBED = longPreferencesKey("total_photos_scrubbed")
    val TOTAL_EXIF_TAGS_REMOVED = longPreferencesKey("total_exif_tags_removed")
    val TOTAL_REDACTION_REGIONS = longPreferencesKey("total_redaction_regions")
    val TOTAL_GPS_LEAKS_BLOCKED = longPreferencesKey("total_gps_leaks_blocked")
    val LAST_SCRUB_AT_MS = longPreferencesKey("last_scrub_at_ms")
}

// Exposes the 12 discrete DataStore preference and telemetry operations required by the data contract.
@Suppress("TooManyFunctions")
class UserPreferencesRepository(
    context: Context,
    private val dataStore: DataStore<Preferences> = context.userPrefsDataStore,
) {
    private val safeData: Flow<Preferences> =
        dataStore.data.catch { err ->
            if (err is IOException) emit(emptyPreferences()) else throw err
        }

    val preferences: Flow<UserPreferences> = safeData.map(::mapPreferences)

    val telemetry: Flow<PrivacyTelemetry> = safeData.map(::mapTelemetry)

    suspend fun updateThemeMode(mode: ThemeMode) {
        dataStore.edit { it[PrefKeys.THEME_MODE] = mode.name }
    }

    suspend fun updateDynamicColor(enabled: Boolean) {
        dataStore.edit { it[PrefKeys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun updateDefaultStyle(style: RedactionStyle) {
        dataStore.edit { it[PrefKeys.DEFAULT_STYLE] = style.id }
    }

    suspend fun updateDefaultIntensity(intensity: Int) {
        dataStore.edit {
            it[PrefKeys.DEFAULT_INTENSITY] = intensity.coerceIn(MIN_INTENSITY, MAX_INTENSITY)
        }
    }

    suspend fun updateDefaultFormat(format: ExportFormat) {
        dataStore.edit { it[PrefKeys.DEFAULT_FORMAT] = format.firestoreValue }
    }

    suspend fun updateExportQuality(quality: Int) {
        dataStore.edit {
            it[PrefKeys.EXPORT_QUALITY] = quality.coerceIn(MIN_EXPORT_QUALITY, MAX_EXPORT_QUALITY)
        }
    }

    suspend fun updateHapticsEnabled(enabled: Boolean) {
        dataStore.edit { it[PrefKeys.HAPTICS_ENABLED] = enabled }
    }

    suspend fun updateActivePresetId(presetId: String) {
        val sanitized = presetId.trim()
        if (sanitized.isNotEmpty()) {
            dataStore.edit { it[PrefKeys.ACTIVE_PRESET_ID] = sanitized }
        }
    }

    suspend fun updateAutoScanFacesOnLoad(enabled: Boolean) {
        dataStore.edit { it[PrefKeys.AUTO_SCAN_FACES_ON_LOAD] = enabled }
    }

    suspend fun recordScrubTelemetry(tagsStripped: Int, regionsApplied: Int, gpsBlocked: Boolean, timestampMs: Long) {
        val safeTags = tagsStripped.coerceAtLeast(0).toLong()
        val safeRegions = regionsApplied.coerceAtLeast(0).toLong()
        val gpsIncrement = if (gpsBlocked) 1L else 0L
        val safeTimestamp = timestampMs.coerceAtLeast(0L)

        dataStore.edit { prefs ->
            val currentPhotos = (prefs[PrefKeys.TOTAL_PHOTOS_SCRUBBED] ?: 0L).coerceAtLeast(0L)
            val currentTags = (prefs[PrefKeys.TOTAL_EXIF_TAGS_REMOVED] ?: 0L).coerceAtLeast(0L)
            val currentRegions = (prefs[PrefKeys.TOTAL_REDACTION_REGIONS] ?: 0L).coerceAtLeast(0L)
            val currentGps = (prefs[PrefKeys.TOTAL_GPS_LEAKS_BLOCKED] ?: 0L).coerceAtLeast(0L)
            val previousTimestamp = (prefs[PrefKeys.LAST_SCRUB_AT_MS] ?: 0L).coerceAtLeast(0L)

            prefs[PrefKeys.TOTAL_PHOTOS_SCRUBBED] = currentPhotos + 1L
            prefs[PrefKeys.TOTAL_EXIF_TAGS_REMOVED] = currentTags + safeTags
            prefs[PrefKeys.TOTAL_REDACTION_REGIONS] = currentRegions + safeRegions
            prefs[PrefKeys.TOTAL_GPS_LEAKS_BLOCKED] = currentGps + gpsIncrement
            prefs[PrefKeys.LAST_SCRUB_AT_MS] = maxOf(previousTimestamp, safeTimestamp)
        }
    }

    suspend fun getCurrentTelemetry(): PrivacyTelemetry = mapTelemetry(safeData.first())

    suspend fun restoreTelemetry(telemetry: PrivacyTelemetry) {
        dataStore.edit { prefs ->
            prefs[PrefKeys.TOTAL_PHOTOS_SCRUBBED] = telemetry.totalPhotosScrubbed.coerceAtLeast(0L)
            prefs[PrefKeys.TOTAL_EXIF_TAGS_REMOVED] = telemetry.totalExifTagsRemoved.coerceAtLeast(0L)
            prefs[PrefKeys.TOTAL_REDACTION_REGIONS] = telemetry.totalRedactionRegions.coerceAtLeast(0L)
            prefs[PrefKeys.TOTAL_GPS_LEAKS_BLOCKED] = telemetry.totalGpsLeaksBlocked.coerceAtLeast(0L)
            prefs[PrefKeys.LAST_SCRUB_AT_MS] = telemetry.lastScrubAtMs.coerceAtLeast(0L)
        }
    }

    companion object {
        internal fun createIsolatedDataStore(produceFile: () -> File): DataStore<Preferences> =
            PreferenceDataStoreFactory.create(
                corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                produceFile = produceFile,
            )
    }
}

private fun mapPreferences(prefs: Preferences): UserPreferences {
    val defaults = UserPreferences()
    val themeMode =
        runCatching {
            ThemeMode.valueOf(prefs[PrefKeys.THEME_MODE] ?: defaults.themeMode.name)
        }.getOrDefault(defaults.themeMode)
    val style = RedactionStyle.fromId(prefs[PrefKeys.DEFAULT_STYLE] ?: defaults.defaultStyle.id)
    val format = ExportFormat.fromId(prefs[PrefKeys.DEFAULT_FORMAT] ?: defaults.defaultFormat.firestoreValue)
    val intensity = (prefs[PrefKeys.DEFAULT_INTENSITY] ?: defaults.defaultIntensity)
        .coerceIn(MIN_INTENSITY, MAX_INTENSITY)
    val quality = (prefs[PrefKeys.EXPORT_QUALITY] ?: defaults.exportQuality)
        .coerceIn(MIN_EXPORT_QUALITY, MAX_EXPORT_QUALITY)
    val activePresetId = (prefs[PrefKeys.ACTIVE_PRESET_ID] ?: defaults.activePresetId)
        .ifBlank { defaults.activePresetId }

    return UserPreferences(
        themeMode = themeMode,
        dynamicColor = prefs[PrefKeys.DYNAMIC_COLOR] ?: defaults.dynamicColor,
        defaultStyle = style,
        defaultIntensity = intensity,
        defaultFormat = format,
        exportQuality = quality,
        hapticsEnabled = prefs[PrefKeys.HAPTICS_ENABLED] ?: defaults.hapticsEnabled,
        activePresetId = activePresetId,
        autoScanFacesOnLoad = prefs[PrefKeys.AUTO_SCAN_FACES_ON_LOAD] ?: defaults.autoScanFacesOnLoad,
    )
}

private fun mapTelemetry(prefs: Preferences): PrivacyTelemetry = PrivacyTelemetry(
    totalPhotosScrubbed = (prefs[PrefKeys.TOTAL_PHOTOS_SCRUBBED] ?: 0L).coerceAtLeast(0L),
    totalExifTagsRemoved = (prefs[PrefKeys.TOTAL_EXIF_TAGS_REMOVED] ?: 0L).coerceAtLeast(0L),
    totalRedactionRegions = (prefs[PrefKeys.TOTAL_REDACTION_REGIONS] ?: 0L).coerceAtLeast(0L),
    totalGpsLeaksBlocked = (prefs[PrefKeys.TOTAL_GPS_LEAKS_BLOCKED] ?: 0L).coerceAtLeast(0L),
    lastScrubAtMs = (prefs[PrefKeys.LAST_SCRUB_AT_MS] ?: 0L).coerceAtLeast(0L),
)
