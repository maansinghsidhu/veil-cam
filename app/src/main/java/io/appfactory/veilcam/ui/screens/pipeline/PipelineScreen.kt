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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
            options = PipelineMode.entries.map { SegmentedOption(it, it.label) },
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
            Text(text = "Batch & Video Veil", style = MaterialTheme.typography.headlineMedium)
            Text(
                text = "High-volume offline scrubbing & MP4 frame redaction",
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
                        "PRO",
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
                    batchPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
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
        BatchSummaryCard(summary = summary)
    }
}

@Composable
private fun BatchQueuePickerRow(selectedCount: Int, onPickPhotos: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = "Multi-Photo Queue", style = MaterialTheme.typography.titleMedium)
        Text(
            text = "$selectedCount / ${BatchScrubPipeline.MAX_BATCH_SIZE}",
            style = MonoTelemetrySmall,
            color = MaterialTheme.colorScheme.primary,
        )
    }
    OutlinedButton(onClick = onPickPhotos, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Icon(Icons.Default.Collections, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(if (selectedCount == 0) "Pick Up to 50 Photos" else "Replace Queue ($selectedCount selected)")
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
            label = { Text("Faces") },
            modifier = Modifier.heightIn(min = 48.dp),
        )
        FilterChip(
            selected = state.detectPlates,
            onClick = { viewModel.toggleBatchOption(plates = !state.detectPlates) },
            label = { Text("Plates") },
            modifier = Modifier.heightIn(min = 48.dp),
        )
        FilterChip(
            selected = state.detectPiiAndQr,
            onClick = { viewModel.toggleBatchOption(piiAndQr = !state.detectPiiAndQr) },
            label = { Text("PII & QR") },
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
                label = { Text(style.label, maxLines = 1) },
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
                label = { Text(policy.label, maxLines = 1) },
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
            text = "Save copies to Pictures/VeilCam",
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
            Text("$done/$total • ${prog?.currentLabel.orEmpty()}", style = MonoTelemetrySmall)
            OutlinedButton(onClick = viewModel::cancelBatch) { Text("Cancel") }
        }
    } else {
        Button(
            onClick = viewModel::runBatchScrub,
            enabled = state.selectedPhotoUris.isNotEmpty() || !isPro,
            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
        ) {
            Icon(Icons.Default.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(if (isPro) "Scrub Queue Offline" else "Unlock Batch Scrub (Pro Preview)")
        }
        if (isPro && state.selectedPhotoUris.isEmpty()) {
            Text(
                text = "Pick at least one photo above to enable batch scrubbing.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun BatchSummaryCard(summary: BatchScrubSummary) {
    val context = LocalContext.current
    Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Batch Complete: ${summary.succeeded}/${summary.totalInput} Cleaned",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
            )
            Text(
                text =
                "EXIF Stripped: ${summary.totalTagsStripped} · " +
                    "GPS Blocked: ${summary.gpsLeaksBlocked} · Masks: ${summary.totalMasksApplied}",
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
                            context.startActivity(Intent.createChooser(share, "Forward Cleaned Batch"))
                        }
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Share All ${summary.outputUris.size} Cleaned Photos")
                }
            }
        }
    }
}

@Composable
private fun VideoSection(state: PipelineUiState, isPro: Boolean, viewModel: PipelineViewModel) {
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
                Text("Local MP4 Frame Redaction", style = MaterialTheme.typography.titleMedium)
            }
            OutlinedButton(
                onClick = {
                    videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Icon(Icons.Default.PlayCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(state.videoSummary?.displayName ?: "Pick Local MP4 Video")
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
        VideoResultCard(result = result)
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
            text = if (summary.hasLocationMetadata) "GPS METADATA PRESENT" else "No GPS Tag",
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
                    contentDescription = "Video playback position"
                    stateDescription = "${formatMs(positionMs)} of ${formatMs(summary.durationMs)}"
                },
        )
        Text(text = formatMs(summary.durationMs), style = MonoTelemetrySmall)
    }
}

@Composable
private fun VideoExportControls(state: PipelineUiState, isPro: Boolean, viewModel: PipelineViewModel) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = viewModel::scanCurrentVideoFrame,
            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
        ) {
            Text("Scan Frame")
        }
        FilterChip(
            selected = state.autoTrackFacesPerFrame,
            onClick = { viewModel.setVideoAutoTrack(faces = !state.autoTrackFacesPerFrame) },
            label = { Text("Track Faces") },
            modifier = Modifier.heightIn(min = 48.dp),
        )
        FilterChip(
            selected = state.autoTrackPlatesPerFrame,
            onClick = { viewModel.setVideoAutoTrack(plates = !state.autoTrackPlatesPerFrame) },
            label = { Text("Plates") },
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
        Text("Encoding frame ${vp?.currentFrame ?: 0}/${vp?.totalFrames ?: 0}…", style = MonoTelemetrySmall)
    } else {
        Button(onClick = viewModel::exportRedactedVideo, modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)) {
            Text(if (isPro) "Export Clean MP4" else "Unlock Video Veil (Pro Preview)")
        }
    }
}

@Composable
private fun VideoResultCard(result: VideoRedactionResult) {
    val context = LocalContext.current
    Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Clean MP4 Ready (${result.framesProcessed} frames · Metadata Stripped)",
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
                        context.startActivity(Intent.createChooser(share, "Share Redacted MP4"))
                    }
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text("Share Clean MP4")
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
