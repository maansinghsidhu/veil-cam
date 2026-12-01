package io.appfactory.veilcam

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import io.appfactory.veilcam.domain.model.ExifPolicyPreset
import io.appfactory.veilcam.domain.processing.RedactionBitmapEngine
import io.appfactory.veilcam.domain.sample.SampleDarkroomGenerator
import io.appfactory.veilcam.domain.vision.FaceAndPlateDetector
import io.appfactory.veilcam.domain.vision.ZxingBarcodeLocator
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SampleDetectionPipelineTest {
    @Test
    fun sampleDarkroomPhotoTriggersExifQrAndFaceDetection() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sampleUri = SampleDarkroomGenerator.generateSamplePhotoUri(context)
        val engine = RedactionBitmapEngine(context)

        val session =
            engine
                .loadPhoto(
                    uri = sampleUri,
                    displayName = "Sample_Street_Receipt.jpg",
                    policy = ExifPolicyPreset.FULL_WIPE,
                ).getOrThrow()

        try {
            assertTrue(session.diffReport.gpsRemoved)
            assertTrue(session.diffReport.serialsRemoved >= 1)
            assertTrue(session.diffReport.hasXmpRemoved)

            val barcodes = ZxingBarcodeLocator.detect(session.bitmap)
            assertTrue(barcodes.isNotEmpty())
            assertTrue(barcodes.any { it.formatName == "QR_CODE" })

            val faces = FaceAndPlateDetector.detectFaces(session.bitmap)
            assertTrue(faces.isNotEmpty())
        } finally {
            session.bitmap.recycle()
        }
    }
}
