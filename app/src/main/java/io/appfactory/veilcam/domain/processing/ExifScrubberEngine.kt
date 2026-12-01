package io.appfactory.veilcam.domain.processing

import androidx.exifinterface.media.ExifInterface
import io.appfactory.veilcam.domain.model.ExifPolicyPreset
import io.appfactory.veilcam.domain.model.MetadataDiffReport
import io.appfactory.veilcam.domain.model.MetadataRisk
import io.appfactory.veilcam.domain.model.MetadataTagEntry
import java.io.File
import java.io.InputStream
import java.util.Locale

private data class TagSpec(val tag: String, val label: String, val category: String, val risk: MetadataRisk)

/**
 * Inspects and strips EXIF, GPS, XMP, IPTC, and embedded thumbnail metadata
 * while generating a transparent Before -> After diff report.
 */
object ExifScrubberEngine {
    private val inspectedSpecs =
        listOf(
            TagSpec(ExifInterface.TAG_GPS_LATITUDE, "GPS Latitude", "Location", MetadataRisk.CRITICAL),
            TagSpec(ExifInterface.TAG_GPS_LONGITUDE, "GPS Longitude", "Location", MetadataRisk.CRITICAL),
            TagSpec(ExifInterface.TAG_GPS_ALTITUDE, "GPS Altitude", "Location", MetadataRisk.CRITICAL),
            TagSpec(ExifInterface.TAG_GPS_TIMESTAMP, "GPS Timestamp", "Location", MetadataRisk.CRITICAL),
            TagSpec(ExifInterface.TAG_GPS_DATESTAMP, "GPS Date", "Location", MetadataRisk.CRITICAL),
            TagSpec(ExifInterface.TAG_GPS_PROCESSING_METHOD, "GPS Method", "Location", MetadataRisk.HIGH),
            TagSpec(ExifInterface.TAG_MAKE, "Camera Make", "Device", MetadataRisk.HIGH),
            TagSpec(ExifInterface.TAG_MODEL, "Camera Model", "Device", MetadataRisk.HIGH),
            TagSpec(ExifInterface.TAG_BODY_SERIAL_NUMBER, "Body Serial #", "Device", MetadataRisk.CRITICAL),
            TagSpec(ExifInterface.TAG_LENS_MAKE, "Lens Make", "Device", MetadataRisk.MEDIUM),
            TagSpec(ExifInterface.TAG_LENS_MODEL, "Lens Model", "Device", MetadataRisk.HIGH),
            TagSpec(ExifInterface.TAG_LENS_SERIAL_NUMBER, "Lens Serial #", "Device", MetadataRisk.CRITICAL),
            TagSpec(ExifInterface.TAG_CAMERA_OWNER_NAME, "Owner Name", "Identity", MetadataRisk.CRITICAL),
            TagSpec(ExifInterface.TAG_ARTIST, "Artist / Creator", "Identity", MetadataRisk.HIGH),
            TagSpec(ExifInterface.TAG_COPYRIGHT, "Copyright", "Identity", MetadataRisk.MEDIUM),
            TagSpec(ExifInterface.TAG_SOFTWARE, "Firmware / Software", "Device", MetadataRisk.MEDIUM),
            TagSpec(ExifInterface.TAG_IMAGE_UNIQUE_ID, "Unique Image ID", "Identity", MetadataRisk.HIGH),
            TagSpec(ExifInterface.TAG_DATETIME_ORIGINAL, "Capture Timestamp", "Timestamps", MetadataRisk.MEDIUM),
            TagSpec(ExifInterface.TAG_DATETIME, "Modify Timestamp", "Timestamps", MetadataRisk.MEDIUM),
            TagSpec(ExifInterface.TAG_DATETIME_DIGITIZED, "Digitized Time", "Timestamps", MetadataRisk.MEDIUM),
            TagSpec(ExifInterface.TAG_OFFSET_TIME_ORIGINAL, "Timezone Offset", "Timestamps", MetadataRisk.HIGH),
            TagSpec(ExifInterface.TAG_USER_COMMENT, "User Comment", "Hidden Notes", MetadataRisk.HIGH),
            TagSpec(ExifInterface.TAG_IMAGE_DESCRIPTION, "Image Description", "Hidden Notes", MetadataRisk.MEDIUM),
            TagSpec(ExifInterface.TAG_MAKER_NOTE, "MakerNote Binary", "Hidden Notes", MetadataRisk.HIGH),
            TagSpec(ExifInterface.TAG_XMP, "Embedded XMP XML", "XMP / IPTC", MetadataRisk.HIGH),
        )

    private val allClearTags =
        listOf(
            ExifInterface.TAG_GPS_LATITUDE,
            ExifInterface.TAG_GPS_LATITUDE_REF,
            ExifInterface.TAG_GPS_LONGITUDE,
            ExifInterface.TAG_GPS_LONGITUDE_REF,
            ExifInterface.TAG_GPS_ALTITUDE,
            ExifInterface.TAG_GPS_ALTITUDE_REF,
            ExifInterface.TAG_GPS_TIMESTAMP,
            ExifInterface.TAG_GPS_DATESTAMP,
            ExifInterface.TAG_GPS_PROCESSING_METHOD,
            ExifInterface.TAG_GPS_SPEED,
            ExifInterface.TAG_GPS_IMG_DIRECTION,
            ExifInterface.TAG_MAKE,
            ExifInterface.TAG_MODEL,
            ExifInterface.TAG_BODY_SERIAL_NUMBER,
            ExifInterface.TAG_LENS_MAKE,
            ExifInterface.TAG_LENS_MODEL,
            ExifInterface.TAG_LENS_SERIAL_NUMBER,
            ExifInterface.TAG_CAMERA_OWNER_NAME,
            ExifInterface.TAG_ARTIST,
            ExifInterface.TAG_COPYRIGHT,
            ExifInterface.TAG_SOFTWARE,
            ExifInterface.TAG_IMAGE_UNIQUE_ID,
            ExifInterface.TAG_DATETIME,
            ExifInterface.TAG_DATETIME_ORIGINAL,
            ExifInterface.TAG_DATETIME_DIGITIZED,
            ExifInterface.TAG_OFFSET_TIME,
            ExifInterface.TAG_OFFSET_TIME_ORIGINAL,
            ExifInterface.TAG_SUBSEC_TIME,
            ExifInterface.TAG_SUBSEC_TIME_ORIGINAL,
            ExifInterface.TAG_USER_COMMENT,
            ExifInterface.TAG_IMAGE_DESCRIPTION,
            ExifInterface.TAG_MAKER_NOTE,
            ExifInterface.TAG_XMP,
        )

    private val marketplaceRetainedTags =
        setOf(
            ExifInterface.TAG_DATETIME_ORIGINAL,
            ExifInterface.TAG_ORIENTATION,
        )

    fun inspectFromStream(inputStream: InputStream, policy: ExifPolicyPreset): MetadataDiffReport {
        val exif = ExifInterface(inputStream)
        return buildDiffReport(exif, policy)
    }

    fun inspectFile(file: File, policy: ExifPolicyPreset): MetadataDiffReport {
        val exif = ExifInterface(file)
        return buildDiffReport(exif, policy)
    }

    fun buildDiffReport(exif: ExifInterface, policy: ExifPolicyPreset): MetadataDiffReport {
        val entries = mutableListOf<MetadataTagEntry>()
        val latLong = exif.latLong
        if (latLong != null) {
            val formattedCoords =
                String.format(Locale.US, "%.5f°, %.5f°", latLong[0], latLong[1])
            entries +=
                MetadataTagEntry(
                    tag = "GPS_COORDINATES",
                    label = "Exact GPS Coordinates",
                    category = "Location",
                    risk = MetadataRisk.CRITICAL,
                    beforeValue = formattedCoords,
                    afterValue = "[STRIPPED]",
                    wasStripped = true,
                )
        }

        entries += collectTagEntries(exif = exif, hasLatLong = latLong != null, policy = policy)

        val hasThumb = exif.hasThumbnail()
        if (hasThumb) {
            entries +=
                MetadataTagEntry(
                    tag = "EMBEDDED_THUMBNAIL",
                    label = "Embedded EXIF Thumbnail",
                    category = "Preview Leak",
                    risk = MetadataRisk.HIGH,
                    beforeValue = "Unredacted JPEG preview embedded",
                    afterValue = "[STRIPPED]",
                    wasStripped = true,
                )
        }

        val hasXmp = !exif.getAttribute(ExifInterface.TAG_XMP).isNullOrBlank()
        val serialsRemoved =
            entries.count {
                it.wasStripped &&
                    it.tag in
                    setOf(
                        ExifInterface.TAG_BODY_SERIAL_NUMBER,
                        ExifInterface.TAG_LENS_SERIAL_NUMBER,
                        ExifInterface.TAG_IMAGE_UNIQUE_ID,
                    )
            }
        val gpsRemoved = entries.any { it.wasStripped && it.category == "Location" }
        return MetadataDiffReport(
            entries = entries,
            strippedCount = entries.count { it.wasStripped },
            gpsRemoved = gpsRemoved,
            serialsRemoved = serialsRemoved,
            hasThumbnailRemoved = hasThumb,
            hasXmpRemoved = hasXmp,
            policyApplied = policy,
        )
    }

    private fun collectTagEntries(
        exif: ExifInterface,
        hasLatLong: Boolean,
        policy: ExifPolicyPreset,
    ): List<MetadataTagEntry> = inspectedSpecs.mapNotNull { spec ->
        val skipRawGps =
            hasLatLong &&
                (spec.tag == ExifInterface.TAG_GPS_LATITUDE || spec.tag == ExifInterface.TAG_GPS_LONGITUDE)
        val rawValue = if (skipRawGps) "" else exif.getAttribute(spec.tag)?.trim().orEmpty()
        if (rawValue.isEmpty()) {
            null
        } else {
            val displayValue = formatTagPreview(spec.tag, rawValue)
            val willStrip = shouldStripTag(spec.tag, policy)
            MetadataTagEntry(
                tag = spec.tag,
                label = spec.label,
                category = spec.category,
                risk = spec.risk,
                beforeValue = displayValue,
                afterValue = if (willStrip) "[STRIPPED]" else displayValue,
                wasStripped = willStrip,
            )
        }
    }

    /**
     * Applies [policy] to an exported image file. When pixels are freshly re-encoded via
     * Bitmap.compress, embedded EXIF thumbnails and XMP packets are already eliminated; this
     * additionally cleans or preserves safe listing tags depending on policy.
     */
    fun scrubOutputFile(outputFile: File, sourceReport: MetadataDiffReport?, policy: ExifPolicyPreset) {
        val exif = ExifInterface(outputFile)
        for (tag in allClearTags) {
            exif.setAttribute(tag, null)
        }
        exif.setAttribute(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL.toString(),
        )
        if (policy == ExifPolicyPreset.MARKETPLACE_SAFE && sourceReport != null) {
            preserveMarketplaceDate(exif, sourceReport)
        }
        if (policy != ExifPolicyPreset.LOCKDOWN_REENCODE) {
            exif.saveAttributes()
        }
    }

    private val exifDateRegex = Regex("""^\d{4}:\d{2}:\d{2}$""")

    private fun preserveMarketplaceDate(exif: ExifInterface, sourceReport: MetadataDiffReport) {
        val dateOnly =
            sourceReport.entries
                .firstOrNull { it.tag == ExifInterface.TAG_DATETIME_ORIGINAL }
                ?.beforeValue
                ?.take(10)
                ?.trim()
                .orEmpty()
        if (exifDateRegex.matches(dateOnly)) {
            // Preserve calendar date while zeroing capture time to midnight (EXIF YYYY:MM:DD HH:MM:SS)
            exif.setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, "$dateOnly 00:00:00")
        }
    }

    private fun shouldStripTag(tag: String, policy: ExifPolicyPreset): Boolean = when (policy) {
        ExifPolicyPreset.FULL_WIPE,
        ExifPolicyPreset.LOCKDOWN_REENCODE,
        -> true
        ExifPolicyPreset.MARKETPLACE_SAFE -> tag !in marketplaceRetainedTags
    }

    private fun formatTagPreview(tag: String, raw: String): String =
        if (tag == ExifInterface.TAG_XMP || tag == ExifInterface.TAG_MAKER_NOTE) {
            "Packet (${raw.length} chars)"
        } else {
            raw.take(64)
        }
}
