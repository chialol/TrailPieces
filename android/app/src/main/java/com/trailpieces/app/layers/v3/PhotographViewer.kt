package com.trailpieces.app.layers.v3

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.trailpieces.app.tutorial.TutorialStore
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val ViewerBackdrop = Color(0xFF0D0E0C)
private val ViewerInk = Color(0xFFE9E5DA)
private const val MoveMs = 240

/**
 * The finished photograph, opened from a reveal or the journal.
 * It starts fitted, so the whole composition is visible, and closes back to the screen that opened it.
 */
@Composable
fun PhotographViewer(
    image: ImageBitmap,
    title: String,
    location: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    details: List<PhotoDetail> = emptyList(),
    closer: CloserOpen = CloserOpen.Admire,
    onDiscoverStory: (() -> Unit)? = null,
) {
    if (details.isNotEmpty() && closer != CloserOpen.Admire) {
        CloserViewer(
            image = image,
            details = details,
            open = closer,
            onClose = onClose,
            onDiscoverStory = onDiscoverStory,
            modifier = modifier,
        )
        return
    }
    val context = LocalContext.current
    val hints = remember { TutorialStore(context) }
    var showHint by rememberSaveable { mutableStateOf(!hints.hasSeenViewerHint()) }
    LaunchedEffect(Unit) { hints.markViewerHintSeen() }
    BackHandler(onBack = onClose)

    val live = remember { LivePhotograph() }
    val scope = rememberCoroutineScope()
    var move by remember { mutableStateOf<Job?>(null) }
    var chrome by remember { mutableStateOf(true) }
    val scaleNow = rememberUpdatedState(live.scale)
    val panNow = rememberUpdatedState(live.pan)

    fun settle(target: PhotographFrame) {
        move?.cancel()
        val fromScale = live.scale
        val fromPan = live.pan
        move = scope.launch {
            animate(0f, 1f, animationSpec = tween(MoveMs, easing = FastOutSlowInEasing)) { t, _ ->
                live.scale = fromScale + (target.scale - fromScale) * t
                live.pan = fromPan + (target.offset - fromPan) * t
            }
            live.scale = target.scale
            live.pan = target.offset
        }
    }

    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .background(ViewerBackdrop)
            .semantics { contentDescription = "Photograph" },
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

        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(view, fitted) {
                    coroutineScope {
                        launch {
                            detectTapGestures(
                                onTap = { chrome = !chrome },
                                onDoubleTap = { tap ->
                                    val current = PhotographFrame(scaleNow.value, panNow.value)
                                    val target = if (current.scale > 1.05f) {
                                        PhotographFrame(PhotographMinScale, Offset.Zero)
                                    } else {
                                        photographZoomTo(current, PhotographDoubleTapScale, tap, view, fitted)
                                    }
                                    settle(target)
                                },
                            )
                        }
                        launch {
                            detectTransformGestures { centroid, pan, zoom, _ ->
                                move?.cancel()
                                val current = PhotographFrame(scaleNow.value, panNow.value)
                                val zoomed = photographZoomTo(current, current.scale * zoom, centroid, view, fitted)
                                val next = photographClamp(zoomed.scale, zoomed.offset + pan, view, fitted)
                                live.scale = next.scale
                                live.pan = next.offset
                            }
                        }
                    }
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

        if (chrome) {
            ViewerChrome(
                scale = live.scale,
                title = title,
                location = location,
                showHint = showHint && live.scale <= 1.02f,
                onClose = onClose,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

private class LivePhotograph {
    var scale by mutableFloatStateOf(PhotographMinScale)
    var pan by mutableStateOf(Offset.Zero)
}

@Composable
private fun ViewerChrome(
    scale: Float,
    title: String,
    location: String,
    showHint: Boolean,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val atFit = scale <= 1.02f
    val label = photographZoomLabel(scale)
    Box(modifier) {
        val quietBar = remember { MutableInteractionSource() }
        val quietCaption = remember { MutableInteractionSource() }
        Row(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .clickable(quietBar, indication = null) {}
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = "Close", tint = ViewerInk)
            }
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = ViewerInk,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .weight(1f)
                    .semantics { contentDescription = "Zoom $label" },
            )
            Box(Modifier.size(48.dp))
        }
        if (atFit) {
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .clickable(quietCaption, indication = null) {}
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.35f to ViewerBackdrop.copy(alpha = 0.72f),
                            1f to ViewerBackdrop,
                        ),
                    )
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (showHint) {
                    Text(
                        text = "Pinch to zoom",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ViewerInk.copy(alpha = 0.62f),
                    )
                }
                if (title.isNotBlank()) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = ViewerInk,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 18.dp),
                    )
                }
                if (location.isNotBlank()) {
                    Text(
                        text = location,
                        style = MaterialTheme.typography.bodyLarge,
                        color = ViewerInk.copy(alpha = 0.72f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }
    }
}
