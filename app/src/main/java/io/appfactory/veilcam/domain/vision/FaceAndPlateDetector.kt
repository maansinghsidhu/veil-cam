package io.appfactory.veilcam.domain.vision

import android.graphics.Bitmap
import android.graphics.PointF
import android.media.FaceDetector
import io.appfactory.veilcam.domain.model.NormalizedRect
import io.appfactory.veilcam.domain.vision.PiiPatternClassifier.detectPlateCandidatesFromOcr
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

private data class FloodGrid(val mask: BooleanArray, val visited: BooleanArray, val w: Int, val h: Int)

private data class RegionBox(val x0: Int, val y0: Int, val maxX: Int, val maxY: Int, val count: Int) {
    val width: Int get() = maxX - x0 + 1
    val height: Int get() = maxY - y0 + 1
}

/**
 * 100% open-source, zero-GMS on-device detector for:
 * 1. Human faces (AOSP android.media.FaceDetector + geometric skin/eye-symmetry ensemble)
 * 2. License plates (OCR pattern match + vertical-edge Sobel stroke density cluster detector)
 */
object FaceAndPlateDetector {
    private const val FACE_SCAN_DIM = 720
    private const val MAX_FACES = 12

    fun detectFaces(bitmap: Bitmap): List<NormalizedRect> {
        if (bitmap.isRecycled || bitmap.width < 16 || bitmap.height < 16) return emptyList()
        val aospFaces = runCatching { detectAospFaces(bitmap) }.getOrDefault(emptyList())
        val fallbackFaces = detectFaceOvalFallback(bitmap)
        return RegionGridSupport.mergeDetections(aospFaces + fallbackFaces, iouThreshold = 0.45f)
    }

    fun detectLicensePlates(bitmap: Bitmap, ocrSpans: List<RecognizedTextSpan>): List<NormalizedRect> {
        if (bitmap.isRecycled || bitmap.width < 24 || bitmap.height < 24) return emptyList()
        val ocrPlates = detectPlateCandidatesFromOcr(ocrSpans)
        val edgePlates = detectPlateEdges(bitmap)
        return RegionGridSupport.mergeDetections(ocrPlates + edgePlates, iouThreshold = 0.4f)
    }

    @Suppress("DEPRECATION")
    private fun detectAospFaces(bitmap: Bitmap): List<NormalizedRect> {
        val scale = (FACE_SCAN_DIM.toFloat() / max(bitmap.width, bitmap.height)).coerceAtMost(1f)
        val rawW = (bitmap.width * scale).toInt().coerceAtLeast(16)
        val evenW = if (rawW % 2 == 0) rawW else rawW - 1
        val targetH = (bitmap.height * scale).toInt().coerceAtLeast(16)

        val scaled = Bitmap.createScaledBitmap(bitmap, evenW, targetH, true)
        val rgb565 =
            if (scaled.config == Bitmap.Config.RGB_565) {
                scaled
            } else {
                scaled.copy(Bitmap.Config.RGB_565, false)
            }
        if (scaled !== bitmap && rgb565 !== scaled) scaled.recycle()

        return try {
            val faces = arrayOfNulls<FaceDetector.Face>(MAX_FACES)
            val detector = FaceDetector(rgb565.width, rgb565.height, MAX_FACES)
            val count = detector.findFaces(rgb565, faces)
            val midpoint = PointF()
            (0 until count).mapNotNull { i ->
                faces[i]?.takeIf { it.confidence() >= 0.35f }?.let { face ->
                    face.getMidPoint(midpoint)
                    val eyes = face.eyesDistance().coerceAtLeast(6f)
                    val halfW = eyes * 1.15f
                    NormalizedRect(
                        left = (midpoint.x - halfW) / rgb565.width,
                        top = (midpoint.y - eyes * 1.15f) / rgb565.height,
                        right = (midpoint.x + halfW) / rgb565.width,
                        bottom = (midpoint.y + eyes * 1.65f) / rgb565.height,
                    ).clamped(minSize = 0.04f)
                }
            }
        } finally {
            if (rgb565 !== bitmap) rgb565.recycle()
        }
    }

    private fun detectFaceOvalFallback(bitmap: Bitmap): List<NormalizedRect> {
        val w = min(180, bitmap.width)
        val h = min(180, bitmap.height)
        val pixels = RegionGridSupport.extractScaledPixels(bitmap, w, h)
        val skinMask =
            BooleanArray(w * h) { idx ->
                val p = pixels[idx]
                RegionGridSupport.isSkinTone((p ushr 16) and 0xFF, (p ushr 8) and 0xFF, p and 0xFF)
            }
        val grid = FloodGrid(skinMask, BooleanArray(w * h), w, h)
        return RegionGridSupport.collectRegions(grid, margin = 2, pad = 0.06f) { box ->
            isFaceRegionValid(pixels, w, h, box)
        }
    }

    private fun isFaceRegionValid(pixels: IntArray, w: Int, h: Int, box: RegionBox): Boolean {
        val bw = box.width
        val bh = box.height
        val aspect = bw.toFloat() / bh.toFloat().coerceAtLeast(1f)
        val fillRatio = box.count.toFloat() / (bw * bh).toFloat()
        val areaValid = box.count in (w * h * 0.008f).toInt()..(w * h * 0.25f).toInt()
        return areaValid && aspect in 0.55f..1.35f && fillRatio > 0.48f && hasEyeDarkContrast(pixels, w, box)
    }

    private fun hasEyeDarkContrast(pixels: IntArray, w: Int, box: RegionBox): Boolean {
        val eyeBandTop = box.y0 + (box.height * 0.22f).toInt()
        val eyeBandBottom = box.y0 + (box.height * 0.52f).toInt()
        val xStart = box.x0 + box.width / 6
        val xEnd = box.x0 + box.width - box.width / 6
        val midX = box.x0 + box.width / 2
        var darkLeft = 0
        var darkRight = 0
        for (y in eyeBandTop..eyeBandBottom) {
            for (x in xStart until xEnd) {
                val isDark = RegionGridSupport.pixelLuma(pixels[y * w + x]) < 120
                if (isDark && x < midX) {
                    darkLeft++
                } else if (isDark) {
                    darkRight++
                }
            }
        }
        return darkLeft >= 2 && darkRight >= 2
    }

    private fun detectPlateEdges(bitmap: Bitmap): List<NormalizedRect> {
        val w = min(180, bitmap.width)
        val h = min(180, bitmap.height)
        val pixels = RegionGridSupport.extractScaledPixels(bitmap, w, h)
        val luma = IntArray(w * h) { RegionGridSupport.pixelLuma(pixels[it]) }
        val edgeMask = buildHorizontalEdgeMask(luma, w, h)
        val grid = FloodGrid(edgeMask, BooleanArray(w * h), w, h)
        return RegionGridSupport.collectRegions(grid, margin = 1, pad = 0.10f) { box ->
            isPlateRegionValid(luma, w, box)
        }
    }

    private fun buildHorizontalEdgeMask(luma: IntArray, w: Int, h: Int): BooleanArray {
        val edgeMask = BooleanArray(w * h)
        for (y in 1 until h - 1) {
            markHorizontalRowEdges(luma, edgeMask, y, w)
        }
        return edgeMask
    }

    private fun markHorizontalRowEdges(luma: IntArray, edgeMask: BooleanArray, y: Int, w: Int) {
        val rowOffset = y * w
        for (x in 1 until w - 1) {
            if (abs(luma[rowOffset + x + 1] - luma[rowOffset + x - 1]) > 52) {
                edgeMask[rowOffset + x] = true
                if (x + 2 < w) edgeMask[rowOffset + x + 1] = true
            }
        }
    }

    private fun isPlateRegionValid(luma: IntArray, w: Int, box: RegionBox): Boolean {
        val bw = box.width
        val bh = box.height
        val aspect = bw.toFloat() / bh.toFloat().coerceAtLeast(1f)
        val fill = box.count.toFloat() / (bw * bh).toFloat()
        val geometryOk = bw >= (w * 0.12f) && bh >= 6 && aspect in 2.0f..5.4f && fill in 0.25f..0.78f
        return geometryOk && RegionGridSupport.hasBrightBackplate(luma, w, box)
    }
}

private object RegionGridSupport {
    fun collectRegions(
        grid: FloodGrid,
        margin: Int,
        pad: Float,
        predicate: (RegionBox) -> Boolean,
    ): List<NormalizedRect> {
        val out = mutableListOf<NormalizedRect>()
        for (y in margin until grid.h - margin) {
            for (x in margin until grid.w - margin) {
                val idx = y * grid.w + x
                val unvisited = grid.mask[idx] && !grid.visited[idx]
                val box = if (unvisited) floodRegion(grid, x, y) else null
                if (box != null && predicate(box)) {
                    out += toExpandedNormRect(box, grid.w, grid.h, pad)
                }
            }
        }
        return out
    }

    fun hasBrightBackplate(luma: IntArray, w: Int, box: RegionBox): Boolean {
        var bright = 0
        var total = 0
        for (y in box.y0..box.maxY) {
            for (x in box.x0..box.maxX) {
                total++
                if (luma[y * w + x] > 160) bright++
            }
        }
        return total > 0 && (bright.toFloat() / total) in 0.35f..0.90f
    }

    fun extractScaledPixels(bitmap: Bitmap, w: Int, h: Int): IntArray {
        val small = Bitmap.createScaledBitmap(bitmap, w, h, true)
        val pixels = IntArray(w * h)
        small.getPixels(pixels, 0, w, 0, 0, w, h)
        if (small !== bitmap) small.recycle()
        return pixels
    }

    fun pixelLuma(p: Int): Int =
        (((p ushr 16) and 0xFF) * 299 + ((p ushr 8) and 0xFF) * 587 + (p and 0xFF) * 114) / 1000

    fun isSkinTone(r: Int, g: Int, b: Int): Boolean {
        val maxC = max(r, max(g, b))
        val minC = min(r, min(g, b))
        return r > 85 && g > 40 && b > 20 && (maxC - minC) > 15 && abs(r - g) > 10 && r > g && r > b
    }

    fun mergeDetections(rects: List<NormalizedRect>, iouThreshold: Float): List<NormalizedRect> {
        val kept = mutableListOf<NormalizedRect>()
        for (rect in rects) {
            if (kept.none { it.iou(rect) > iouThreshold }) kept += rect
        }
        return kept
    }

    private fun floodRegion(grid: FloodGrid, startX: Int, startY: Int): RegionBox? {
        val stack = IntArray(grid.w * grid.h)
        var sp = 0
        stack[sp++] = startY * grid.w + startX
        grid.visited[startY * grid.w + startX] = true

        var minX = startX
        var minY = startY
        var maxX = startX
        var maxY = startY
        var count = 0

        while (sp > 0) {
            val cur = stack[--sp]
            val cx = cur % grid.w
            val cy = cur / grid.w
            count++
            minX = min(minX, cx)
            maxX = max(maxX, cx)
            minY = min(minY, cy)
            maxY = max(maxY, cy)
            sp = enqueueNeighbors(grid, stack, sp, cx, cy)
        }
        return if (count >= 12) RegionBox(minX, minY, maxX, maxY, count) else null
    }

    private fun enqueueNeighbors(grid: FloodGrid, stack: IntArray, initialSp: Int, cx: Int, cy: Int): Int {
        var sp = initialSp
        for (ny in max(0, cy - 1)..min(grid.h - 1, cy + 1)) {
            for (nx in max(0, cx - 1)..min(grid.w - 1, cx + 1)) {
                val nIdx = ny * grid.w + nx
                if (grid.mask[nIdx] && !grid.visited[nIdx]) {
                    grid.visited[nIdx] = true
                    stack[sp++] = nIdx
                }
            }
        }
        return sp
    }

    private fun toExpandedNormRect(box: RegionBox, w: Int, h: Int, pad: Float): NormalizedRect = NormalizedRect(
        left = box.x0.toFloat() / w,
        top = box.y0.toFloat() / h,
        right = (box.maxX + 1).toFloat() / w,
        bottom = (box.maxY + 1).toFloat() / h,
    ).expanded(pad)
}
