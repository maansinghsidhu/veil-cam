package io.appfactory.veilcam.domain.processing

import android.net.Uri
import io.appfactory.veilcam.domain.model.BatchItemResult
import io.appfactory.veilcam.domain.model.BatchScrubSummary
import io.appfactory.veilcam.domain.model.ExifPolicyPreset
import io.appfactory.veilcam.domain.model.ExportFormat
import io.appfactory.veilcam.domain.model.RedactionStyle
import io.appfactory.veilcam.platform.VisionAnalyzer
import io.appfactory.veilcam.platform.VisionScanRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.IOException

data class BatchScrubRequest(
    val uris: List<Uri>,
    val detectFaces: Boolean,
    val detectPlates: Boolean,
    val detectPiiAndQr: Boolean,
    val style: RedactionStyle,
    val intensity: Int,
    val policy: ExifPolicyPreset,
    val format: ExportFormat,
    val quality: Int,
    val saveToGallery: Boolean,
)

data class BatchProgress(val completed: Int, val total: Int, val currentLabel: String)

/**
 * Sequential memory-safe batch processor for up to 50 photos per pass.
 * Recycles each decoded bitmap immediately after writing cleaned output to avoid OOM.
 */
class BatchScrubPipeline(private val bitmapEngine: RedactionBitmapEngine, private val visionAnalyzer: VisionAnalyzer) {
    suspend fun processBatch(request: BatchScrubRequest, onProgress: (BatchProgress) -> Unit): BatchScrubSummary {
        val cappedUris = request.uris.take(MAX_BATCH_SIZE)
        val results = mutableListOf<BatchItemResult>()
        val outputUris = mutableListOf<String>()
        var totalTagsStripped = 0
        var totalGpsBlocked = 0
        var totalMasks = 0

        cappedUris.forEachIndexed { index, uri ->
            currentCoroutineContext().ensureActive()
            val label = resolveDisplayName(uri, index)
            onProgress(BatchProgress(completed = index, total = cappedUris.size, currentLabel = label))

            val itemResult =
                processSingle(uri, label, request)
            results += itemResult
            if (itemResult.success) {
                itemResult.outputUriString?.let(outputUris::add)
                totalTagsStripped += itemResult.tagsStripped
                if (itemResult.gpsBlocked) totalGpsBlocked++
                totalMasks += itemResult.masksApplied
            }
        }
        onProgress(BatchProgress(completed = cappedUris.size, total = cappedUris.size, currentLabel = "Complete"))

        return BatchScrubSummary(
            totalInput = cappedUris.size,
            succeeded = results.count { it.success },
            failed = results.count { !it.success },
            totalTagsStripped = totalTagsStripped,
            gpsLeaksBlocked = totalGpsBlocked,
            totalMasksApplied = totalMasks,
            outputUris = outputUris,
            items = results,
        )
    }

    private suspend fun processSingle(uri: Uri, label: String, request: BatchScrubRequest): BatchItemResult {
        var session: LoadedPhotoSession? = null
        return try {
            val loaded = bitmapEngine.loadPhoto(uri, label, request.policy).getOrThrow()
            session = loaded
            val needsVision = request.detectFaces || request.detectPlates || request.detectPiiAndQr
            val masks =
                if (needsVision) {
                    visionAnalyzer.scan(
                        loaded.bitmap,
                        VisionScanRequest(
                            detectFaces = request.detectFaces,
                            detectPlates = request.detectPlates,
                            detectPiiAndQr = request.detectPiiAndQr,
                            defaultStyle = request.style,
                            defaultIntensity = request.intensity,
                        ),
                    ).masks
                } else {
                    emptyList()
                }
            val export =
                bitmapEngine.exportCleanPhoto(
                    ExportPhotoRequest(
                        sourceUri = uri,
                        previewBitmap = loaded.bitmap,
                        masks = masks,
                        format = request.format,
                        quality = request.quality,
                        policy = request.policy,
                        sourceDiffReport = loaded.diffReport,
                        saveToGallery = request.saveToGallery,
                        outputBaseName = "batch_${label.substringBeforeLast('.')}",
                    ),
                ).getOrThrow()

            BatchItemResult(
                sourceLabel = label,
                success = true,
                outputUriString = export.shareUri.toString(),
                tagsStripped = loaded.diffReport.strippedCount,
                gpsBlocked = loaded.diffReport.gpsRemoved,
                masksApplied = masks.count { it.isEnabled },
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: IOException) {
            failedItem(label, e)
        } catch (e: OutOfMemoryError) {
            failedItem(label, e)
        } catch (e: SecurityException) {
            failedItem(label, e)
        } catch (e: IllegalStateException) {
            failedItem(label, e)
        } catch (e: IllegalArgumentException) {
            failedItem(label, e)
        } catch (e: UnsupportedOperationException) {
            failedItem(label, e)
        } finally {
            session?.bitmap?.recycle()
        }
    }

    private fun failedItem(label: String, e: Throwable): BatchItemResult = BatchItemResult(
        sourceLabel = label,
        success = false,
        outputUriString = null,
        tagsStripped = 0,
        gpsBlocked = false,
        masksApplied = 0,
        errorMessage = e.localizedMessage ?: "Failed to scrub $label",
    )

    private fun resolveDisplayName(uri: Uri, index: Int): String {
        val lastSeg = uri.lastPathSegment?.substringAfterLast('/')?.take(42)
        return if (!lastSeg.isNullOrBlank()) lastSeg else "Photo #${index + 1}"
    }

    companion object {
        const val MAX_BATCH_SIZE = 50
    }
}
