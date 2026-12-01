package io.appfactory.veilcam.ui.screens.vault

import android.net.Uri
import io.appfactory.veilcam.domain.model.PrivacyTelemetry
import io.appfactory.veilcam.domain.model.RedactionPreset
import io.appfactory.veilcam.domain.model.ScrubAuditRecord

data class VaultUiState(
    val telemetry: PrivacyTelemetry = PrivacyTelemetry(),
    val history: List<ScrubAuditRecord> = emptyList(),
    val presets: List<RedactionPreset> = emptyList(),
    val activePresetId: String = "preset_social",
    val showCreatePresetDialog: Boolean = false,
    val statusMessage: String? = null,
    val pendingBackupShareUri: Uri? = null,
)
