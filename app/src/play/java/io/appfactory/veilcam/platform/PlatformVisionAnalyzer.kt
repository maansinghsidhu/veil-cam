package io.appfactory.veilcam.platform

import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import io.appfactory.veilcam.domain.model.DetectionCategory
import io.appfactory.veilcam.domain.model.NormalizedRect
import io.appfactory.veilcam.domain.model.RedactionMask
import io.appfactory.veilcam.domain.vision.BarcodeDetectionHit
import io.appfactory.veilcam.domain.vision.FaceAndPlateDetector
import io.appfactory.veilcam.domain.vision.PiiPatternClassifier
import io.appfactory.veilcam.domain.vision.RecognizedTextSpan
import io.appfactory.veilcam.domain.vision.ZxingBarcodeLocator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

/**
 * Play-flavor bundled on-device vision analyzer using ML Kit Text Recognition & Barcode Scanning
 * plus open-source AOSP FaceDetector, Sobel Plate Detector, and ZXing fallback under Robolectric.
 */
class PlatformVisionAnalyzer(@Suppress("unused") private val context: Context) : VisionAnalyzer {
    override val engineName: String = "Bundled On-Device Vision (ML Kit + ZXing + AOSP)"

    private val isRobolectric: Boolean =
        Build.FINGERPRINT.equals("robolectric", ignoreCase = true)

    private val textRecognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }
    private val barcodeScanner by lazy { BarcodeScanning.getClient() }

    override suspend fun scan(bitmap: Bitmap, request: VisionScanRequest): VisionScanResult =
        withContext(Dispatchers.Default) {
            if (bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) {
                return@withContext VisionScanResult(emptyList(), engineName)
            }
            val found = mutableListOf<RedactionMask>()
            if (request.detectFaces) {
                FaceAndPlateDetector.detectFaces(bitmap).forEachIndexed { idx, rect ->
                    found +=
                        RedactionMask(
                            id = VisionAnalyzer.newMaskId(DetectionCategory.FACE),
                            rect = rect,
                            category = DetectionCategory.FACE,
                            style = request.defaultStyle,
                            intensity = request.defaultIntensity,
                            isEnabled = true,
                            confidence = 0.91f,
                            detailLabel = "Face #${idx + 1}",
                        )
                }
            }

            val needOcr = request.detectPlates || request.detectPiiAndQr
            val ocrSpans =
                if (needOcr && !isRobolectric) {
                    extractMlKitSpans(bitmap)
                } else {
                    emptyList()
                }

            if (request.detectPlates) {
                FaceAndPlateDetector.detectLicensePlates(bitmap, ocrSpans).forEachIndexed { idx, rect ->
                    found +=
                        RedactionMask(
                            id = VisionAnalyzer.newMaskId(DetectionCategory.LICENSE_PLATE),
                            rect = rect,
                            category = DetectionCategory.LICENSE_PLATE,
                            style = request.defaultStyle,
                            intensity = request.defaultIntensity,
                            isEnabled = true,
                            confidence = 0.87f,
                            detailLabel = "Plate #${idx + 1}",
                        )
                }
            }

            if (request.detectPiiAndQr) {
                val piiHits = PiiPatternClassifier.detectPii(ocrSpans)
                found +=
                    PiiPatternClassifier.toRedactionMasks(
                        hits = piiHits,
                        style = request.defaultStyle,
                        intensity = request.defaultIntensity,
                    )
                val barcodes = detectBarcodes(bitmap)
                barcodes.forEach { hit ->
                    found +=
                        RedactionMask(
                            id = VisionAnalyzer.newMaskId(DetectionCategory.QR_CODE),
                            rect = hit.rect,
                            category = DetectionCategory.QR_CODE,
                            style = request.defaultStyle,
                            intensity = request.defaultIntensity,
                            isEnabled = true,
                            confidence = 0.98f,
                            detailLabel = "${hit.formatName}: ${hit.previewValue}",
                        )
                }
            }

            VisionScanResult(masks = found, engineSummary = engineName)
        }

    private suspend fun extractMlKitSpans(bitmap: Bitmap): List<RecognizedTextSpan> {
        val textResult =
            runCatching {
                suspendCancellableCoroutine { cont ->
                    textRecognizer.process(InputImage.fromBitmap(bitmap, 0))
                        .addOnSuccessListener { if (cont.isActive) cont.resume(it) }
                        .addOnFailureListener { if (cont.isActive) cont.resume(null) }
                        .addOnCanceledListener { if (cont.isActive) cont.resume(null) }
                }
            }.getOrNull() ?: return emptyList()

        val w = bitmap.width.toFloat()
        val h = bitmap.height.toFloat()
        val spans = mutableListOf<RecognizedTextSpan>()
        var lineIdx = 0
        for (block in textResult.textBlocks) {
            for (line in block.lines) {
                val elements = line.elements
                if (elements.isEmpty()) {
                    line.boundingBox?.let { box ->
                        spans +=
                            RecognizedTextSpan(
                                text = line.text,
                                rect =
                                NormalizedRect(
                                    box.left / w,
                                    box.top / h,
                                    box.right / w,
                                    box.bottom / h,
                                ).clamped(),
                                lineIndex = lineIdx,
                            )
                    }
                } else {
                    for (el in elements) {
                        val box = el.boundingBox ?: continue
                        spans +=
                            RecognizedTextSpan(
                                text = el.text,
                                rect =
                                NormalizedRect(
                                    box.left / w,
                                    box.top / h,
                                    box.right / w,
                                    box.bottom / h,
                                ).clamped(),
                                lineIndex = lineIdx,
                            )
                    }
                }
                lineIdx++
            }
        }
        return spans
    }

    private suspend fun detectBarcodes(bitmap: Bitmap): List<BarcodeDetectionHit> {
        if (!isRobolectric) {
            val mlHits =
                runCatching {
                    suspendCancellableCoroutine { cont ->
                        barcodeScanner.process(InputImage.fromBitmap(bitmap, 0))
                            .addOnSuccessListener { list ->
                                val w = bitmap.width.toFloat()
                                val h = bitmap.height.toFloat()
                                val mapped =
                                    list.mapNotNull { barcode ->
                                        val box = barcode.boundingBox ?: return@mapNotNull null
                                        val raw = barcode.rawValue.orEmpty().trim()
                                        BarcodeDetectionHit(
                                            formatName = "QR/Barcode",
                                            previewValue = if (raw.length > 18) "${raw.take(15)}…" else raw,
                                            rect =
                                            NormalizedRect(
                                                box.left / w,
                                                box.top / h,
                                                box.right / w,
                                                box.bottom / h,
                                            ).clamped(),
                                        )
                                    }
                                if (cont.isActive) cont.resume(mapped)
                            }
                            .addOnFailureListener { if (cont.isActive) cont.resume(emptyList()) }
                            .addOnCanceledListener { if (cont.isActive) cont.resume(emptyList()) }
                    }
                }.getOrDefault(emptyList())
            if (mlHits.isNotEmpty()) return mlHits
        }
        return ZxingBarcodeLocator.detect(bitmap)
    }

    override fun close() {
        runCatching { textRecognizer.close() }
        runCatching { barcodeScanner.close() }
    }
}
