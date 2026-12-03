package io.appfactory.veilcam.ui.screens.pipeline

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
import io.appfactory.veilcam.platform.VeilCamGlanceWidget
import io.appfactory.veilcam.platform.VisionAnalyzer
import io.appfactory.veilcam.platform.VisionScanRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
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
    private val _uiState = MutableStateFlow(PipelineUiState())
    val uiState: StateFlow<PipelineUiState> = _uiState.asStateFlow()
    val tier: StateFlow<AppTier> = entitlementRepository.tier

    private var batchJob: Job? = null
    private var videoJob: Job? = null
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
                val prefs = repository.preferences.first()
                _uiState.update { it.copy(isBatchRunning = true, batchError = null, batchSummary = null) }
                try {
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
                } catch (e: IllegalStateException) {
                    _uiState.update {
                        it.copy(
                            isBatchRunning = false,
                            batchError = e.localizedMessage ?: context.getString(R.string.pipeline_error_batch_failed),
                        )
                    }
                } catch (e: SecurityException) {
                    _uiState.update {
                        it.copy(
                            isBatchRunning = false,
                            batchError =
                            e.localizedMessage ?: context.getString(R.string.pipeline_error_permission_denied),
                        )
                    }
                }
            }
    }

    fun cancelBatch() {
        batchJob?.cancel()
        _uiState.update { it.copy(isBatchRunning = false, batchProgress = null) }
    }

    fun loadVideo(uri: Uri, displayName: String = "clip.mp4") {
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
                        videoError = err.localizedMessage ?: context.getString(R.string.pipeline_error_video_inspect),
                    )
                }
            }
        }
    }

    fun scrubVideoPosition(positionMs: Long) {
        val summary = _uiState.value.videoSummary ?: return
        _uiState.update { it.copy(previewPositionMs = positionMs.coerceIn(0L, summary.durationMs)) }
        viewModelScope.launch {
            videoPipeline.extractPreviewFrame(summary.sourceUri, positionMs).onSuccess { frame ->
                _uiState.update { it.copy(previewFrameOriginal = frame) }
                scheduleVideoPreviewRender()
            }
        }
    }

    fun scanCurrentVideoFrame() {
        val frame = _uiState.value.previewFrameOriginal ?: return
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isVideoScanning = true) }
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
                            presetUsed = "MP4 Video Veil",
                            timestampMs = System.currentTimeMillis(),
                        ),
                    )
                    VeilCamGlanceWidget.refreshAll(context)
                    _uiState.update { it.copy(isVideoExporting = false, videoResult = exported) }
                }.onFailure { err ->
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

    fun enableProPreview() {
        viewModelScope.launch {
            entitlementRepository.setPreviewTier(AppTier.PRO)
            _uiState.update { it.copy(proPromptFeature = null) }
        }
    }

    private fun scheduleVideoPreviewRender() {
        val state = _uiState.value
        val frame = state.previewFrameOriginal ?: return
        previewRenderJob?.cancel()
        previewRenderJob =
            viewModelScope.launch {
                val rendered = bitmapEngine.renderRedactedBitmap(frame, state.videoMasks)
                _uiState.update { it.copy(previewFrameRedacted = rendered) }
            }
    }

    fun dispose() {
        viewModelScope.cancel()
    }
}
