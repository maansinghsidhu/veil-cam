package io.appfactory.veilcam.ui.screens.settings

import android.app.Activity
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.appfactory.veilcam.domain.model.ExportFormat
import io.appfactory.veilcam.domain.model.RedactionStyle
import io.appfactory.veilcam.domain.model.ThemeMode
import io.appfactory.veilcam.platform.AccountState
import io.appfactory.veilcam.platform.AppTier
import io.appfactory.veilcam.platform.TenantConfig
import io.appfactory.veilcam.ui.components.DarkroomSegmentedControl
import io.appfactory.veilcam.ui.components.SegmentedOption
import io.appfactory.veilcam.ui.theme.MonoTelemetrySmall

@Composable
fun SettingsScreen(viewModel: SettingsViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = context as? Activity

    Column(
        modifier =
        modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(text = "Studio Settings", style = MaterialTheme.typography.headlineMedium)

        TierPreviewSection(state = state, onSelectTier = viewModel::setPreviewTier)
        AppearanceSection(state = state, viewModel = viewModel)
        DefaultsSection(state = state, viewModel = viewModel)
        AccountAndTenantSyncSection(
            state = state,
            onSignIn = { viewModel.signIn(activity) },
            onSignOut = viewModel::signOut,
            onSync = viewModel::syncTenantMetadata,
        )
        PrivacyGuaranteeCard(state = state)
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
                Text("Tier & Pro Preview", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = if (state.isBillingLive) "PLAY BILLING LIVE" else "BILLING OFF (QA MODE)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Text(
                text =
                "Switch between Free and Pro Preview at runtime to test Plates, PII/QR auto-redaction, " +
                    "50-photo Batch Scrub, Marketplace/Lockdown presets, and MP4 Video Veil.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            DarkroomSegmentedControl(
                options =
                listOf(
                    SegmentedOption(AppTier.FREE, "Free Tier"),
                    SegmentedOption(AppTier.PRO, "Pro Preview"),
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
            Text("Darkroom Appearance", style = MaterialTheme.typography.titleMedium)
            DarkroomSegmentedControl(
                options = ThemeMode.entries.map { SegmentedOption(it, it.label) },
                selectedValue = state.preferences.themeMode,
                onSelect = viewModel::setThemeMode,
            )
            SettingSwitchRow(
                title = "Material You Dynamic Color",
                subtitle = "Opt-in wallpaper tinting (off preserves Darkroom palette)",
                checked = state.preferences.dynamicColor,
                onCheckedChange = viewModel::setDynamicColor,
            )
            SettingSwitchRow(
                title = "Shutter-Detent Haptics",
                subtitle = "Tactile feedback on mask toggles, drawing, and loupe peek",
                checked = state.preferences.hapticsEnabled,
                onCheckedChange = viewModel::setHapticsEnabled,
            )
        }
    }
}

@Composable
private fun DefaultsSection(state: SettingsUiState, viewModel: SettingsViewModel) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        modifier =
        Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp)),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Redaction & Export Defaults", style = MaterialTheme.typography.titleMedium)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RedactionStyle.entries.forEach { style ->
                    FilterChip(
                        selected = state.preferences.defaultStyle == style,
                        onClick = { viewModel.setDefaultStyle(style) },
                        label = { Text(style.label, maxLines = 1) },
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
                Text("Export Quality", style = MaterialTheme.typography.bodySmall)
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
                            contentDescription = "Export quality"
                            stateDescription = "${state.preferences.exportQuality} percent"
                        },
                )
                Text(
                    "${state.preferences.exportQuality}%",
                    style = MonoTelemetrySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            SettingSwitchRow(
                title = "Auto-Scan Faces on Photo Load",
                subtitle = "Automatically bracket human faces when opening a photo",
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
                Text("Optional Preset Sync", style = MaterialTheme.typography.titleMedium)
            }
            Text(
                text = "Channel: ${state.distributionChannel} · Tenant: ${TenantConfig.APP_TENANT_ID}",
                style = MonoTelemetrySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (state.isFossBuild) {
                Text(
                    text =
                    "FOSS builds are 100% offline with zero Google Play Services, zero Firebase, " +
                        "and zero network permissions. Use Audit Vault -> Export JSON for backups.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            } else {
                PlayAccountSyncContent(
                    state = state,
                    onSignIn = onSignIn,
                    onSignOut = onSignOut,
                    onSync = onSync,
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
) {
    when (val acc = state.accountState) {
        AccountState.SignedOut -> {
            Text(
                text =
                "Optional Google Sign-In syncs only redaction presets and aggregate telemetry " +
                    "under /tenants/${TenantConfig.APP_TENANT_ID}/users/{uid}/...",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                onClick = onSignIn,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text("Sign in with Google (Optional)")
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
                    Text(if (state.isSyncing) "Syncing…" else "Sync Presets")
                }
                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Sign Out")
                }
            }
        }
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
private fun PrivacyGuaranteeCard(state: SettingsUiState) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        modifier =
        Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp)),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Shield,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text("100% On-Device Privacy Architecture", style = MaterialTheme.typography.titleSmall)
            }
            Text(
                text =
                "Zero ads, zero trackers, zero unredacted cloud uploads. All blur, pixel mosaic, " +
                    "EXIF/GPS scrubbing, face/plate/PII/QR detection, and MP4 encoding run locally on your device.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Build: ${state.distributionChannel} · Tenant: ${TenantConfig.APP_TENANT_ID}",
                style = MonoTelemetrySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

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
