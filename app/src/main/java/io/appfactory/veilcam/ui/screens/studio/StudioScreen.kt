package io.appfactory.veilcam.ui.screens.studio

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.semantics.Role
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.appfactory.veilcam.R
import io.appfactory.veilcam.domain.model.RedactionStyle
import io.appfactory.veilcam.platform.AppTier
import io.appfactory.veilcam.ui.components.DarkroomCanvas
import io.appfactory.veilcam.ui.components.MaskChipStrip
import io.appfactory.veilcam.ui.components.MetadataDiffSheet
import io.appfactory.veilcam.ui.components.ProPreviewSheet
import io.appfactory.veilcam.ui.theme.MonoTelemetrySmall
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun StudioScreen(viewModel: StudioViewModel, triggerPhotoPickerSignal: Int, modifier: Modifier = Modifier) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val tier by viewModel.tier.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val isPro = tier == AppTier.PRO
    var pendingCameraUri by rememberSaveable { mutableStateOf<Uri?>(null) }

    val pickPhotoLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) viewModel.loadPhoto(uri)
        }
    val takePhotoLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { captured ->
            val target = pendingCameraUri
            if (captured && target != null) {
                viewModel.loadPhoto(target, "Camera_${System.currentTimeMillis()}.jpg")
            }
        }
    val legacyWritePermissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) viewModel.exportPhoto(saveToGallery = true, openShareSheet = false)
        }

    val launchPicker: () -> Unit = {
        runCatching {
            pickPhotoLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }.onFailure {
            viewModel.reportStatus(context.getString(R.string.error_no_picker_handler))
        }
    }

    LaunchedEffect(state.lastExportResult) {
        if (state.lastExportResult != null && state.hapticsEnabled) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    StudioLaunchEffects(
        triggerSignal = triggerPhotoPickerSignal,
        pendingShareUri = state.pendingShareUri,
        onLaunchPicker = launchPicker,
        onShareClean = { shareUri ->
            shareCleanedImage(context, shareUri) {
                viewModel.reportStatus(context.getString(R.string.error_no_share_handler))
            }
            viewModel.consumePendingShareUri()
        },
    )

    StudioContentFrame(
        state = state,
        isPro = isPro,
        viewModel = viewModel,
        onPickPhoto = launchPicker,
        onTakePhoto = {
            scope.launch {
                val uri = withContext(Dispatchers.IO) { runCatching { createTempCameraUri(context) }.getOrNull() }
                if (uri == null) {
                    viewModel.reportStatus(context.getString(R.string.error_no_camera_handler))
                    return@launch
                }
                pendingCameraUri = uri
                runCatching { takePhotoLauncher.launch(uri) }
                    .onFailure { viewModel.reportStatus(context.getString(R.string.error_no_camera_handler)) }
            }
        },
        onRequestSaveClean = {
            requestSaveCleanPhoto(
                context = context,
                permissionLauncher = legacyWritePermissionLauncher,
                viewModel = viewModel,
            )
        },
        modifier = modifier,
    )
    StudioDialogs(state = state, isPro = isPro, viewModel = viewModel)
}

private fun shareCleanedImage(context: android.content.Context, shareUri: Uri, onError: () -> Unit) {
    val shareIntent =
        Intent(Intent.ACTION_SEND).apply {
            type = "image/*"
            putExtra(Intent.EXTRA_STREAM, shareUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    runCatching {
        context.startActivity(
            Intent.createChooser(shareIntent, context.getString(R.string.share_chooser_clean_forward)),
        )
    }.onFailure { onError() }
}

private fun requestSaveCleanPhoto(
    context: android.content.Context,
    permissionLauncher: androidx.activity.result.ActivityResultLauncher<String>,
    viewModel: StudioViewModel,
) {
    val needsLegacyPerm =
        Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
            PackageManager.PERMISSION_GRANTED
    if (needsLegacyPerm) {
        runCatching { permissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE) }
            .onFailure { viewModel.reportStatus(context.getString(R.string.pipeline_error_permission_denied)) }
    } else {
        viewModel.exportPhoto(saveToGallery = true, openShareSheet = false)
    }
}

@Composable
private fun StudioContentFrame(
    state: StudioUiState,
    isPro: Boolean,
    viewModel: StudioViewModel,
    onPickPhoto: () -> Unit,
    onTakePhoto: () -> Unit,
    onRequestSaveClean: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize()) {
        if (state.originalBitmap == null) {
            StudioEmptyContactTray(
                state = state,
                isPro = isPro,
                onPickPhoto = onPickPhoto,
                onTakePhoto = onTakePhoto,
                onLoadSample = viewModel::loadSamplePhoto,
            )
        } else {
            StudioActiveWorkbench(
                state = state,
                isPro = isPro,
                viewModel = viewModel,
                onRequestSaveClean = onRequestSaveClean,
            )
        }
        StudioBusyOverlay(
            isScanning = state.isScanning,
            isExporting = state.isExporting,
            modifier = Modifier.align(Alignment.Center),
        )
    }
}

@Composable
private fun StudioLaunchEffects(
    triggerSignal: Int,
    pendingShareUri: Uri?,
    onLaunchPicker: () -> Unit,
    onShareClean: (Uri) -> Unit,
) {
    LaunchedEffect(triggerSignal) {
        if (triggerSignal > 0) onLaunchPicker()
    }
    LaunchedEffect(pendingShareUri) {
        pendingShareUri?.let(onShareClean)
    }
}

@Composable
private fun StudioBusyOverlay(isScanning: Boolean, isExporting: Boolean, modifier: Modifier = Modifier) {
    if (!isScanning && !isExporting) return
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(14.dp)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.5.dp,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text =
                stringResource(
                    if (isExporting) R.string.studio_busy_scrubbing else R.string.studio_busy_scanning,
                ),
                style = MaterialTheme.typography.titleSmall,
            )
        }
    }
}

@Composable
private fun StudioDialogs(state: StudioUiState, isPro: Boolean, viewModel: StudioViewModel) {
    val report = state.diffReport
    if (state.showDiffSheet && report != null) {
        MetadataDiffSheet(
            report = report,
            isPro = isPro,
            onSelectPolicy = viewModel::selectExifPolicy,
            onDismiss = { viewModel.setDiffSheetVisible(false) },
        )
    }
    state.proPromptFeature?.let { featureName ->
        ProPreviewSheet(
            featureTitle = featureName,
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
private fun StudioActiveWorkbench(
    state: StudioUiState,
    isPro: Boolean,
    viewModel: StudioViewModel,
    onRequestSaveClean: () -> Unit,
) {
    val configuration = LocalConfiguration.current
    val isLandscapeWide =
        configuration.orientation == Configuration.ORIENTATION_LANDSCAPE && configuration.screenWidthDp >= 600

    Column(modifier = Modifier.fillMaxSize()) {
        WorkbenchTelemetryTopBar(state = state, viewModel = viewModel)
        if (isLandscapeWide) {
            Row(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                WorkbenchCanvasColumn(
                    state = state,
                    viewModel = viewModel,
                    modifier = Modifier.weight(1.2f).fillMaxHeight(),
                )
                Column(modifier = Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState())) {
                    WorkbenchControlDeck(
                        state = state,
                        isPro = isPro,
                        viewModel = viewModel,
                        onRequestSaveClean = onRequestSaveClean,
                    )
                }
            }
        } else {
            Column(modifier = Modifier.weight(1f).fillMaxWidth()) {
                WorkbenchCanvasColumn(
                    state = state,
                    viewModel = viewModel,
                    modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                )
                WorkbenchControlDeck(
                    state = state,
                    isPro = isPro,
                    viewModel = viewModel,
                    onRequestSaveClean = onRequestSaveClean,
                )
            }
        }
    }
}

@Composable
private fun WorkbenchCanvasColumn(state: StudioUiState, viewModel: StudioViewModel, modifier: Modifier = Modifier) {
    val bitmap = state.originalBitmap ?: return
    Column(modifier = modifier) {
        DarkroomCanvas(
            originalBitmap = bitmap,
            redactedPreviewBitmap = state.redactedPreviewBitmap,
            masks = state.masks,
            selectedMaskId = state.selectedMaskId,
            isDrawMode = state.isDrawMode,
            isPeekingOriginal = state.isPeekingOriginal,
            hapticsEnabled = state.hapticsEnabled,
            onToggleMask = viewModel::toggleMask,
            onSelectMask = viewModel::selectMask,
            onAddManualRect = viewModel::addManualRect,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.height(6.dp))
        MaskChipStrip(
            masks = state.masks,
            selectedMaskId = state.selectedMaskId,
            onToggleMask = viewModel::toggleMask,
            onDeleteMask = viewModel::deleteMask,
        )
    }
}

@Composable
private fun WorkbenchTelemetryTopBar(state: StudioUiState, viewModel: StudioViewModel) {
    val leaksCount = state.diffReport?.strippedCount ?: 0
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.weight(1f).padding(end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = viewModel::clearPhoto, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Default.Close, contentDescription = stringResource(R.string.cd_close_photo))
            }
            ExifDiffPill(leaksCount = leaksCount, onClick = { viewModel.setDiffSheetVisible(true) })
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "${state.imageWidth}×${state.imageHeight}",
                style = MonoTelemetrySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                modifier = Modifier.padding(end = 4.dp),
            )
            IconButton(onClick = viewModel::undo, enabled = state.canUndo, modifier = Modifier.size(48.dp)) {
                Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = stringResource(R.string.cd_undo_redaction))
            }
            IconButton(onClick = viewModel::redo, enabled = state.canRedo, modifier = Modifier.size(48.dp)) {
                Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = stringResource(R.string.cd_redo_redaction))
            }
            LoupePeekButton(
                isPeeking = state.isPeekingOriginal,
                hapticsEnabled = state.hapticsEnabled,
                onPeekChange = viewModel::setPeekingOriginal,
            )
        }
    }
}

@Composable
private fun ExifDiffPill(leaksCount: Int, onClick: () -> Unit) {
    val bg =
        if (leaksCount > 0) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.tertiaryContainer
        }
    val fg =
        if (leaksCount > 0) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onTertiaryContainer
        }
    val inspectCd = stringResource(R.string.cd_inspect_exif_diff, leaksCount)
    Surface(
        color = bg,
        shape = RoundedCornerShape(10.dp),
        modifier =
        Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = inspectCd },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AnimatedContent(targetState = leaksCount, label = "leakCounter") { count ->
                Text(
                    text =
                    if (count > 0) {
                        stringResource(R.string.studio_exif_leaks_diff, count)
                    } else {
                        stringResource(R.string.studio_exif_clean_diff)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun LoupePeekButton(isPeeking: Boolean, hapticsEnabled: Boolean, onPeekChange: (Boolean) -> Unit) {
    val haptics = LocalHapticFeedback.current
    val peekCd = stringResource(R.string.cd_loupe_peek)
    val peekAction = stringResource(R.string.cd_loupe_peek_action)
    Surface(
        color = if (isPeeking) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(10.dp),
        modifier =
        Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .pointerInput(hapticsEnabled) {
                detectTapGestures(
                    onPress = {
                        if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onPeekChange(true)
                        tryAwaitRelease()
                        onPeekChange(false)
                    },
                )
            }
            .semantics {
                role = Role.Button
                contentDescription = peekCd
                onClick(label = peekAction) {
                    onPeekChange(!isPeeking)
                    true
                }
            },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Default.Visibility,
                contentDescription = null,
                tint = if (isPeeking) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun WorkbenchControlDeck(
    state: StudioUiState,
    isPro: Boolean,
    viewModel: StudioViewModel,
    onRequestSaveClean: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        state.statusMessage?.let { msg ->
            Text(
                text = msg,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
        AutoScanPillRow(isPro = isPro, isDrawMode = state.isDrawMode, viewModel = viewModel)
        RedactionStyleRow(
            activeStyle = state.activeStyle,
            hapticsEnabled = state.hapticsEnabled,
            onSelectStyle = viewModel::updateStyle,
        )
        if (state.activeStyle != RedactionStyle.SOLID_BLACK) {
            val strengthCd = stringResource(R.string.cd_redaction_strength)
            val strengthStateCd = stringResource(R.string.cd_percent_value, state.activeIntensity)
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.studio_strength_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Slider(
                    value = state.activeIntensity.toFloat(),
                    onValueChange = { viewModel.updateIntensity(it.toInt()) },
                    valueRange = 10f..100f,
                    colors =
                    SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                    ),
                    modifier =
                    Modifier
                        .weight(1f)
                        .padding(horizontal = 10.dp)
                        .semantics {
                            contentDescription = strengthCd
                            stateDescription = strengthStateCd
                        },
                )
                Text(
                    stringResource(R.string.percent_format, state.activeIntensity),
                    style = MonoTelemetrySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        ExportActionRow(
            onSaveClean = onRequestSaveClean,
            onCleanAndForward = { viewModel.exportPhoto(saveToGallery = false, openShareSheet = true) },
        )
    }
}

@Composable
private fun AutoScanPillRow(isPro: Boolean, isDrawMode: Boolean, viewModel: StudioViewModel) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilterChip(
            selected = false,
            onClick = { viewModel.scanCategory(detectFaces = true) },
            label = { Text(stringResource(R.string.scan_chip_faces)) },
            leadingIcon = { Icon(Icons.Default.Face, contentDescription = null, modifier = Modifier.size(16.dp)) },
            modifier = Modifier.heightIn(min = 48.dp),
        )
        FilterChip(
            selected = false,
            onClick = { viewModel.scanCategory(detectPlates = true) },
            label = {
                Text(stringResource(if (isPro) R.string.scan_chip_plates else R.string.scan_chip_plates_pro))
            },
            leadingIcon = {
                Icon(
                    if (isPro) Icons.Default.DirectionsCar else Icons.Default.Lock,
                    contentDescription = null,
                    tint = if (isPro) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
            },
            modifier = Modifier.heightIn(min = 48.dp),
        )
        FilterChip(
            selected = false,
            onClick = { viewModel.scanCategory(detectPiiAndQr = true) },
            label = {
                Text(stringResource(if (isPro) R.string.scan_chip_pii_qr else R.string.scan_chip_pii_qr_pro))
            },
            leadingIcon = {
                Icon(
                    if (isPro) Icons.Default.QrCodeScanner else Icons.Default.Lock,
                    contentDescription = null,
                    tint = if (isPro) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
            },
            modifier = Modifier.heightIn(min = 48.dp),
        )
        FilterChip(
            selected = isDrawMode,
            onClick = { viewModel.setDrawMode(!isDrawMode) },
            label = {
                Text(stringResource(if (isDrawMode) R.string.scan_chip_drawing_box else R.string.scan_chip_draw_box))
            },
            leadingIcon = {
                Icon(Icons.Default.AddBox, contentDescription = null, modifier = Modifier.size(16.dp))
            },
            colors =
            FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
            modifier = Modifier.heightIn(min = 48.dp),
        )
    }
}

@Composable
private fun RedactionStyleRow(
    activeStyle: RedactionStyle,
    hapticsEnabled: Boolean,
    onSelectStyle: (RedactionStyle) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RedactionStyle.entries.forEach { style ->
            val selected = activeStyle == style
            val bg =
                if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer
            val fg =
                if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
            Surface(
                color = bg,
                shape = RoundedCornerShape(10.dp),
                modifier =
                Modifier
                    .widthIn(min = 78.dp)
                    .heightIn(min = 48.dp)
                    .border(
                        1.dp,
                        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        RoundedCornerShape(10.dp),
                    )
                    .clip(RoundedCornerShape(10.dp))
                    .selectable(selected = selected, role = Role.Tab) {
                        if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectStyle(style)
                    },
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                    Text(
                        text = stringResource(style.labelRes),
                        style = MaterialTheme.typography.labelLarge,
                        color = fg,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun ExportActionRow(onSaveClean: () -> Unit, onCleanAndForward: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedButton(onClick = onSaveClean, modifier = Modifier.weight(1f).heightIn(min = 50.dp)) {
            Icon(Icons.Default.SaveAlt, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.studio_btn_save_clean),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
        Button(
            onClick = onCleanAndForward,
            colors =
            ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
            modifier = Modifier.weight(1.25f).heightIn(min = 50.dp),
        ) {
            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.share_clean_forward),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private fun createTempCameraUri(context: android.content.Context): Uri {
    val dir = File(context.cacheDir, "camera_captures").apply { mkdirs() }
    val file = File(dir, "capture_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}
