package io.appfactory.veilcam.ui.screens.vault

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.appfactory.veilcam.R
import io.appfactory.veilcam.domain.model.RedactionPreset
import io.appfactory.veilcam.domain.model.RedactionStyle
import io.appfactory.veilcam.domain.model.ScrubAuditRecord
import io.appfactory.veilcam.ui.components.localizedName
import io.appfactory.veilcam.ui.theme.MonoTelemetryLarge
import io.appfactory.veilcam.ui.theme.MonoTelemetrySmall
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun VaultScreen(
    viewModel: VaultViewModel,
    onApplyPresetToStudio: (RedactionPreset) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val importJsonLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) viewModel.importBackupUri(uri)
        }

    VaultBackupShareEffect(pendingShareUri = state.pendingBackupShareUri, viewModel = viewModel)

    LazyColumn(
        modifier = modifier.padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            VaultHeader(statusMessage = state.statusMessage)
        }
        item {
            LedgerSummaryCard(state = state)
        }
        item {
            VaultBackupRow(
                onExportJson = viewModel::exportBackupJson,
                onImportJson = {
                    runCatching {
                        importJsonLauncher.launch(arrayOf("application/json", "*/*"))
                    }.onFailure {
                        viewModel.reportStatus(context.getString(R.string.error_no_picker_handler))
                    }
                },
            )
        }
        item {
            PresetsSectionHeader(onAddPreset = { viewModel.setCreateDialogVisible(true) })
        }
        items(state.presets, key = { it.presetId }) { preset ->
            PresetCard(
                preset = preset,
                isActive = preset.presetId == state.activePresetId,
                onActivate = {
                    viewModel.selectPreset(preset)
                    onApplyPresetToStudio(preset)
                },
                onDelete = { viewModel.deletePreset(preset.presetId) },
            )
        }
        item {
            HistorySectionHeader(
                hasHistory = state.history.isNotEmpty(),
                onClearAll = viewModel::clearHistory,
            )
        }
        if (state.history.isEmpty()) {
            item { EmptyHistoryCard() }
        } else {
            items(state.history, key = { it.id }) { item ->
                HistoryRow(record = item, onDelete = { viewModel.deleteHistoryItem(item.id) })
            }
        }
    }

    if (state.showCreatePresetDialog) {
        CreatePresetDialog(
            onCreate = viewModel::createPreset,
            onDismiss = { viewModel.setCreateDialogVisible(false) },
        )
    }
}

@Composable
private fun VaultBackupShareEffect(pendingShareUri: android.net.Uri?, viewModel: VaultViewModel) {
    val context = LocalContext.current
    LaunchedEffect(pendingShareUri) {
        val uri = pendingShareUri ?: return@LaunchedEffect
        val share =
            Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        runCatching {
            context.startActivity(
                Intent.createChooser(share, context.getString(R.string.share_chooser_export_vault)),
            )
        }.onFailure {
            viewModel.reportStatus(context.getString(R.string.error_no_share_handler))
        }
        viewModel.consumePendingBackupShareUri()
    }
}

@Composable
private fun VaultHeader(statusMessage: String?) {
    Text(text = stringResource(R.string.vault_title), style = MaterialTheme.typography.headlineMedium)
    Text(
        text = stringResource(R.string.vault_subtitle),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    statusMessage?.let { msg ->
        Spacer(Modifier.height(6.dp))
        Text(text = msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun VaultBackupRow(onExportJson: () -> Unit, onImportJson: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedButton(onClick = onExportJson, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
            Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.vault_btn_export_json),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
        OutlinedButton(onClick = onImportJson, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
            Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.vault_btn_import_json),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun PresetsSectionHeader(onAddPreset: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.vault_presets_header),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.weight(1f).padding(end = 8.dp),
        )
        TextButton(onClick = onAddPreset, modifier = Modifier.heightIn(min = 48.dp)) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text(stringResource(R.string.vault_btn_new_preset))
        }
    }
}

@Composable
private fun HistorySectionHeader(hasHistory: Boolean, onClearAll: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.vault_history_header),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.weight(1f).padding(end = 8.dp),
        )
        if (hasHistory) {
            TextButton(onClick = onClearAll, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.vault_btn_clear_all), color = MaterialTheme.colorScheme.secondary)
            }
        }
    }
}

@Composable
private fun EmptyHistoryCard() {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = stringResource(R.string.vault_empty_history),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LedgerSummaryCard(state: VaultUiState) {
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
                Icon(Icons.Default.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.vault_ledger_title), style = MaterialTheme.typography.titleMedium)
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                maxItemsInEachRow = 2,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.telemetry.totalGpsLeaksBlocked.toString(),
                        style = MonoTelemetryLarge,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                    Text(stringResource(R.string.metric_gps_blocked), style = MaterialTheme.typography.labelSmall)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        state.telemetry.totalExifTagsRemoved.toString(),
                        style = MonoTelemetryLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(stringResource(R.string.metric_exif_stripped), style = MaterialTheme.typography.labelSmall)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        state.telemetry.totalRedactionRegions.toString(),
                        style = MonoTelemetryLarge,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                    Text(
                        stringResource(R.string.vault_metric_regions_veiled),
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(state.telemetry.totalPhotosScrubbed.toString(), style = MonoTelemetryLarge)
                    Text(stringResource(R.string.vault_metric_files), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun PresetCard(preset: RedactionPreset, isActive: Boolean, onActivate: () -> Unit, onDelete: () -> Unit) {
    Surface(
        color =
        if (isActive) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        shape = RoundedCornerShape(14.dp),
        modifier =
        Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                RoundedCornerShape(14.dp),
            )
            .clip(RoundedCornerShape(14.dp))
            .clickable(role = Role.Button, onClick = onActivate),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            val displayName = preset.localizedName()
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = displayName,
                    style = MaterialTheme.typography.titleSmall,
                    color =
                    if (isActive) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                )
                Text(
                    text =
                    stringResource(
                        R.string.vault_preset_summary,
                        stringResource(preset.redactionStyle.labelRes),
                        preset.blurRadius,
                        preset.defaultExportFormat.name,
                        stringResource(if (preset.stripGps) R.string.state_on else R.string.state_off),
                    ),
                    style = MonoTelemetrySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (!preset.presetId.startsWith("preset_social") &&
                !preset.presetId.startsWith("preset_marketplace") &&
                !preset.presetId.startsWith("preset_lockdown")
            ) {
                IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = stringResource(R.string.cd_delete_preset, displayName),
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryRow(record: ScrubAuditRecord, onDelete: () -> Unit) {
    val formatter = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(12.dp),
        modifier =
        Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp)),
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = record.sourceName,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = record.mediaType,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                val historyMeta =
                    stringResource(
                        R.string.vault_history_meta,
                        formatter.format(Date(record.timestampMs)),
                        record.exifTagsStripped,
                        record.totalMasksApplied,
                    ) + if (record.gpsLeakBlocked) stringResource(R.string.vault_history_gps_blocked) else ""
                Text(
                    text = historyMeta,
                    style = MonoTelemetrySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = stringResource(R.string.cd_delete_audit_item, record.sourceName),
                )
            }
        }
    }
}

@Composable
private fun CreatePresetDialog(onCreate: (CreatePresetRequest) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var style by rememberSaveable { mutableStateOf(RedactionStyle.PIXELATE) }
    var stripCamera by rememberSaveable { mutableStateOf(true) }
    var detectFaces by rememberSaveable { mutableStateOf(true) }
    var detectPlates by rememberSaveable { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.vault_dialog_new_preset_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.vault_dialog_preset_name_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    RedactionStyle.entries.forEach { option ->
                        FilterChip(
                            selected = style == option,
                            onClick = { style = option },
                            label = { Text(stringResource(option.labelRes), maxLines = 1) },
                            modifier = Modifier.heightIn(min = 48.dp),
                        )
                    }
                }
                DialogSwitchRow(stringResource(R.string.vault_dialog_strip_camera), stripCamera) { stripCamera = it }
                DialogSwitchRow(stringResource(R.string.vault_dialog_detect_faces), detectFaces) { detectFaces = it }
                DialogSwitchRow(stringResource(R.string.vault_dialog_detect_plates), detectPlates) { detectPlates = it }
            }
        },
        confirmButton = {
            Button(onClick = {
                onCreate(
                    CreatePresetRequest(
                        name = name,
                        style = style,
                        intensity = 70,
                        stripGps = true,
                        stripCameraModel = stripCamera,
                        detectFaces = detectFaces,
                        detectPlates = detectPlates,
                        detectText = false,
                    ),
                )
            }) {
                Text(stringResource(R.string.vault_dialog_save_preset))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun DialogSwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier =
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(1f).padding(end = 12.dp),
        )
        Switch(checked = checked, onCheckedChange = null)
    }
}
