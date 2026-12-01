package io.appfactory.veilcam.domain.vision

import io.appfactory.veilcam.domain.model.DetectionCategory
import io.appfactory.veilcam.domain.model.NormalizedRect
import io.appfactory.veilcam.domain.model.RedactionMask
import io.appfactory.veilcam.domain.model.RedactionStyle

data class RecognizedTextSpan(
    val text: String,
    val rect: NormalizedRect,
    val lineIndex: Int,
    val confidence: Float = 0.88f,
)

enum class PiiType(val label: String) {
    EMAIL("Email"),
    PHONE("Phone"),
    PAYMENT_CARD("Card #"),
    SSN_ID("Gov ID"),
    ADDRESS("Address"),
    SECRET_TOKEN("API Token"),
}

data class PiiDetectionHit(
    val piiType: PiiType,
    val matchedPreview: String,
    val rect: NormalizedRect,
    val confidence: Float,
)

/**
 * Pure-Kotlin sensitive PII detector operating over OCR word/line bounding boxes.
 * Validates payment cards via Luhn checksum to avoid flagging harmless prices or dates.
 */
object PiiPatternClassifier {
    private val emailRegex = Regex("""[A-Za-z0-9._%+\-]+@[A-Za-z0-9.\-]+\.[A-Za-z]{2,}""")
    private val phoneRegex = Regex("""(?:\+?\d{1,3}[\s.\-]?)?\(?\d{3}\)?[\s.\-]?\d{3}[\s.\-]?\d{4}""")
    private val cardRegex = Regex("""(?:\d[\s\-]?){13,19}""")
    private val ssnRegex = Regex("""\b\d{3}-\d{2}-\d{4}\b""")
    private val addressRegex =
        Regex(
            "\\b\\d{1,5}\\s+[A-Za-z0-9.\\- ]{2,28}\\s+" +
                "(?:St|Street|Ave|Avenue|Rd|Road|Blvd|Ln|Lane|Dr|Drive|Way|Ct|Court)\\b",
            RegexOption.IGNORE_CASE,
        )
    private val secretTokenRegex =
        Regex("""\b(?:sk_[a-zA-Z0-9]{12,}|AIza[0-9A-Za-z\-_]{16,}|ghp_[0-9A-Za-z]{16,})\b""")
    private val plateTextRegex = Regex("""^[A-Z0-9]{2,4}[-\s]?[A-Z0-9]{2,4}$""")

    fun detectPii(spans: List<RecognizedTextSpan>): List<PiiDetectionHit> {
        if (spans.isEmpty()) return emptyList()
        val hits = mutableListOf<PiiDetectionHit>()
        val lines = spans.groupBy { it.lineIndex }

        for ((_, lineSpans) in lines) {
            val ordered = lineSpans.sortedBy { it.rect.left }
            val fullLine = ordered.joinToString(" ") { it.text }
            val lineUnion = unionRect(ordered.map { it.rect }) ?: continue

            findSpanMatches(ordered, emailRegex, PiiType.EMAIL, hits)
            findSpanMatches(ordered, ssnRegex, PiiType.SSN_ID, hits)
            findSpanMatches(ordered, secretTokenRegex, PiiType.SECRET_TOKEN, hits)

            phoneRegex.findAll(fullLine).forEach { match ->
                val rect = subLineRect(ordered, fullLine, match.range, lineUnion)
                hits += PiiDetectionHit(PiiType.PHONE, maskPreview(match.value), rect, 0.92f)
            }
            cardRegex.findAll(fullLine).forEach { match ->
                val digits = match.value.filter(Char::isDigit)
                if (digits.length in 13..19 && passesLuhnCheck(digits)) {
                    val rect = subLineRect(ordered, fullLine, match.range, lineUnion)
                    hits += PiiDetectionHit(PiiType.PAYMENT_CARD, "•••• ${digits.takeLast(4)}", rect, 0.96f)
                }
            }
            addressRegex.findAll(fullLine).forEach { match ->
                val rect = subLineRect(ordered, fullLine, match.range, lineUnion)
                hits += PiiDetectionHit(PiiType.ADDRESS, "Street Address", rect, 0.87f)
            }
        }
        return deduplicateHits(hits)
    }

    fun detectPlateCandidatesFromOcr(spans: List<RecognizedTextSpan>): List<NormalizedRect> {
        if (spans.isEmpty()) return emptyList()
        val candidates = mutableListOf<NormalizedRect>()
        val lines = spans.groupBy { it.lineIndex }
        for ((_, lineSpans) in lines) {
            val ordered = lineSpans.sortedBy { it.rect.left }
            for (span in ordered) {
                val cleaned = span.text.trim().uppercase()
                if (looksLikePlate(cleaned, span.rect)) {
                    candidates += span.rect.expanded(0.18f)
                }
            }
            if (ordered.size in 2..3) {
                val joined = ordered.joinToString("") { it.text.trim().uppercase() }
                val union = unionRect(ordered.map { it.rect })
                if (union != null && looksLikePlate(joined, union)) {
                    candidates += union.expanded(0.16f)
                }
            }
        }
        return candidates
    }

    fun toRedactionMasks(
        hits: List<PiiDetectionHit>,
        style: RedactionStyle,
        intensity: Int,
        prefix: String = "pii",
    ): List<RedactionMask> = hits.mapIndexed { idx, hit ->
        RedactionMask(
            id = "${prefix}_$idx",
            rect = hit.rect.expanded(0.08f),
            category = DetectionCategory.PII_TEXT,
            style = style,
            intensity = intensity,
            isEnabled = true,
            confidence = hit.confidence,
            detailLabel = "${hit.piiType.label}: ${hit.matchedPreview}",
        )
    }

    fun passesLuhnCheck(digitsOnly: String): Boolean {
        if (digitsOnly.length < 13 || digitsOnly.any { !it.isDigit() }) return false
        var sum = 0
        var doubleIt = false
        for (i in digitsOnly.length - 1 downTo 0) {
            var n = digitsOnly[i] - '0'
            if (doubleIt) {
                n *= 2
                if (n > 9) n -= 9
            }
            sum += n
            doubleIt = !doubleIt
        }
        return sum % 10 == 0
    }

    private fun looksLikePlate(candidate: String, rect: NormalizedRect): Boolean {
        val compact = candidate.replace(" ", "").replace("-", "")
        val hasLetter = compact.any { it in 'A'..'Z' }
        val hasDigit = compact.any { it in '0'..'9' }
        val aspect = rect.width / rect.height.coerceAtLeast(0.002f)
        return compact.length in 5..8 &&
            hasLetter &&
            hasDigit &&
            plateTextRegex.matches(candidate) &&
            aspect in 1.4f..6.2f
    }

    private fun findSpanMatches(
        spans: List<RecognizedTextSpan>,
        regex: Regex,
        type: PiiType,
        out: MutableList<PiiDetectionHit>,
    ) {
        for (span in spans) {
            if (regex.containsMatchIn(span.text)) {
                out +=
                    PiiDetectionHit(
                        piiType = type,
                        matchedPreview = maskPreview(span.text),
                        rect = span.rect,
                        confidence = span.confidence,
                    )
            }
        }
    }

    private fun subLineRect(
        ordered: List<RecognizedTextSpan>,
        fullLine: String,
        matchRange: IntRange,
        fallback: NormalizedRect,
    ): NormalizedRect {
        var cursor = 0
        val matchedRects = mutableListOf<NormalizedRect>()
        for (span in ordered) {
            val start = fullLine.indexOf(span.text, cursor).takeIf { it >= 0 } ?: cursor
            val end = start + span.text.length - 1
            if (end >= matchRange.first && start <= matchRange.last) {
                matchedRects += span.rect
            }
            cursor = end + 2
        }
        return unionRect(matchedRects) ?: fallback
    }

    private fun unionRect(rects: List<NormalizedRect>): NormalizedRect? {
        if (rects.isEmpty()) return null
        return NormalizedRect(
            left = rects.minOf { it.left },
            top = rects.minOf { it.top },
            right = rects.maxOf { it.right },
            bottom = rects.maxOf { it.bottom },
        ).clamped()
    }

    private fun deduplicateHits(hits: List<PiiDetectionHit>): List<PiiDetectionHit> {
        val result = mutableListOf<PiiDetectionHit>()
        for (hit in hits) {
            if (result.none { it.rect.iou(hit.rect) > 0.65f && it.piiType == hit.piiType }) {
                result += hit
            }
        }
        return result
    }

    private fun maskPreview(raw: String): String {
        val trimmed = raw.trim()
        return if (trimmed.length <= 4) {
            "••••"
        } else {
            "${trimmed.take(2)}•••${trimmed.takeLast(2)}"
        }
    }
}
