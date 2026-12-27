package io.appfactory.veilcam.data.backup

import io.appfactory.veilcam.domain.model.ExportFormat
import io.appfactory.veilcam.domain.model.PrivacyTelemetry
import io.appfactory.veilcam.domain.model.RedactionPreset
import io.appfactory.veilcam.domain.model.RedactionStyle
import io.appfactory.veilcam.domain.model.ScrubAuditRecord
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class VeilCamBackupBundle(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val exportedAtMs: Long = 0L,
    val presets: List<PresetBackupDto> = emptyList(),
    val history: List<ScrubRecordBackupDto> = emptyList(),
    val telemetry: TelemetryBackupDto = TelemetryBackupDto(),
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

@Serializable
data class PresetBackupDto(
    val presetId: String,
    val name: String,
    val redactionStyle: String = RedactionStyle.PIXELATE.id,
    val blurRadius: Int = 68,
    val stripExif: Boolean = true,
    val stripGps: Boolean = true,
    val stripCameraModel: Boolean = true,
    val autoDetectFaces: Boolean = true,
    val autoDetectText: Boolean = false,
    val autoDetectPlates: Boolean = false,
    val defaultExportFormat: String = ExportFormat.JPEG.firestoreValue,
    val exportQuality: Int = 92,
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L,
)

@Serializable
data class ScrubRecordBackupDto(
    val id: Long = 0L,
    val sourceName: String = "",
    val mediaType: String = "image/jpeg",
    val exifTagsStripped: Int = 0,
    val gpsLeakBlocked: Boolean = false,
    val facesMasked: Int = 0,
    val platesMasked: Int = 0,
    val piiMasked: Int = 0,
    val qrMasked: Int = 0,
    val manualMasks: Int = 0,
    val presetUsed: String = "",
    val timestampMs: Long = 0L,
)

@Serializable
data class TelemetryBackupDto(
    val totalPhotosScrubbed: Long = 0L,
    val totalExifTagsRemoved: Long = 0L,
    val totalRedactionRegions: Long = 0L,
    val totalGpsLeaksBlocked: Long = 0L,
    val lastScrubAtMs: Long = 0L,
)

data class DecodedBackup(
    val schemaVersion: Int,
    val exportedAtMs: Long,
    val presets: List<RedactionPreset>,
    val history: List<ScrubAuditRecord>,
    val telemetry: PrivacyTelemetry,
)

class VaultBackupSerializer {
    private val json =
        Json {
            prettyPrint = true
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

    fun encode(
        presets: List<RedactionPreset>,
        history: List<ScrubAuditRecord>,
        telemetry: PrivacyTelemetry,
        exportedAtMs: Long = System.currentTimeMillis(),
    ): String {
        val bundle =
            VeilCamBackupBundle(
                schemaVersion = VeilCamBackupBundle.CURRENT_SCHEMA_VERSION,
                exportedAtMs = exportedAtMs.coerceAtLeast(0L),
                presets = presets.take(MAX_PRESETS).map { it.toBackupDto() },
                history = history.take(MAX_HISTORY_RECORDS).map { it.toBackupDto() },
                telemetry = telemetry.toBackupDto(),
            )
        return json.encodeToString(bundle)
    }

    fun decode(rawJson: String): Result<DecodedBackup> = runCatching {
        require(rawJson.isNotBlank()) { "Backup JSON is empty." }
        require(rawJson.length <= MAX_RAW_JSON_CHARS) { "Backup JSON exceeds maximum allowed size." }
        val bundle = json.decodeFromString<VeilCamBackupBundle>(rawJson)
        require(bundle.schemaVersion in MIN_SCHEMA_VERSION..MAX_SCHEMA_VERSION) {
            "Unsupported backup schema version: ${bundle.schemaVersion}"
        }

        val presets =
            bundle.presets
                .asSequence()
                .take(MAX_PRESETS)
                .mapNotNull { it.toDomainOrNull() }
                .toList()

        val history =
            bundle.history
                .asSequence()
                .take(MAX_HISTORY_RECORDS)
                .map { it.toDomain() }
                .toList()

        DecodedBackup(
            schemaVersion = bundle.schemaVersion,
            exportedAtMs = bundle.exportedAtMs.coerceAtLeast(0L),
            presets = presets,
            history = history,
            telemetry = bundle.telemetry.toDomain(),
        )
    }

    private fun RedactionPreset.toBackupDto(): PresetBackupDto = PresetBackupDto(
        presetId = presetId,
        name = name,
        redactionStyle = redactionStyle.id,
        blurRadius = blurRadius.coerceIn(MIN_BLUR_RADIUS, MAX_BLUR_RADIUS),
        stripExif = stripExif,
        stripGps = stripGps,
        stripCameraModel = stripCameraModel,
        autoDetectFaces = autoDetectFaces,
        autoDetectText = autoDetectText,
        autoDetectPlates = autoDetectPlates,
        defaultExportFormat = defaultExportFormat.firestoreValue,
        exportQuality = exportQuality.coerceIn(MIN_EXPORT_QUALITY, MAX_EXPORT_QUALITY),
        createdAtMs = createdAtMs.coerceAtLeast(0L),
        updatedAtMs = updatedAtMs.coerceAtLeast(0L),
    )

    private fun PresetBackupDto.toDomainOrNull(): RedactionPreset? {
        val cleanId = presetId.trim().take(MAX_PRESET_ID_LENGTH)
        if (cleanId.isEmpty()) return null
        return RedactionPreset(
            presetId = cleanId,
            name = name.trim().ifEmpty { DEFAULT_PRESET_NAME }.take(MAX_PRESET_NAME_LENGTH),
            redactionStyle = RedactionStyle.fromId(redactionStyle),
            blurRadius = blurRadius.coerceIn(MIN_BLUR_RADIUS, MAX_BLUR_RADIUS),
            stripExif = stripExif,
            stripGps = stripGps,
            stripCameraModel = stripCameraModel,
            autoDetectFaces = autoDetectFaces,
            autoDetectText = autoDetectText,
            autoDetectPlates = autoDetectPlates,
            defaultExportFormat = ExportFormat.fromId(defaultExportFormat),
            exportQuality = exportQuality.coerceIn(MIN_EXPORT_QUALITY, MAX_EXPORT_QUALITY),
            createdAtMs = createdAtMs.coerceAtLeast(0L),
            updatedAtMs = updatedAtMs.coerceAtLeast(0L),
        )
    }

    private fun ScrubAuditRecord.toBackupDto(): ScrubRecordBackupDto = ScrubRecordBackupDto(
        id = id.coerceAtLeast(0L),
        sourceName = sourceName,
        mediaType = mediaType,
        exifTagsStripped = exifTagsStripped.coerceAtLeast(0),
        gpsLeakBlocked = gpsLeakBlocked,
        facesMasked = facesMasked.coerceAtLeast(0),
        platesMasked = platesMasked.coerceAtLeast(0),
        piiMasked = piiMasked.coerceAtLeast(0),
        qrMasked = qrMasked.coerceAtLeast(0),
        manualMasks = manualMasks.coerceAtLeast(0),
        presetUsed = presetUsed,
        timestampMs = timestampMs.coerceAtLeast(0L),
    )

    private fun ScrubRecordBackupDto.toDomain(): ScrubAuditRecord = ScrubAuditRecord(
        id = id.coerceAtLeast(0L),
        sourceName = sourceName.trim().ifEmpty { DEFAULT_SOURCE_NAME }.take(MAX_SOURCE_NAME_LENGTH),
        mediaType = mediaType.trim().ifEmpty { DEFAULT_MEDIA_TYPE }.take(MAX_MEDIA_TYPE_LENGTH),
        exifTagsStripped = exifTagsStripped.coerceAtLeast(0),
        gpsLeakBlocked = gpsLeakBlocked,
        facesMasked = facesMasked.coerceAtLeast(0),
        platesMasked = platesMasked.coerceAtLeast(0),
        piiMasked = piiMasked.coerceAtLeast(0),
        qrMasked = qrMasked.coerceAtLeast(0),
        manualMasks = manualMasks.coerceAtLeast(0),
        presetUsed = presetUsed.trim().take(MAX_PRESET_NAME_LENGTH),
        timestampMs = timestampMs.coerceAtLeast(0L),
    )

    private fun PrivacyTelemetry.toBackupDto(): TelemetryBackupDto = TelemetryBackupDto(
        totalPhotosScrubbed = totalPhotosScrubbed.coerceAtLeast(0L),
        totalExifTagsRemoved = totalExifTagsRemoved.coerceAtLeast(0L),
        totalRedactionRegions = totalRedactionRegions.coerceAtLeast(0L),
        totalGpsLeaksBlocked = totalGpsLeaksBlocked.coerceAtLeast(0L),
        lastScrubAtMs = lastScrubAtMs.coerceAtLeast(0L),
    )

    private fun TelemetryBackupDto.toDomain(): PrivacyTelemetry = PrivacyTelemetry(
        totalPhotosScrubbed = totalPhotosScrubbed.coerceAtLeast(0L),
        totalExifTagsRemoved = totalExifTagsRemoved.coerceAtLeast(0L),
        totalRedactionRegions = totalRedactionRegions.coerceAtLeast(0L),
        totalGpsLeaksBlocked = totalGpsLeaksBlocked.coerceAtLeast(0L),
        lastScrubAtMs = lastScrubAtMs.coerceAtLeast(0L),
    )

    private companion object {
        const val MIN_SCHEMA_VERSION = 1
        const val MAX_SCHEMA_VERSION = VeilCamBackupBundle.CURRENT_SCHEMA_VERSION
        const val MAX_PRESETS = 200
        const val MAX_HISTORY_RECORDS = 2000
        const val MAX_RAW_JSON_CHARS = 5 * 1024 * 1024
        const val MIN_BLUR_RADIUS = 1
        const val MAX_BLUR_RADIUS = 100
        const val MIN_EXPORT_QUALITY = 50
        const val MAX_EXPORT_QUALITY = 100
        const val DEFAULT_PRESET_NAME = "Imported Preset"
        const val DEFAULT_SOURCE_NAME = "unnamed_media"
        const val DEFAULT_MEDIA_TYPE = "image/jpeg"
        const val MAX_PRESET_ID_LENGTH = 128
        const val MAX_PRESET_NAME_LENGTH = 80
        const val MAX_SOURCE_NAME_LENGTH = 120
        const val MAX_MEDIA_TYPE_LENGTH = 32
    }
}
