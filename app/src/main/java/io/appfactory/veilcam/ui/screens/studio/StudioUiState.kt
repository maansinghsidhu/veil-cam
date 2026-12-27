package io.appfactory.veilcam.ui.screens.studio

import android.graphics.Bitmap
import android.net.Uri
import io.appfactory.veilcam.domain.model.ExifPolicyPreset
import io.appfactory.veilcam.domain.model.MetadataDiffReport
import io.appfactory.veilcam.domain.model.PrivacyTelemetry
import io.appfactory.veilcam.domain.model.RedactionMask
import io.appfactory.veilcam.domain.model.RedactionStyle
import io.appfactory.veilcam.domain.processing.ExportResult
import io.appfactory.veilcam.platform.BillingCatalogState
import io.appfactory.veilcam.platform.BillingPlanOption

data class StudioUiState(
    val photoUri: Uri? = null,
    val displayName: String = "",
    val originalBitmap: Bitmap? = null,
    val redactedPreviewBitmap: Bitmap? = null,
    val imageWidth: Int = 0,
    val imageHeight: Int = 0,
    val masks: List<RedactionMask> = emptyList(),
    val undoStack: List<List<RedactionMask>> = emptyList(),
    val redoStack: List<List<RedactionMask>> = emptyList(),
    val selectedMaskId: String? = null,
    val activeStyle: RedactionStyle = RedactionStyle.PIXELATE,
    val activeIntensity: Int = 68,
    val exifPolicy: ExifPolicyPreset = ExifPolicyPreset.FULL_WIPE,
    val diffReport: MetadataDiffReport? = null,
    val isDrawMode: Boolean = false,
    val isPeekingOriginal: Boolean = false,
    val isScanning: Boolean = false,
    val isExporting: Boolean = false,
    val showDiffSheet: Boolean = false,
    val proPromptFeature: String? = null,
    val statusMessage: String? = null,
    val pendingShareUri: Uri? = null,
    val lastExportResult: ExportResult? = null,
    val telemetry: PrivacyTelemetry = PrivacyTelemetry(),
    val hapticsEnabled: Boolean = true,
    val isBillingLive: Boolean = false,
    val selectedBillingPlan: BillingPlanOption = BillingPlanOption.YEARLY,
    val billingCatalog: BillingCatalogState = BillingCatalogState(),
) {
    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()
    val enabledMasksCount: Int get() = masks.count { it.isEnabled }
}
