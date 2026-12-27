package io.appfactory.veilcam.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.appfactory.veilcam.R
import io.appfactory.veilcam.platform.BillingCatalogState
import io.appfactory.veilcam.platform.BillingPlanOption
import io.appfactory.veilcam.platform.BillingProductOffer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProPreviewSheet(
    featureTitle: String,
    onEnableProPreview: () -> Unit,
    onDismiss: () -> Unit,
    isBillingLive: Boolean = false,
    selectedPlan: BillingPlanOption = BillingPlanOption.YEARLY,
    billingCatalog: BillingCatalogState = BillingCatalogState(),
    onSelectPlan: (BillingPlanOption) -> Unit = {},
    onUpgradePlan: (BillingPlanOption, Activity?) -> Unit = { _, _ -> onEnableProPreview() },
    onRestorePurchases: () -> Unit = {},
    onRefreshBilling: () -> Unit = {},
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val activity = LocalContext.current.unwrapActivity()

    LaunchedEffect(isBillingLive) {
        if (isBillingLive) onRefreshBilling()
    }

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
                text = stringResource(R.string.pro_sheet_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            ProFeatureBulletsCard()
            if (isBillingLive) {
                Spacer(Modifier.height(12.dp))
                ProBillingPlansSection(
                    selectedPlan = selectedPlan,
                    billingCatalog = billingCatalog,
                    onSelectPlan = onSelectPlan,
                )
            }
            Spacer(Modifier.height(16.dp))
            ProSheetActionButtons(
                isBillingLive = isBillingLive,
                selectedPlan = selectedPlan,
                activity = activity,
                onUpgradePlan = onUpgradePlan,
                onEnableProPreview = onEnableProPreview,
                onRestorePurchases = onRestorePurchases,
                onDismiss = onDismiss,
            )
        }
    }
}

@Composable
private fun ProSheetActionButtons(
    isBillingLive: Boolean,
    selectedPlan: BillingPlanOption,
    activity: Activity?,
    onUpgradePlan: (BillingPlanOption, Activity?) -> Unit,
    onEnableProPreview: () -> Unit,
    onRestorePurchases: () -> Unit,
    onDismiss: () -> Unit,
) {
    Button(
        onClick = {
            if (isBillingLive) {
                onUpgradePlan(selectedPlan, activity)
            } else {
                onEnableProPreview()
            }
            onDismiss()
        },
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
    ) {
        Text(
            text = stringResource(if (isBillingLive) R.string.pro_btn_unlock else R.string.pro_btn_enable_preview),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
    if (isBillingLive) {
        Spacer(Modifier.height(8.dp))
        TextButton(
            onClick = onRestorePurchases,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
            Text(
                stringResource(R.string.sub_restore_purchases),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
    Spacer(Modifier.height(8.dp))
    OutlinedButton(
        onClick = onDismiss,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
    ) {
        Text(
            stringResource(R.string.pro_btn_continue_free),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ProBillingPlansSection(
    selectedPlan: BillingPlanOption,
    billingCatalog: BillingCatalogState,
    onSelectPlan: (BillingPlanOption) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BillingPlanOption.entries.forEach { plan ->
            ProBillingPlanCard(
                plan = plan,
                offer = billingCatalog.offers[plan],
                selected = plan == selectedPlan,
                onSelect = { onSelectPlan(plan) },
            )
        }
        if (billingCatalog.hasPendingPurchase) {
            Text(
                text = stringResource(R.string.sub_pending_notice),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProBillingPlanCard(
    plan: BillingPlanOption,
    offer: BillingProductOffer?,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    val priceText = offer?.formattedPrice ?: stringResource(plan.priceRes)
    Surface(
        shape = RoundedCornerShape(12.dp),
        color =
        if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border =
        BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier =
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = if (selected) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(stringResource(plan.titleRes), style = MaterialTheme.typography.titleSmall)
                    plan.badgeRes?.let { badgeRes ->
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(6.dp),
                        ) {
                            Text(
                                text = stringResource(badgeRes),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                Text(
                    text = stringResource(plan.subtitleRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = priceText,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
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
        Column(modifier = Modifier.weight(1f)) {
            Text(text = stringResource(R.string.pro_sheet_title), style = MaterialTheme.typography.titleLarge)
            Text(
                text = stringResource(R.string.pro_sheet_requested, featureTitle),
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
            stringResource(R.string.pro_bullet_1),
            stringResource(R.string.pro_bullet_2),
            stringResource(R.string.pro_bullet_3),
            stringResource(R.string.pro_bullet_4),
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

private tailrec fun Context.unwrapActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.unwrapActivity()
    else -> null
}
