package io.appfactory.veilcam.domain.vision

import android.graphics.Bitmap
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.NotFoundException
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.Result
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.multi.qrcode.QRCodeMultiReader
import io.appfactory.veilcam.domain.model.NormalizedRect
import kotlin.math.max

data class BarcodeDetectionHit(val formatName: String, val previewValue: String, val rect: NormalizedRect)

/**
 * Pure-Java Apache-2.0 ZXing QR & 1D/2D barcode locator returning normalized bounding boxes.
 * Works identically in both FOSS and Play builds with zero proprietary SDKs.
 */
object ZxingBarcodeLocator {
    fun detect(bitmap: Bitmap): List<BarcodeDetectionHit> {
        if (bitmap.isRecycled || bitmap.width < 16 || bitmap.height < 16) return emptyList()
        val scale = (MAX_SCAN_DIM.toFloat() / max(bitmap.width, bitmap.height)).coerceAtMost(1f)
        val scaled =
            if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    bitmap,
                    (bitmap.width * scale).toInt().coerceAtLeast(16),
                    (bitmap.height * scale).toInt().coerceAtLeast(16),
                    true,
                )
            } else {
                bitmap
            }
        val w = scaled.width
        val h = scaled.height
        val pixels = IntArray(w * h)
        scaled.getPixels(pixels, 0, w, 0, 0, w, h)
        if (scaled !== bitmap) scaled.recycle()

        val source = RGBLuminanceSource(w, h, pixels)
        val hints = mapOf(DecodeHintType.TRY_HARDER to true)
        val hits = mutableListOf<BarcodeDetectionHit>()

        val qrReader = QRCodeMultiReader()
        runCatching {
            val qrResults = qrReader.decodeMultiple(BinaryBitmap(HybridBinarizer(source)), hints)
            qrResults.forEach { result -> toHit(result, w, h)?.let(hits::add) }
        }

        if (hits.isEmpty()) {
            val multiReader = MultiFormatReader().apply { setHints(hints) }
            listOf(source, source.invert()).forEach { src ->
                try {
                    val result = multiReader.decodeWithState(BinaryBitmap(HybridBinarizer(src)))
                    toHit(result, w, h)?.let(hits::add)
                } catch (_: NotFoundException) {
                    // No barcode on this pass
                } finally {
                    multiReader.reset()
                }
            }
        }
        return deduplicate(hits)
    }

    private fun toHit(result: Result, width: Int, height: Int): BarcodeDetectionHit? {
        val validPts = result.resultPoints?.filterNotNull()?.takeIf { it.size >= 2 } ?: return null
        val minX = validPts.minOf { it.x }
        val maxX = validPts.maxOf { it.x }
        val minY = validPts.minOf { it.y }
        val maxY = validPts.maxOf { it.y }
        val spanW = max(16f, maxX - minX)
        val spanH = max(16f, maxY - minY)
        val padX = spanW * 0.16f
        val padY = spanH * 0.16f
        val rect =
            NormalizedRect(
                left = (minX - padX) / width,
                top = (minY - padY) / height,
                right = (maxX + padX) / width,
                bottom = (maxY + padY) / height,
            ).clamped(minSize = 0.04f)
        val text = result.text.orEmpty().trim()
        val preview = if (text.length > 20) "${text.take(16)}…" else text
        return BarcodeDetectionHit(
            formatName = result.barcodeFormat.name,
            previewValue = preview,
            rect = rect,
        )
    }

    private fun deduplicate(hits: List<BarcodeDetectionHit>): List<BarcodeDetectionHit> {
        val out = mutableListOf<BarcodeDetectionHit>()
        for (hit in hits) {
            if (out.none { it.rect.iou(hit.rect) > 0.5f }) {
                out += hit
            }
        }
        return out
    }

    private const val MAX_SCAN_DIM = 1280
}
