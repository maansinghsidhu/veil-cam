package io.appfactory.veilcam.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BurstMode
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PhotoFilter
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import io.appfactory.veilcam.AppContainer
import io.appfactory.veilcam.R
import io.appfactory.veilcam.VeilCamApplication
import io.appfactory.veilcam.domain.model.ThemeMode
import io.appfactory.veilcam.domain.model.UserPreferences
import io.appfactory.veilcam.ui.screens.pipeline.PipelineMode
import io.appfactory.veilcam.ui.screens.pipeline.PipelineScreen
import io.appfactory.veilcam.ui.screens.pipeline.PipelineViewModel
import io.appfactory.veilcam.ui.screens.settings.SettingsScreen
import io.appfactory.veilcam.ui.screens.settings.SettingsViewModel
import io.appfactory.veilcam.ui.screens.studio.StudioScreen
import io.appfactory.veilcam.ui.screens.studio.StudioViewModel
import io.appfactory.veilcam.ui.screens.vault.VaultScreen
import io.appfactory.veilcam.ui.screens.vault.VaultViewModel
import io.appfactory.veilcam.ui.theme.VeilCamTheme
import kotlinx.coroutines.launch

enum class VeilCamTab(val label: String, val icon: ImageVector) {
    STUDIO("Studio", Icons.Default.PhotoFilter),
    PIPELINE("Batch & Video", Icons.Default.BurstMode),
    VAULT("Vault", Icons.Default.History),
    SETTINGS("Settings", Icons.Default.Settings),
    ;

    @get:StringRes
    val labelRes: Int
        get() =
            when (this) {
                STUDIO -> R.string.nav_studio
                PIPELINE -> R.string.nav_pipeline
                VAULT -> R.string.nav_vault
                SETTINGS -> R.string.nav_settings
            }
}

sealed interface LaunchCommand {
    data object None : LaunchCommand

    data class OpenPhoto(val uri: Uri, val label: String) : LaunchCommand

    data class OpenBatch(val uris: List<Uri>) : LaunchCommand

    data class OpenVideo(val uri: Uri, val label: String) : LaunchCommand

    data object OpenQuickScrubPicker : LaunchCommand

    data object OpenBatchTab : LaunchCommand

    data object OpenVideoTab : LaunchCommand
}

private class VeilCamViewModels(
    val studio: StudioViewModel,
    val pipeline: PipelineViewModel,
    val vault: VaultViewModel,
    val settings: SettingsViewModel,
)

@Composable
fun AppRoot(
    launchCommand: LaunchCommand = LaunchCommand.None,
    onConsumeLaunchCommand: () -> Unit = {},
    onDarkThemeChanged: (Boolean) -> Unit = {},
    containerOverride: AppContainer? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val container =
        remember(context, containerOverride) {
            containerOverride
                ?: (context.applicationContext as? VeilCamApplication)?.container
                ?: AppContainer(context)
        }
    val prefs by container.repository.preferences.collectAsStateWithLifecycle(initialValue = UserPreferences())
    val darkTheme = resolveDarkTheme(prefs.themeMode)
    LaunchedEffect(darkTheme) { onDarkThemeChanged(darkTheme) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, container) {
        if (!container.entitlementRepository.isBillingLive) return@DisposableEffect onDispose {}
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    lifecycleOwner.lifecycleScope.launch {
                        container.entitlementRepository.refreshEntitlements()
                    }
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    VeilCamTheme(darkTheme = darkTheme, dynamicColor = prefs.dynamicColor) {
        val vms = rememberVeilCamViewModels(context.applicationContext, container)
        var selectedTab by rememberSaveable { mutableStateOf(VeilCamTab.STUDIO) }
        var pickerSignal by rememberSaveable { mutableIntStateOf(0) }

        HandleLaunchCommandEffect(
            launchCommand = launchCommand,
            vms = vms,
            onSelectTab = { selectedTab = it },
            onTriggerPicker = { pickerSignal++ },
            onConsumeLaunchCommand = onConsumeLaunchCommand,
        )

        BackHandler(enabled = selectedTab != VeilCamTab.STUDIO) {
            selectedTab = VeilCamTab.STUDIO
        }

        VeilCamAdaptiveScaffold(
            selectedTab = selectedTab,
            onSelectTab = { selectedTab = it },
            vms = vms,
            pickerSignal = pickerSignal,
            modifier = modifier,
        )
    }
}

@Composable
private fun rememberVeilCamViewModels(
    appContext: android.content.Context,
    container: AppContainer,
): VeilCamViewModels {
    val owner = LocalViewModelStoreOwner.current
    return remember(owner, container) {
        val factory = createVeilCamViewModelFactory(appContext, container)
        val keyPrefix = "veilcam_${System.identityHashCode(container)}_"
        if (owner != null) {
            val provider = ViewModelProvider(owner, factory)
            VeilCamViewModels(
                studio = provider["${keyPrefix}studio", StudioViewModel::class.java],
                pipeline = provider["${keyPrefix}pipeline", PipelineViewModel::class.java],
                vault = provider["${keyPrefix}vault", VaultViewModel::class.java],
                settings = provider["${keyPrefix}settings", SettingsViewModel::class.java],
            )
        } else {
            VeilCamViewModels(
                studio = factory.create(StudioViewModel::class.java),
                pipeline = factory.create(PipelineViewModel::class.java),
                vault = factory.create(VaultViewModel::class.java),
                settings = factory.create(SettingsViewModel::class.java),
            )
        }
    }
}

private fun createVeilCamViewModelFactory(
    appContext: android.content.Context,
    container: AppContainer,
): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = when {
        modelClass.isAssignableFrom(StudioViewModel::class.java) ->
            StudioViewModel(
                context = appContext,
                repository = container.repository,
                bitmapEngine = container.bitmapEngine,
                visionAnalyzer = container.visionAnalyzer,
                entitlementRepository = container.entitlementRepository,
            ) as T
        modelClass.isAssignableFrom(PipelineViewModel::class.java) ->
            PipelineViewModel(context = appContext, container = container) as T
        modelClass.isAssignableFrom(VaultViewModel::class.java) ->
            VaultViewModel(
                context = appContext,
                repository = container.repository,
                preferencesRepository = container.preferencesRepository,
            ) as T
        modelClass.isAssignableFrom(SettingsViewModel::class.java) ->
            SettingsViewModel(
                context = appContext,
                repository = container.repository,
                preferencesRepository = container.preferencesRepository,
                entitlementRepository = container.entitlementRepository,
                accountAuthRepository = container.accountAuthRepository,
                cloudSyncRepository = container.cloudSyncRepository,
            ) as T
        else -> error("Unknown ViewModel class: ${modelClass.name}")
    }
}

@Composable
private fun resolveDarkTheme(themeMode: ThemeMode): Boolean = when (themeMode) {
    ThemeMode.DARK -> true
    ThemeMode.LIGHT -> false
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
}

@Composable
private fun HandleLaunchCommandEffect(
    launchCommand: LaunchCommand,
    vms: VeilCamViewModels,
    onSelectTab: (VeilCamTab) -> Unit,
    onTriggerPicker: () -> Unit,
    onConsumeLaunchCommand: () -> Unit,
) {
    LaunchedEffect(launchCommand) {
        when (launchCommand) {
            LaunchCommand.None -> Unit
            is LaunchCommand.OpenPhoto -> {
                onSelectTab(VeilCamTab.STUDIO)
                vms.studio.loadPhoto(launchCommand.uri, launchCommand.label)
                onConsumeLaunchCommand()
            }
            is LaunchCommand.OpenBatch -> {
                onSelectTab(VeilCamTab.PIPELINE)
                vms.pipeline.setBatchPhotos(launchCommand.uris)
                onConsumeLaunchCommand()
            }
            is LaunchCommand.OpenVideo -> {
                onSelectTab(VeilCamTab.PIPELINE)
                vms.pipeline.loadVideo(launchCommand.uri, launchCommand.label)
                onConsumeLaunchCommand()
            }
            LaunchCommand.OpenQuickScrubPicker -> {
                onSelectTab(VeilCamTab.STUDIO)
                onTriggerPicker()
                onConsumeLaunchCommand()
            }
            LaunchCommand.OpenBatchTab -> {
                onSelectTab(VeilCamTab.PIPELINE)
                vms.pipeline.setMode(PipelineMode.BATCH_PHOTOS)
                onConsumeLaunchCommand()
            }
            LaunchCommand.OpenVideoTab -> {
                onSelectTab(VeilCamTab.PIPELINE)
                vms.pipeline.setMode(PipelineMode.MP4_VIDEO)
                onConsumeLaunchCommand()
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun VeilCamAdaptiveScaffold(
    selectedTab: VeilCamTab,
    onSelectTab: (VeilCamTab) -> Unit,
    vms: VeilCamViewModels,
    pickerSignal: Int,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize().semantics { testTagsAsResourceId = true }) {
        val useRail = maxWidth >= 600.dp
        if (useRail) {
            Row(modifier = Modifier.fillMaxSize()) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface,
                    windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.Start),
                ) {
                    VeilCamTab.entries.forEach { tab ->
                        NavigationRailItem(
                            selected = selectedTab == tab,
                            onClick = { onSelectTab(tab) },
                            icon = { Icon(tab.icon, contentDescription = null) },
                            label = {
                                Text(
                                    stringResource(tab.labelRes),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                        )
                    }
                }
                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    contentWindowInsets =
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.End),
                    modifier = Modifier.weight(1f).fillMaxSize(),
                ) { innerPadding ->
                    VeilCamTabContent(
                        selectedTab = selectedTab,
                        vms = vms,
                        pickerSignal = pickerSignal,
                        onJumpToStudio = { onSelectTab(VeilCamTab.STUDIO) },
                        modifier = Modifier.fillMaxSize().padding(innerPadding),
                    )
                }
            }
        } else {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        VeilCamTab.entries.forEach { tab ->
                            NavigationBarItem(
                                selected = selectedTab == tab,
                                onClick = { onSelectTab(tab) },
                                icon = { Icon(tab.icon, contentDescription = null) },
                                label = {
                                    Text(
                                        stringResource(tab.labelRes),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                            )
                        }
                    }
                },
            ) { innerPadding ->
                VeilCamTabContent(
                    selectedTab = selectedTab,
                    vms = vms,
                    pickerSignal = pickerSignal,
                    onJumpToStudio = { onSelectTab(VeilCamTab.STUDIO) },
                    modifier = Modifier.fillMaxSize().padding(innerPadding),
                )
            }
        }
    }
}

@Composable
private fun VeilCamTabContent(
    selectedTab: VeilCamTab,
    vms: VeilCamViewModels,
    pickerSignal: Int,
    onJumpToStudio: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (selectedTab) {
        VeilCamTab.STUDIO ->
            StudioScreen(
                viewModel = vms.studio,
                triggerPhotoPickerSignal = pickerSignal,
                modifier = modifier,
            )
        VeilCamTab.PIPELINE ->
            PipelineScreen(viewModel = vms.pipeline, modifier = modifier)
        VeilCamTab.VAULT ->
            VaultScreen(
                viewModel = vms.vault,
                onApplyPresetToStudio = { preset ->
                    vms.studio.applyStudioPreset(preset)
                    onJumpToStudio()
                },
                modifier = modifier,
            )
        VeilCamTab.SETTINGS ->
            SettingsScreen(viewModel = vms.settings, modifier = modifier)
    }
}
