package io.appfactory.veilcam.ui.screens.vault

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.appfactory.veilcam.R
import io.appfactory.veilcam.data.preferences.UserPreferencesRepository
import io.appfactory.veilcam.data.repository.VeilCamRepository
import io.appfactory.veilcam.domain.model.ExportFormat
import io.appfactory.veilcam.domain.model.RedactionPreset
import io.appfactory.veilcam.domain.model.RedactionStyle
import io.appfactory.veilcam.platform.VeilCamGlanceWidget
import io.appfactory.veilcam.ui.components.localizedPresetName
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

data class CreatePresetRequest(
    val name: String,
    val style: RedactionStyle,
    val intensity: Int,
    val stripGps: Boolean,
    val stripCameraModel: Boolean,
    val detectFaces: Boolean,
    val detectPlates: Boolean,
    val detectText: Boolean,
)

// ViewModel exposes discrete UI intents for VaultScreen
@Suppress("TooManyFunctions")
class VaultViewModel(
    private val context: Context,
    private val repository: VeilCamRepository,
    private val preferencesRepository: UserPreferencesRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(VaultUiState())
    val uiState: StateFlow<VaultUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                repository.telemetry,
                repository.history,
                repository.presets,
                repository.preferences,
            ) { telemetry, history, presets, prefs ->
                _uiState.value.copy(
                    telemetry = telemetry,
                    history = history,
                    presets = presets,
                    activePresetId = prefs.activePresetId,
                )
            }.collect { next -> _uiState.value = next }
        }
    }

    fun selectPreset(preset: RedactionPreset) {
        viewModelScope.launch {
            runCatching {
                preferencesRepository.updateActivePresetId(preset.presetId)
                preferencesRepository.updateDefaultStyle(preset.redactionStyle)
                preferencesRepository.updateDefaultIntensity(preset.blurRadius)
                preferencesRepository.updateDefaultFormat(preset.defaultExportFormat)
                preferencesRepository.updateExportQuality(preset.exportQuality)
                val displayName = localizedPresetName(context, preset)
                _uiState.update {
                    it.copy(statusMessage = context.getString(R.string.vault_status_activated_preset, displayName))
                }
            }.onFailure { err ->
                if (err is CancellationException) throw err
                _uiState.update { it.copy(statusMessage = err.localizedMessage) }
            }
        }
    }

    fun setCreateDialogVisible(visible: Boolean) {
        _uiState.update { it.copy(showCreatePresetDialog = visible) }
    }

    fun createPreset(request: CreatePresetRequest) {
        val fallbackName = context.getString(R.string.vault_default_custom_preset_name)
        val cleanName = request.name.trim().ifBlank { fallbackName }.take(60)
        val now = System.currentTimeMillis()
        val preset =
            RedactionPreset(
                presetId = "preset_${UUID.randomUUID().toString().take(8)}",
                name = cleanName,
                redactionStyle = request.style,
                blurRadius = request.intensity.coerceIn(1, 100),
                stripExif = true,
                stripGps = request.stripGps,
                stripCameraModel = request.stripCameraModel,
                autoDetectFaces = request.detectFaces,
                autoDetectText = request.detectText,
                autoDetectPlates = request.detectPlates,
                defaultExportFormat = ExportFormat.JPEG,
                exportQuality = 92,
                createdAtMs = now,
                updatedAtMs = now,
            )
        viewModelScope.launch {
            runCatching {
                repository.savePreset(preset)
                preferencesRepository.updateActivePresetId(preset.presetId)
                _uiState.update {
                    it.copy(
                        showCreatePresetDialog = false,
                        statusMessage = context.getString(R.string.vault_status_saved_preset, cleanName),
                    )
                }
            }.onFailure { err ->
                if (err is CancellationException) throw err
                _uiState.update { it.copy(statusMessage = err.localizedMessage) }
            }
        }
    }

    fun deletePreset(presetId: String) {
        viewModelScope.launch {
            runCatching {
                repository.deletePreset(presetId)
                _uiState.update { it.copy(statusMessage = context.getString(R.string.vault_status_deleted_preset)) }
            }.onFailure { err ->
                if (err is CancellationException) throw err
                _uiState.update { it.copy(statusMessage = err.localizedMessage) }
            }
        }
    }

    fun deleteHistoryItem(id: Long) {
        viewModelScope.launch {
            repository.deleteHistoryItem(id)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            runCatching {
                repository.clearHistory()
                _uiState.update { it.copy(statusMessage = context.getString(R.string.vault_status_history_cleared)) }
            }.onFailure { err ->
                if (err is CancellationException) throw err
                _uiState.update { it.copy(statusMessage = err.localizedMessage) }
            }
        }
    }

    fun exportBackupJson() {
        viewModelScope.launch {
            runCatching {
                val json = repository.exportBackupJson()
                withContext(Dispatchers.IO) {
                    val dir = File(context.filesDir, "backups").apply { mkdirs() }
                    val file = File(dir, "veilcam_vault_backup_${System.currentTimeMillis()}.json")
                    file.writeText(json, Charsets.UTF_8)
                    if (isRobolectricRuntime()) {
                        runCatching {
                            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                        }.getOrElse { Uri.fromFile(file) }
                    } else {
                        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                    }
                }
            }.onSuccess { uri ->
                _uiState.update {
                    it.copy(
                        pendingBackupShareUri = uri,
                        statusMessage = context.getString(R.string.vault_status_exported_json),
                    )
                }
            }.onFailure { err ->
                if (err is CancellationException) throw err
                _uiState.update {
                    it.copy(
                        statusMessage =
                        err.localizedMessage ?: context.getString(R.string.vault_error_export_failed),
                    )
                }
            }
        }
    }

    fun importBackupUri(uri: Uri) {
        viewModelScope.launch {
            val res =
                runCatching {
                    val raw =
                        withContext(Dispatchers.IO) {
                            context.contentResolver.openInputStream(uri)?.use { stream ->
                                readBoundedUtf8(stream, MAX_BACKUP_BYTES)
                            } ?: error(context.getString(R.string.vault_error_read_backup))
                        }
                    repository.importBackupJson(raw).getOrThrow()
                }
            res.onSuccess { count ->
                runCatching { VeilCamGlanceWidget.refreshAll(context) }
                    .onFailure { if (it is CancellationException) throw it }
                _uiState.update {
                    it.copy(statusMessage = context.getString(R.string.vault_status_imported_records, count))
                }
            }.onFailure { err ->
                if (err is CancellationException) throw err
                _uiState.update {
                    it.copy(
                        statusMessage =
                        err.localizedMessage ?: context.getString(R.string.vault_error_invalid_backup),
                    )
                }
            }
        }
    }

    fun consumePendingBackupShareUri() {
        _uiState.update { it.copy(pendingBackupShareUri = null) }
    }

    fun reportStatus(message: String) {
        _uiState.update { it.copy(statusMessage = message) }
    }

    fun dispose() {
        viewModelScope.cancel()
    }

    private companion object {
        const val MAX_BACKUP_BYTES = 5 * 1024 * 1024
    }
}

private fun readBoundedUtf8(input: java.io.InputStream, maxBytes: Int): String {
    val out = java.io.ByteArrayOutputStream()
    val buf = ByteArray(8192)
    var total = 0
    while (true) {
        val read = input.read(buf)
        if (read <= 0) break
        total += read
        require(total <= maxBytes) { "Backup file exceeds 5 MB safety limit." }
        out.write(buf, 0, read)
    }
    return out.toString(Charsets.UTF_8.name())
}

private fun isRobolectricRuntime(): Boolean = android.os.Build.FINGERPRINT.equals("robolectric", ignoreCase = true)
