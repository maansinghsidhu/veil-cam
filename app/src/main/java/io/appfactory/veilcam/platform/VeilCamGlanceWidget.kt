package io.appfactory.veilcam.platform

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import io.appfactory.veilcam.MainActivity
import io.appfactory.veilcam.R
import io.appfactory.veilcam.data.preferences.UserPreferencesRepository
import io.appfactory.veilcam.domain.model.PrivacyTelemetry

class VeilCamWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = VeilCamGlanceWidget()
}

class VeilCamGlanceWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val telemetry = UserPreferencesRepository(context).getCurrentTelemetry()
        provideContent {
            VeilCamWidgetContent(context = context, telemetry = telemetry)
        }
    }

    companion object {
        suspend fun refreshAll(context: Context) {
            runCatching {
                val manager = GlanceAppWidgetManager(context)
                val ids = manager.getGlanceIds(VeilCamGlanceWidget::class.java)
                val widget = VeilCamGlanceWidget()
                ids.forEach { glanceId -> widget.update(context, glanceId) }
            }
        }
    }
}

@Composable
private fun VeilCamWidgetContent(context: Context, telemetry: PrivacyTelemetry) {
    val bg = ColorProvider(Color(0xFF0F1115))
    val card = ColorProvider(Color(0xFF1E222B))
    val silver = ColorProvider(Color(0xFFF4F4F0))
    val muted = ColorProvider(Color(0xFF9CA3AF))
    val amber = ColorProvider(Color(0xFFF59E0B))
    val emerald = ColorProvider(Color(0xFF10B981))

    Column(
        modifier =
        GlanceModifier
            .fillMaxSize()
            .background(bg)
            .padding(14.dp),
        verticalAlignment = Alignment.Vertical.CenterVertically,
    ) {
        WidgetHeaderRow(context = context, telemetry = telemetry, amber = amber, emerald = emerald)
        Spacer(modifier = GlanceModifier.height(10.dp))
        WidgetMetricsRow(context = context, telemetry = telemetry, card = card, silver = silver, muted = muted)
        Spacer(modifier = GlanceModifier.height(10.dp))
        WidgetActionRow(context = context, card = card, silver = silver, amber = amber)
    }
}

@Composable
private fun WidgetHeaderRow(
    context: Context,
    telemetry: PrivacyTelemetry,
    amber: ColorProvider,
    emerald: ColorProvider,
) {
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.Vertical.CenterVertically,
    ) {
        Text(
            text = context.getString(R.string.widget_header_title),
            style = TextStyle(color = amber, fontSize = 12.sp, fontWeight = FontWeight.Bold),
        )
        Spacer(modifier = GlanceModifier.defaultWeight())
        Text(
            text = context.getString(R.string.widget_scrubbed_count, telemetry.totalPhotosScrubbed),
            style = TextStyle(color = emerald, fontSize = 11.sp, fontWeight = FontWeight.Medium),
        )
    }
}

@Composable
private fun WidgetMetricsRow(
    context: Context,
    telemetry: PrivacyTelemetry,
    card: ColorProvider,
    silver: ColorProvider,
    muted: ColorProvider,
) {
    Row(modifier = GlanceModifier.fillMaxWidth()) {
        WidgetMetricTile(
            modifier = GlanceModifier.defaultWeight(),
            cardColor = card,
            valueColor = silver,
            labelColor = muted,
            value = telemetry.totalGpsLeaksBlocked.toString(),
            label = context.getString(R.string.metric_gps_blocked),
        )
        Spacer(modifier = GlanceModifier.width(8.dp))
        WidgetMetricTile(
            modifier = GlanceModifier.defaultWeight(),
            cardColor = card,
            valueColor = silver,
            labelColor = muted,
            value = telemetry.totalExifTagsRemoved.toString(),
            label = context.getString(R.string.metric_exif_stripped),
        )
    }
}

@Composable
private fun WidgetActionRow(context: Context, card: ColorProvider, silver: ColorProvider, amber: ColorProvider) {
    val amberText = ColorProvider(Color(0xFF1E1300))
    val scrubIntent =
        Intent(context, MainActivity::class.java).apply {
            action = MainActivity.ACTION_SCRUB_PHOTO
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
    val batchIntent =
        Intent(context, MainActivity::class.java).apply {
            action = MainActivity.ACTION_BATCH_SCRUB
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }

    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.Vertical.CenterVertically,
    ) {
        Column(
            modifier =
            GlanceModifier
                .defaultWeight()
                .height(48.dp)
                .background(amber)
                .cornerRadius(8.dp)
                .padding(horizontal = 10.dp)
                .clickable(actionStartActivity(scrubIntent)),
            verticalAlignment = Alignment.Vertical.CenterVertically,
            horizontalAlignment = Alignment.Horizontal.CenterHorizontally,
        ) {
            Text(
                text = context.getString(R.string.tile_label),
                style = TextStyle(color = amberText, fontSize = 12.sp, fontWeight = FontWeight.Bold),
            )
        }
        Spacer(modifier = GlanceModifier.width(8.dp))
        Column(
            modifier =
            GlanceModifier
                .height(48.dp)
                .background(card)
                .cornerRadius(8.dp)
                .padding(horizontal = 14.dp)
                .clickable(actionStartActivity(batchIntent)),
            verticalAlignment = Alignment.Vertical.CenterVertically,
            horizontalAlignment = Alignment.Horizontal.CenterHorizontally,
        ) {
            Text(
                text = context.getString(R.string.widget_btn_batch),
                style = TextStyle(color = silver, fontSize = 12.sp, fontWeight = FontWeight.Medium),
            )
        }
    }
}

@Composable
private fun WidgetMetricTile(
    modifier: GlanceModifier,
    cardColor: ColorProvider,
    valueColor: ColorProvider,
    labelColor: ColorProvider,
    value: String,
    label: String,
) {
    Column(
        modifier =
        modifier
            .background(cardColor)
            .cornerRadius(10.dp)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Text(
            text = value,
            style = TextStyle(color = valueColor, fontSize = 18.sp, fontWeight = FontWeight.Bold),
        )
        Text(
            text = label,
            style = TextStyle(color = labelColor, fontSize = 11.sp),
        )
    }
}
