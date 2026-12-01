package io.appfactory.veilcam.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.appfactory.veilcam.BuildConfig

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProPreviewSheet(featureTitle: String, onEnableProPreview: () -> Unit, onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier =
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            ProSheetHeader(featureTitle = featureTitle)
            Spacer(Modifier.height(14.dp))
            Text(
                text =
                "VeilCam Free gives you unlimited offline manual blur/mosaic/blackout, " +
                    "Auto-Face detection, full-res exports, and EXIF wipes. Pro adds multi-class AI & pipelines:",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            ProFeatureBulletsCard()
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = {
                    onEnableProPreview()
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    if (BuildConfig.BILLING_ENABLED) "Unlock VeilCam Pro" else "Enable Pro Preview (Free QA Mode)",
                )
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text("Continue with Free Tier")
            }
        }
    }
}

@Composable
private fun ProSheetHeader(featureTitle: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = RoundedCornerShape(10.dp),
        ) {
            Icon(
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(10.dp).size(22.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(text = "VeilCam Pro Studio", style = MaterialTheme.typography.titleLarge)
            Text(
                text = "Requested: $featureTitle",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun ProFeatureBulletsCard() {
    val bullets =
        listOf(
            "Auto License Plate, PII Text (Email/Phone/Card/Address) & QR/Barcode redaction",
            "Batch multi-photo Share-Sheet scrubbing (up to 50 photos per pass)",
            "Granular EXIF presets: Marketplace Safe & Lockdown lossless re-encode",
            "Local frame-by-frame MP4 video redaction & metadata scrubbing",
        )
    Column(
        modifier =
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(12.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        bullets.forEach { line ->
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 2.dp).size(16.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(text = line, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
