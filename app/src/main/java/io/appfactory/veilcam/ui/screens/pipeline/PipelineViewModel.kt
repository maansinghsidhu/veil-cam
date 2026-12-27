package io.appfactory.veilcam.ui.screens.pipeline

import android.app.Activity
import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.appfactory.veilcam.AppContainer
import io.appfactory.veilcam.R
import io.appfactory.veilcam.domain.model.DetectionCategory
import io.appfactory.veilcam.domain.model.ExifPolicyPreset
import io.appfactory.veilcam.domain.model.NormalizedRect
import io.appfactory.veilcam.domain.model.RedactionMask
import io.appfactory.veilcam.domain.model.RedactionStyle
import io.appfactory.veilcam.domain.model.ScrubAuditRecord
import io.appfactory.veilcam.domain.processing.BatchScrubPipeline
import io.appfactory.veilcam.domain.processing.BatchScrubRequest
import io.appfactory.veilcam.domain.video.VideoRedactionRequest
import io.appfactory.veilcam.platform.AppTier
import io.appfactory.veilcam.platform.BillingPlanOption
import io.appfactory.veilcam.platform.VeilCamGlanceWidget
import io.appfactory.veilcam.platform.VisionAnalyzer
import io.appfactory.veilcam.platform.VisionScanRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Suppress("TooManyFunctions")
class PipelineViewModel(private val context: Context, private val container: AppContainer) : ViewModel() {
    private val repository = container.repository
    private val bitmapEngine = container.bitmapEngine
    private val batchPipeline = container.batchScrubPipeline
    private val videoPipeline = container.videoRedactionPipeline
    private val visionAnalyzer = container.visionAnalyzer
    private val entitlementRepository = container.entitlementRepository
    private val _uiState =
        MutableStateFlow(
            PipelineUiState(isBillingLive = entitlementRepository.isBillingLive),
        )
    val uiState: StateFlow<PipelineUiState> = _uiState.asStateFlow()
    val tier: StateFlow<AppTier> = entitlementRepository.tier

    init {
        viewModelScope.launch {
            entitlementRepository.billingCatalog.collect { catalog ->
                _uiState.update { it.copy(billingCatalog = catalog) }
            }
        }
        viewModelScope.launch {
            entitlementRepository.selectedPlan.collect { plan ->
                _uiState.update { it.copy(selectedBillingPlan = plan) }
            }
        }
    }

    private var batchJob: Job? = null
    private var videoJob: Job? = null
    private var loadVideoJob: Job? = null
    private var scrubJob: Job? = null
    private var scanVideoJob: Job? = null
    private var previewRenderJob: Job? = null

    fun setMode(mode: PipelineMode) {
        _uiState.update { it.copy(mode = mode) }
    }

    fun setBatchPhotos(uris: List<Uri>) {
        val capped = uris.distinct().take(BatchScrubPipeline.MAX_BATCH_SIZE)
        _uiState.update {
            it.copy(
                mode = PipelineMode.BATCH_PHOTOS,
                selectedPhotoUris = capped,
                batchSummary = null,
                batchError = null,
            )
        }
    }

    fun toggleBatchOption(
        faces: Boolean? = null,
        plates: Boolean? = null,
        piiAndQr: Boolean? = null,
        saveToGallery: Boolean? = null,
    ) {
        _uiState.update {
            it.copy(
                detectFaces = faces ?: it.detectFaces,
                detectPlates = plates ?: it.detectPlates,
                detectPiiAndQr = piiAndQr ?: it.detectPiiAndQr,
                saveBatchToGallery = saveToGallery ?: it.saveBatchToGallery,
            )
        }
    }

    fun updateBatchStyle(style: RedactionStyle) {
        _uiState.update { it.copy(batchStyle = style) }
    }

    fun updateBatchPolicy(policy: ExifPolicyPreset) {
        _uiState.update { it.copy(batchPolicy = policy) }
    }

    // Catch non-cancellation Throwables so batch loading state never gets stuck
    @Suppress("TooGenericExceptionCaught")
    fun runBatchScrub() {
        if (tier.value != AppTier.PRO) {
            _uiState.update { it.copy(proPromptFeature = context.getString(R.string.pro_feature_batch)) }
            return
        }
        val state = _uiState.value
        if (state.selectedPhotoUris.isEmpty()) return
        batchJob?.cancel()
        batchJob =
            viewModelScope.launch {
                _uiState.update { it.copy(isBatchRunning = true, batchError = null, batchSummary = null) }
                try {
                    val prefs = repository.preferences.first()
                    val summary =
                        batchPipeline.processBatch(
                            BatchScrubRequest(
                                uris = state.selectedPhotoUris,
                                detectFaces = state.detectFaces,
                                detectPlates = state.detectPlates,
                                detectPiiAndQr = state.detectPiiAndQr,
                                style = state.batchStyle,
                                intensity = state.batchIntensity,
                                policy = state.batchPolicy,
                                format = prefs.defaultFormat,
                                quality = prefs.exportQuality,
                                saveToGallery = state.saveBatchToGallery,
                            ),
                        ) { progress ->
                            _uiState.update { it.copy(batchProgress = progress) }
                        }
                    if (summary.succeeded > 0) {
                        repository.recordScrub(
                            ScrubAuditRecord(
                                sourceName = context.getString(R.string.pipeline_batch_source_name, summary.succeeded),
                                mediaType = "BATCH",
                                exifTagsStripped = summary.totalTagsStripped,
                                gpsLeakBlocked = summary.gpsLeaksBlocked > 0,
                                facesMasked = 0,
                                platesMasked = 0,
                                piiMasked = 0,
                                qrMasked = 0,
                                manualMasks = summary.totalMasksApplied,
                                presetUsed = state.batchPolicy.label,
                                timestampMs = System.currentTimeMillis(),
                            ),
                        )
                        VeilCamGlanceWidget.refreshAll(context)
                    }
                    _uiState.update { it.copy(isBatchRunning = false, batchSummary = summary) }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: SecurityException) {
                    _uiState.update {
                        it.copy(
                            isBatchRunning = false,
                            batchProgress = null,
                            batchError =
                            e.localizedMessage ?: context.getString(R.string.pipeline_error_permission_denied),
                        )
                    }
                } catch (t: Throwable) {
                    _uiState.update {
                        it.copy(
                            isBatchRunning = false,
                            batchProgress = null,
                            batchError = t.localizedMessage ?: context.getString(R.string.pipeline_error_batch_failed),
                        )
                    }
                }
            }
    }

    fun cancelBatch() {
        batchJob?.cancel()
        _uiState.update { it.copy(isBatchRunning = false, batchProgress = null) }
    }

    fun reportBatchError(message: String) {
        _uiState.update { it.copy(batchError = message) }
    }

    fun reportVideoError(message: String) {
        _uiState.update { it.copy(videoError = message) }
    }

    // Catch non-cancellation Throwables so video scanning state never gets stuck
    @Suppress("TooGenericExceptionCaught")
    fun loadVideo(uri: Uri, displayName: String = "clip.mp4") {
        loadVideoJob?.cancel()
        scrubJob?.cancel()
        scanVideoJob?.cancel()
        previewRenderJob?.cancel()
        loadVideoJob =
            viewModelScope.launch {
                _uiState.update {
                    it.copy(
                        mode = PipelineMode.MP4_VIDEO,
                        isVideoScanning = true,
                        videoError = null,
                        videoResult = null,
                        videoMasks = emptyList(),
                    )
                }
                try {
                    videoPipeline.inspectVideo(uri, displayName).onSuccess { summary ->
                        val firstFrame = videoPipeline.extractPreviewFrame(uri, 0L).getOrNull()
                        _uiState.update {
                            it.copy(
                                videoSummary = summary,
                                previewPositionMs = 0L,
                                previewFrameOriginal = firstFrame,
                                previewFrameRedacted = null,
                                isVideoScanning = false,
                            )
                        }
                        scheduleVideoPreviewRender()
                    }.onFailure { err ->
                        _uiState.update {
                            it.copy(
                                isVideoScanning = false,
                                videoError =
                                err.localizedMessage ?: context.getString(R.string.pipeline_error_video_inspect),
                            )
                        }
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (t: Throwable) {
                    _uiState.update {
                        it.copy(
                            isVideoScanning = false,
                            videoError = t.localizedMessage ?: context.getString(R.string.pipeline_error_video_inspect),
                        )
                    }
                }
            }
    }

    fun scrubVideoPosition(positionMs: Long) {
        val summary = _uiState.value.videoSummary ?: return
        val clamped = positionMs.coerceIn(0L, summary.durationMs)
        _uiState.update { it.copy(previewPositionMs = clamped) }
        scrubJob?.cancel()
        scrubJob =
            viewModelScope.launch {
                delay(SCRUB_DEBOUNCE_MS)
                runCatching { videoPipeline.extractPreviewFrame(summary.sourceUri, clamped) }
                    .onFailure { if (it is CancellationException) throw it }
                    .getOrNull()
                    ?.onSuccess { frame ->
                        _uiState.update { it.copy(previewFrameOriginal = frame) }
                        scheduleVideoPreviewRender()
                    }
            }
    }

    // Catch non-cancellation Throwables so frame scanning state never gets stuck
    @Suppress("TooGenericExceptionCaught")
    fun scanCurrentVideoFrame() {
        val frame = _uiState.value.previewFrameOriginal ?: return
        scanVideoJob?.cancel()
        scanVideoJob =
            viewModelScope.launch {
                _uiState.update { it.copy(isVideoScanning = true, videoError = null) }
                try {
                    val state = _uiState.value
                    val result =
                        visionAnalyzer.scan(
                            frame,
                            VisionScanRequest(
                                detectFaces = true,
                                detectPlates = true,
                                detectPiiAndQr = false,
                                defaultStyle = state.videoStyle,
                                defaultIntensity = state.videoIntensity,
                            ),
                        )
                    _uiState.update {
                        it.copy(
                            videoMasks = it.videoMasks + result.masks,
                            isVideoScanning = false,
                        )
                    }
                    scheduleVideoPreviewRender()
                } catch (ce: CancellationException) {
                    throw ce
                } catch (t: Throwable) {
                    _uiState.update {
                        it.copy(
                            isVideoScanning = false,
                            videoError =
                            t.localizedMessage ?: context.getString(R.string.studio_status_detection_unavailable),
                        )
                    }
                }
            }
    }

    fun addVideoMaskRect(rect: NormalizedRect) {
        val state = _uiState.value
        val next =
            RedactionMask(
                id = VisionAnalyzer.newMaskId(DetectionCategory.MANUAL),
                rect = rect.clamped(),
                category = DetectionCategory.MANUAL,
                style = state.videoStyle,
                intensity = state.videoIntensity,
                isEnabled = true,
                detailLabel = context.getString(R.string.pipeline_video_track_label, state.videoMasks.size + 1),
            )
        _uiState.update { it.copy(videoMasks = it.videoMasks + next) }
        scheduleVideoPreviewRender()
    }

    fun toggleVideoMask(id: String) {
        _uiState.update {
            it.copy(
                videoMasks = it.videoMasks.map { m -> if (m.id == id) m.copy(isEnabled = !m.isEnabled) else m },
            )
        }
        scheduleVideoPreviewRender()
    }

    fun deleteVideoMask(id: String) {
        _uiState.update { it.copy(videoMasks = it.videoMasks.filterNot { m -> m.id == id }) }
        scheduleVideoPreviewRender()
    }

    fun setVideoAutoTrack(faces: Boolean? = null, plates: Boolean? = null) {
        _uiState.update {
            it.copy(
                autoTrackFacesPerFrame = faces ?: it.autoTrackFacesPerFrame,
                autoTrackPlatesPerFrame = plates ?: it.autoTrackPlatesPerFrame,
            )
        }
    }

    fun exportRedactedVideo() {
        if (tier.value != AppTier.PRO) {
            _uiState.update { it.copy(proPromptFeature = context.getString(R.string.pro_feature_video)) }
            return
        }
        val state = _uiState.value
        val summary = state.videoSummary ?: return
        videoJob?.cancel()
        videoJob =
            viewModelScope.launch {
                _uiState.update { it.copy(isVideoExporting = true, videoError = null, videoResult = null) }
                val res =
                    videoPipeline.exportRedactedMp4(
                        VideoRedactionRequest(
                            sourceUri = summary.sourceUri,
                            masks = state.videoMasks,
                            autoTrackFacesPerFrame = state.autoTrackFacesPerFrame,
                            autoTrackPlatesPerFrame = state.autoTrackPlatesPerFrame,
                        ),
                    ) { progress ->
                        _uiState.update { it.copy(videoProgress = progress) }
                    }
                res.onSuccess { exported ->
                    runCatching {
                        repository.recordScrub(
                            ScrubAuditRecord(
                                sourceName = summary.displayName,
                                mediaType = "VIDEO",
                                exifTagsStripped = if (summary.hasLocationMetadata) 1 else 0,
                                gpsLeakBlocked = summary.hasLocationMetadata,
                                facesMasked = 0,
                                platesMasked = 0,
                                piiMasked = 0,
                                qrMasked = 0,
                                manualMasks = state.videoMasks.count { it.isEnabled },
                                presetUsed = context.getString(R.string.pipeline_mode_video),
                                timestampMs = System.currentTimeMillis(),
                            ),
                        )
                        VeilCamGlanceWidget.refreshAll(context)
                        _uiState.update { it.copy(isVideoExporting = false, videoResult = exported) }
                    }.onFailure { err ->
                        if (err is CancellationException) {
                            _uiState.update { it.copy(isVideoExporting = false) }
                            throw err
                        }
                        _uiState.update {
                            it.copy(
                                isVideoExporting = false,
                                videoError =
                                err.localizedMessage ?: context.getString(R.string.pipeline_error_video_encode),
                            )
                        }
                    }
                }.onFailure { err ->
                    if (err is CancellationException) {
                        _uiState.update { it.copy(isVideoExporting = false) }
                        throw err
                    }
                    _uiState.update {
                        it.copy(
                            isVideoExporting = false,
                            videoError =
                            err.localizedMessage ?: context.getString(R.string.pipeline_error_video_encode),
                        )
                    }
                }
            }
    }

    fun dismissProPrompt() {
        _uiState.update { it.copy(proPromptFeature = null) }
    }

    fun selectBillingPlan(plan: BillingPlanOption) {
        _uiState.update { it.copy(selectedBillingPlan = plan) }
        viewModelScope.launch {
            runCatching { entitlementRepository.selectPlan(plan) }
                .onFailure { if (it is CancellationException) throw it }
        }
    }

    fun refreshBilling() {
        viewModelScope.launch {
            runCatching { entitlementRepository.refreshEntitlements() }
                .onFailure { if (it is CancellationException) throw it }
        }
    }

    fun purchasePlan(plan: BillingPlanOption, activity: Activity?) {
        viewModelScope.launch {
            runCatching {
                val res = entitlementRepository.purchaseOrPreviewUpgrade(plan = plan, activity = activity)
                if (res.getOrNull() == AppTier.PRO) _uiState.update { it.copy(proPromptFeature = null) }
            }.onFailure { if (it is CancellationException) throw it }
        }
    }

    fun restorePurchases() {
        viewModelScope.launch {
            runCatching {
                val res = entitlementRepository.restorePurchases()
                if (res.getOrNull() == AppTier.PRO) _uiState.update { it.copy(proPromptFeature = null) }
            }.onFailure { if (it is CancellationException) throw it }
        }
    }

    fun enableProPreview() {
        viewModelScope.launch {
            runCatching {
                entitlementRepository.setPreviewTier(AppTier.PRO)
                _uiState.update { it.copy(proPromptFeature = null) }
            }.onFailure { if (it is CancellationException) throw it }
        }
    }

    private fun scheduleVideoPreviewRender() {
        val frame = _uiState.value.previewFrameOriginal ?: return
        previewRenderJob?.cancel()
        previewRenderJob =
            viewModelScope.launch {
                val latestMasks = _uiState.value.videoMasks
                val rendered =
                    runCatching { bitmapEngine.renderRedactedBitmap(frame, latestMasks) }
                        .onFailure { if (it is CancellationException) throw it }
                        .getOrNull()
                if (rendered != null) {
                    _uiState.update { it.copy(previewFrameRedacted = rendered) }
                }
            }
    }

    fun dispose() {
        viewModelScope.cancel()
    }

    private companion object {
        const val SCRUB_DEBOUNCE_MS = 60L
    }
}
