package io.appfactory.veilcam.domain.processing

import io.appfactory.veilcam.domain.model.RedactionStyle
import java.security.SecureRandom
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class PixelBuffer(val pixels: IntArray, val width: Int, val height: Int)

data class PixelBounds(val left: Int, val top: Int, val right: Int, val bottom: Int)

private data class ClampedRegion(val x0: Int, val y0: Int, val w: Int, val h: Int)

/**
 * Pure-Kotlin pixel redaction DSP operating on ARGB_8888 integer arrays.
 * Performs irreversible in-place pixel destruction for Gaussian blur (3-pass separable box),
 * mosaic pixelation, solid blackout, and cryptographic speckle noise.
 */
object PixelBlurAlgorithms {
    private val secureRandom = SecureRandom()

    fun applyStyleToRegion(buffer: PixelBuffer, bounds: PixelBounds, style: RedactionStyle, intensity: Int) {
        val x0 = bounds.left.coerceIn(0, buffer.width)
        val y0 = bounds.top.coerceIn(0, buffer.height)
        val x1 = bounds.right.coerceIn(x0, buffer.width)
        val y1 = bounds.bottom.coerceIn(y0, buffer.height)
        val regionW = x1 - x0
        val regionH = y1 - y0
        if (regionW <= 0 || regionH <= 0) return

        val region = ClampedRegion(x0 = x0, y0 = y0, w = regionW, h = regionH)
        val clampedIntensity = intensity.coerceIn(1, 100)
        when (style) {
            RedactionStyle.SOLID_BLACK -> fillSolidBlack(buffer, region)
            RedactionStyle.PIXELATE -> pixelateRegion(buffer, region, clampedIntensity)
            RedactionStyle.GAUSSIAN_BLUR -> gaussianBlurRegion(buffer, region, clampedIntensity)
            RedactionStyle.NOISE_MASK -> applyNoiseMask(buffer, region, clampedIntensity)
        }
    }

    private fun fillSolidBlack(buffer: PixelBuffer, region: ClampedRegion) {
        val black = 0xFF090A0D.toInt()
        for (row in region.y0 until (region.y0 + region.h)) {
            val rowStart = row * buffer.width + region.x0
            buffer.pixels.fill(black, rowStart, rowStart + region.w)
        }
    }

    private fun pixelateRegion(buffer: PixelBuffer, region: ClampedRegion, intensity: Int) {
        val maxSide = max(region.w, region.h)
        val baseBlock = ((maxSide * (0.04f + (intensity / 100f) * 0.14f))).roundToInt()
        val blockSize = baseBlock.coerceIn(6, max(8, maxSide / 2))

        var by = 0
        while (by < region.h) {
            val bh = min(blockSize, region.h - by)
            var bx = 0
            while (bx < region.w) {
                val bw = min(blockSize, region.w - bx)
                val block = ClampedRegion(region.x0 + bx, region.y0 + by, bw, bh)
                val avg = averageBlockColor(buffer, block)
                fillBlock(buffer, block, avg)
                bx += blockSize
            }
            by += blockSize
        }
    }

    private fun averageBlockColor(buffer: PixelBuffer, block: ClampedRegion): Int {
        var sumR = 0L
        var sumG = 0L
        var sumB = 0L
        val count = block.w * block.h
        for (dy in 0 until block.h) {
            val rowOffset = (block.y0 + dy) * buffer.width + block.x0
            for (dx in 0 until block.w) {
                val argb = buffer.pixels[rowOffset + dx]
                sumR += (argb ushr 16) and 0xFF
                sumG += (argb ushr 8) and 0xFF
                sumB += argb and 0xFF
            }
        }
        val r = (sumR / count).toInt().coerceIn(0, 255)
        val g = (sumG / count).toInt().coerceIn(0, 255)
        val b = (sumB / count).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    private fun fillBlock(buffer: PixelBuffer, block: ClampedRegion, color: Int) {
        for (dy in 0 until block.h) {
            val rowOffset = (block.y0 + dy) * buffer.width + block.x0
            buffer.pixels.fill(color, rowOffset, rowOffset + block.w)
        }
    }

    private fun gaussianBlurRegion(buffer: PixelBuffer, region: ClampedRegion, intensity: Int) {
        val radius = ((min(region.w, region.h) * 0.22f) * (intensity / 100f)).roundToInt().coerceIn(4, 48)
        val sub: IntArray
        val scratch: IntArray
        try {
            sub = IntArray(region.w * region.h)
            scratch = IntArray(region.w * region.h)
        } catch (_: OutOfMemoryError) {
            pixelateRegion(buffer, region, intensity)
            return
        }
        for (row in 0 until region.h) {
            System.arraycopy(buffer.pixels, (region.y0 + row) * buffer.width + region.x0, sub, row * region.w, region.w)
        }
        repeat(3) {
            horizontalBoxBlur(sub, scratch, region.w, region.h, radius)
            verticalBoxBlur(scratch, sub, region.w, region.h, radius)
        }
        for (row in 0 until region.h) {
            System.arraycopy(sub, row * region.w, buffer.pixels, (region.y0 + row) * buffer.width + region.x0, region.w)
        }
    }

    private fun horizontalBoxBlur(src: IntArray, dst: IntArray, w: Int, h: Int, radius: Int) {
        val window = radius * 2 + 1
        for (y in 0 until h) {
            val row = y * w
            var sumR = 0
            var sumG = 0
            var sumB = 0
            for (k in -radius..radius) {
                val p = src[row + k.coerceIn(0, w - 1)]
                sumR += (p ushr 16) and 0xFF
                sumG += (p ushr 8) and 0xFF
                sumB += p and 0xFF
            }
            for (x in 0 until w) {
                dst[row + x] =
                    (0xFF shl 24) or
                    ((sumR / window) shl 16) or
                    ((sumG / window) shl 8) or
                    (sumB / window)
                val outP = src[row + (x - radius).coerceIn(0, w - 1)]
                val inP = src[row + (x + radius + 1).coerceIn(0, w - 1)]
                sumR += ((inP ushr 16) and 0xFF) - ((outP ushr 16) and 0xFF)
                sumG += ((inP ushr 8) and 0xFF) - ((outP ushr 8) and 0xFF)
                sumB += (inP and 0xFF) - (outP and 0xFF)
            }
        }
    }

    private fun verticalBoxBlur(src: IntArray, dst: IntArray, w: Int, h: Int, radius: Int) {
        val window = radius * 2 + 1
        for (x in 0 until w) {
            var sumR = 0
            var sumG = 0
            var sumB = 0
            for (k in -radius..radius) {
                val p = src[k.coerceIn(0, h - 1) * w + x]
                sumR += (p ushr 16) and 0xFF
                sumG += (p ushr 8) and 0xFF
                sumB += p and 0xFF
            }
            for (y in 0 until h) {
                dst[y * w + x] =
                    (0xFF shl 24) or
                    ((sumR / window) shl 16) or
                    ((sumG / window) shl 8) or
                    (sumB / window)
                val outP = src[(y - radius).coerceIn(0, h - 1) * w + x]
                val inP = src[(y + radius + 1).coerceIn(0, h - 1) * w + x]
                sumR += ((inP ushr 16) and 0xFF) - ((outP ushr 16) and 0xFF)
                sumG += ((inP ushr 8) and 0xFF) - ((outP ushr 8) and 0xFF)
                sumB += (inP and 0xFF) - (outP and 0xFF)
            }
        }
    }

    private fun applyNoiseMask(buffer: PixelBuffer, region: ClampedRegion, intensity: Int) {
        val tile = (3 + (intensity / 25)).coerceIn(3, 7)
        var by = 0
        while (by < region.h) {
            val bh = min(tile, region.h - by)
            var bx = 0
            while (bx < region.w) {
                val bw = min(tile, region.w - bx)
                val luma = secureRandom.nextInt(190) + 20
                val tint = secureRandom.nextInt(40) - 20
                val r = (luma + tint).coerceIn(0, 255)
                val g = luma.coerceIn(0, 255)
                val b = (luma - tint).coerceIn(0, 255)
                val color = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                fillBlock(buffer, ClampedRegion(region.x0 + bx, region.y0 + by, bw, bh), color)
                bx += tile
            }
            by += tile
        }
    }
}
