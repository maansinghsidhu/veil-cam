package io.appfactory.veilcam.ui.screens.pipeline

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.appfactory.veilcam.R
import io.appfactory.veilcam.domain.model.BatchScrubSummary
import io.appfactory.veilcam.domain.model.ExifPolicyPreset
import io.appfactory.veilcam.domain.model.RedactionStyle
import io.appfactory.veilcam.domain.processing.BatchScrubPipeline
import io.appfactory.veilcam.domain.video.VideoInspectionSummary
import io.appfactory.veilcam.domain.video.VideoRedactionResult
import io.appfactory.veilcam.platform.AppTier
import io.appfactory.veilcam.ui.components.DarkroomCanvas
import io.appfactory.veilcam.ui.components.DarkroomSegmentedControl
import io.appfactory.veilcam.ui.components.MaskChipStrip
import io.appfactory.veilcam.ui.components.ProPreviewSheet
import io.appfactory.veilcam.ui.components.SegmentedOption
import io.appfactory.veilcam.ui.theme.MonoTelemetrySmall
import java.util.Locale

@Composable
fun PipelineScreen(viewModel: PipelineViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val tier by viewModel.tier.collectAsStateWithLifecycle()
    val isPro = tier == AppTier.PRO

    Column(
        modifier =
        modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        PipelineHeader(isPro = isPro)
        DarkroomSegmentedControl(
            options = PipelineMode.entries.map { SegmentedOption(it, stringResource(it.labelRes)) },
            selectedValue = state.mode,
            onSelect = viewModel::setMode,
        )
        when (state.mode) {
            PipelineMode.BATCH_PHOTOS -> BatchSection(state = state, isPro = isPro, viewModel = viewModel)
            PipelineMode.MP4_VIDEO -> VideoSection(state = state, isPro = isPro, viewModel = viewModel)
        }
    }

    state.proPromptFeature?.let { feature ->
        ProPreviewSheet(
            featureTitle = feature,
            onEnableProPreview = viewModel::enableProPreview,
            onDismiss = viewModel::dismissProPrompt,
            isBillingLive = state.isBillingLive,
            selectedPlan = state.selectedBillingPlan,
            billingCatalog = state.billingCatalog,
            onSelectPlan = viewModel::selectBillingPlan,
            onUpgradePlan = viewModel::purchasePlan,
            onRestorePurchases = viewModel::restorePurchases,
            onRefreshBilling = viewModel::refreshBilling,
        )
    }
}

@Composable
private fun PipelineHeader(isPro: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(text = stringResource(R.string.pipeline_title), style = MaterialTheme.typography.headlineMedium)
            Text(
                text = stringResource(R.string.pipeline_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (!isPro) {
            Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(8.dp)) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Default.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(13.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        stringResource(R.string.badge_pro),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        }
    }
}

@Composable
private fun BatchSection(state: PipelineUiState, isPro: Boolean, viewModel: PipelineViewModel) {
    val context = LocalContext.current
    val batchPicker =
        rememberLauncherForActivityResult(
            ActivityResultContracts.PickMultipleVisualMedia(BatchScrubPipeline.MAX_BATCH_SIZE),
        ) { uris ->
            if (uris.isNotEmpty()) viewModel.setBatchPhotos(uris)
        }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        modifier =
        Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp)),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            BatchQueuePickerRow(
                selectedCount = state.selectedPhotoUris.size,
                onPickPhotos = {
                    runCatching {
                        batchPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }.onFailure {
                        viewModel.reportBatchError(context.getString(R.string.error_no_picker_handler))
                    }
                },
            )
            BatchOptionsControls(state = state, viewModel = viewModel)
            BatchRunControls(state = state, isPro = isPro, viewModel = viewModel)
        }
    }

    state.batchError?.let { err ->
        Text(text = err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
    }
    state.batchSummary?.let { summary ->
        BatchSummaryCard(summary = summary, onShareError = viewModel::reportBatchError)
    }
}

@Composable
private fun BatchQueuePickerRow(selectedCount: Int, onPickPhotos: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.pipeline_batch_queue_title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f).padding(end = 8.dp),
        )
        Text(
            text = stringResource(R.string.pipeline_queue_count, selectedCount, BatchScrubPipeline.MAX_BATCH_SIZE),
            style = MonoTelemetrySmall,
            color = MaterialTheme.colorScheme.primary,
        )
    }
    OutlinedButton(onClick = onPickPhotos, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Icon(Icons.Default.Collections, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            if (selectedCount == 0) {
                stringResource(R.string.pipeline_btn_pick_batch)
            } else {
                stringResource(R.string.pipeline_btn_replace_batch, selectedCount)
            },
        )
    }
}

@Composable
private fun BatchOptionsControls(state: PipelineUiState, viewModel: PipelineViewModel) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilterChip(
            selected = state.detectFaces,
            onClick = { viewModel.toggleBatchOption(faces = !state.detectFaces) },
            label = { Text(stringResource(R.string.scan_chip_faces)) },
            modifier = Modifier.heightIn(min = 48.dp),
        )
        FilterChip(
            selected = state.detectPlates,
            onClick = { viewModel.toggleBatchOption(plates = !state.detectPlates) },
            label = { Text(stringResource(R.string.scan_chip_plates)) },
            modifier = Modifier.heightIn(min = 48.dp),
        )
        FilterChip(
            selected = state.detectPiiAndQr,
            onClick = { viewModel.toggleBatchOption(piiAndQr = !state.detectPiiAndQr) },
            label = { Text(stringResource(R.string.scan_chip_pii_qr)) },
            modifier = Modifier.heightIn(min = 48.dp),
        )
    }
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        RedactionStyle.entries.forEach { style ->
            FilterChip(
                selected = state.batchStyle == style,
                onClick = { viewModel.updateBatchStyle(style) },
                label = { Text(stringResource(style.labelRes), maxLines = 1) },
                modifier = Modifier.heightIn(min = 48.dp),
            )
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ExifPolicyPreset.entries.forEach { policy ->
            FilterChip(
                selected = state.batchPolicy == policy,
                onClick = { viewModel.updateBatchPolicy(policy) },
                label = { Text(stringResource(policy.labelRes), maxLines = 1) },
                modifier = Modifier.heightIn(min = 48.dp),
            )
        }
    }
    Row(
        modifier =
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(
                value = state.saveBatchToGallery,
                role = Role.Switch,
                onValueChange = { viewModel.toggleBatchOption(saveToGallery = it) },
            ),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.pipeline_save_to_gallery),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f).padding(end = 12.dp),
        )
        Switch(
            checked = state.saveBatchToGallery,
            onCheckedChange = null,
        )
    }
}

@Composable
private fun BatchRunControls(state: PipelineUiState, isPro: Boolean, viewModel: PipelineViewModel) {
    if (state.isBatchRunning) {
        val prog = state.batchProgress
        val fraction = if (prog != null && prog.total > 0) prog.completed.toFloat() / prog.total else 0f
        LinearProgressIndicator(
            progress = { fraction },
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val done = prog?.completed ?: 0
            val total = prog?.total ?: 0
            Text(
                stringResource(R.string.pipeline_batch_progress, done, total, prog?.currentLabel.orEmpty()),
                style = MonoTelemetrySmall,
                modifier = Modifier.weight(1f).padding(end = 8.dp),
            )
            OutlinedButton(
                onClick = viewModel::cancelBatch,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(stringResource(R.string.action_cancel)) }
        }
    } else {
        Button(
            onClick = viewModel::runBatchScrub,
            enabled = state.selectedPhotoUris.isNotEmpty() || !isPro,
            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
        ) {
            Icon(Icons.Default.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                stringResource(
                    if (isPro) R.string.pipeline_btn_scrub_queue else R.string.pipeline_btn_unlock_batch,
                ),
            )
        }
        if (isPro && state.selectedPhotoUris.isEmpty()) {
            Text(
                text = stringResource(R.string.pipeline_batch_empty_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun BatchSummaryCard(summary: BatchScrubSummary, onShareError: (String) -> Unit) {
    val context = LocalContext.current
    Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.pipeline_batch_complete, summary.succeeded, summary.totalInput),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
            )
            Text(
                text =
                stringResource(
                    R.string.pipeline_batch_stats,
                    summary.totalTagsStripped,
                    summary.gpsLeaksBlocked,
                    summary.totalMasksApplied,
                ),
                style = MonoTelemetrySmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
            )
            if (summary.outputUris.isNotEmpty()) {
                Button(
                    onClick = {
                        val uris = ArrayList(summary.outputUris.map(Uri::parse))
                        val share =
                            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                                type = "image/*"
                                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                        runCatching {
                            context.startActivity(
                                Intent.createChooser(
                                    share,
                                    context.getString(R.string.share_chooser_forward_batch),
                                ),
                            )
                        }.onFailure {
                            onShareError(context.getString(R.string.error_no_share_handler))
                        }
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.pipeline_btn_share_batch, summary.outputUris.size))
                }
            }
        }
    }
}

@Composable
private fun VideoSection(state: PipelineUiState, isPro: Boolean, viewModel: PipelineViewModel) {
    val context = LocalContext.current
    val videoPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) {
                viewModel.loadVideo(uri, uri.lastPathSegment?.substringAfterLast('/') ?: "clip.mp4")
            }
        }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        modifier =
        Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp)),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Movie, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.pipeline_video_title), style = MaterialTheme.typography.titleMedium)
            }
            OutlinedButton(
                onClick = {
                    runCatching {
                        videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                    }.onFailure {
                        viewModel.reportVideoError(context.getString(R.string.error_no_picker_handler))
                    }
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Icon(Icons.Default.PlayCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(state.videoSummary?.displayName ?: stringResource(R.string.pipeline_btn_pick_video))
            }

            val summary = state.videoSummary
            val frame = state.previewFrameOriginal
            if (summary != null && frame != null) {
                VideoPreviewStage(
                    summary = summary,
                    frame = frame,
                    state = state,
                    isPro = isPro,
                    viewModel = viewModel,
                )
            }
        }
    }

    state.videoError?.let { err ->
        Text(text = err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
    }
    state.videoResult?.let { result ->
        VideoResultCard(result = result, onShareError = viewModel::reportVideoError)
    }
}

@Composable
private fun VideoPreviewStage(
    summary: VideoInspectionSummary,
    frame: android.graphics.Bitmap,
    state: PipelineUiState,
    isPro: Boolean,
    viewModel: PipelineViewModel,
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("${summary.width}×${summary.height}", style = MonoTelemetrySmall)
        Text(
            text =
            stringResource(
                if (summary.hasLocationMetadata) {
                    R.string.pipeline_video_gps_present
                } else {
                    R.string.pipeline_video_no_gps
                },
            ),
            style = MaterialTheme.typography.labelSmall,
            color =
            if (summary.hasLocationMetadata) {
                MaterialTheme.colorScheme.secondary
            } else {
                MaterialTheme.colorScheme.tertiary
            },
        )
    }
    DarkroomCanvas(
        originalBitmap = frame,
        redactedPreviewBitmap = state.previewFrameRedacted,
        masks = state.videoMasks,
        selectedMaskId = state.selectedVideoMaskId,
        isDrawMode = state.isVideoDrawMode,
        isPeekingOriginal = false,
        hapticsEnabled = true,
        onToggleMask = viewModel::toggleVideoMask,
        onSelectMask = {},
        onAddManualRect = viewModel::addVideoMaskRect,
        modifier = Modifier.height(220.dp),
    )
    MaskChipStrip(
        masks = state.videoMasks,
        selectedMaskId = state.selectedVideoMaskId,
        onToggleMask = viewModel::toggleVideoMask,
        onDeleteMask = viewModel::deleteVideoMask,
    )
    VideoTimelineStrip(summary = summary, positionMs = state.previewPositionMs, onScrub = viewModel::scrubVideoPosition)
    VideoExportControls(state = state, isPro = isPro, viewModel = viewModel)
}

@Composable
private fun VideoTimelineStrip(summary: VideoInspectionSummary, positionMs: Long, onScrub: (Long) -> Unit) {
    if (summary.timelineThumbnails.isNotEmpty()) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            items(summary.timelineThumbnails) { thumb ->
                val bmp = remember(thumb) { thumb.asImageBitmap() }
                Image(
                    bitmap = bmp,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(width = 64.dp, height = 40.dp).clip(RoundedCornerShape(6.dp)),
                )
            }
        }
    }
    val playbackCd = stringResource(R.string.cd_video_playback_position)
    val playbackStateCd =
        stringResource(R.string.cd_video_position_of, formatMs(positionMs), formatMs(summary.durationMs))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(text = formatMs(positionMs), style = MonoTelemetrySmall)
        Slider(
            value = positionMs.toFloat(),
            onValueChange = { onScrub(it.toLong()) },
            valueRange = 0f..summary.durationMs.coerceAtLeast(100L).toFloat(),
            colors =
            SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
            ),
            modifier =
            Modifier
                .weight(1f)
                .padding(horizontal = 8.dp)
                .semantics {
                    contentDescription = playbackCd
                    stateDescription = playbackStateCd
                },
        )
        Text(text = formatMs(summary.durationMs), style = MonoTelemetrySmall)
    }
}

@Composable
private fun VideoExportControls(state: PipelineUiState, isPro: Boolean, viewModel: PipelineViewModel) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedButton(
            onClick = viewModel::scanCurrentVideoFrame,
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.pipeline_btn_scan_frame), maxLines = 1)
        }
        FilterChip(
            selected = state.autoTrackFacesPerFrame,
            onClick = { viewModel.setVideoAutoTrack(faces = !state.autoTrackFacesPerFrame) },
            label = { Text(stringResource(R.string.pipeline_chip_track_faces), maxLines = 1) },
            modifier = Modifier.heightIn(min = 48.dp),
        )
        FilterChip(
            selected = state.autoTrackPlatesPerFrame,
            onClick = { viewModel.setVideoAutoTrack(plates = !state.autoTrackPlatesPerFrame) },
            label = { Text(stringResource(R.string.scan_chip_plates), maxLines = 1) },
            modifier = Modifier.heightIn(min = 48.dp),
        )
    }
    if (state.isVideoExporting) {
        val vp = state.videoProgress
        val frac = if (vp != null && vp.totalFrames > 0) vp.currentFrame.toFloat() / vp.totalFrames else 0f
        LinearProgressIndicator(
            progress = { frac },
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            stringResource(R.string.pipeline_video_encoding, vp?.currentFrame ?: 0, vp?.totalFrames ?: 0),
            style = MonoTelemetrySmall,
        )
    } else {
        Button(onClick = viewModel::exportRedactedVideo, modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)) {
            Text(
                stringResource(
                    if (isPro) R.string.pipeline_btn_export_video else R.string.pipeline_btn_unlock_video,
                ),
            )
        }
    }
}

@Composable
private fun VideoResultCard(result: VideoRedactionResult, onShareError: (String) -> Unit) {
    val context = LocalContext.current
    Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.pipeline_video_ready, result.framesProcessed),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
            )
            Button(
                onClick = {
                    val share =
                        Intent(Intent.ACTION_SEND).apply {
                            type = "video/mp4"
                            putExtra(Intent.EXTRA_STREAM, result.shareUri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                    runCatching {
                        context.startActivity(
                            Intent.createChooser(share, context.getString(R.string.share_chooser_redacted_mp4)),
                        )
                    }.onFailure {
                        onShareError(context.getString(R.string.error_no_share_handler))
                    }
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.pipeline_btn_share_video))
            }
        }
    }
}

private fun formatMs(ms: Long): String {
    val totalSec = ms / 1000
    val min = totalSec / 60
    val sec = totalSec % 60
    return String.format(Locale.US, "%02d:%02d", min, sec)
}
