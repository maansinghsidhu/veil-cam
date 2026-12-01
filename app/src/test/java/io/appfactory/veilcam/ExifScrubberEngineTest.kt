package io.appfactory.veilcam

import android.content.Context
import android.graphics.Bitmap
import androidx.exifinterface.media.ExifInterface
import androidx.test.core.app.ApplicationProvider
import io.appfactory.veilcam.domain.model.ExifPolicyPreset
import io.appfactory.veilcam.domain.processing.ExifScrubberEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
class ExifScrubberEngineTest {
    @Test
    fun fullWipeFlagsAllSensitiveTagsAndScrubsOutputClean() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sourceFile = createTaggedJpeg(context, "source_full_wipe.jpg")

        val fullReport = ExifScrubberEngine.inspectFile(sourceFile, ExifPolicyPreset.FULL_WIPE)
        assertTrue(fullReport.gpsRemoved)
        assertTrue(fullReport.serialsRemoved >= 1)
        assertTrue(fullReport.hasXmpRemoved)
        assertTrue(fullReport.strippedCount >= 5)
        assertTrue(fullReport.entries.all { it.wasStripped })

        val outputFile = File(context.cacheDir, "scrubbed_full_wipe.jpg")
        sourceFile.copyTo(outputFile, overwrite = true)

        ExifScrubberEngine.scrubOutputFile(outputFile, fullReport, ExifPolicyPreset.FULL_WIPE)
        val postReport = ExifScrubberEngine.inspectFile(outputFile, ExifPolicyPreset.FULL_WIPE)

        assertEquals(0, postReport.strippedCount)
        assertFalse(postReport.gpsRemoved)
        assertEquals(0, postReport.serialsRemoved)
        assertFalse(postReport.hasXmpRemoved)
        assertTrue(postReport.entries.isEmpty())
    }

    @Test
    fun marketplaceSafeRetainsCaptureDateWhileStrippingGpsAndSerial() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sourceFile = createTaggedJpeg(context, "source_marketplace.jpg")

        val report = ExifScrubberEngine.inspectFile(sourceFile, ExifPolicyPreset.MARKETPLACE_SAFE)
        assertTrue(report.gpsRemoved)
        assertTrue(report.serialsRemoved >= 1)

        val dateEntry = report.entries.firstOrNull { it.tag == ExifInterface.TAG_DATETIME_ORIGINAL }
        assertNotNull(dateEntry)
        assertFalse(dateEntry!!.wasStripped)
        assertEquals("2026:11:30 14:22:08", dateEntry.afterValue)

        val outputFile = File(context.cacheDir, "scrubbed_marketplace.jpg")
        sourceFile.copyTo(outputFile, overwrite = true)
        ExifScrubberEngine.scrubOutputFile(outputFile, report, ExifPolicyPreset.MARKETPLACE_SAFE)

        val postExif = ExifInterface(outputFile)
        assertEquals(null, postExif.latLong)
        assertEquals(null, postExif.getAttribute(ExifInterface.TAG_BODY_SERIAL_NUMBER))
        assertEquals("2026:11:30 00:00:00", postExif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL))
    }

    private fun createTaggedJpeg(context: Context, fileName: String): File {
        val file = File(context.cacheDir, fileName)
        val bmp = Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888)
        FileOutputStream(file).use { out ->
            bmp.compress(Bitmap.CompressFormat.JPEG, 92, out)
        }
        bmp.recycle()

        val exif = ExifInterface(file)
        exif.setLatLong(37.77493, -122.41942)
        exif.setAttribute(ExifInterface.TAG_MAKE, "Google")
        exif.setAttribute(ExifInterface.TAG_MODEL, "Pixel 9 Pro")
        exif.setAttribute(ExifInterface.TAG_BODY_SERIAL_NUMBER, "SN-9482-VCAM-771")
        exif.setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, "2026:11:30 14:22:08")
        exif.setAttribute(
            ExifInterface.TAG_XMP,
            "<x:xmpmeta><dc:creator>VeilCamTest</dc:creator></x:xmpmeta>",
        )
        exif.saveAttributes()
        return file
    }
}
