package io.appfactory.veilcam.ui.components

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.exifinterface.media.ExifInterface
import io.appfactory.veilcam.R
import io.appfactory.veilcam.domain.model.MetadataTagEntry
import io.appfactory.veilcam.domain.model.RedactionMask
import io.appfactory.veilcam.domain.model.RedactionPreset

private val indexedNumberRegex = Regex("""^(Face|Plate) #(\d+)$""")
private val packetCharsRegex = Regex("""^Packet \((\d+) chars\)$""")

fun localizedPresetName(context: Context, preset: RedactionPreset): String = when (preset.presetId) {
    "preset_social" -> context.getString(R.string.preset_social_name)
    "preset_marketplace" -> context.getString(R.string.preset_marketplace_name)
    "preset_lockdown" -> context.getString(R.string.preset_lockdown_name)
    else -> preset.name
}

@Composable
fun RedactionPreset.localizedName(): String = when (presetId) {
    "preset_social" -> stringResource(R.string.preset_social_name)
    "preset_marketplace" -> stringResource(R.string.preset_marketplace_name)
    "preset_lockdown" -> stringResource(R.string.preset_lockdown_name)
    else -> name
}

@Composable
fun RedactionMask.localizedDetailLabel(): String {
    val raw = detailLabel.trim()
    if (raw.isEmpty()) return stringResource(category.labelRes)
    val numbered = indexedNumberRegex.matchEntire(raw)
    if (numbered != null) {
        val index = numbered.groupValues[2].toIntOrNull() ?: 1
        return when (numbered.groupValues[1]) {
            "Face" -> stringResource(R.string.mask_detail_face, index)
            "Plate" -> stringResource(R.string.mask_detail_plate, index)
            else -> raw
        }
    }
    return localizePiiDetail(raw)
}

@Composable
private fun localizePiiDetail(raw: String): String {
    val colonIdx = raw.indexOf(": ")
    if (colonIdx <= 0) return raw
    val prefix = raw.substring(0, colonIdx)
    val suffix = raw.substring(colonIdx + 2)
    val localizedPrefix =
        when (prefix) {
            "Email" -> stringResource(R.string.pii_label_email)
            "Phone" -> stringResource(R.string.pii_label_phone)
            "Card #" -> stringResource(R.string.pii_label_card)
            "Gov ID" -> stringResource(R.string.pii_label_gov_id)
            "Address" -> stringResource(R.string.pii_label_address)
            "API Token" -> stringResource(R.string.pii_label_token)
            else -> return raw
        }
    val localizedSuffix =
        if (suffix == "Street Address") stringResource(R.string.pii_value_street_address) else suffix
    return "$localizedPrefix: $localizedSuffix"
}

@Composable
fun MetadataTagEntry.localizedLabel(): String {
    val res = exifLabelResMap[tag]
    return if (res != null) stringResource(res) else label
}

@Composable
fun MetadataTagEntry.localizedCategory(): String {
    val res = exifCategoryResMap[category]
    return if (res != null) stringResource(res) else category
}

@Composable
fun MetadataTagEntry.localizedBeforeValue(): String {
    if (beforeValue == "Unredacted JPEG preview embedded") {
        return stringResource(R.string.exif_value_thumb_embedded)
    }
    val packetMatch = packetCharsRegex.matchEntire(beforeValue)
    if (packetMatch != null) {
        val count = packetMatch.groupValues[1].toIntOrNull() ?: 0
        return stringResource(R.string.exif_value_packet_chars, count)
    }
    return beforeValue
}

@Composable
fun MetadataTagEntry.localizedAfterValue(): String {
    return if (wasStripped && afterValue == "[STRIPPED]") {
        stringResource(R.string.exif_value_stripped)
    } else {
        afterValue
    }
}

private val exifCategoryResMap =
    mapOf(
        "Location" to R.string.exif_cat_location,
        "Device" to R.string.exif_cat_device,
        "Identity" to R.string.exif_cat_identity,
        "Timestamps" to R.string.exif_cat_timestamps,
        "Hidden Notes" to R.string.exif_cat_hidden_notes,
        "XMP / IPTC" to R.string.exif_cat_xmp,
        "Preview Leak" to R.string.exif_cat_preview_leak,
    )

private val exifLabelResMap =
    mapOf(
        "GPS_COORDINATES" to R.string.exif_tag_gps_coords,
        "EMBEDDED_THUMBNAIL" to R.string.exif_tag_embedded_thumb,
        ExifInterface.TAG_GPS_LATITUDE to R.string.exif_tag_gps_lat,
        ExifInterface.TAG_GPS_LONGITUDE to R.string.exif_tag_gps_lon,
        ExifInterface.TAG_GPS_ALTITUDE to R.string.exif_tag_gps_alt,
        ExifInterface.TAG_GPS_TIMESTAMP to R.string.exif_tag_gps_ts,
        ExifInterface.TAG_GPS_DATESTAMP to R.string.exif_tag_gps_date,
        ExifInterface.TAG_GPS_PROCESSING_METHOD to R.string.exif_tag_gps_method,
        ExifInterface.TAG_MAKE to R.string.exif_tag_make,
        ExifInterface.TAG_MODEL to R.string.exif_tag_model,
        ExifInterface.TAG_BODY_SERIAL_NUMBER to R.string.exif_tag_body_serial,
        ExifInterface.TAG_LENS_MAKE to R.string.exif_tag_lens_make,
        ExifInterface.TAG_LENS_MODEL to R.string.exif_tag_lens_model,
        ExifInterface.TAG_LENS_SERIAL_NUMBER to R.string.exif_tag_lens_serial,
        ExifInterface.TAG_CAMERA_OWNER_NAME to R.string.exif_tag_owner,
        ExifInterface.TAG_ARTIST to R.string.exif_tag_artist,
        ExifInterface.TAG_COPYRIGHT to R.string.exif_tag_copyright,
        ExifInterface.TAG_SOFTWARE to R.string.exif_tag_software,
        ExifInterface.TAG_IMAGE_UNIQUE_ID to R.string.exif_tag_unique_id,
        ExifInterface.TAG_DATETIME_ORIGINAL to R.string.exif_tag_dt_original,
        ExifInterface.TAG_DATETIME to R.string.exif_tag_dt_modify,
        ExifInterface.TAG_DATETIME_DIGITIZED to R.string.exif_tag_dt_digitized,
        ExifInterface.TAG_OFFSET_TIME_ORIGINAL to R.string.exif_tag_offset_time,
        ExifInterface.TAG_USER_COMMENT to R.string.exif_tag_user_comment,
        ExifInterface.TAG_IMAGE_DESCRIPTION to R.string.exif_tag_image_desc,
        ExifInterface.TAG_MAKER_NOTE to R.string.exif_tag_maker_note,
        ExifInterface.TAG_XMP to R.string.exif_tag_xmp,
    )
