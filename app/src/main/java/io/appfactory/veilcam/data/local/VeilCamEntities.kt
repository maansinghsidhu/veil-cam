package io.appfactory.veilcam.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import io.appfactory.veilcam.domain.model.ExportFormat
import io.appfactory.veilcam.domain.model.RedactionPreset
import io.appfactory.veilcam.domain.model.RedactionStyle
import io.appfactory.veilcam.domain.model.ScrubAuditRecord

@Entity(tableName = "redaction_presets")
data class RedactionPresetEntity(
    @PrimaryKey val presetId: String,
    val name: String,
    val redactionStyle: String,
    val blurRadius: Int,
    val stripExif: Boolean,
    val stripGps: Boolean,
    val stripCameraModel: Boolean,
    val autoDetectFaces: Boolean,
    val autoDetectText: Boolean,
    val autoDetectPlates: Boolean,
    val defaultExportFormat: String,
    val exportQuality: Int,
    val createdAtMs: Long,
    val updatedAtMs: Long,
) {
    fun toDomain(): RedactionPreset = RedactionPreset(
        presetId = presetId,
        name = name,
        redactionStyle = RedactionStyle.fromId(redactionStyle),
        blurRadius = blurRadius,
        stripExif = stripExif,
        stripGps = stripGps,
        stripCameraModel = stripCameraModel,
        autoDetectFaces = autoDetectFaces,
        autoDetectText = autoDetectText,
        autoDetectPlates = autoDetectPlates,
        defaultExportFormat = ExportFormat.fromId(defaultExportFormat),
        exportQuality = exportQuality,
        createdAtMs = createdAtMs,
        updatedAtMs = updatedAtMs,
    )
}

fun RedactionPreset.toEntity(): RedactionPresetEntity = RedactionPresetEntity(
    presetId = presetId,
    name = name,
    redactionStyle = redactionStyle.id,
    blurRadius = blurRadius,
    stripExif = stripExif,
    stripGps = stripGps,
    stripCameraModel = stripCameraModel,
    autoDetectFaces = autoDetectFaces,
    autoDetectText = autoDetectText,
    autoDetectPlates = autoDetectPlates,
    defaultExportFormat = defaultExportFormat.firestoreValue,
    exportQuality = exportQuality,
    createdAtMs = createdAtMs,
    updatedAtMs = updatedAtMs,
)

@Entity(tableName = "scrub_history")
data class ScrubHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val sourceName: String,
    val mediaType: String,
    val exifTagsStripped: Int,
    val gpsLeakBlocked: Boolean,
    val facesMasked: Int,
    val platesMasked: Int,
    val piiMasked: Int,
    val qrMasked: Int,
    val manualMasks: Int,
    val presetUsed: String,
    val timestampMs: Long,
) {
    fun toDomain(): ScrubAuditRecord = ScrubAuditRecord(
        id = id,
        sourceName = sourceName,
        mediaType = mediaType,
        exifTagsStripped = exifTagsStripped,
        gpsLeakBlocked = gpsLeakBlocked,
        facesMasked = facesMasked,
        platesMasked = platesMasked,
        piiMasked = piiMasked,
        qrMasked = qrMasked,
        manualMasks = manualMasks,
        presetUsed = presetUsed,
        timestampMs = timestampMs,
    )
}

fun ScrubAuditRecord.toEntity(): ScrubHistoryEntity = ScrubHistoryEntity(
    id = id,
    sourceName = sourceName,
    mediaType = mediaType,
    exifTagsStripped = exifTagsStripped,
    gpsLeakBlocked = gpsLeakBlocked,
    facesMasked = facesMasked,
    platesMasked = platesMasked,
    piiMasked = piiMasked,
    qrMasked = qrMasked,
    manualMasks = manualMasks,
    presetUsed = presetUsed,
    timestampMs = timestampMs,
)
