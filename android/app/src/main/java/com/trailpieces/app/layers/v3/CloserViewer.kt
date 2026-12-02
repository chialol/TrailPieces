package com.trailpieces.app.layers.v3

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

private val CloserBackdrop = Color(0xFF0D0E0C)
private val CloserInk = Color(0xFFE9E5DA)
private val CloserSun = Color(0xFFE9C38A)
private val CloserPanel = Color(0xFF101C18)
private const val CloserPanelFraction = 0.28f

private enum class CloserPhase { Browse, Inspect, Done }

/**
 * The same photograph, opened to its details.
 * Points of interest appear only after the viewer is open, then a tap moves the camera.
 */
@Composable
internal fun CloserViewer(
    image: ImageBitmap,
    details: List<PhotoDetail>,
    open: CloserOpen,
    onClose: () -> Unit,
    onDiscoverStory: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val fromStory = open is CloserOpen.Focus
    var phase by remember {
        mutableStateOf(if (fromStory) CloserPhase.Inspect else CloserPhase.Browse)
    }
    var index by remember {
        mutableStateOf(((open as? CloserOpen.Focus)?.index ?: 0).coerceIn(0, details.lastIndex.coerceAtLeast(0)))
    }
    var opened by remember { mutableStateOf(false) }
    val live = remember { CloserFrame() }

    fun nextDetail() {
        if (index < details.lastIndex) {
            index += 1
            phase = CloserPhase.Inspect
        } else if (fromStory) {
            index = 0
            phase = CloserPhase.Inspect
        } else {
            phase = CloserPhase.Done
        }
    }

    BackHandler {
        when (phase) {
            CloserPhase.Browse -> onClose()
            CloserPhase.Inspect -> if (fromStory) onClose() else phase = CloserPhase.Browse
            CloserPhase.Done -> onClose()
        }
    }

    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .background(CloserBackdrop)
            .semantics { contentDescription = "Look closer" },
    ) {
        val view = Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
        val fitted = photographFitSize(
            image.width.toFloat(),
            image.height.toFloat(),
            view.width,
            view.height,
        )
        val density = LocalDensity.current
        val imageW = with(density) { fitted.width.toDp() }
        val imageH = with(density) { fitted.height.toDp() }

        LaunchedEffect(phase, index, view.width.toInt(), view.height.toInt()) {
            if (view.width < 1f || view.height < 1f || details.isEmpty()) return@LaunchedEffect
            val target = if (phase == CloserPhase.Inspect) {
                val detail = details[index.coerceIn(details.indices)]
                photographFrameOnDetail(
                    detail.anchorX,
                    detail.anchorY,
                    detail.zoom,
                    view,
                    fitted,
                    CloserPanelFraction,
                )
            } else {
                PhotographFrame(PhotographMinScale, Offset.Zero)
            }
            if (!opened && phase == CloserPhase.Inspect && fromStory) {
                live.scale = target.scale
                live.pan = target.offset
                opened = true
                return@LaunchedEffect
            }
            opened = true
            val fromScale = live.scale
            val fromPan = live.pan
            val ms = if (phase == CloserPhase.Inspect) 720 else 480
            animate(0f, 1f, animationSpec = tween(ms, easing = FastOutSlowInEasing)) { t, _ ->
                live.scale = fromScale + (target.scale - fromScale) * t
                live.pan = fromPan + (target.offset - fromPan) * t
            }
            live.scale = target.scale
            live.pan = target.offset
        }

        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = if (fromStory && !opened) 0f else 1f }
                .pointerInput(phase) {
                    if (phase != CloserPhase.Inspect) return@pointerInput
                    detectTapGestures(onTap = { phase = CloserPhase.Browse })
                },
        ) {
            if (fitted.width > 1f && fitted.height > 1f) {
                Canvas(
                    Modifier
                        .align(Alignment.Center)
                        .size(imageW, imageH)
                        .graphicsLayer {
                            scaleX = live.scale
                            scaleY = live.scale
                            translationX = live.pan.x
                            translationY = live.pan.y
                            transformOrigin = TransformOrigin.Center
                        },
                ) {
                    drawImage(
                        image,
                        dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                    )
                }
            }
        }

        val showPoints = phase == CloserPhase.Browse
        val pointAlpha by animateFloatAsState(
            targetValue = if (showPoints) 1f else 0f,
            animationSpec = tween(
                durationMillis = if (showPoints) 560 else 180,
                delayMillis = if (showPoints) 280 else 0,
                easing = FastOutSlowInEasing,
            ),
            label = "points",
        )
        if (pointAlpha > 0.02f && fitted.width > 1f) {
            val reach = with(density) { 24.dp.toPx() }
            details.forEachIndexed { i, detail ->
                val point = photographAnchorViewPoint(
                    detail.anchorX,
                    detail.anchorY,
                    live.scale,
                    live.pan,
                    view,
                    fitted,
                )
                Box(
                    Modifier
                        .offset {
                            IntOffset(
                                (point.x - reach).roundToInt(),
                                (point.y - reach).roundToInt(),
                            )
                        }
                        .size(48.dp)
                        .graphicsLayer {
                            alpha = pointAlpha
                            val pop = 0.86f + 0.14f * pointAlpha
                            scaleX = pop
                            scaleY = pop
                        }
                        .clip(CircleShape)
                        .clickable(
                            enabled = showPoints,
                            onClick = {
                                index = i
                                phase = CloserPhase.Inspect
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(Modifier.size(30.dp)) {
                        drawCircle(CloserPanel.copy(alpha = 0.78f))
                        drawCircle(CloserSun, style = Stroke(width = 1.6.dp.toPx()))
                    }
                    Text(
                        text = "${i + 1}",
                        style = MaterialTheme.typography.labelLarge,
                        color = CloserInk,
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = phase == CloserPhase.Browse,
            enter = fadeIn(tween(360, delayMillis = 200)),
            exit = fadeOut(tween(180)),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            BrowseCaption(details.size)
        }

        AnimatedVisibility(
            visible = phase == CloserPhase.Inspect && index in details.indices,
            enter = slideInVertically(tween(420, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(280)),
            exit = slideOutVertically(tween(260)) { it } + fadeOut(tween(180)),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            if (index in details.indices) {
                DetailPanel(details[index], onNext = ::nextDetail)
            }
        }

        AnimatedVisibility(
            visible = phase == CloserPhase.Done,
            enter = fadeIn(tween(360)),
            exit = fadeOut(tween(200)),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            ReturnCaption(onDiscoverStory = onDiscoverStory, onClose = onClose)
        }

        CloserHeader(
            title = when (phase) {
                CloserPhase.Inspect -> "Detail ${index + 1} of ${details.size}"
                else -> "Look closer"
            },
            back = phase == CloserPhase.Inspect,
            onBack = {
                when (phase) {
                    CloserPhase.Inspect -> if (fromStory) onClose() else phase = CloserPhase.Browse
                    else -> onClose()
                }
            },
            modifier = Modifier.align(Alignment.TopCenter),
        )
    }
}

private class CloserFrame {
    var scale by mutableFloatStateOf(PhotographMinScale)
    var pan by mutableStateOf(Offset.Zero)
}

@Composable
private fun CloserHeader(
    title: String,
    back: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val quiet = remember { MutableInteractionSource() }
    Row(
        modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(CloserBackdrop.copy(alpha = 0.72f), Color.Transparent),
                ),
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .clickable(quiet, indication = null) {}
            .padding(horizontal = 4.dp)
            .padding(bottom = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(
                if (back) Icons.AutoMirrored.Filled.ArrowBack else Icons.Filled.Close,
                contentDescription = if (back) "Back" else "Close",
                tint = CloserInk,
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = CloserInk,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f),
        )
        Box(Modifier.size(48.dp))
    }
}

@Composable
private fun BrowseCaption(count: Int) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(Color.Transparent, CloserBackdrop.copy(alpha = 0.88f)),
                ),
            )
            .navigationBarsPadding()
            .padding(horizontal = 28.dp)
            .padding(top = 48.dp, bottom = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "There's more to this photograph.",
            style = MaterialTheme.typography.bodyLarge,
            color = CloserInk,
            textAlign = TextAlign.Center,
        )
        Text(
            text = "Tap a detail to explore.",
            style = MaterialTheme.typography.bodyMedium,
            color = CloserInk.copy(alpha = 0.72f),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp),
        )
        Row(Modifier.padding(top = 16.dp)) {
            repeat(count) {
                Box(
                    Modifier
                        .padding(horizontal = 4.dp)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(CloserSun.copy(alpha = 0.45f)),
                )
            }
        }
    }
}

@Composable
private fun DetailPanel(detail: PhotoDetail, onNext: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
            .background(CloserPanel)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 24.dp)
            .padding(top = 20.dp, bottom = 16.dp),
    ) {
        Text(
            text = "A CLOSER LOOK",
            style = MaterialTheme.typography.labelSmall,
            color = CloserSun,
        )
        Text(
            text = detail.title,
            style = MaterialTheme.typography.headlineSmall,
            color = CloserInk,
            modifier = Modifier.padding(top = 6.dp),
        )
        Text(
            text = detail.description,
            style = MaterialTheme.typography.bodyLarge,
            color = CloserInk.copy(alpha = 0.88f),
            modifier = Modifier.padding(top = 8.dp),
        )
        Text(
            text = "Next detail  ›",
            style = MaterialTheme.typography.titleMedium,
            color = CloserInk,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onNext)
                .padding(vertical = 16.dp),
        )
    }
}

@Composable
private fun ReturnCaption(onDiscoverStory: (() -> Unit)?, onClose: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(Color.Transparent, CloserBackdrop.copy(alpha = 0.92f)),
                ),
            )
            .navigationBarsPadding()
            .padding(horizontal = 28.dp)
            .padding(top = 56.dp, bottom = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(CloserSun),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Check, contentDescription = null, tint = CloserPanel, modifier = Modifier.size(20.dp))
        }
        Text(
            text = "A little more discovered.",
            style = MaterialTheme.typography.titleMedium,
            color = CloserInk,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 14.dp, bottom = 18.dp),
        )
        if (onDiscoverStory != null) {
            Button(
                onClick = onDiscoverStory,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary,
                ),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp),
            ) {
                Text("Discover its story", style = MaterialTheme.typography.labelLarge)
            }
        }
        Text(
            text = "Back to photograph",
            style = MaterialTheme.typography.bodyLarge,
            color = CloserInk.copy(alpha = 0.84f),
            textAlign = TextAlign.Center,
            modifier = Modifier
                .clickable(onClick = onClose)
                .padding(vertical = 14.dp),
        )
    }
}
