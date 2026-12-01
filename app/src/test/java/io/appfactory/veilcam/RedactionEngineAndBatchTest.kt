package io.appfactory.veilcam

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import androidx.test.core.app.ApplicationProvider
import io.appfactory.veilcam.data.local.DefaultPresets
import io.appfactory.veilcam.domain.model.DetectionCategory
import io.appfactory.veilcam.domain.model.ExifPolicyPreset
import io.appfactory.veilcam.domain.model.ExportFormat
import io.appfactory.veilcam.domain.model.MetadataDiffReport
import io.appfactory.veilcam.domain.model.MetadataRisk
import io.appfactory.veilcam.domain.model.MetadataTagEntry
import io.appfactory.veilcam.domain.model.NormalizedRect
import io.appfactory.veilcam.domain.model.RedactionMask
import io.appfactory.veilcam.domain.model.RedactionStyle
import io.appfactory.veilcam.domain.processing.BatchProgress
import io.appfactory.veilcam.domain.processing.BatchScrubPipeline
import io.appfactory.veilcam.domain.processing.BatchScrubRequest
import io.appfactory.veilcam.domain.processing.ExifScrubberEngine
import io.appfactory.veilcam.domain.processing.ExportPhotoRequest
import io.appfactory.veilcam.domain.processing.RedactionBitmapEngine
import io.appfactory.veilcam.domain.sample.SampleDarkroomGenerator
import io.appfactory.veilcam.platform.PlatformFactory
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RedactionEngineAndBatchTest {
    @Test
    fun defaultPresetsResolveExpectedExifPoliciesByTier() {
        val presets = DefaultPresets.defaultList(1000L).associateBy { it.presetId }

        val social = presets.getValue("preset_social")
        assertEquals(ExifPolicyPreset.FULL_WIPE, social.toExifPolicy(isPro = true))
        assertEquals(ExifPolicyPreset.FULL_WIPE, social.toExifPolicy(isPro = false))

        val marketplace = presets.getValue("preset_marketplace")
        assertEquals(ExifPolicyPreset.MARKETPLACE_SAFE, marketplace.toExifPolicy(isPro = true))
        assertEquals(ExifPolicyPreset.FULL_WIPE, marketplace.toExifPolicy(isPro = false))

        val lockdown = presets.getValue("preset_lockdown")
        assertEquals(ExifPolicyPreset.LOCKDOWN_REENCODE, lockdown.toExifPolicy(isPro = true))
        assertEquals(ExifPolicyPreset.FULL_WIPE, lockdown.toExifPolicy(isPro = false))
    }

    @Test
    fun marketplaceSafeScrubZeroesValidDateTimeAndIgnoresMalformedDate() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val validTarget = createPlainJpeg(context, "marketplace_valid_date.jpg")
        val validReport = buildDateReport(beforeValue = "2026:11:30 14:22:08")

        ExifScrubberEngine.scrubOutputFile(validTarget, validReport, ExifPolicyPreset.MARKETPLACE_SAFE)
        val validExif = ExifInterface(validTarget)
        assertEquals("2026:11:30 00:00:00", validExif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL))

        val invalidTarget = createPlainJpeg(context, "marketplace_bad_date.jpg")
        val invalidReport = buildDateReport(beforeValue = "bad-date")

        ExifScrubberEngine.scrubOutputFile(invalidTarget, invalidReport, ExifPolicyPreset.MARKETPLACE_SAFE)
        val invalidExif = ExifInterface(invalidTarget)
        assertNull(invalidExif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL))
    }

    @Test
    fun exportCleanPhotoWritesRedactedFileWithAllSensitiveExifStripped() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sampleUri = SampleDarkroomGenerator.generateSamplePhotoUri(context)
        val engine = RedactionBitmapEngine(context)
        val activeMask =
            RedactionMask(
                id = "manual_test_1",
                rect = NormalizedRect(0.18f, 0.16f, 0.42f, 0.38f),
                category = DetectionCategory.MANUAL,
                style = RedactionStyle.PIXELATE,
                intensity = 72,
                isEnabled = true,
            )

        val exportResult =
            engine.exportCleanPhoto(
                ExportPhotoRequest(
                    sourceUri = sampleUri,
                    previewBitmap = null,
                    masks = listOf(activeMask),
                    format = ExportFormat.JPEG,
                    quality = 92,
                    policy = ExifPolicyPreset.FULL_WIPE,
                    sourceDiffReport = null,
                    saveToGallery = false,
                    outputBaseName = "veilcam_unit_export",
                ),
            )

        assertTrue(exportResult.isSuccess)
        val exported = exportResult.getOrThrow()
        assertTrue(exported.cachedFile.exists())
        assertTrue(exported.cachedFile.length() > 0L)
        assertEquals(1, exported.masksApplied)

        val postReport = ExifScrubberEngine.inspectFile(exported.cachedFile, ExifPolicyPreset.FULL_WIPE)
        assertFalse(postReport.gpsRemoved)
        assertEquals(0, postReport.strippedCount)
        assertEquals(0, postReport.serialsRemoved)
        assertFalse(postReport.hasXmpRemoved)
    }

    @Test
    fun batchPipelineContinuesPastMissingUriAndReturnsValidOutput() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sampleUri = SampleDarkroomGenerator.generateSamplePhotoUri(context)
        val missingUri = Uri.parse("file:///nonexistent_veilcam_missing.jpg")
        val visionAnalyzer = PlatformFactory.createVisionAnalyzer(context)
        val pipeline = BatchScrubPipeline(RedactionBitmapEngine(context), visionAnalyzer)
        val progressEvents = mutableListOf<BatchProgress>()

        try {
            val summary =
                pipeline.processBatch(
                    BatchScrubRequest(
                        uris = listOf(sampleUri, missingUri),
                        detectFaces = true,
                        detectPlates = false,
                        detectPiiAndQr = false,
                        style = RedactionStyle.PIXELATE,
                        intensity = 68,
                        policy = ExifPolicyPreset.FULL_WIPE,
                        format = ExportFormat.JPEG,
                        quality = 92,
                        saveToGallery = false,
                    ),
                ) { progress ->
                    progressEvents += progress
                }

            assertEquals(2, summary.totalInput)
            assertEquals(1, summary.succeeded)
            assertEquals(1, summary.failed)
            assertEquals(1, summary.outputUris.size)
            assertTrue(summary.outputUris.first().isNotBlank())
            assertTrue(summary.items[0].success)
            assertFalse(summary.items[1].success)
            assertTrue(progressEvents.isNotEmpty())
        } finally {
            visionAnalyzer.close()
        }
    }

    private fun createPlainJpeg(context: Context, fileName: String): File {
        val file = File(context.cacheDir, fileName)
        val bmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        try {
            FileOutputStream(file).use { out ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 90, out)
            }
        } finally {
            bmp.recycle()
        }
        return file
    }

    private fun buildDateReport(beforeValue: String): MetadataDiffReport = MetadataDiffReport(
        entries =
        listOf(
            MetadataTagEntry(
                tag = ExifInterface.TAG_DATETIME_ORIGINAL,
                label = "Capture Timestamp",
                category = "Timestamps",
                risk = MetadataRisk.MEDIUM,
                beforeValue = beforeValue,
                afterValue = beforeValue,
                wasStripped = false,
            ),
        ),
        strippedCount = 0,
        gpsRemoved = false,
        serialsRemoved = 0,
        hasThumbnailRemoved = false,
        hasXmpRemoved = false,
        policyApplied = ExifPolicyPreset.MARKETPLACE_SAFE,
    )
}
