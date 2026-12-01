package io.appfactory.veilcam.platform

import android.graphics.Bitmap
import io.appfactory.veilcam.domain.model.DetectionCategory
import io.appfactory.veilcam.domain.model.RedactionMask
import io.appfactory.veilcam.domain.model.RedactionStyle
import java.util.UUID

data class VisionScanRequest(
    val detectFaces: Boolean = true,
    val detectPlates: Boolean = false,
    val detectPiiAndQr: Boolean = false,
    val defaultStyle: RedactionStyle = RedactionStyle.PIXELATE,
    val defaultIntensity: Int = 68,
)

data class VisionScanResult(val masks: List<RedactionMask>, val engineSummary: String)

/**
 * Dual-flavor on-device vision analyzer.
 * - `foss`: AOSP FaceDetector + Sobel plate detector + ZXing QR/barcodes + Tesseract 5 OCR.
 * - `play`: AOSP FaceDetector + Sobel plate detector + ML Kit Text Recognition & Barcode Scanning.
 */
interface VisionAnalyzer {
    val engineName: String

    suspend fun scan(bitmap: Bitmap, request: VisionScanRequest): VisionScanResult

    fun close()

    companion object {
        fun newMaskId(category: DetectionCategory): String =
            "${category.name.lowercase()}_${UUID.randomUUID().toString().take(8)}"
    }
}
