package io.appfactory.veilcam

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.IntentCompat
import androidx.core.os.BundleCompat
import io.appfactory.veilcam.platform.AppLocaleManager
import io.appfactory.veilcam.platform.ScrubLatestTileService
import io.appfactory.veilcam.ui.AppRoot
import io.appfactory.veilcam.ui.LaunchCommand

class MainActivity : ComponentActivity() {
    private var pendingCommand by mutableStateOf<LaunchCommand>(LaunchCommand.None)

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocaleManager.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingCommand =
            if (savedInstanceState != null) {
                restoreLaunchCommand(savedInstanceState)
            } else {
                parseLaunchIntent(intent)
            }
        setContent {
            AppRoot(
                launchCommand = pendingCommand,
                onConsumeLaunchCommand = { pendingCommand = LaunchCommand.None },
                onDarkThemeChanged = { darkTheme -> applySystemBarStyle(darkTheme) },
            )
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        saveLaunchCommand(outState, pendingCommand)
    }

    private fun applySystemBarStyle(darkTheme: Boolean) {
        val barStyle =
            if (darkTheme) {
                SystemBarStyle.dark(Color.TRANSPARENT)
            } else {
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
            }
        enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingCommand = parseLaunchIntent(intent)
    }

    private fun parseLaunchIntent(intent: Intent?): LaunchCommand {
        if (intent == null) return LaunchCommand.None
        return when (intent.action) {
            Intent.ACTION_SEND -> parseSingleShare(intent)
            Intent.ACTION_SEND_MULTIPLE -> parseMultipleShare(intent)
            ScrubLatestTileService.ACTION_QUICK_SCRUB,
            ACTION_SCRUB_PHOTO,
            -> LaunchCommand.OpenQuickScrubPicker
            ACTION_BATCH_SCRUB -> LaunchCommand.OpenBatchTab
            ACTION_VIDEO_VEIL -> LaunchCommand.OpenVideoTab
            else -> LaunchCommand.None
        }
    }

    private fun parseSingleShare(intent: Intent): LaunchCommand {
        val streamUri = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
            ?: return LaunchCommand.None
        val mime = intent.type.orEmpty()
        val label = streamUri.lastPathSegment?.substringAfterLast('/') ?: "SharedMedia"
        return if (mime.startsWith("video/")) {
            LaunchCommand.OpenVideo(streamUri, label)
        } else {
            LaunchCommand.OpenPhoto(streamUri, label)
        }
    }

    private fun parseMultipleShare(intent: Intent): LaunchCommand {
        val uris = IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
            ?: return LaunchCommand.None
        return if (uris.size == 1) {
            val single = uris.first()
            LaunchCommand.OpenPhoto(single, single.lastPathSegment?.substringAfterLast('/') ?: "SharedPhoto.jpg")
        } else if (uris.isNotEmpty()) {
            LaunchCommand.OpenBatch(uris)
        } else {
            LaunchCommand.None
        }
    }

    private fun saveLaunchCommand(outState: Bundle, cmd: LaunchCommand) {
        when (cmd) {
            LaunchCommand.None -> outState.putString(KEY_CMD_TYPE, CMD_NONE)
            is LaunchCommand.OpenPhoto -> {
                outState.putString(KEY_CMD_TYPE, CMD_OPEN_PHOTO)
                outState.putParcelable(KEY_CMD_URI, cmd.uri)
                outState.putString(KEY_CMD_LABEL, cmd.label)
            }
            is LaunchCommand.OpenBatch -> {
                outState.putString(KEY_CMD_TYPE, CMD_OPEN_BATCH)
                outState.putParcelableArrayList(KEY_CMD_URIS, ArrayList(cmd.uris.take(50)))
            }
            is LaunchCommand.OpenVideo -> {
                outState.putString(KEY_CMD_TYPE, CMD_OPEN_VIDEO)
                outState.putParcelable(KEY_CMD_URI, cmd.uri)
                outState.putString(KEY_CMD_LABEL, cmd.label)
            }
            LaunchCommand.OpenQuickScrubPicker -> outState.putString(KEY_CMD_TYPE, CMD_QUICK_SCRUB)
            LaunchCommand.OpenBatchTab -> outState.putString(KEY_CMD_TYPE, CMD_BATCH_TAB)
            LaunchCommand.OpenVideoTab -> outState.putString(KEY_CMD_TYPE, CMD_VIDEO_TAB)
        }
    }

    private fun restoreLaunchCommand(savedState: Bundle): LaunchCommand = when (savedState.getString(KEY_CMD_TYPE)) {
        CMD_OPEN_PHOTO -> {
            val uri = BundleCompat.getParcelable(savedState, KEY_CMD_URI, Uri::class.java)
            val label = savedState.getString(KEY_CMD_LABEL).orEmpty().ifBlank { "SharedMedia" }
            if (uri != null) LaunchCommand.OpenPhoto(uri, label) else LaunchCommand.None
        }
        CMD_OPEN_BATCH -> {
            val uris = BundleCompat.getParcelableArrayList(savedState, KEY_CMD_URIS, Uri::class.java)
            if (!uris.isNullOrEmpty()) LaunchCommand.OpenBatch(uris) else LaunchCommand.None
        }
        CMD_OPEN_VIDEO -> {
            val uri = BundleCompat.getParcelable(savedState, KEY_CMD_URI, Uri::class.java)
            val label = savedState.getString(KEY_CMD_LABEL).orEmpty().ifBlank { "SharedMedia" }
            if (uri != null) LaunchCommand.OpenVideo(uri, label) else LaunchCommand.None
        }
        CMD_QUICK_SCRUB -> LaunchCommand.OpenQuickScrubPicker
        CMD_BATCH_TAB -> LaunchCommand.OpenBatchTab
        CMD_VIDEO_TAB -> LaunchCommand.OpenVideoTab
        else -> LaunchCommand.None
    }

    companion object {
        const val ACTION_SCRUB_PHOTO = "io.appfactory.veilcam.action.SCRUB_PHOTO"
        const val ACTION_BATCH_SCRUB = "io.appfactory.veilcam.action.BATCH_SCRUB"
        const val ACTION_VIDEO_VEIL = "io.appfactory.veilcam.action.VIDEO_VEIL"

        private const val KEY_CMD_TYPE = "veilcam_cmd_type"
        private const val KEY_CMD_URI = "veilcam_cmd_uri"
        private const val KEY_CMD_URIS = "veilcam_cmd_uris"
        private const val KEY_CMD_LABEL = "veilcam_cmd_label"
        private const val CMD_NONE = "NONE"
        private const val CMD_OPEN_PHOTO = "OPEN_PHOTO"
        private const val CMD_OPEN_BATCH = "OPEN_BATCH"
        private const val CMD_OPEN_VIDEO = "OPEN_VIDEO"
        private const val CMD_QUICK_SCRUB = "QUICK_SCRUB"
        private const val CMD_BATCH_TAB = "BATCH_TAB"
        private const val CMD_VIDEO_TAB = "VIDEO_TAB"
    }
}
