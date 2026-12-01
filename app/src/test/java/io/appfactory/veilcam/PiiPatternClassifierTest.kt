package io.appfactory.veilcam

import io.appfactory.veilcam.domain.model.DetectionCategory
import io.appfactory.veilcam.domain.model.NormalizedRect
import io.appfactory.veilcam.domain.model.RedactionStyle
import io.appfactory.veilcam.domain.vision.PiiPatternClassifier
import io.appfactory.veilcam.domain.vision.PiiType
import io.appfactory.veilcam.domain.vision.RecognizedTextSpan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PiiPatternClassifierTest {
    @Test
    fun detectsEmailPhoneAddressSsnAndApiToken() {
        val spans =
            listOf(
                span("alex.mercer@example.org", line = 0, top = 0.10f),
                span("(415) 555-0192", line = 1, top = 0.20f),
                span("742 Evergreen St", line = 2, top = 0.30f),
                span("123-45-6789", line = 3, top = 0.40f),
                span("sk_liveToken987654321", line = 4, top = 0.50f),
            )

        val hits = PiiPatternClassifier.detectPii(spans)
        val detectedTypes = hits.map { it.piiType }.toSet()

        assertTrue(PiiType.EMAIL in detectedTypes)
        assertTrue(PiiType.PHONE in detectedTypes)
        assertTrue(PiiType.ADDRESS in detectedTypes)
        assertTrue(PiiType.SSN_ID in detectedTypes)
        assertTrue(PiiType.SECRET_TOKEN in detectedTypes)

        val masks =
            PiiPatternClassifier.toRedactionMasks(
                hits = hits,
                style = RedactionStyle.SOLID_BLACK,
                intensity = 90,
            )
        assertEquals(hits.size, masks.size)
        assertTrue(masks.all { it.category == DetectionCategory.PII_TEXT })
    }

    @Test
    fun validatesPaymentCardWithLuhnChecksumAndRejectsInvalidCard() {
        assertTrue(PiiPatternClassifier.passesLuhnCheck("4242424242424242"))
        assertFalse(PiiPatternClassifier.passesLuhnCheck("4242424242424243"))

        val validHits =
            PiiPatternClassifier.detectPii(
                listOf(span("4242 4242 4242 4242", line = 0, top = 0.25f)),
            )
        val validCards = validHits.filter { it.piiType == PiiType.PAYMENT_CARD }
        assertEquals(1, validCards.size)
        assertEquals("•••• 4242", validCards.first().matchedPreview)

        val invalidHits =
            PiiPatternClassifier.detectPii(
                listOf(span("4242 4242 4242 4243", line = 0, top = 0.25f)),
            )
        assertTrue(invalidHits.none { it.piiType == PiiType.PAYMENT_CARD })
    }

    @Test
    fun detectsOcrLicensePlateCandidatesAndIgnoresNonPlateText() {
        val plateSpan =
            RecognizedTextSpan(
                text = "7XKP-492",
                rect = NormalizedRect(left = 0.25f, top = 0.45f, right = 0.55f, bottom = 0.55f),
                lineIndex = 0,
            )
        val nonPlateSpan =
            RecognizedTextSpan(
                text = "DELIVERY",
                rect = NormalizedRect(left = 0.20f, top = 0.70f, right = 0.50f, bottom = 0.80f),
                lineIndex = 1,
            )
        val badAspectPlate =
            RecognizedTextSpan(
                text = "7XKP-492",
                rect = NormalizedRect(left = 0.10f, top = 0.10f, right = 0.20f, bottom = 0.20f),
                lineIndex = 2,
            )

        val candidates =
            PiiPatternClassifier.detectPlateCandidatesFromOcr(
                listOf(plateSpan, nonPlateSpan, badAspectPlate),
            )
        assertEquals(1, candidates.size)
        assertTrue(candidates.first().left < plateSpan.rect.left)
        assertTrue(candidates.first().right > plateSpan.rect.right)
    }

    private fun span(text: String, line: Int, top: Float): RecognizedTextSpan = RecognizedTextSpan(
        text = text,
        rect = NormalizedRect(left = 0.1f, top = top, right = 0.8f, bottom = top + 0.05f),
        lineIndex = line,
    )
}
