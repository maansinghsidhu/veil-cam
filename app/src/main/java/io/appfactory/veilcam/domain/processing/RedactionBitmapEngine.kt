package io.appfactory.veilcam.domain.processing

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import io.appfactory.veilcam.domain.model.ExifPolicyPreset
import io.appfactory.veilcam.domain.model.ExportFormat
import io.appfactory.veilcam.domain.model.MetadataDiffReport
import io.appfactory.veilcam.domain.model.RedactionMask
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import kotlin.math.max
import kotlin.math.roundToInt

data class LoadedPhotoSession(
    val sourceUri: Uri,
    val displayName: String,
    val bitmap: Bitmap,
    val originalWidth: Int,
    val originalHeight: Int,
    val diffReport: MetadataDiffReport,
)

data class ExportPhotoRequest(
    val sourceUri: Uri?,
    val previewBitmap: Bitmap?,
    val masks: List<RedactionMask>,
    val format: ExportFormat,
    val quality: Int,
    val policy: ExifPolicyPreset,
    val sourceDiffReport: MetadataDiffReport?,
    val saveToGallery: Boolean,
    val outputBaseName: String,
)

data class ExportResult(
    val shareUri: Uri,
    val cachedFile: File,
    val savedGalleryUri: Uri?,
    val postScrubReport: MetadataDiffReport,
    val masksApplied: Int,
)

/**
 * Loads photos with EXIF-orientation normalization, executes full-resolution pixel
 * redactions, strips metadata per [ExifPolicyPreset], and writes shareable or gallery outputs.
 */
class RedactionBitmapEngine(private val context: Context) {
    private val isRobolectric: Boolean =
        Build.FINGERPRINT.equals("robolectric", ignoreCase = true)

    suspend fun loadPhoto(
        uri: Uri,
        displayName: String,
        policy: ExifPolicyPreset,
        maxDimension: Int = MAX_STUDIO_DIMENSION,
    ): Result<LoadedPhotoSession> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val orientation = readExifOrientation(resolver, uri)
            val diffReport =
                resolver.openInputStream(uri)?.use { stream ->
                    ExifScrubberEngine.inspectFromStream(stream, policy)
                } ?: MetadataDiffReport(emptyList(), 0, false, 0, false, false, policy)

            val bounds = readBounds(resolver, uri)
            val sampleSize = computeInSampleSize(bounds.first, bounds.second, maxDimension)
            val options =
                BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
            val decoded =
                resolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, options)
                } ?: error("Unable to decode image stream.")
            val upright = applyOrientation(decoded, orientation)
            if (upright !== decoded) decoded.recycle()

            LoadedPhotoSession(
                sourceUri = uri,
                displayName = displayName,
                bitmap = upright,
                originalWidth = upright.width,
                originalHeight = upright.height,
                diffReport = diffReport,
            )
        }
    }

    suspend fun renderRedactedBitmap(source: Bitmap, masks: List<RedactionMask>): Bitmap =
        withContext(Dispatchers.Default) {
            val activeMasks = masks.filter { it.isEnabled }
            val copy =
                try {
                    source.copy(Bitmap.Config.ARGB_8888, true)
                } catch (oom: OutOfMemoryError) {
                    throw IllegalStateException("Insufficient memory to render image.", oom)
                } ?: error("Unable to allocate mutable bitmap.")
            if (activeMasks.isEmpty()) return@withContext copy

            val w = copy.width
            val h = copy.height
            val pixels =
                try {
                    IntArray(w * h)
                } catch (oom: OutOfMemoryError) {
                    copy.recycle()
                    throw IllegalStateException("Insufficient memory for pixel redaction.", oom)
                }
            copy.getPixels(pixels, 0, w, 0, 0, w, h)
            val buffer = PixelBuffer(pixels, w, h)
            for (mask in activeMasks) {
                val rect = mask.rect.clamped()
                PixelBlurAlgorithms.applyStyleToRegion(
                    buffer = buffer,
                    bounds =
                    PixelBounds(
                        left = (rect.left * w).roundToInt(),
                        top = (rect.top * h).roundToInt(),
                        right = (rect.right * w).roundToInt(),
                        bottom = (rect.bottom * h).roundToInt(),
                    ),
                    style = mask.style,
                    intensity = mask.intensity,
                )
            }
            copy.setPixels(pixels, 0, w, 0, 0, w, h)
            copy
        }

    suspend fun exportCleanPhoto(request: ExportPhotoRequest): Result<ExportResult> = withContext(Dispatchers.IO) {
        runCatching {
            val fullResBase =
                if (request.sourceUri != null) {
                    decodeFullResolutionOrNull(request.sourceUri) ?: request.previewBitmap
                } else {
                    request.previewBitmap
                } ?: error("No bitmap available to export.")

            val rendered = renderRedactedBitmap(fullResBase, request.masks)
            if (request.sourceUri != null && fullResBase !== request.previewBitmap) {
                fullResBase.recycle()
            }

            val outDir = File(context.cacheDir, "cleaned_exports").apply { mkdirs() }
            val safeName = request.outputBaseName.replace(Regex("[^A-Za-z0-9_\\-]"), "_").take(36)
            val outFile =
                File(outDir, "veilcam_${safeName}_${System.currentTimeMillis()}.${request.format.extension}")
            try {
                FileOutputStream(outFile).use { out ->
                    val compressFormat = toCompressFormat(request.format)
                    val compressed = rendered.compress(compressFormat, request.quality.coerceIn(50, 100), out)
                    check(compressed) { "Failed to encode exported image." }
                }
            } finally {
                rendered.recycle()
            }

            ExifScrubberEngine.scrubOutputFile(outFile, request.sourceDiffReport, request.policy)
            val postReport = ExifScrubberEngine.inspectFile(outFile, request.policy)
            val galleryUri =
                if (request.saveToGallery) {
                    saveFileToGallery(outFile, request.format)
                } else {
                    null
                }
            val shareUri = resolveShareUri(outFile)
            ExportResult(
                shareUri = shareUri,
                cachedFile = outFile,
                savedGalleryUri = galleryUri,
                postScrubReport = postReport,
                masksApplied = request.masks.count { it.isEnabled },
            )
        }
    }

    private fun resolveShareUri(outFile: File): Uri = if (isRobolectric) {
        runCatching {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        }.getOrElse { Uri.fromFile(outFile) }
    } else {
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
    }

    private fun decodeFullResolutionOrNull(uri: Uri): Bitmap? = runCatching {
        val resolver = context.contentResolver
        val orientation = readExifOrientation(resolver, uri)
        val bounds = readBounds(resolver, uri)
        val sample = computeInSampleSize(bounds.first, bounds.second, MAX_EXPORT_DIMENSION)
        val opts =
            BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
        val decoded =
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, opts)
            } ?: return null
        val upright = applyOrientation(decoded, orientation)
        if (upright !== decoded) decoded.recycle()
        upright
    }.getOrNull()

    private fun readBounds(resolver: ContentResolver, uri: Uri): Pair<Int, Int> {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, opts)
        }
        return max(1, opts.outWidth) to max(1, opts.outHeight)
    }

    private fun readExifOrientation(resolver: ContentResolver, uri: Uri): Int = runCatching {
        resolver.openInputStream(uri)?.use { stream ->
            ExifInterface(stream).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        } ?: ExifInterface.ORIENTATION_NORMAL
    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

    private fun applyOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun saveFileToGallery(file: File, format: ExportFormat): Uri? {
        val values =
            ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, file.name)
                put(MediaStore.Images.Media.MIME_TYPE, format.mimeType)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/VeilCam")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
        val resolver = context.contentResolver
        val itemUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
        return try {
            val outStream = resolver.openOutputStream(itemUri)
                ?: throw IOException("Unable to open MediaStore output stream.")
            outStream.use { out ->
                file.inputStream().use { input -> input.copyTo(out) }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val done = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
                resolver.update(itemUri, done, null, null)
            }
            itemUri
        } catch (_: IOException) {
            runCatching { resolver.delete(itemUri, null, null) }
            null
        } catch (_: SecurityException) {
            runCatching { resolver.delete(itemUri, null, null) }
            null
        }
    }

    private companion object {
        const val MAX_STUDIO_DIMENSION = 1600
        const val MAX_EXPORT_DIMENSION = 3840
    }
}

private fun computeInSampleSize(width: Int, height: Int, maxDimension: Int): Int {
    var sample = 1
    var w = width
    var h = height
    while (max(w, h) > maxDimension) {
        w /= 2
        h /= 2
        sample *= 2
    }
    return sample
}

@Suppress("DEPRECATION")
private fun toCompressFormat(format: ExportFormat): Bitmap.CompressFormat = when (format) {
    ExportFormat.JPEG -> Bitmap.CompressFormat.JPEG
    ExportFormat.PNG -> Bitmap.CompressFormat.PNG
    ExportFormat.WEBP ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            Bitmap.CompressFormat.WEBP
        }
}
