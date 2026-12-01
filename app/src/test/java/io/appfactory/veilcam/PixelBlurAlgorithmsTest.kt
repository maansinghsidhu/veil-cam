package io.appfactory.veilcam

import io.appfactory.veilcam.domain.model.RedactionStyle
import io.appfactory.veilcam.domain.processing.PixelBlurAlgorithms
import io.appfactory.veilcam.domain.processing.PixelBounds
import io.appfactory.veilcam.domain.processing.PixelBuffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PixelBlurAlgorithmsTest {
    @Test
    fun solidBlackReplacesInteriorAndPreservesExterior() {
        val bounds = PixelBounds(left = 10, top = 10, right = 30, bottom = 30)
        val buffer = createPatternBuffer(width = 40, height = 40, bounds = bounds, exterior = EXTERIOR_COLOR)

        PixelBlurAlgorithms.applyStyleToRegion(
            buffer = buffer,
            bounds = bounds,
            style = RedactionStyle.SOLID_BLACK,
            intensity = 80,
        )

        assertExteriorIntact(buffer, bounds, EXTERIOR_COLOR)
        for (y in bounds.top until bounds.bottom) {
            for (x in bounds.left until bounds.right) {
                assertEquals(SOLID_BLACK_COLOR, buffer.pixels[y * buffer.width + x])
            }
        }
    }

    @Test
    fun pixelateAveragesBlocksInsideBoundsAndPreservesExterior() {
        val bounds = PixelBounds(left = 8, top = 8, right = 32, bottom = 32)
        val buffer = createPatternBuffer(width = 40, height = 40, bounds = bounds, exterior = EXTERIOR_COLOR)
        val snapshot = buffer.pixels.copyOf()

        PixelBlurAlgorithms.applyStyleToRegion(
            buffer = buffer,
            bounds = bounds,
            style = RedactionStyle.PIXELATE,
            intensity = 70,
        )

        assertExteriorIntact(buffer, bounds, EXTERIOR_COLOR)
        var changedCount = 0
        for (y in bounds.top until bounds.bottom) {
            for (x in bounds.left until bounds.right) {
                if (buffer.pixels[y * buffer.width + x] != snapshot[y * buffer.width + x]) {
                    changedCount++
                }
            }
        }
        assertTrue(changedCount > 0)
        val blockColor = buffer.pixels[bounds.top * buffer.width + bounds.left]
        assertEquals(blockColor, buffer.pixels[(bounds.top + 1) * buffer.width + bounds.left + 1])
    }

    @Test
    fun gaussianBlurModifiesContrastInsideBoundsAndPreservesExterior() {
        val bounds = PixelBounds(left = 8, top = 8, right = 32, bottom = 32)
        val buffer =
            createUniformBuffer(
                width = 40,
                height = 40,
                bounds = bounds,
                exterior = EXTERIOR_COLOR,
                interior = 0xFF000000.toInt(),
            )
        // 10x10 bright block inside dark interior so blur spreads luminance smoothly to neighbors
        for (y in 15 until 25) {
            for (x in 15 until 25) {
                buffer.pixels[y * buffer.width + x] = 0xFFFFFFFF.toInt()
            }
        }
        val snapshot = buffer.pixels.copyOf()

        PixelBlurAlgorithms.applyStyleToRegion(
            buffer = buffer,
            bounds = bounds,
            style = RedactionStyle.GAUSSIAN_BLUR,
            intensity = 85,
        )

        assertExteriorIntact(buffer, bounds, EXTERIOR_COLOR)
        assertNotEquals(snapshot[20 * buffer.width + 20], buffer.pixels[20 * buffer.width + 20])
        assertNotEquals(snapshot[20 * buffer.width + 14], buffer.pixels[20 * buffer.width + 14])
    }

    @Test
    fun noiseMaskRandomizesInteriorAndPreservesExterior() {
        val interiorColor = 0xFF000000.toInt()
        val bounds = PixelBounds(left = 6, top = 6, right = 30, bottom = 30)
        val buffer =
            createUniformBuffer(
                width = 36,
                height = 36,
                bounds = bounds,
                exterior = EXTERIOR_COLOR,
                interior = interiorColor,
            )

        PixelBlurAlgorithms.applyStyleToRegion(
            buffer = buffer,
            bounds = bounds,
            style = RedactionStyle.NOISE_MASK,
            intensity = 65,
        )

        assertExteriorIntact(buffer, bounds, EXTERIOR_COLOR)
        val distinctColors = mutableSetOf<Int>()
        for (y in bounds.top until bounds.bottom) {
            for (x in bounds.left until bounds.right) {
                val pixel = buffer.pixels[y * buffer.width + x]
                assertNotEquals(interiorColor, pixel)
                distinctColors += pixel
            }
        }
        assertTrue(distinctColors.size > 1)
    }

    @Test
    fun outOfBoundsAndEmptyRegionsAreHandledSafely() {
        val bounds = PixelBounds(left = 6, top = 6, right = 18, bottom = 18)
        val buffer = createPatternBuffer(width = 24, height = 24, bounds = bounds, exterior = EXTERIOR_COLOR)
        val original = buffer.pixels.copyOf()

        // Empty and inverted bounds must leave buffer untouched
        PixelBlurAlgorithms.applyStyleToRegion(
            buffer = buffer,
            bounds = PixelBounds(left = 10, top = 10, right = 10, bottom = 20),
            style = RedactionStyle.SOLID_BLACK,
            intensity = 50,
        )
        PixelBlurAlgorithms.applyStyleToRegion(
            buffer = buffer,
            bounds = PixelBounds(left = 18, top = 5, right = 10, bottom = 15),
            style = RedactionStyle.PIXELATE,
            intensity = 50,
        )
        PixelBlurAlgorithms.applyStyleToRegion(
            buffer = buffer,
            bounds = PixelBounds(left = 30, top = 30, right = 50, bottom = 50),
            style = RedactionStyle.GAUSSIAN_BLUR,
            intensity = 50,
        )
        assertTrue(original.contentEquals(buffer.pixels))

        // Partially overflowing bounds clamp cleanly without throwing
        val overflowBounds = PixelBounds(left = -5, top = -5, right = 12, bottom = 12)
        PixelBlurAlgorithms.applyStyleToRegion(
            buffer = buffer,
            bounds = overflowBounds,
            style = RedactionStyle.SOLID_BLACK,
            intensity = 100,
        )
        assertEquals(SOLID_BLACK_COLOR, buffer.pixels[0])
        assertEquals(SOLID_BLACK_COLOR, buffer.pixels[11 * 24 + 11])
        assertEquals(EXTERIOR_COLOR, buffer.pixels[20 * 24 + 20])
    }

    private fun createPatternBuffer(width: Int, height: Int, bounds: PixelBounds, exterior: Int): PixelBuffer {
        val pixels = IntArray(width * height) { idx ->
            val x = idx % width
            val y = idx / width
            if (x in bounds.left until bounds.right && y in bounds.top until bounds.bottom) {
                if ((x + y) % 2 == 0) 0xFFFF0000.toInt() else 0xFF0000FF.toInt()
            } else {
                exterior
            }
        }
        return PixelBuffer(pixels, width, height)
    }

    private fun createUniformBuffer(
        width: Int,
        height: Int,
        bounds: PixelBounds,
        exterior: Int,
        interior: Int,
    ): PixelBuffer {
        val pixels = IntArray(width * height) { idx ->
            val x = idx % width
            val y = idx / width
            if (x in bounds.left until bounds.right && y in bounds.top until bounds.bottom) interior else exterior
        }
        return PixelBuffer(pixels, width, height)
    }

    private fun assertExteriorIntact(buffer: PixelBuffer, bounds: PixelBounds, expected: Int) {
        for (y in 0 until buffer.height) {
            for (x in 0 until buffer.width) {
                val inside = x in bounds.left until bounds.right && y in bounds.top until bounds.bottom
                if (!inside) {
                    assertEquals(
                        "Exterior pixel ($x, $y) was modified",
                        expected,
                        buffer.pixels[y * buffer.width + x],
                    )
                }
            }
        }
    }

    private companion object {
        const val EXTERIOR_COLOR = 0xFF00FF00.toInt()
        const val SOLID_BLACK_COLOR = 0xFF090A0D.toInt()
    }
}
