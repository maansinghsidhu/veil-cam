package io.appfactory.veilcam.platform

import android.content.Context
import android.graphics.Bitmap
import com.googlecode.tesseract.android.TessBaseAPI
import io.appfactory.veilcam.domain.model.DetectionCategory
import io.appfactory.veilcam.domain.model.RedactionMask
import io.appfactory.veilcam.domain.vision.FaceAndPlateDetector
import io.appfactory.veilcam.domain.vision.PiiPatternClassifier
import io.appfactory.veilcam.domain.vision.RecognizedTextSpan
import io.appfactory.veilcam.domain.vision.ZxingBarcodeLocator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/**
 * 100% open-source, zero-GMS offline vision pipeline for F-Droid & GitHub Releases.
 */
class PlatformVisionAnalyzer(private val context: Context) : VisionAnalyzer {
    override val engineName: String = "Open-Source Offline Engine (Tesseract 5 + ZXing + AOSP)"

    private val tessMutex = Mutex()
    private var tessApi: TessBaseAPI? = null
    private var nativeUnavailable: Boolean = false

    override suspend fun scan(bitmap: Bitmap, request: VisionScanRequest): VisionScanResult =
        withContext(Dispatchers.Default) {
            if (bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) {
                return@withContext VisionScanResult(emptyList(), engineName)
            }
            val found = mutableListOf<RedactionMask>()
            if (request.detectFaces) {
                val faces = FaceAndPlateDetector.detectFaces(bitmap)
                faces.forEachIndexed { idx, rect ->
                    found +=
                        RedactionMask(
                            id = VisionAnalyzer.newMaskId(DetectionCategory.FACE),
                            rect = rect,
                            category = DetectionCategory.FACE,
                            style = request.defaultStyle,
                            intensity = request.defaultIntensity,
                            isEnabled = true,
                            confidence = 0.9f,
                            detailLabel = "Face #${idx + 1}",
                        )
                }
            }

            val needOcr = request.detectPlates || request.detectPiiAndQr
            val ocrSpans = if (needOcr) extractOcrSpans(bitmap) else emptyList()

            if (request.detectPlates) {
                val plates = FaceAndPlateDetector.detectLicensePlates(bitmap, ocrSpans)
                plates.forEachIndexed { idx, rect ->
                    found +=
                        RedactionMask(
                            id = VisionAnalyzer.newMaskId(DetectionCategory.LICENSE_PLATE),
                            rect = rect,
                            category = DetectionCategory.LICENSE_PLATE,
                            style = request.defaultStyle,
                            intensity = request.defaultIntensity,
                            isEnabled = true,
                            confidence = 0.85f,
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
                val barcodes = ZxingBarcodeLocator.detect(bitmap)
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

    private suspend fun extractOcrSpans(bitmap: Bitmap): List<RecognizedTextSpan> {
        val api = ensureTesseract() ?: return emptyList()
        return runCatching {
            synchronized(api) {
                api.pageSegMode = TessBaseAPI.PageSegMode.PSM_SPARSE_TEXT
                api.setImage(bitmap)
                collectTesseractWords(api, bitmap.width, bitmap.height)
            }
        }.getOrDefault(emptyList())
    }

    private suspend fun ensureTesseract(): TessBaseAPI? {
        if (isClosed || nativeUnavailable) return null
        tessApi?.let { return it }
        return tessMutex.withLock {
            if (isClosed || nativeUnavailable) return@withLock null
            tessApi?.let { return@withLock it }
            if (nativeUnavailable) return@withLock null
            val createdApi =
                withContext(Dispatchers.IO) {
                    try {
                        val tessDir = File(context.filesDir, "tesseract")
                        val dataDir = File(tessDir, "tessdata").apply { mkdirs() }
                        val trainedFile = File(dataDir, "eng.traineddata")
                        if (!trainedFile.exists() || trainedFile.length() == 0L) {
                            context.assets.open("tessdata/eng.traineddata").use { input ->
                                FileOutputStream(trainedFile).use { output -> input.copyTo(output) }
                            }
                        }
                        TessBaseAPI().apply {
                            if (!init(tessDir.absolutePath, "eng")) {
                                recycle()
                                return@withContext null
                            }
                        }
                    } catch (_: IOException) {
                        null
                    } catch (_: IllegalStateException) {
                        null
                    } catch (_: UnsatisfiedLinkError) {
                        nativeUnavailable = true
                        null
                    } catch (_: NoClassDefFoundError) {
                        nativeUnavailable = true
                        null
                    }
                }
            if (isClosed) {
                if (createdApi != null) {
                    synchronized(createdApi) {
                        runCatching { createdApi.recycle() }
                    }
                }
                return@withLock null
            }
            tessApi = createdApi
            createdApi
        }
    }

    private fun collectTesseractWords(tess: TessBaseAPI, width: Int, height: Int): List<RecognizedTextSpan> {
        val iterator = tess.resultIterator ?: return emptyList()
        val spans = mutableListOf<RecognizedTextSpan>()
        try {
            iterator.begin()
            var lineIdx = 0
            do {
                val word = iterator.getUTF8Text(TessBaseAPI.PageIteratorLevel.RIL_WORD).orEmpty().trim()
                val rect = iterator.getBoundingRect(TessBaseAPI.PageIteratorLevel.RIL_WORD)
                val conf = iterator.confidence(TessBaseAPI.PageIteratorLevel.RIL_WORD) / 100f
                if (word.isNotEmpty() && rect != null && rect.width() > 0 && rect.height() > 0) {
                    spans +=
                        RecognizedTextSpan(
                            text = word,
                            rect =
                            io.appfactory.veilcam.domain.model.NormalizedRect(
                                left = rect.left.toFloat() / width,
                                top = rect.top.toFloat() / height,
                                right = rect.right.toFloat() / width,
                                bottom = rect.bottom.toFloat() / height,
                            ).clamped(),
                            lineIndex = lineIdx,
                            confidence = conf.coerceIn(0f, 1f),
                        )
                }
                if (iterator.isAtFinalElement(
                        TessBaseAPI.PageIteratorLevel.RIL_TEXTLINE,
                        TessBaseAPI.PageIteratorLevel.RIL_WORD,
                    )
                ) {
                    lineIdx++
                }
            } while (iterator.next(TessBaseAPI.PageIteratorLevel.RIL_WORD))
        } finally {
            runCatching { iterator.delete() }
        }
        return spans
    }

    @Volatile
    private var isClosed: Boolean = false

    override fun close() {
        isClosed = true
        val api = tessApi
        tessApi = null
        if (api != null) {
            synchronized(api) {
                runCatching { api.recycle() }
            }
        }
    }
}
