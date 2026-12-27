package io.appfactory.veilcam.ui.screens.studio

import android.app.Activity
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.appfactory.veilcam.R
import io.appfactory.veilcam.data.repository.VeilCamRepository
import io.appfactory.veilcam.domain.model.DetectionCategory
import io.appfactory.veilcam.domain.model.ExifPolicyPreset
import io.appfactory.veilcam.domain.model.NormalizedRect
import io.appfactory.veilcam.domain.model.RedactionMask
import io.appfactory.veilcam.domain.model.RedactionPreset
import io.appfactory.veilcam.domain.model.RedactionStyle
import io.appfactory.veilcam.domain.model.ScrubAuditRecord
import io.appfactory.veilcam.domain.processing.ExifScrubberEngine
import io.appfactory.veilcam.domain.processing.ExportPhotoRequest
import io.appfactory.veilcam.domain.processing.RedactionBitmapEngine
import io.appfactory.veilcam.domain.sample.SampleDarkroomGenerator
import io.appfactory.veilcam.platform.AppTier
import io.appfactory.veilcam.platform.BillingPlanOption
import io.appfactory.veilcam.platform.EntitlementRepository
import io.appfactory.veilcam.platform.VeilCamGlanceWidget
import io.appfactory.veilcam.platform.VisionAnalyzer
import io.appfactory.veilcam.platform.VisionScanRequest
import io.appfactory.veilcam.ui.components.localizedPresetName
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Suppress("TooManyFunctions")
class StudioViewModel(
    private val context: Context,
    private val repository: VeilCamRepository,
    private val bitmapEngine: RedactionBitmapEngine,
    private val visionAnalyzer: VisionAnalyzer,
    private val entitlementRepository: EntitlementRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(
        StudioUiState(isBillingLive = entitlementRepository.isBillingLive),
    )
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    val tier: StateFlow<AppTier> = entitlementRepository.tier

    private var previewRenderJob: Job? = null
    private var scanJob: Job? = null
    private var loadPhotoJob: Job? = null
    private var reInspectJob: Job? = null
    private var exportJob: Job? = null

    init {
        viewModelScope.launch {
            repository.telemetry.collect { telemetry ->
                _uiState.update { it.copy(telemetry = telemetry) }
            }
        }
        viewModelScope.launch {
            repository.preferences.collect { prefs ->
                _uiState.update { state ->
                    if (state.photoUri == null) {
                        state.copy(
                            activeStyle = prefs.defaultStyle,
                            activeIntensity = prefs.defaultIntensity,
                            hapticsEnabled = prefs.hapticsEnabled,
                        )
                    } else {
                        state.copy(hapticsEnabled = prefs.hapticsEnabled)
                    }
                }
            }
        }
        viewModelScope.launch {
            entitlementRepository.selectedPlan.collect { plan ->
                _uiState.update { it.copy(selectedBillingPlan = plan) }
            }
        }
        viewModelScope.launch {
            entitlementRepository.billingCatalog.collect { catalog ->
                _uiState.update { it.copy(billingCatalog = catalog) }
            }
        }
    }

    fun loadSamplePhoto() {
        viewModelScope.launch {
            _uiState.update {
                it.copy(isScanning = true, statusMessage = context.getString(R.string.studio_status_generating_sample))
            }
            runCatching { SampleDarkroomGenerator.generateSamplePhotoUri(context) }
                .onSuccess { uri -> loadPhoto(uri, "Sample_Street_Receipt.jpg") }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isScanning = false,
                            statusMessage =
                            err.localizedMessage ?: context.getString(R.string.studio_status_sample_failed),
                        )
                    }
                }
        }
    }

    fun loadPhoto(uri: Uri, displayName: String? = null) {
        loadPhotoJob?.cancel()
        scanJob?.cancel()
        previewRenderJob?.cancel()
        loadPhotoJob =
            viewModelScope.launch {
                val currentState = _uiState.value
                val prefs = repository.preferences.first()
                _uiState.update { it.copy(isScanning = true, statusMessage = null) }
                val resolvedName = displayName?.takeIf { it.isNotBlank() } ?: resolveFileName(uri)
                val result = bitmapEngine.loadPhoto(uri, resolvedName, currentState.exifPolicy)
                result.onSuccess { loaded ->
                    val initialMasks =
                        if (prefs.autoScanFacesOnLoad) {
                            runCatching {
                                visionAnalyzer.scan(
                                    loaded.bitmap,
                                    VisionScanRequest(
                                        detectFaces = true,
                                        detectPlates = false,
                                        detectPiiAndQr = false,
                                        defaultStyle = currentState.activeStyle,
                                        defaultIntensity = currentState.activeIntensity,
                                    ),
                                ).masks
                            }.onFailure { if (it is CancellationException) throw it }.getOrDefault(emptyList())
                        } else {
                            emptyList()
                        }
                    _uiState.update {
                        it.copy(
                            photoUri = loaded.sourceUri,
                            displayName = loaded.displayName,
                            originalBitmap = loaded.bitmap,
                            redactedPreviewBitmap = null,
                            imageWidth = loaded.originalWidth,
                            imageHeight = loaded.originalHeight,
                            masks = initialMasks,
                            undoStack = emptyList(),
                            redoStack = emptyList(),
                            selectedMaskId = null,
                            diffReport = loaded.diffReport,
                            isDrawMode = false,
                            isScanning = false,
                            lastExportResult = null,
                            statusMessage =
                            if (initialMasks.isNotEmpty()) {
                                context.getString(R.string.studio_status_faces_detected, initialMasks.size)
                            } else {
                                context.getString(R.string.studio_status_loaded_ready, loaded.displayName)
                            },
                        )
                    }
                    schedulePreviewRender()
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isScanning = false,
                            statusMessage =
                            err.localizedMessage ?: context.getString(R.string.studio_status_open_failed),
                        )
                    }
                }
            }
    }

    fun scanCategory(detectFaces: Boolean = false, detectPlates: Boolean = false, detectPiiAndQr: Boolean = false) {
        val isPro = tier.value == AppTier.PRO
        if ((detectPlates || detectPiiAndQr) && !isPro) {
            val featureLabel =
                context.getString(if (detectPlates) R.string.pro_feature_plates else R.string.pro_feature_pii_qr)
            _uiState.update { it.copy(proPromptFeature = featureLabel) }
            return
        }
        val bitmap = _uiState.value.originalBitmap ?: return
        scanJob?.cancel()
        scanJob =
            viewModelScope.launch {
                _uiState.update { it.copy(isScanning = true) }
                try {
                    val state = _uiState.value
                    val res =
                        runCatching {
                            visionAnalyzer.scan(
                                bitmap,
                                VisionScanRequest(
                                    detectFaces = detectFaces,
                                    detectPlates = detectPlates,
                                    detectPiiAndQr = detectPiiAndQr,
                                    defaultStyle = state.activeStyle,
                                    defaultIntensity = state.activeIntensity,
                                ),
                            )
                        }.onFailure { if (it is CancellationException) throw it }.getOrNull()
                    if (res == null) {
                        _uiState.update {
                            it.copy(
                                isScanning = false,
                                statusMessage = context.getString(R.string.studio_status_detection_unavailable),
                            )
                        }
                        return@launch
                    }
                    var addedCount = 0
                    _uiState.update { latest ->
                        val merged = mergeNewMasks(latest.masks, res.masks)
                        addedCount = merged.size - latest.masks.size
                        if (addedCount > 0) {
                            latest.copy(
                                masks = merged,
                                undoStack = (latest.undoStack + listOf(latest.masks)).takeLast(MAX_UNDO_STEPS),
                                redoStack = emptyList(),
                                isScanning = false,
                                statusMessage = context.getString(R.string.studio_status_added_regions, addedCount),
                            )
                        } else {
                            latest.copy(
                                isScanning = false,
                                statusMessage = context.getString(R.string.studio_status_no_additional_regions),
                            )
                        }
                    }
                    if (addedCount > 0) {
                        schedulePreviewRender()
                    }
                } finally {
                    _uiState.update { it.copy(isScanning = false) }
                }
            }
    }

    fun applyStudioPreset(preset: RedactionPreset) {
        val isPro = tier.value == AppTier.PRO
        val policy = preset.toExifPolicy(isPro)
        _uiState.update {
            it.copy(
                activeStyle = preset.redactionStyle,
                activeIntensity = preset.blurRadius,
                exifPolicy = policy,
            )
        }
        reInspectCurrentExif(policy)
        val updated =
            _uiState.value.masks.map { m ->
                m.copy(style = preset.redactionStyle, intensity = preset.blurRadius)
            }
        val displayName = localizedPresetName(context, preset)
        if (updated.isNotEmpty()) {
            commitMaskMutation(updated, context.getString(R.string.studio_status_applied_preset, displayName))
        } else {
            _uiState.update {
                it.copy(statusMessage = context.getString(R.string.studio_status_preset_active, displayName))
            }
        }
    }

    fun toggleMask(maskId: String) {
        val updated =
            _uiState.value.masks.map { m ->
                if (m.id == maskId) m.copy(isEnabled = !m.isEnabled) else m
            }
        commitMaskMutation(updated)
    }

    fun selectMask(maskId: String?) {
        _uiState.update { it.copy(selectedMaskId = maskId) }
    }

    fun deleteMask(maskId: String) {
        val updated = _uiState.value.masks.filterNot { it.id == maskId }
        commitMaskMutation(updated, context.getString(R.string.studio_status_removed_mask))
    }

    fun addManualRect(rect: NormalizedRect) {
        val state = _uiState.value
        val manualCount = state.masks.count { it.category == DetectionCategory.MANUAL } + 1
        val newMask =
            RedactionMask(
                id = VisionAnalyzer.newMaskId(DetectionCategory.MANUAL),
                rect = rect.clamped(),
                category = DetectionCategory.MANUAL,
                style = state.activeStyle,
                intensity = state.activeIntensity,
                isEnabled = true,
                detailLabel = context.getString(R.string.studio_manual_box_label, manualCount),
            )
        commitMaskMutation(state.masks + newMask, context.getString(R.string.studio_status_added_manual))
    }

    fun setDrawMode(enabled: Boolean) {
        _uiState.update { it.copy(isDrawMode = enabled) }
    }

    fun setPeekingOriginal(peeking: Boolean) {
        _uiState.update { it.copy(isPeekingOriginal = peeking) }
    }

    fun updateStyle(style: RedactionStyle) {
        val state = _uiState.value
        val updated =
            if (state.selectedMaskId != null) {
                state.masks.map { if (it.id == state.selectedMaskId) it.copy(style = style) else it }
            } else {
                state.masks.map { it.copy(style = style) }
            }
        _uiState.update { it.copy(activeStyle = style) }
        if (updated != state.masks) {
            commitMaskMutation(updated)
        }
    }

    fun updateIntensity(intensity: Int) {
        val clamped = intensity.coerceIn(1, 100)
        _uiState.update { state ->
            val updated =
                if (state.selectedMaskId != null) {
                    state.masks.map { if (it.id == state.selectedMaskId) it.copy(intensity = clamped) else it }
                } else {
                    state.masks.map { it.copy(intensity = clamped) }
                }
            state.copy(activeIntensity = clamped, masks = updated)
        }
        schedulePreviewRender(debounceMs = RENDER_DEBOUNCE_MS)
    }

    fun undo() {
        val state = _uiState.value
        val prev = state.undoStack.lastOrNull() ?: return
        _uiState.update {
            it.copy(
                masks = prev,
                undoStack = state.undoStack.dropLast(1),
                redoStack = state.redoStack + listOf(state.masks),
            )
        }
        schedulePreviewRender()
    }

    fun redo() {
        val state = _uiState.value
        val next = state.redoStack.lastOrNull() ?: return
        _uiState.update {
            it.copy(
                masks = next,
                undoStack = state.undoStack + listOf(state.masks),
                redoStack = state.redoStack.dropLast(1),
            )
        }
        schedulePreviewRender()
    }

    fun setDiffSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showDiffSheet = visible) }
    }

    fun selectExifPolicy(policy: ExifPolicyPreset) {
        if (policy.isProOnly && tier.value != AppTier.PRO) {
            _uiState.update {
                it.copy(showDiffSheet = false, proPromptFeature = context.getString(policy.labelRes))
            }
            return
        }
        _uiState.update { it.copy(exifPolicy = policy) }
        reInspectCurrentExif(policy)
    }

    fun exportPhoto(saveToGallery: Boolean, openShareSheet: Boolean) {
        if (exportJob?.isActive == true) return
        val state = _uiState.value
        if (state.originalBitmap == null) return
        exportJob =
            viewModelScope.launch {
                _uiState.update { it.copy(isExporting = true, statusMessage = null) }
                try {
                    val prefs = repository.preferences.first()
                    val result =
                        bitmapEngine.exportCleanPhoto(
                            ExportPhotoRequest(
                                sourceUri = state.photoUri,
                                previewBitmap = state.originalBitmap,
                                masks = state.masks,
                                format = prefs.defaultFormat,
                                quality = prefs.exportQuality,
                                policy = state.exifPolicy,
                                sourceDiffReport = state.diffReport,
                                saveToGallery = saveToGallery,
                                outputBaseName = state.displayName.substringBeforeLast('.').ifBlank { "photo" },
                            ),
                        )
                    result.onSuccess { export ->
                        val enabled = state.masks.filter { it.isEnabled }
                        val tagsStripped = state.diffReport?.strippedCount ?: 0
                        val gpsBlocked = state.diffReport?.gpsRemoved ?: false
                        try {
                            repository.recordScrub(
                                ScrubAuditRecord(
                                    sourceName = state.displayName.ifBlank { "Photo" },
                                    mediaType = "PHOTO",
                                    exifTagsStripped = tagsStripped,
                                    gpsLeakBlocked = gpsBlocked,
                                    facesMasked = enabled.count { it.category == DetectionCategory.FACE },
                                    platesMasked = enabled.count { it.category == DetectionCategory.LICENSE_PLATE },
                                    piiMasked = enabled.count { it.category == DetectionCategory.PII_TEXT },
                                    qrMasked = enabled.count { it.category == DetectionCategory.QR_CODE },
                                    manualMasks = enabled.count { it.category == DetectionCategory.MANUAL },
                                    presetUsed = state.exifPolicy.label,
                                    timestampMs = System.currentTimeMillis(),
                                ),
                            )
                            VeilCamGlanceWidget.refreshAll(context)
                        } catch (ce: CancellationException) {
                            throw ce
                        } catch (_: Throwable) {
                        }
                        _uiState.update {
                            it.copy(
                                isExporting = false,
                                lastExportResult = export,
                                pendingShareUri = if (openShareSheet) export.shareUri else null,
                                statusMessage =
                                buildString {
                                    append(
                                        context.getString(
                                            R.string.studio_status_scrubbed_summary,
                                            tagsStripped,
                                            export.masksApplied,
                                        ),
                                    )
                                    if (export.savedGalleryUri != null) {
                                        append(context.getString(R.string.studio_status_saved_gallery_suffix))
                                    }
                                },
                            )
                        }
                    }.onFailure { err ->
                        _uiState.update {
                            it.copy(
                                isExporting = false,
                                statusMessage =
                                err.localizedMessage ?: context.getString(R.string.studio_status_export_failed),
                            )
                        }
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (err: Throwable) {
                    _uiState.update {
                        it.copy(
                            isExporting = false,
                            statusMessage =
                            err.localizedMessage ?: context.getString(R.string.studio_status_export_failed),
                        )
                    }
                }
            }
    }

    fun reportStatus(message: String) {
        _uiState.update { it.copy(statusMessage = message) }
    }

    fun consumePendingShareUri() {
        _uiState.update { it.copy(pendingShareUri = null) }
    }

    fun dismissProPrompt() {
        _uiState.update { it.copy(proPromptFeature = null) }
    }

    fun selectBillingPlan(plan: BillingPlanOption) {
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

    fun restorePurchases() {
        viewModelScope.launch {
            val res = entitlementRepository.restorePurchases()
            val msg =
                res.fold(
                    onSuccess = {
                        if (it == AppTier.PRO) {
                            context.getString(R.string.studio_status_pro_enabled)
                        } else {
                            context.getString(R.string.pro_btn_continue_free)
                        }
                    },
                    onFailure = { it.message ?: context.getString(R.string.studio_status_export_failed) },
                )
            _uiState.update { it.copy(statusMessage = msg) }
        }
    }

    fun purchasePlan(plan: BillingPlanOption, activity: Activity?) {
        viewModelScope.launch {
            val res = entitlementRepository.purchaseOrPreviewUpgrade(plan, activity)
            res.onSuccess { activeTier ->
                _uiState.update {
                    it.copy(
                        proPromptFeature = null,
                        statusMessage =
                        if (activeTier == AppTier.PRO) {
                            context.getString(R.string.studio_status_pro_enabled)
                        } else {
                            it.statusMessage
                        },
                    )
                }
            }.onFailure { err ->
                _uiState.update { it.copy(proPromptFeature = null, statusMessage = err.message) }
            }
        }
    }

    fun enableProPreview() {
        viewModelScope.launch {
            runCatching { entitlementRepository.setPreviewTier(AppTier.PRO) }
                .onFailure { if (it is CancellationException) throw it }
            _uiState.update {
                it.copy(
                    proPromptFeature = null,
                    statusMessage = context.getString(R.string.studio_status_pro_enabled),
                )
            }
        }
    }

    fun clearPhoto() {
        previewRenderJob?.cancel()
        scanJob?.cancel()
        exportJob?.cancel()
        _uiState.update {
            StudioUiState(
                activeStyle = it.activeStyle,
                activeIntensity = it.activeIntensity,
                exifPolicy = it.exifPolicy,
                telemetry = it.telemetry,
                hapticsEnabled = it.hapticsEnabled,
            )
        }
    }

    fun dispose() {
        viewModelScope.cancel()
    }

    private fun reInspectCurrentExif(policy: ExifPolicyPreset) {
        val uri = _uiState.value.photoUri ?: return
        reInspectJob?.cancel()
        reInspectJob =
            viewModelScope.launch {
                val report =
                    withContext(Dispatchers.IO) {
                        runCatching {
                            context.contentResolver.openInputStream(uri)?.use { stream ->
                                ExifScrubberEngine.inspectFromStream(stream, policy)
                            }
                        }.getOrNull()
                    }
                if (report != null) {
                    _uiState.update { it.copy(diffReport = report) }
                }
            }
    }

    private suspend fun resolveFileName(uri: Uri): String = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val value = if (idx >= 0) cursor.getString(idx) else null
                    if (!value.isNullOrBlank()) return@withContext value
                }
            }
        }
        uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() } ?: "photo.jpg"
    }

    private fun commitMaskMutation(newMasks: List<RedactionMask>, status: String? = null) {
        _uiState.update { latest ->
            latest.copy(
                masks = newMasks,
                undoStack = (latest.undoStack + listOf(latest.masks)).takeLast(MAX_UNDO_STEPS),
                redoStack = emptyList(),
                isScanning = false,
                statusMessage = status ?: latest.statusMessage,
            )
        }
        schedulePreviewRender()
    }

    private fun schedulePreviewRender(debounceMs: Long = 0L) {
        if (_uiState.value.originalBitmap == null) return
        previewRenderJob?.cancel()
        previewRenderJob =
            viewModelScope.launch {
                if (debounceMs > 0L) delay(debounceMs)
                val latest = _uiState.value
                val original = latest.originalBitmap ?: return@launch
                val rendered =
                    runCatching { bitmapEngine.renderRedactedBitmap(original, latest.masks) }
                        .onFailure { if (it is CancellationException) throw it }
                        .getOrNull()
                if (rendered != null) {
                    _uiState.update { it.copy(redactedPreviewBitmap = rendered) }
                }
            }
    }

    private fun mergeNewMasks(existing: List<RedactionMask>, incoming: List<RedactionMask>): List<RedactionMask> {
        val out = existing.toMutableList()
        for (candidate in incoming) {
            val duplicatesExisting =
                out.any { it.category == candidate.category && it.rect.iou(candidate.rect) > 0.5f }
            if (!duplicatesExisting) out += candidate
        }
        return out
    }

    private companion object {
        const val MAX_UNDO_STEPS = 20
        const val RENDER_DEBOUNCE_MS = 60L
    }
}
