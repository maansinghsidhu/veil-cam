package io.appfactory.veilcam.domain.model

import androidx.annotation.StringRes
import io.appfactory.veilcam.R
import kotlin.math.max
import kotlin.math.min

enum class RedactionStyle(val id: String, val label: String, val firestoreValue: String) {
    GAUSSIAN_BLUR("gaussian_blur", "Blur", "gaussian_blur"),
    PIXELATE("pixelate", "Mosaic", "pixelate"),
    SOLID_BLACK("solid_black", "Blackout", "solid_black"),
    NOISE_MASK("noise_mask", "Noise", "noise_mask"),
    ;

    @get:StringRes
    val labelRes: Int
        get() =
            when (this) {
                GAUSSIAN_BLUR -> R.string.style_blur
                PIXELATE -> R.string.style_mosaic
                SOLID_BLACK -> R.string.style_blackout
                NOISE_MASK -> R.string.style_noise
            }

    companion object {
        fun fromId(value: String?): RedactionStyle =
            entries.firstOrNull { it.id.equals(value, ignoreCase = true) } ?: PIXELATE
    }
}

enum class DetectionCategory(val label: String, val isProOnly: Boolean) {
    MANUAL("Manual", false),
    FACE("Face", false),
    LICENSE_PLATE("Plate", true),
    PII_TEXT("PII", true),
    QR_CODE("QR / Code", true),
    ;

    @get:StringRes
    val labelRes: Int
        get() =
            when (this) {
                MANUAL -> R.string.category_manual
                FACE -> R.string.category_face
                LICENSE_PLATE -> R.string.category_plate
                PII_TEXT -> R.string.category_pii
                QR_CODE -> R.string.category_qr
            }
}

enum class ExifPolicyPreset(val id: String, val label: String, val description: String, val isProOnly: Boolean) {
    FULL_WIPE(
        id = "full_wipe",
        label = "Full Wipe",
        description = "Strips all GPS coordinates, camera serials, timestamps, XMP packets, and embedded thumbnails.",
        isProOnly = false,
    ),
    MARKETPLACE_SAFE(
        id = "marketplace_safe",
        label = "Marketplace Safe",
        description = "Strips GPS, device serials, owner, XMP & thumbnails while keeping photo date and orientation.",
        isProOnly = true,
    ),
    LOCKDOWN_REENCODE(
        id = "lockdown_reencode",
        label = "Lockdown Re-encode",
        description = "Re-encodes raw pixels into a clean container with zero metadata segments or thumbnails.",
        isProOnly = true,
    ),
    ;

    @get:StringRes
    val labelRes: Int
        get() =
            when (this) {
                FULL_WIPE -> R.string.policy_full_wipe_label
                MARKETPLACE_SAFE -> R.string.policy_marketplace_safe_label
                LOCKDOWN_REENCODE -> R.string.policy_lockdown_label
            }

    @get:StringRes
    val descriptionRes: Int
        get() =
            when (this) {
                FULL_WIPE -> R.string.policy_full_wipe_desc
                MARKETPLACE_SAFE -> R.string.policy_marketplace_safe_desc
                LOCKDOWN_REENCODE -> R.string.policy_lockdown_desc
            }
}

enum class ExportFormat(val extension: String, val mimeType: String, val firestoreValue: String) {
    JPEG("jpg", "image/jpeg", "jpeg"),
    PNG("png", "image/png", "png"),
    WEBP("webp", "image/webp", "webp"),
    ;

    companion object {
        fun fromId(value: String?): ExportFormat = entries.firstOrNull {
            it.firestoreValue.equals(value, ignoreCase = true) ||
                it.name.equals(value, ignoreCase = true)
        } ?: JPEG
    }
}

data class NormalizedRect(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = max(0f, right - left)
    val height: Float get() = max(0f, bottom - top)
    val centerX: Float get() = (left + right) * 0.5f
    val centerY: Float get() = (top + bottom) * 0.5f

    fun clamped(minSize: Float = 0.02f): NormalizedRect {
        val rawL = if (left.isFinite()) left else 0f
        val rawT = if (top.isFinite()) top else 0f
        val rawR = if (right.isFinite()) right else minSize
        val rawB = if (bottom.isFinite()) bottom else minSize
        val l = rawL.coerceIn(0f, 1f - minSize)
        val t = rawT.coerceIn(0f, 1f - minSize)
        val r = max(l + minSize, rawR).coerceIn(l + minSize, 1f)
        val b = max(t + minSize, rawB).coerceIn(t + minSize, 1f)
        return NormalizedRect(l, t, r, b)
    }

    fun expanded(paddingRatio: Float): NormalizedRect {
        val padX = width * paddingRatio
        val padY = height * paddingRatio
        return NormalizedRect(
            left = left - padX,
            top = top - padY,
            right = right + padX,
            bottom = bottom + padY,
        ).clamped()
    }

    fun iou(other: NormalizedRect): Float {
        val iLeft = max(left, other.left)
        val iTop = max(top, other.top)
        val iRight = min(right, other.right)
        val iBottom = min(bottom, other.bottom)
        val interArea = max(0f, iRight - iLeft) * max(0f, iBottom - iTop)
        if (interArea <= 0f) return 0f
        val unionArea = (width * height) + (other.width * other.height) - interArea
        return if (unionArea > 0f) interArea / unionArea else 0f
    }
}

data class RedactionMask(
    val id: String,
    val rect: NormalizedRect,
    val category: DetectionCategory,
    val style: RedactionStyle,
    val intensity: Int = 68,
    val isEnabled: Boolean = true,
    val confidence: Float = 1f,
    val detailLabel: String = "",
)

enum class MetadataRisk(val label: String) {
    CRITICAL("CRITICAL"),
    HIGH("HIGH"),
    MEDIUM("MEDIUM"),
    LOW("INFO"),
    ;

    @get:StringRes
    val labelRes: Int
        get() =
            when (this) {
                CRITICAL -> R.string.risk_critical
                HIGH -> R.string.risk_high
                MEDIUM -> R.string.risk_medium
                LOW -> R.string.risk_low
            }
}

data class MetadataTagEntry(
    val tag: String,
    val label: String,
    val category: String,
    val risk: MetadataRisk,
    val beforeValue: String,
    val afterValue: String,
    val wasStripped: Boolean,
)

data class MetadataDiffReport(
    val entries: List<MetadataTagEntry>,
    val strippedCount: Int,
    val gpsRemoved: Boolean,
    val serialsRemoved: Int,
    val hasThumbnailRemoved: Boolean,
    val hasXmpRemoved: Boolean,
    val policyApplied: ExifPolicyPreset,
) {
    val totalInspectedCount: Int get() = entries.size
}

data class RedactionPreset(
    val presetId: String,
    val name: String,
    val redactionStyle: RedactionStyle,
    val blurRadius: Int,
    val stripExif: Boolean,
    val stripGps: Boolean,
    val stripCameraModel: Boolean,
    val autoDetectFaces: Boolean,
    val autoDetectText: Boolean,
    val autoDetectPlates: Boolean,
    val defaultExportFormat: ExportFormat,
    val exportQuality: Int,
    val createdAtMs: Long,
    val updatedAtMs: Long,
) {
    fun toExifPolicy(isPro: Boolean): ExifPolicyPreset = when {
        isPro &&
            stripExif &&
            stripGps &&
            stripCameraModel &&
            (presetId == "preset_lockdown" || defaultExportFormat == ExportFormat.PNG) ->
            ExifPolicyPreset.LOCKDOWN_REENCODE
        isPro && stripExif && stripGps && !stripCameraModel ->
            ExifPolicyPreset.MARKETPLACE_SAFE
        else -> ExifPolicyPreset.FULL_WIPE
    }
}

data class ScrubAuditRecord(
    val id: Long = 0L,
    val sourceName: String,
    val mediaType: String,
    val exifTagsStripped: Int,
    val gpsLeakBlocked: Boolean,
    val facesMasked: Int,
    val platesMasked: Int,
    val piiMasked: Int,
    val qrMasked: Int,
    val manualMasks: Int,
    val presetUsed: String,
    val timestampMs: Long,
) {
    val totalMasksApplied: Int
        get() = facesMasked + platesMasked + piiMasked + qrMasked + manualMasks
}

data class PrivacyTelemetry(
    val totalPhotosScrubbed: Long = 0L,
    val totalExifTagsRemoved: Long = 0L,
    val totalRedactionRegions: Long = 0L,
    val totalGpsLeaksBlocked: Long = 0L,
    val lastScrubAtMs: Long = 0L,
)

enum class ThemeMode(val label: String) {
    DARK("Darkroom"),
    LIGHT("Silver Paper"),
    SYSTEM("System"),
    ;

    @get:StringRes
    val labelRes: Int
        get() =
            when (this) {
                DARK -> R.string.theme_darkroom
                LIGHT -> R.string.theme_silver_paper
                SYSTEM -> R.string.theme_system
            }
}

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val dynamicColor: Boolean = false,
    val defaultStyle: RedactionStyle = RedactionStyle.PIXELATE,
    val defaultIntensity: Int = 68,
    val defaultFormat: ExportFormat = ExportFormat.JPEG,
    val exportQuality: Int = 92,
    val hapticsEnabled: Boolean = true,
    val activePresetId: String = "preset_social",
    val autoScanFacesOnLoad: Boolean = true,
)

data class BatchItemResult(
    val sourceLabel: String,
    val success: Boolean,
    val outputUriString: String?,
    val tagsStripped: Int,
    val gpsBlocked: Boolean,
    val masksApplied: Int,
    val errorMessage: String? = null,
)

data class BatchScrubSummary(
    val totalInput: Int,
    val succeeded: Int,
    val failed: Int,
    val totalTagsStripped: Int,
    val gpsLeaksBlocked: Int,
    val totalMasksApplied: Int,
    val outputUris: List<String>,
    val items: List<BatchItemResult>,
)
