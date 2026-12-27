package io.appfactory.veilcam.ui.screens.pipeline

import android.graphics.Bitmap
import android.net.Uri
import androidx.annotation.StringRes
import io.appfactory.veilcam.R
import io.appfactory.veilcam.domain.model.BatchScrubSummary
import io.appfactory.veilcam.domain.model.ExifPolicyPreset
import io.appfactory.veilcam.domain.model.RedactionMask
import io.appfactory.veilcam.domain.model.RedactionStyle
import io.appfactory.veilcam.domain.processing.BatchProgress
import io.appfactory.veilcam.domain.video.VideoExportProgress
import io.appfactory.veilcam.domain.video.VideoInspectionSummary
import io.appfactory.veilcam.domain.video.VideoRedactionResult
import io.appfactory.veilcam.platform.BillingCatalogState
import io.appfactory.veilcam.platform.BillingPlanOption

enum class PipelineMode(val label: String) {
    BATCH_PHOTOS("Batch (Up to 50)"),
    MP4_VIDEO("MP4 Video Veil"),
    ;

    @get:StringRes
    val labelRes: Int
        get() =
            when (this) {
                BATCH_PHOTOS -> R.string.pipeline_mode_batch
                MP4_VIDEO -> R.string.pipeline_mode_video
            }
}

data class PipelineUiState(
    val mode: PipelineMode = PipelineMode.BATCH_PHOTOS,
    val selectedPhotoUris: List<Uri> = emptyList(),
    val detectFaces: Boolean = true,
    val detectPlates: Boolean = true,
    val detectPiiAndQr: Boolean = false,
    val batchStyle: RedactionStyle = RedactionStyle.PIXELATE,
    val batchIntensity: Int = 70,
    val batchPolicy: ExifPolicyPreset = ExifPolicyPreset.FULL_WIPE,
    val saveBatchToGallery: Boolean = false,
    val isBatchRunning: Boolean = false,
    val batchProgress: BatchProgress? = null,
    val batchSummary: BatchScrubSummary? = null,
    val batchError: String? = null,
    val videoSummary: VideoInspectionSummary? = null,
    val previewPositionMs: Long = 0L,
    val previewFrameOriginal: Bitmap? = null,
    val previewFrameRedacted: Bitmap? = null,
    val videoMasks: List<RedactionMask> = emptyList(),
    val selectedVideoMaskId: String? = null,
    val isVideoDrawMode: Boolean = true,
    val videoStyle: RedactionStyle = RedactionStyle.SOLID_BLACK,
    val videoIntensity: Int = 72,
    val autoTrackFacesPerFrame: Boolean = true,
    val autoTrackPlatesPerFrame: Boolean = false,
    val isVideoScanning: Boolean = false,
    val isVideoExporting: Boolean = false,
    val videoProgress: VideoExportProgress? = null,
    val videoResult: VideoRedactionResult? = null,
    val videoError: String? = null,
    val proPromptFeature: String? = null,
    val isBillingLive: Boolean = false,
    val selectedBillingPlan: BillingPlanOption = BillingPlanOption.YEARLY,
    val billingCatalog: BillingCatalogState = BillingCatalogState(),
)
