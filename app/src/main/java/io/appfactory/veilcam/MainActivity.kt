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
        if (savedInstanceState == null) {
            pendingCommand = parseLaunchIntent(intent)
        }
        setContent {
            AppRoot(
                launchCommand = pendingCommand,
                onConsumeLaunchCommand = { pendingCommand = LaunchCommand.None },
                onDarkThemeChanged = { darkTheme -> applySystemBarStyle(darkTheme) },
            )
        }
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

    companion object {
        const val ACTION_SCRUB_PHOTO = "io.appfactory.veilcam.action.SCRUB_PHOTO"
        const val ACTION_BATCH_SCRUB = "io.appfactory.veilcam.action.BATCH_SCRUB"
        const val ACTION_VIDEO_VEIL = "io.appfactory.veilcam.action.VIDEO_VEIL"
    }
}
