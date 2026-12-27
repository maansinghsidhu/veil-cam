package io.appfactory.veilcam.ui.screens.settings

import android.app.Activity
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.appfactory.veilcam.BuildConfig
import io.appfactory.veilcam.R
import io.appfactory.veilcam.data.preferences.UserPreferencesRepository
import io.appfactory.veilcam.data.repository.VeilCamRepository
import io.appfactory.veilcam.domain.model.ExportFormat
import io.appfactory.veilcam.domain.model.RedactionStyle
import io.appfactory.veilcam.domain.model.ThemeMode
import io.appfactory.veilcam.platform.AccountAuthRepository
import io.appfactory.veilcam.platform.AppTier
import io.appfactory.veilcam.platform.CloudSyncRepository
import io.appfactory.veilcam.platform.EntitlementRepository
import io.appfactory.veilcam.platform.RecentLoginRequiredException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Suppress("TooManyFunctions")
class SettingsViewModel(
    private val context: Context,
    private val repository: VeilCamRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val entitlementRepository: EntitlementRepository,
    private val accountAuthRepository: AccountAuthRepository,
    private val cloudSyncRepository: CloudSyncRepository,
) : ViewModel() {
    private val _uiState =
        MutableStateFlow(
            SettingsUiState(
                isBillingLive = entitlementRepository.isBillingLive,
                isFirebaseConfigured = accountAuthRepository.isFirebaseConfigured,
                isCloudSyncSupported = cloudSyncRepository.isCloudSyncSupported,
            ),
        )
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                repository.preferences,
                entitlementRepository.tier,
                entitlementRepository.source,
                accountAuthRepository.accountState,
            ) { prefs, tier, source, account ->
                _uiState.value.copy(
                    preferences = prefs,
                    tier = tier,
                    entitlementSource = source,
                    accountState = account,
                    isFirebaseConfigured = accountAuthRepository.isFirebaseConfigured,
                )
            }.collect { next -> _uiState.value = next }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesRepository.updateThemeMode(mode) }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.updateDynamicColor(enabled) }
    }

    fun setDefaultStyle(style: RedactionStyle) {
        viewModelScope.launch { preferencesRepository.updateDefaultStyle(style) }
    }

    fun setDefaultIntensity(intensity: Int) {
        viewModelScope.launch { preferencesRepository.updateDefaultIntensity(intensity) }
    }

    fun setDefaultFormat(format: ExportFormat) {
        viewModelScope.launch { preferencesRepository.updateDefaultFormat(format) }
    }

    fun setExportQuality(quality: Int) {
        viewModelScope.launch { preferencesRepository.updateExportQuality(quality) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.updateHapticsEnabled(enabled) }
    }

    fun setAutoScanFacesOnLoad(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.updateAutoScanFacesOnLoad(enabled) }
    }

    fun setPreviewTier(tier: AppTier) {
        viewModelScope.launch {
            entitlementRepository.setPreviewTier(tier)
        }
    }

    fun signIn(activity: Activity?) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncing = true, syncStatusMessage = null) }
            accountAuthRepository.signIn(activity)
                .onSuccess { signedIn ->
                    _uiState.update {
                        it.copy(
                            isSyncing = false,
                            syncStatusMessage =
                            context.getString(R.string.settings_status_signed_in, signedIn.provider),
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isSyncing = false,
                            syncStatusMessage =
                            err.localizedMessage ?: context.getString(R.string.settings_status_signin_cancelled),
                        )
                    }
                }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            accountAuthRepository.signOut()
            _uiState.update {
                it.copy(syncStatusMessage = context.getString(R.string.settings_status_signed_out))
            }
        }
    }

    fun deleteAccount() {
        if (_uiState.value.isSyncing) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncing = true, syncStatusMessage = null) }
            accountAuthRepository
                .deleteAccount { uid -> cloudSyncRepository.deleteUserCloudData(uid) }
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            isSyncing = false,
                            syncStatusMessage = context.getString(R.string.settings_status_account_deleted),
                        )
                    }
                }.onFailure { err ->
                    val msg =
                        if (err is RecentLoginRequiredException) {
                            context.getString(R.string.settings_status_reauth_required)
                        } else {
                            err.localizedMessage
                                ?: context.getString(R.string.settings_status_delete_account_failed)
                        }
                    _uiState.update {
                        it.copy(
                            isSyncing = false,
                            syncStatusMessage = msg,
                        )
                    }
                }
        }
    }

    fun reportSyncLinkError(message: String) {
        _uiState.update { it.copy(syncStatusMessage = message) }
    }

    fun reportPrivacyLinkError(message: String) {
        _uiState.update { it.copy(privacyStatusMessage = message) }
    }

    fun clearPrivacyLinkError() {
        _uiState.update { it.copy(privacyStatusMessage = null) }
    }

    fun syncTenantMetadata() {
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncing = true, syncStatusMessage = null) }
            try {
                val presets = repository.presets.first()
                val telemetry = repository.telemetry.first()
                cloudSyncRepository.syncTenantMetadata(
                    accountState = accountAuthRepository.accountState.value,
                    presets = presets,
                    telemetry = telemetry,
                    appVersion = BuildConfig.VERSION_NAME,
                ).onSuccess { outcome ->
                    _uiState.update {
                        it.copy(
                            isSyncing = false,
                            syncStatusMessage = "${outcome.summary} (${outcome.destinationPath})",
                        )
                    }
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isSyncing = false,
                            syncStatusMessage =
                            err.localizedMessage ?: context.getString(R.string.settings_status_sync_deferred),
                        )
                    }
                }
            } catch (ce: CancellationException) {
                _uiState.update { it.copy(isSyncing = false) }
                throw ce
            } catch (err: Throwable) {
                _uiState.update {
                    it.copy(
                        isSyncing = false,
                        syncStatusMessage =
                        err.localizedMessage ?: context.getString(R.string.settings_status_sync_deferred),
                    )
                }
            }
        }
    }

    fun dispose() {
        viewModelScope.cancel()
    }
}
