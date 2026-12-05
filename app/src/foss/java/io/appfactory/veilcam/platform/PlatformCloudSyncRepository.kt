package io.appfactory.veilcam.platform

import io.appfactory.veilcam.domain.model.PrivacyTelemetry
import io.appfactory.veilcam.domain.model.RedactionPreset

/**
 * 100% offline FOSS stub: zero network calls, zero Firebase SDK dependencies.
 */
class PlatformCloudSyncRepository : CloudSyncRepository {
    override val isCloudSyncSupported: Boolean = false

    override suspend fun syncTenantMetadata(
        accountState: AccountState,
        presets: List<RedactionPreset>,
        telemetry: PrivacyTelemetry,
        appVersion: String,
    ): Result<CloudSyncOutcome> = Result.success(
        CloudSyncOutcome(
            syncedAtMs = System.currentTimeMillis(),
            destinationPath = "Local Device Only (FOSS)",
            presetsSynced = presets.size,
            summary = "FOSS builds keep all ${presets.size} preset(s) and telemetry 100% offline.",
        ),
    )

    override suspend fun deleteUserCloudData(uid: String): Result<Unit> = Result.success(Unit)
}
