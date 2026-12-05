package io.appfactory.veilcam.platform

import io.appfactory.veilcam.domain.model.PrivacyTelemetry
import io.appfactory.veilcam.domain.model.RedactionPreset

data class CloudSyncOutcome(
    val syncedAtMs: Long,
    val destinationPath: String,
    val presetsSynced: Int,
    val summary: String,
)

/**
 * Optional tenant-isolated cloud sync for presets and non-PII scrub telemetry.
 * Scoped strictly under `/tenants/veil-cam/users/{uid}/...` in Play builds and
 * offline-only in FOSS builds.
 */
interface CloudSyncRepository {
    val isCloudSyncSupported: Boolean

    suspend fun syncTenantMetadata(
        accountState: AccountState,
        presets: List<RedactionPreset>,
        telemetry: PrivacyTelemetry,
        appVersion: String,
    ): Result<CloudSyncOutcome>

    suspend fun deleteUserCloudData(uid: String): Result<Unit>
}
