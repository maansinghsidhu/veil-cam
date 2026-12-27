package io.appfactory.veilcam.ui.screens.settings

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.appfactory.veilcam.BuildConfig
import io.appfactory.veilcam.R
import io.appfactory.veilcam.domain.model.ExportFormat
import io.appfactory.veilcam.domain.model.RedactionStyle
import io.appfactory.veilcam.domain.model.ThemeMode
import io.appfactory.veilcam.platform.AccountState
import io.appfactory.veilcam.platform.AppLocaleManager
import io.appfactory.veilcam.platform.AppTier
import io.appfactory.veilcam.platform.TenantConfig
import io.appfactory.veilcam.ui.components.DarkroomSegmentedControl
import io.appfactory.veilcam.ui.components.SegmentedOption
import io.appfactory.veilcam.ui.theme.MonoTelemetrySmall

@Composable
fun SettingsScreen(viewModel: SettingsViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = context.findActivity()
    var showLanguageDialog by rememberSaveable { mutableStateOf(false) }
    var showPrivacyDialog by rememberSaveable { mutableStateOf(false) }
    var showDeleteAccountDialog by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier =
        modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = stringResource(R.string.settings_title),
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.semantics { heading() },
        )

        if (BuildConfig.DEBUG || BuildConfig.FLAVOR == "foss") {
            TierPreviewSection(state = state, onSelectTier = viewModel::setPreviewTier)
        }
        AppearanceSection(state = state, viewModel = viewModel)
        LanguageSectionCard(onOpenLanguagePicker = { showLanguageDialog = true })
        DefaultsSection(state = state, viewModel = viewModel)
        AccountAndTenantSyncSection(
            state = state,
            onSignIn = { viewModel.signIn(activity) },
            onSignOut = viewModel::signOut,
            onSync = viewModel::syncTenantMetadata,
            onRequestDeleteAccount = { showDeleteAccountDialog = true },
            onOpenDeletePortal = {
                openExternalUrl(context, DELETE_ACCOUNT_PORTAL_URL, viewModel::reportSyncLinkError)
            },
        )
        PrivacyGuaranteeCard(
            state = state,
            onOpenPrivacyDialog = {
                viewModel.clearPrivacyLinkError()
                showPrivacyDialog = true
            },
            onOpenWebPolicy = {
                openExternalUrl(context, PRIVACY_POLICY_URL, viewModel::reportPrivacyLinkError)
            },
        )
    }

    if (showLanguageDialog) {
        LanguagePickerDialog(onDismiss = { showLanguageDialog = false })
    }
    if (showPrivacyDialog) {
        PrivacyPolicyDialog(
            errorMessage = state.privacyStatusMessage,
            onOpenWebPolicy = {
                openExternalUrl(context, PRIVACY_POLICY_URL, viewModel::reportPrivacyLinkError)
            },
            onDismiss = { showPrivacyDialog = false },
        )
    }
    if (showDeleteAccountDialog) {
        DeleteAccountConfirmDialog(
            onConfirmDelete = {
                showDeleteAccountDialog = false
                viewModel.deleteAccount()
            },
            onDismiss = { showDeleteAccountDialog = false },
        )
    }
}

@Composable
private fun TierPreviewSection(state: SettingsUiState, onSelectTier: (AppTier) -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        modifier =
        Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp)),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.settings_tier_title),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                )
                Text(
                    text =
                    stringResource(
                        if (state.isBillingLive) R.string.settings_billing_live else R.string.settings_billing_off,
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Text(
                text = stringResource(R.string.settings_tier_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            DarkroomSegmentedControl(
                options =
                listOf(
                    SegmentedOption(AppTier.FREE, stringResource(R.string.settings_tier_free)),
                    SegmentedOption(AppTier.PRO, stringResource(R.string.settings_tier_pro)),
                ),
                selectedValue = state.tier,
                onSelect = onSelectTier,
            )
        }
    }
}

@Composable
private fun AppearanceSection(state: SettingsUiState, viewModel: SettingsViewModel) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        modifier =
        Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp)),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.settings_appearance_title), style = MaterialTheme.typography.titleMedium)
            DarkroomSegmentedControl(
                options = ThemeMode.entries.map { SegmentedOption(it, stringResource(it.labelRes)) },
                selectedValue = state.preferences.themeMode,
                onSelect = viewModel::setThemeMode,
            )
            SettingSwitchRow(
                title = stringResource(R.string.settings_dynamic_color_title),
                subtitle = stringResource(R.string.settings_dynamic_color_subtitle),
                checked = state.preferences.dynamicColor,
                onCheckedChange = viewModel::setDynamicColor,
            )
            SettingSwitchRow(
                title = stringResource(R.string.settings_haptics_title),
                subtitle = stringResource(R.string.settings_haptics_subtitle),
                checked = state.preferences.hapticsEnabled,
                onCheckedChange = viewModel::setHapticsEnabled,
            )
        }
    }
}

@Composable
private fun LanguageSectionCard(onOpenLanguagePicker: () -> Unit) {
    val context = LocalContext.current
    val currentLanguage =
        AppLocaleManager.displayNameForTag(
            AppLocaleManager.getSelectedLocaleTag(context),
            stringResource(R.string.language_system_default),
        )
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        modifier =
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onOpenLanguagePicker),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Outlined.Language, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.settings_language_title),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        text = currentLanguage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Text(
                text = stringResource(R.string.settings_language_change),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun LanguagePickerDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val currentTag = AppLocaleManager.getSelectedLocaleTag(context)
    val options =
        listOf(AppLocaleManager.SYSTEM_DEFAULT_TAG to stringResource(R.string.language_system_default)) +
            AppLocaleManager.supportedLocales.map { it.languageTag to it.nativeName }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_language_dialog_title)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                for ((tag, label) in options) {
                    val selected = currentTag.equals(tag, ignoreCase = true)
                    Row(
                        modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(
                                selected = selected,
                                role = Role.RadioButton,
                                onClick = {
                                    onDismiss()
                                    context.findActivity()?.let { activity ->
                                        AppLocaleManager.setApplicationLocale(activity, tag)
                                    }
                                },
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = selected, onClick = null)
                        Spacer(Modifier.width(8.dp))
                        Text(label, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
private fun DefaultsSection(state: SettingsUiState, viewModel: SettingsViewModel) {
    val qualityCd = stringResource(R.string.cd_export_quality)
    val qualityStateCd = stringResource(R.string.cd_percent_value, state.preferences.exportQuality)
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        modifier =
        Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp)),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.settings_defaults_title), style = MaterialTheme.typography.titleMedium)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RedactionStyle.entries.forEach { style ->
                    FilterChip(
                        selected = state.preferences.defaultStyle == style,
                        onClick = { viewModel.setDefaultStyle(style) },
                        label = { Text(stringResource(style.labelRes), maxLines = 1) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ExportFormat.entries.forEach { fmt ->
                    FilterChip(
                        selected = state.preferences.defaultFormat == fmt,
                        onClick = { viewModel.setDefaultFormat(fmt) },
                        label = { Text(fmt.name, maxLines = 1) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.settings_export_quality), style = MaterialTheme.typography.bodySmall)
                Slider(
                    value = state.preferences.exportQuality.toFloat(),
                    onValueChange = { viewModel.setExportQuality(it.toInt()) },
                    valueRange = 50f..100f,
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
                            contentDescription = qualityCd
                            stateDescription = qualityStateCd
                        },
                )
                Text(
                    stringResource(R.string.percent_format, state.preferences.exportQuality),
                    style = MonoTelemetrySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            SettingSwitchRow(
                title = stringResource(R.string.settings_auto_scan_faces_title),
                subtitle = stringResource(R.string.settings_auto_scan_faces_subtitle),
                checked = state.preferences.autoScanFacesOnLoad,
                onCheckedChange = viewModel::setAutoScanFacesOnLoad,
            )
        }
    }
}

@Composable
private fun AccountAndTenantSyncSection(
    state: SettingsUiState,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onSync: () -> Unit,
    onRequestDeleteAccount: () -> Unit,
    onOpenDeletePortal: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        modifier =
        Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp)),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.CloudSync, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.settings_sync_title), style = MaterialTheme.typography.titleMedium)
            }
            Text(
                text =
                stringResource(
                    R.string.settings_channel_tenant,
                    state.distributionChannel,
                    TenantConfig.APP_TENANT_ID,
                ),
                style = MonoTelemetrySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (state.isFossBuild) {
                Text(
                    text = stringResource(R.string.settings_foss_sync_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            } else {
                PlayAccountSyncContent(
                    state = state,
                    onSignIn = onSignIn,
                    onSignOut = onSignOut,
                    onSync = onSync,
                    onRequestDeleteAccount = onRequestDeleteAccount,
                    onOpenDeletePortal = onOpenDeletePortal,
                )
            }
        }
    }
}

@Composable
private fun PlayAccountSyncContent(
    state: SettingsUiState,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onSync: () -> Unit,
    onRequestDeleteAccount: () -> Unit,
    onOpenDeletePortal: () -> Unit,
) {
    when (val acc = state.accountState) {
        AccountState.SignedOut -> {
            Text(
                text = stringResource(R.string.settings_play_sync_desc, TenantConfig.APP_TENANT_ID),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                onClick = onSignIn,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.settings_btn_sign_in))
            }
        }
        is AccountState.SignedIn -> {
            Text(
                text = "${acc.displayName} (${acc.provider})",
                style = MaterialTheme.typography.bodyMedium,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onSync,
                    enabled = !state.isSyncing,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) {
                    Text(
                        stringResource(
                            if (state.isSyncing) R.string.settings_btn_syncing else R.string.settings_btn_sync_presets,
                        ),
                    )
                }
                OutlinedButton(
                    onClick = onSignOut,
                    enabled = !state.isSyncing,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.settings_btn_sign_out))
                }
            }
            OutlinedButton(
                onClick = onRequestDeleteAccount,
                enabled = !state.isSyncing,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.settings_btn_delete_account))
            }
        }
    }
    TextButton(
        onClick = onOpenDeletePortal,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
    ) {
        Text(stringResource(R.string.settings_btn_delete_account_portal))
    }
    state.syncStatusMessage?.let { msg ->
        Text(
            text = msg,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun PrivacyGuaranteeCard(
    state: SettingsUiState,
    onOpenPrivacyDialog: () -> Unit,
    onOpenWebPolicy: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        modifier =
        Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp)),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Shield,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.settings_privacy_title), style = MaterialTheme.typography.titleSmall)
            }
            Text(
                text = stringResource(R.string.settings_privacy_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onOpenPrivacyDialog,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) {
                    Text(
                        text = stringResource(R.string.settings_btn_privacy_policy),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                }
                TextButton(
                    onClick = onOpenWebPolicy,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(
                        text = stringResource(R.string.settings_btn_open_web_policy),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            state.privacyStatusMessage?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Text(
                text =
                stringResource(
                    R.string.settings_build_tenant,
                    state.distributionChannel,
                    TenantConfig.APP_TENANT_ID,
                ),
                style = MonoTelemetrySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PrivacyPolicyDialog(errorMessage: String?, onOpenWebPolicy: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_privacy_dialog_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(R.string.settings_privacy_dialog_summary),
                    style = MaterialTheme.typography.bodySmall,
                )
                TextButton(
                    onClick = onOpenWebPolicy,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.settings_btn_open_web_policy))
                }
                errorMessage?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun DeleteAccountConfirmDialog(onConfirmDelete: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_delete_dialog_title)) },
        text = {
            Text(
                text = stringResource(R.string.settings_delete_dialog_body),
                style = MaterialTheme.typography.bodySmall,
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirmDelete,
                colors =
                ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.settings_delete_dialog_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

private fun openExternalUrl(context: Context, url: String, onError: (String) -> Unit) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
    runCatching {
        context.startActivity(intent)
    }.onFailure {
        onError(context.getString(R.string.error_no_browser_handler))
    }
}

private const val PRIVACY_POLICY_URL =
    "https://maansinghsidhu.github.io/northfield-software-ltd/privacy-policy.html#veil-cam"
private const val DELETE_ACCOUNT_PORTAL_URL =
    "https://maansinghsidhu.github.io/northfield-software-ltd/delete-account.html#veil-cam"

@Composable
private fun SettingSwitchRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier =
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}
