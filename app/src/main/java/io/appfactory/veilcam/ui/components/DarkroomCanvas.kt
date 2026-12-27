package io.appfactory.veilcam.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import io.appfactory.veilcam.R
import io.appfactory.veilcam.domain.model.NormalizedRect
import io.appfactory.veilcam.domain.model.RedactionMask
import io.appfactory.veilcam.ui.theme.CrimsonTape
import io.appfactory.veilcam.ui.theme.SafetyAmber
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

private data class CanvasMetrics(val offsetX: Float, val offsetY: Float, val contentW: Float, val contentH: Float)

private data class DragPoints(val start: Offset? = null, val end: Offset? = null)

private data class ReticleFrame(val left: Float, val top: Float, val width: Float, val height: Float)

/**
 * Interactive Darkroom Loupe Canvas supporting pinch/pan inspection, tap-to-toggle
 * detected masks, drag-to-draw manual redaction boxes, and hold-to-peek original crossfade.
 */
@Composable
fun DarkroomCanvas(
    originalBitmap: Bitmap,
    redactedPreviewBitmap: Bitmap?,
    masks: List<RedactionMask>,
    selectedMaskId: String?,
    isDrawMode: Boolean,
    isPeekingOriginal: Boolean,
    hapticsEnabled: Boolean,
    onToggleMask: (String) -> Unit,
    onSelectMask: (String?) -> Unit,
    onAddManualRect: (NormalizedRect) -> Unit,
    modifier: Modifier = Modifier,
) {
    val displayBitmap =
        if (isPeekingOriginal || redactedPreviewBitmap == null) originalBitmap else redactedPreviewBitmap
    val imageBitmap = remember(displayBitmap) { displayBitmap.asImageBitmap() }

    BoxWithConstraints(
        modifier =
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp)),
        contentAlignment = Alignment.Center,
    ) {
        val metrics = rememberCanvasMetrics(originalBitmap, maxWidth, maxHeight)
        DarkroomInteractiveViewport(
            imageBitmap = imageBitmap,
            metrics = metrics,
            masks = masks,
            selectedMaskId = selectedMaskId,
            isDrawMode = isDrawMode,
            isPeekingOriginal = isPeekingOriginal,
            hapticsEnabled = hapticsEnabled,
            onToggleMask = onToggleMask,
            onSelectMask = onSelectMask,
            onAddManualRect = onAddManualRect,
        )
        PeekOriginalBadge(
            visible = isPeekingOriginal,
            modifier =
            Modifier
                .align(Alignment.TopCenter)
                .padding(10.dp),
        )
    }
}

@Composable
private fun rememberCanvasMetrics(
    bitmap: Bitmap,
    maxWidth: androidx.compose.ui.unit.Dp,
    maxHeight: androidx.compose.ui.unit.Dp,
): CanvasMetrics {
    val density = LocalDensity.current
    val boxW = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
    val boxH = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
    val bmpAspect = bitmap.width.toFloat() / bitmap.height.toFloat().coerceAtLeast(1f)
    val (contentW, contentH) =
        if (bmpAspect > (boxW / boxH)) boxW to (boxW / bmpAspect) else (boxH * bmpAspect) to boxH
    return CanvasMetrics(
        offsetX = (boxW - contentW) * 0.5f,
        offsetY = (boxH - contentH) * 0.5f,
        contentW = contentW,
        contentH = contentH,
    )
}

@Composable
private fun DarkroomInteractiveViewport(
    imageBitmap: androidx.compose.ui.graphics.ImageBitmap,
    metrics: CanvasMetrics,
    masks: List<RedactionMask>,
    selectedMaskId: String?,
    isDrawMode: Boolean,
    isPeekingOriginal: Boolean,
    hapticsEnabled: Boolean,
    onToggleMask: (String) -> Unit,
    onSelectMask: (String?) -> Unit,
    onAddManualRect: (NormalizedRect) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    var scale by remember(imageBitmap) { mutableFloatStateOf(1f) }
    var panOffset by remember(imageBitmap) { mutableStateOf(Offset.Zero) }
    var dragPoints by remember { mutableStateOf(DragPoints()) }

    val gestureModifier =
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationX = panOffset.x
                translationY = panOffset.y
            }
            .darkroomTapGesture(
                isDrawMode = isDrawMode,
                masks = masks,
                metrics = metrics,
                hapticsEnabled = hapticsEnabled,
                onSelectMask = onSelectMask,
                onToggleMask = onToggleMask,
            )
            .darkroomDragOrZoomGesture(
                isDrawMode = isDrawMode,
                metrics = metrics,
                hapticsEnabled = hapticsEnabled,
                onDragUpdate = { dragPoints = it },
                onAddManualRect = onAddManualRect,
                onZoomPan = { zoom, pan ->
                    val safeZoom = if (zoom.isFinite() && zoom > 0f) zoom else 1f
                    val nextScale = (scale * safeZoom).coerceIn(1f, 4f)
                    scale = nextScale
                    val panX = if (pan.x.isFinite()) pan.x else 0f
                    val panY = if (pan.y.isFinite()) pan.y else 0f
                    panOffset =
                        if (nextScale <= 1.02f) {
                            Offset.Zero
                        } else {
                            val maxX = ((metrics.contentW * (nextScale - 1f)) * 0.5f).coerceAtLeast(0f)
                            val maxY = ((metrics.contentH * (nextScale - 1f)) * 0.5f).coerceAtLeast(0f)
                            Offset(
                                x = (panOffset.x + panX).coerceIn(-maxX, maxX),
                                y = (panOffset.y + panY).coerceIn(-maxY, maxY),
                            )
                        }
                },
            )

    Box(modifier = gestureModifier) {
        Image(
            bitmap = imageBitmap,
            contentDescription = stringResource(R.string.cd_darkroom_workbench_photo),
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize(),
        )
        ReticleOverlayCanvas(
            masks = masks,
            selectedMaskId = selectedMaskId,
            isDrawMode = isDrawMode,
            isPeekingOriginal = isPeekingOriginal,
            metrics = metrics,
            dragPoints = dragPoints,
        )
    }
}

@Composable
private fun Modifier.darkroomTapGesture(
    isDrawMode: Boolean,
    masks: List<RedactionMask>,
    metrics: CanvasMetrics,
    hapticsEnabled: Boolean,
    onSelectMask: (String?) -> Unit,
    onToggleMask: (String) -> Unit,
): Modifier {
    val haptics = LocalHapticFeedback.current
    return pointerInput(isDrawMode, masks, metrics) {
        if (!isDrawMode) {
            detectTapGestures { pos ->
                val normX = (pos.x - metrics.offsetX) / metrics.contentW
                val normY = (pos.y - metrics.offsetY) / metrics.contentH
                val hit =
                    masks.lastOrNull { m ->
                        normX in m.rect.left..m.rect.right && normY in m.rect.top..m.rect.bottom
                    }
                if (hit != null) {
                    if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelectMask(hit.id)
                    onToggleMask(hit.id)
                } else {
                    onSelectMask(null)
                }
            }
        }
    }
}

@Composable
private fun Modifier.darkroomDragOrZoomGesture(
    isDrawMode: Boolean,
    metrics: CanvasMetrics,
    hapticsEnabled: Boolean,
    onDragUpdate: (DragPoints) -> Unit,
    onAddManualRect: (NormalizedRect) -> Unit,
    onZoomPan: (Float, Offset) -> Unit,
): Modifier {
    val haptics = LocalHapticFeedback.current
    var latestPoints by remember { mutableStateOf(DragPoints()) }
    return pointerInput(isDrawMode, metrics) {
        if (isDrawMode) {
            detectDragGestures(
                onDragStart = { start ->
                    latestPoints = DragPoints(start, start)
                    onDragUpdate(latestPoints)
                },
                onDrag = { change, _ ->
                    change.consume()
                    latestPoints = latestPoints.copy(end = change.position)
                    onDragUpdate(latestPoints)
                },
                onDragEnd = {
                    toNormalizedDragRect(latestPoints, metrics)?.let { rect ->
                        if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onAddManualRect(rect)
                    }
                    latestPoints = DragPoints()
                    onDragUpdate(latestPoints)
                },
                onDragCancel = {
                    latestPoints = DragPoints()
                    onDragUpdate(latestPoints)
                },
            )
        } else {
            detectTransformGestures { _, pan, zoom, _ -> onZoomPan(zoom, pan) }
        }
    }
}

@Composable
private fun PeekOriginalBadge(visible: Boolean, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier,
    ) {
        Surface(color = MaterialTheme.colorScheme.primary, shape = RoundedCornerShape(8.dp)) {
            Text(
                text = stringResource(R.string.studio_peeking_original),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun ReticleOverlayCanvas(
    masks: List<RedactionMask>,
    selectedMaskId: String?,
    isDrawMode: Boolean,
    isPeekingOriginal: Boolean,
    metrics: CanvasMetrics,
    dragPoints: DragPoints,
) {
    val activeAlpha by animateFloatAsState(
        targetValue = if (isPeekingOriginal) 0.25f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
        label = "reticleAlpha",
    )
    val reticleSnapScale by animateFloatAsState(
        targetValue = if (selectedMaskId != null) 1.12f else 1f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 420f),
        label = "reticleSnapScale",
    )

    Canvas(modifier = Modifier.fillMaxSize()) {
        if (isDrawMode) {
            drawRect(
                color = CrimsonTape.copy(alpha = 0.85f),
                topLeft = Offset(metrics.offsetX + 4f, metrics.offsetY + 4f),
                size = Size((metrics.contentW - 8f).coerceAtLeast(1f), (metrics.contentH - 8f).coerceAtLeast(1f)),
                style = Stroke(width = 4f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 12f))),
            )
        }
        for (mask in masks) {
            val frame =
                ReticleFrame(
                    left = metrics.offsetX + mask.rect.left * metrics.contentW,
                    top = metrics.offsetY + mask.rect.top * metrics.contentH,
                    width = mask.rect.width * metrics.contentW,
                    height = mask.rect.height * metrics.contentH,
                )
            val isSelected = mask.id == selectedMaskId
            val baseColor =
                when {
                    isSelected -> SafetyAmber
                    mask.isEnabled -> CrimsonTape
                    else -> Color(0xFF9CA3AF)
                }.copy(alpha = activeAlpha)
            val bracketScale = if (isSelected) reticleSnapScale else 1f
            drawMaskReticle(
                frame = frame,
                isEnabled = mask.isEnabled,
                isSelected = isSelected,
                color = baseColor,
                bracketScale = bracketScale,
            )
        }
        drawDragPreview(dragPoints)
    }
}

private fun DrawScope.drawMaskReticle(
    frame: ReticleFrame,
    isEnabled: Boolean,
    isSelected: Boolean,
    color: Color,
    bracketScale: Float = 1f,
) {
    val topLeft = Offset(frame.left, frame.top)
    val size = Size(frame.width, frame.height)
    if (!isEnabled) {
        drawRect(
            color = color.copy(alpha = color.alpha * 0.7f),
            topLeft = topLeft,
            size = size,
            style = Stroke(width = 3f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f))),
        )
    } else {
        drawRect(
            color = color.copy(alpha = color.alpha * 0.28f),
            topLeft = topLeft,
            size = size,
            style = Stroke(width = 2f),
        )
        drawCornerReticles(
            frame = frame,
            color = color,
            strokeWidth = if (isSelected) 6f else 4.5f,
            bracketScale = bracketScale,
        )
    }
}

private fun DrawScope.drawDragPreview(dragPoints: DragPoints) {
    val start = dragPoints.start ?: return
    val end = dragPoints.end ?: return
    val left = min(start.x, end.x)
    val top = min(start.y, end.y)
    val w = max(4f, abs(end.x - start.x))
    val h = max(4f, abs(end.y - start.y))
    drawRect(color = SafetyAmber.copy(alpha = 0.18f), topLeft = Offset(left, top), size = Size(w, h))
    drawRect(color = SafetyAmber, topLeft = Offset(left, top), size = Size(w, h), style = Stroke(width = 4f))
}

private fun DrawScope.drawCornerReticles(
    frame: ReticleFrame,
    color: Color,
    strokeWidth: Float,
    bracketScale: Float = 1f,
) {
    val bracket = (min(min(frame.width, frame.height) * 0.28f, 26f) * bracketScale).coerceAtLeast(10f)
    val right = frame.left + frame.width
    val bottom = frame.top + frame.height
    drawLine(color, Offset(frame.left, frame.top), Offset(frame.left + bracket, frame.top), strokeWidth)
    drawLine(color, Offset(frame.left, frame.top), Offset(frame.left, frame.top + bracket), strokeWidth)
    drawLine(color, Offset(right - bracket, frame.top), Offset(right, frame.top), strokeWidth)
    drawLine(color, Offset(right, frame.top), Offset(right, frame.top + bracket), strokeWidth)
    drawLine(color, Offset(frame.left, bottom - bracket), Offset(frame.left, bottom), strokeWidth)
    drawLine(color, Offset(frame.left, bottom), Offset(frame.left + bracket, bottom), strokeWidth)
    drawLine(color, Offset(right - bracket, bottom), Offset(right, bottom), strokeWidth)
    drawLine(color, Offset(right, bottom - bracket), Offset(right, bottom), strokeWidth)
}

private fun toNormalizedDragRect(dragPoints: DragPoints, metrics: CanvasMetrics): NormalizedRect? {
    val s = dragPoints.start
    val e = dragPoints.end
    return if (s != null && e != null) {
        val lPx = min(s.x, e.x) - metrics.offsetX
        val rPx = max(s.x, e.x) - metrics.offsetX
        val tPx = min(s.y, e.y) - metrics.offsetY
        val bPx = max(s.y, e.y) - metrics.offsetY
        if (rPx - lPx >= 18f && bPx - tPx >= 18f) {
            NormalizedRect(
                left = lPx / metrics.contentW,
                top = tPx / metrics.contentH,
                right = rPx / metrics.contentW,
                bottom = bPx / metrics.contentH,
            ).clamped(minSize = 0.03f)
        } else {
            null
        }
    } else {
        null
    }
}

/**
 * Accessible chip strip listing every detected or manual redaction mask so users can
 * toggle masks on/off or remove them with TalkBack and >= 48dp touch targets.
 */
@Composable
fun MaskChipStrip(
    masks: List<RedactionMask>,
    selectedMaskId: String?,
    onToggleMask: (String) -> Unit,
    onDeleteMask: (String) -> Unit,
    modifier: Modifier = Modifier,
    hapticsEnabled: Boolean = true,
) {
    if (masks.isEmpty()) return
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(masks, key = { it.id }) { mask ->
            MaskChipItem(
                mask = mask,
                isSelected = mask.id == selectedMaskId,
                hapticsEnabled = hapticsEnabled,
                onToggle = { onToggleMask(mask.id) },
                onDelete = { onDeleteMask(mask.id) },
            )
        }
    }
}

@Composable
private fun MaskChipItem(
    mask: RedactionMask,
    isSelected: Boolean,
    hapticsEnabled: Boolean,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val containerColor =
        when {
            isSelected -> MaterialTheme.colorScheme.primaryContainer
            mask.isEnabled -> MaterialTheme.colorScheme.secondaryContainer
            else -> MaterialTheme.colorScheme.surfaceContainerHigh
        }
    val contentColor =
        when {
            isSelected -> MaterialTheme.colorScheme.onPrimaryContainer
            mask.isEnabled -> MaterialTheme.colorScheme.onSecondaryContainer
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        }
    val categoryLabel = stringResource(mask.category.labelRes)
    val labelText = mask.localizedDetailLabel()
    val stateText = stringResource(if (mask.isEnabled) R.string.mask_state_masked else R.string.mask_state_visible)
    val chipCd = stringResource(R.string.cd_mask_chip_toggle, categoryLabel, labelText, stateText)
    val styleText = stringResource(if (mask.isEnabled) mask.style.labelRes else R.string.mask_unmasked)
    val removeCd = stringResource(R.string.cd_remove_mask, labelText)

    Surface(
        color = containerColor,
        shape = RoundedCornerShape(10.dp),
        modifier =
        Modifier
            .heightIn(min = 48.dp)
            .border(
                1.dp,
                if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                RoundedCornerShape(10.dp),
            )
            .clip(RoundedCornerShape(10.dp))
            .clickable(role = Role.Switch) {
                if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onToggle()
            }
            .semantics {
                contentDescription = chipCd
                stateDescription = stateText
            },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 10.dp, end = 2.dp),
        ) {
            Icon(
                imageVector = if (mask.isEnabled) Icons.Default.VisibilityOff else Icons.Default.CheckCircle,
                contentDescription = null,
                tint = if (mask.isEnabled) contentColor else MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Column {
                Text(labelText, style = MaterialTheme.typography.labelLarge, color = contentColor, maxLines = 1)
                Text(
                    text = styleText,
                    style = MaterialTheme.typography.labelSmall,
                    color = contentColor,
                )
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = removeCd,
                    tint = contentColor,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}
