package io.appfactory.veilcam.ui.screens.settings

import io.appfactory.veilcam.domain.model.UserPreferences
import io.appfactory.veilcam.platform.AccountState
import io.appfactory.veilcam.platform.AppTier
import io.appfactory.veilcam.platform.DistributionInfo
import io.appfactory.veilcam.platform.EntitlementSource

data class SettingsUiState(
    val preferences: UserPreferences = UserPreferences(),
    val tier: AppTier = AppTier.FREE,
    val entitlementSource: EntitlementSource = EntitlementSource.DEFAULT_FREE,
    val isBillingLive: Boolean = false,
    val accountState: AccountState = AccountState.SignedOut,
    val isFirebaseConfigured: Boolean = false,
    val isCloudSyncSupported: Boolean = false,
    val isSyncing: Boolean = false,
    val syncStatusMessage: String? = null,
    val privacyStatusMessage: String? = null,
    val distributionChannel: String = DistributionInfo.CHANNEL,
    val isFossBuild: Boolean = DistributionInfo.IS_FOSS,
)
