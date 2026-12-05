package io.appfactory.veilcam

import io.appfactory.veilcam.data.backup.VaultBackupSerializer
import io.appfactory.veilcam.domain.model.ExportFormat
import io.appfactory.veilcam.domain.model.PrivacyTelemetry
import io.appfactory.veilcam.domain.model.RedactionPreset
import io.appfactory.veilcam.domain.model.RedactionStyle
import io.appfactory.veilcam.domain.model.ScrubAuditRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultBackupSerializerTest {
    private val serializer = VaultBackupSerializer()

    @Test
    fun roundTripsPresetsHistoryAndTelemetry() {
        val presets =
            listOf(
                RedactionPreset(
                    presetId = "preset_custom_1",
                    name = "Field Reporter",
                    redactionStyle = RedactionStyle.SOLID_BLACK,
                    blurRadius = 90,
                    stripExif = true,
                    stripGps = true,
                    stripCameraModel = true,
                    autoDetectFaces = true,
                    autoDetectText = true,
                    autoDetectPlates = true,
                    defaultExportFormat = ExportFormat.PNG,
                    exportQuality = 95,
                    createdAtMs = 1_700_000_000_000L,
                    updatedAtMs = 1_700_000_100_000L,
                ),
            )
        val history =
            listOf(
                ScrubAuditRecord(
                    id = 42L,
                    sourceName = "IMG_8841.jpg",
                    mediaType = "PHOTO",
                    exifTagsStripped = 11,
                    gpsLeakBlocked = true,
                    facesMasked = 2,
                    platesMasked = 1,
                    piiMasked = 3,
                    qrMasked = 1,
                    manualMasks = 0,
                    presetUsed = "Full Wipe",
                    timestampMs = 1_700_000_200_000L,
                ),
            )
        val telemetry =
            PrivacyTelemetry(
                totalPhotosScrubbed = 15L,
                totalExifTagsRemoved = 148L,
                totalRedactionRegions = 39L,
                totalGpsLeaksBlocked = 12L,
                lastScrubAtMs = 1_700_000_200_000L,
            )

        val encoded = serializer.encode(presets, history, telemetry, exportedAtMs = 1_700_000_300_000L)
        val decoded = serializer.decode(encoded).getOrThrow()

        assertEquals(1, decoded.schemaVersion)
        assertEquals(1_700_000_300_000L, decoded.exportedAtMs)
        assertEquals(presets, decoded.presets)
        assertEquals(history, decoded.history)
        assertEquals(telemetry, decoded.telemetry)
    }

    @Test
    fun rejectsCorruptedAndBlankJsonWithFailure() {
        assertTrue(serializer.decode("{corrupted json").isFailure)
        assertTrue(serializer.decode("   ").isFailure)
        assertTrue(serializer.decode("[]").isFailure)
    }

    @Test
    fun rejectsOutOfRangeSchemaVersionWithFailure() {
        val zeroSchema = """{"schemaVersion":0,"exportedAtMs":1,"presets":[],"history":[]}"""
        val schemaTwo = """{"schemaVersion":2,"exportedAtMs":1,"presets":[],"history":[]}"""
        val futureSchema = """{"schemaVersion":11,"exportedAtMs":1,"presets":[],"history":[]}"""

        assertTrue(serializer.decode(zeroSchema).isFailure)
        assertTrue(serializer.decode(schemaTwo).isFailure)
        assertTrue(serializer.decode(futureSchema).isFailure)
    }

    @Test
    fun enforcesPerFieldMaxCharacterLengthsOnDecode() {
        val longId = "id_${"a".repeat(250)}"
        val longName = "N".repeat(200)
        val longSource = "S".repeat(250)
        val longMedia = "M".repeat(100)
        val longPresetUsed = "P".repeat(200)
        val json =
            """
            {
              "schemaVersion": 1,
              "exportedAtMs": 1700000000000,
              "presets": [
                {
                  "presetId": "$longId",
                  "name": "$longName"
                }
              ],
              "history": [
                {
                  "id": 1,
                  "sourceName": "$longSource",
                  "mediaType": "$longMedia",
                  "presetUsed": "$longPresetUsed"
                }
              ]
            }
            """.trimIndent()

        val decoded = serializer.decode(json).getOrThrow()
        assertEquals(128, decoded.presets.single().presetId.length)
        assertEquals(80, decoded.presets.single().name.length)
        assertEquals(120, decoded.history.single().sourceName.length)
        assertEquals(32, decoded.history.single().mediaType.length)
        assertEquals(80, decoded.history.single().presetUsed.length)
    }
}
