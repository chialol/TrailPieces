@file:OptIn(ExperimentalSharedTransitionApi::class)

package com.trailpieces.app.layers.v3

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.trailpieces.app.R
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val SnapThresholdDp = 20.dp
private val StripIconHeight = 76.dp
private val IconMaxWidth = 180.dp
private val Backdrop = Color(0xFF0D0E0C)
private val OnBackdrop = Color(0xFFE9E5DA)
private val Sunlight = Color(0xFFE9C38A)
private const val HintMs = 700

private const val GrowMs = 170
private const val CenterMs = 140
/** Midpoint of the piece. The finger stays here so the piece can reach the bottom edge. */
private val PieceCenter = Offset(0.5f, 0.5f)
private const val ReturnMs = 260
internal const val SettleSlide = 0.3f
private const val SettleMs = 520
private const val ShrinkMs = 1000
private val LensEasing = CubicBezierEasing(0.45f, 0.05f, 0.2f, 1f)
private val MinBand = 168.dp
private val MaxBand = 300.dp

@Composable
fun RevealScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    feedback: RevealFeedback = rememberPieceReward(),
    ambience: SceneAmbience = QuietSceneAmbience,
    ending: RevealEnding? = null,
    guide: FieldGuide? = null,
    lens: LensProfile? = null,
    onContinue: () -> Unit = {},
    initialSceneId: String? = null,
    onCompleted: () -> Unit = {},
    onPresentationSettled: () -> Unit = {},
    onReplayStarted: () -> Unit = {},
    /** Piece ids already home from a previous visit. Ignored once the photo is complete. */
    initialPlaced: Set<Int> = emptySet(),
    /** Called with the placed piece ids before leaving an unfinished puzzle. */
    onLeaveProgress: (List<Int>) -> Unit = {},
    startCompleted: Boolean = false,
    /** Pieces are already home. Play the gloss, zoom out, then the reading band. */
    celebrate: Boolean = false,
    readingBand: Boolean = false,
    footer: @Composable () -> Unit = {},
) {
    val context = LocalContext.current
    val scenes = remember { RevealLoader.loadAll(context) }
    var selectedId by rememberSaveable(initialSceneId) { mutableStateOf(initialSceneId) }
    val selected = scenes.firstOrNull { it.id == selectedId }
    val locked = initialSceneId != null
    fun leave() {
        if (locked) onBack() else selectedId = null
    }

    when {
        scenes.isEmpty() || (locked && selected == null) -> MissingRevealScene(onBack = onBack, modifier = modifier)
        selected == null -> ScenePicker(
            scenes = scenes,
            onPick = { selectedId = it.id },
            onBack = onBack,
            modifier = modifier,
        )
        else -> {
            BackHandler { leave() }
            key(selected.id) {
                RevealPlayfield(
                    scene = selected,
                    onBack = { leave() },
                    feedback = feedback,
                    ambience = ambience,
                    ending = ending,
                    guide = guide,
                    lens = lens,
                    onContinue = onContinue,
                    onCompleted = onCompleted,
                    onPresentationSettled = onPresentationSettled,
                    onReplayStarted = onReplayStarted,
                    initialPlaced = initialPlaced,
                    onLeaveProgress = onLeaveProgress,
                    startCompleted = startCompleted,
                    celebrate = celebrate,
                    readingBand = readingBand,
                    footer = footer,
                    modifier = modifier,
                )
            }
        }
    }
}

@Composable
private fun ScenePicker(
    scenes: List<RevealScene>,
    onPick: (RevealScene) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Backdrop)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = OnBackdrop)
        }
        Text(
            text = "Choose a photo",
            style = MaterialTheme.typography.headlineSmall,
            color = OnBackdrop,
            modifier = Modifier.padding(start = 4.dp, top = 4.dp, bottom = 16.dp),
        )
        scenes.forEach { scene ->
            key(scene.id) {
                SceneCard(scene = scene, onClick = { onPick(scene) })
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun SceneCard(scene: RevealScene, onClick: () -> Unit) {
    val context = LocalContext.current
    val cover by produceState<ImageBitmap?>(null, scene.id) {
        value = runCatching { RevealBitmaps.loadCover(context, scene) }.getOrNull()
    }
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp)
            .clip(shape)
            .background(Color(0xFF1C1E1A))
            .clickable(onClick = onClick),
    ) {
        cover?.let { bitmap ->
            Image(
                bitmap = bitmap,
                contentDescription = scene.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.55f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.7f),
                    ),
                ),
        )
        Text(
            text = scene.title,
            style = MaterialTheme.typography.titleLarge,
            color = Color.White,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(16.dp),
        )
    }
}

/** Lift-in-progress. [finger] changes every frame and is only read while drawing. */
private class DragState {
    var pieceId by mutableStateOf<Int?>(null)
    var finger by mutableStateOf(Offset.Zero)
    /**
     * Where on the lift image the finger is, 0–1 on each axis. Starts at the touch
     * point and settles on the center while the piece is still icon-sized.
     */
    val grabAnim = Animatable(PieceCenter, Offset.VectorConverter)
    val grab: Offset get() = grabAnim.value
    var iconSizePx = Size.Zero
    var iconTopLeftInRoot = Offset.Zero
    val grow = Animatable(0f)
    var returning = false
}

/** Layout positions that change with pan or resize, written from layout callbacks. */
private class PlayGeometry {
    var rootOrigin = Offset.Zero
    var viewportBounds = Rect.Zero
    var imageTopLeftInRoot = Offset.Zero
    var viewW = 0f
    var viewH = 0f
    val iconTopLeftInRoot = HashMap<Int, Offset>()
}

internal class Settle(val pieceId: Int, val fromScene: Offset) {
    val progress = Animatable(0f)
}

private class Viewer {
    var scale by mutableFloatStateOf(1f)
    var pan by mutableStateOf(Offset.Zero)
}

private class Finale(
    aliveStart: Float = 0f,
    sheenStart: Float = 0f,
    chromeStart: Float = 1f,
    cardStart: Float = 0f,
) {
    val alive = Animatable(aliveStart)
    val flash = Animatable(0f)
    val sheen = Animatable(sheenStart)
    val pulse = Animatable(1f)
    /** 1 while the tray and progress are up, 0 when they have left. */
    val chrome = Animatable(chromeStart)
    /** 0 while the photograph stands alone, 1 when its name is in. */
    val card = Animatable(cardStart)
}

@Composable
private fun RevealPlayfield(
    scene: RevealScene,
    onBack: () -> Unit,
    feedback: RevealFeedback,
    ambience: SceneAmbience,
    ending: RevealEnding?,
    guide: FieldGuide?,
    lens: LensProfile?,
    onContinue: () -> Unit,
    onCompleted: () -> Unit,
    onPresentationSettled: () -> Unit,
    onReplayStarted: () -> Unit,
    initialPlaced: Set<Int>,
    onLeaveProgress: (List<Int>) -> Unit,
    startCompleted: Boolean,
    celebrate: Boolean,
    readingBand: Boolean,
    footer: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var failed by remember { mutableStateOf(false) }
    val bitmaps by produceState<RevealBitmaps?>(null, scene.id) {
        value = runCatching { RevealBitmaps.load(context, scene) }
            .onFailure { failed = true }
            .getOrNull()
    }
    val loaded = bitmaps
    if (failed) {
        MissingRevealScene(onBack = onBack, modifier = modifier)
        return
    }
    if (loaded == null) {
        Box(modifier.fillMaxSize().background(Backdrop), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = OnBackdrop)
        }
        return
    }

    DisposableEffect(ambience) {
        ambience.ensurePlaying()
        onDispose { ambience.endVisit() }
    }
    var showFinished by remember { mutableStateOf(startCompleted) }
    var celebrateRound by remember { mutableStateOf(celebrate) }
    var epoch by remember { mutableStateOf(0) }
    key(epoch) {
        RevealRound(
            scene = scene,
            bitmaps = loaded,
            feedback = feedback,
            ambience = ambience,
            ending = ending,
            guide = guide,
            profile = lens,
            onContinue = onContinue,
            onBack = onBack,
            onReplay = {
                showFinished = false
                celebrateRound = false
                onReplayStarted()
                epoch++
            },
            onCompleted = onCompleted,
            initialPlaced = if (epoch == 0) initialPlaced else emptySet(),
            onLeaveProgress = onLeaveProgress,
            onPresentationSettled = onPresentationSettled,
            startCompleted = showFinished,
            celebrate = celebrateRound,
            readingBand = readingBand,
            footer = footer,
            modifier = modifier,
        )
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun RevealRound(
    scene: RevealScene,
    bitmaps: RevealBitmaps,
    feedback: RevealFeedback,
    ambience: SceneAmbience,
    ending: RevealEnding?,
    guide: FieldGuide?,
    profile: LensProfile?,
    onContinue: () -> Unit,
    onBack: () -> Unit,
    onReplay: () -> Unit,
    onCompleted: () -> Unit,
    initialPlaced: Set<Int>,
    onLeaveProgress: (List<Int>) -> Unit,
    onPresentationSettled: () -> Unit,
    startCompleted: Boolean,
    celebrate: Boolean,
    readingBand: Boolean,
    footer: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val session = remember {
        RevealSession(scene).also {
            if (startCompleted || celebrate) it.restoreComplete() else it.restorePlaced(initialPlaced)
        }
    }
    session.feedback = feedback
    if (feedback is PieceReward) {
        DisposableEffect(feedback) {
            onDispose { feedback.dismiss() }
        }
    }
    val settledAlready = startCompleted && !celebrate
    val notes = remember(scene.id) { PhotographNotesSource.load(scene.id) }
    var openedPhoto by remember { mutableStateOf<CloserOpen?>(null) }
    var storyOpen by remember { mutableStateOf(false) }
    var lensOpen by remember { mutableStateOf(false) }
    val openPhotoTouch = remember { MutableInteractionSource() }
    val revealRest by animateFloatAsState(if (storyOpen) 0f else 1f, tween(420), label = "revealRest")
    val finale = remember {
        Finale(
            aliveStart = if (settledAlready) 1f else 0f,
            sheenStart = if (settledAlready) 1f else 0f,
            chromeStart = if (settledAlready) 0f else 1f,
            cardStart = if (settledAlready && ending != null) 1f else 0f,
        )
    }
    val drag = remember { DragState() }
    val geo = remember { PlayGeometry() }
    val viewer = remember { Viewer() }
    val lens = remember { Animatable(if (settledAlready && scene.isLandscape) 1f else 0f) }
    val shrink = remember { Animatable(if (settledAlready) 1f else 0f) }
    var settled by remember { mutableStateOf(settledAlready) }
    var pinchOn by remember { mutableStateOf(settledAlready) }
    var lensStartScroll by remember { mutableFloatStateOf(0f) }
    var notified by remember { mutableStateOf(false) }
    // The drag gesture captures the first release lambda. These refs stay current.
    val onCompletedRef = remember { arrayOf(onCompleted) }
    onCompletedRef[0] = onCompleted
    val onSettledRef = remember { arrayOf(onPresentationSettled) }
    onSettledRef[0] = onPresentationSettled
    var settle by remember { mutableStateOf<Settle?>(null) }
    var fit by remember { mutableStateOf(PhotoFit(0f, 0f)) }
    val scroll = rememberScrollState()
    val bandScroll = rememberScrollState()
    val snapThresholdPx = with(density) { SnapThresholdDp.toPx() }
    var hintPieceId by remember { mutableStateOf<Int?>(null) }
    val hintAlpha = remember { Animatable(0f) }
    var hintJob by remember { mutableStateOf<Job?>(null) }

    LaunchedEffect(Unit) {
        if (celebrate) return@LaunchedEffect
        if (startCompleted) {
            if (!notified) {
                notified = true
                onSettledRef[0].invoke()
            }
            return@LaunchedEffect
        }
        val max = snapshotFlow { scroll.maxValue }.first { it in 1 until Int.MAX_VALUE }
        if (lens.value == 0f) scroll.scrollTo(max / 2)
    }

    LaunchedEffect(Unit) {
        snapshotFlow { drag.pieceId != null && geo.viewportBounds.contains(drag.finger) }
            .distinctUntilChanged()
            .collect { over ->
                if (!drag.returning && drag.pieceId != null) {
                    launch {
                        runCatching {
                            drag.grow.animateTo(if (over) 1f else 0f, tween(GrowMs, easing = FastOutSlowInEasing))
                        }
                    }
                }
            }
    }

    fun displayScale(): Float = session.displayScale(fit.widthPx)

    fun returnToRow(pieceId: Int) {
        drag.returning = true
        scope.launch {
            val iconTopLeft = geo.iconTopLeftInRoot[pieceId] ?: drag.iconTopLeftInRoot
            val target = iconTopLeft + Offset(
                drag.grab.x * drag.iconSizePx.width,
                drag.grab.y * drag.iconSizePx.height,
            )
            try {
                coroutineScope {
                    launch {
                        runCatching { drag.grow.animateTo(0f, tween(ReturnMs, easing = FastOutSlowInEasing)) }
                    }
                    animate(
                        typeConverter = Offset.VectorConverter,
                        initialValue = drag.finger,
                        targetValue = target,
                        animationSpec = tween(ReturnMs, easing = FastOutSlowInEasing),
                    ) { value, _ -> drag.finger = value }
                }
            } finally {
                drag.pieceId = null
                drag.returning = false
            }
        }
    }

    fun cancelDrag() {
        val id = drag.pieceId ?: return
        if (drag.returning) return
        session.cancelDrag()
        returnToRow(id)
    }

    fun notifySettled() {
        if (notified) return
        notified = true
        pinchOn = true
        settled = true
        onSettledRef[0].invoke()
    }

    var finaleJob by remember { mutableStateOf<Job?>(null) }

    suspend fun pullCamera(durationMs: Int = CinematicTiming.PullMs) {
        val viewW = geo.viewW
        val viewH = geo.viewH
        if (viewW <= 0f || viewH <= 0f || !scene.isLandscape) return
        val play = PhotoFit.of(scene, viewW, viewH)
        if (!play.pans(viewW)) return
        if (lensStartScroll == 0f) lensStartScroll = scroll.value.toFloat()
        lens.animateTo(1f, tween(durationMs, easing = LensEasing))
    }

    suspend fun openEnding(durationMs: Int = CinematicTiming.CardMs) {
        if (ending != null) {
            finale.card.animateTo(1f, tween(durationMs, easing = FastOutSlowInEasing))
            return
        }
        if (!readingBand) return
        val viewW = geo.viewW
        val viewH = geo.viewH
        if (viewW <= 0f || viewH <= 0f) return
        val contain = PhotoFit.contained(scene, viewW, viewH)
        val plan = settledBand(
            containHeightPx = contain.heightPx,
            viewportHeightPx = viewH,
            minBandPx = with(density) { MinBand.toPx() },
            maxBandPx = with(density) { MaxBand.toPx() },
        )
        if (plan.mode == BandMode.Shrink) {
            shrink.animateTo(1f, tween(durationMs.coerceAtMost(ShrinkMs), easing = FastOutSlowInEasing))
        }
    }

    // The sound bed belongs to the visit. This sequence never starts or stops it.
    fun playFinale() {
        finaleJob?.cancel()
        finaleJob = scope.launch {
            launch { finale.chrome.animateTo(0f, tween(CinematicTiming.ChromeMs, easing = FastOutSlowInEasing)) }
            launch { finale.alive.animateTo(1f, tween(CinematicTiming.ChromeMs, easing = FastOutSlowInEasing)) }
            launch { finale.sheen.animateTo(1f, tween(CinematicTiming.SheenMs, easing = FastOutSlowInEasing)) }
            delay(CinematicTiming.ChromeMs.toLong())
            pullCamera()
            delay(CinematicTiming.AloneMs.toLong())
            openEnding()
            notifySettled()
        }
    }

    fun finishQuickly() {
        if (!session.isComplete) return
        if (finale.card.value >= 0.98f && finale.chrome.value <= 0.02f) return
        finaleJob?.cancel()
        finaleJob = scope.launch {
            settle?.progress?.snapTo(1f)
            launch { finale.chrome.animateTo(0f, tween(CinematicTiming.SkipMs)) }
            finale.alive.snapTo(1f)
            finale.sheen.snapTo(1f)
            pullCamera(CinematicTiming.SkipMs)
            openEnding(CinematicTiming.SkipMs)
            notifySettled()
        }
    }

    LaunchedEffect(Unit) {
        if (!celebrate) return@LaunchedEffect
        snapshotFlow { fit.widthPx }.first { it > 0f }
        if (scroll.maxValue > 0) scroll.scrollTo(scroll.maxValue / 2)
        playFinale()
    }

    fun release() {
        val id = drag.pieceId ?: return
        if (drag.returning) return
        val lift = bitmaps.lifts.getValue(id)
        val scale = displayScale()
        val finger = drag.finger
        if (!geo.viewportBounds.contains(finger) || scale <= 0f) {
            session.cancelDrag()
            returnToRow(id)
            return
        }
        val liftTopLeft = anchoredTopLeft(finger, drag.grab, lift.width * scale, lift.height * scale)
        val pieceTopLeft = liftTopLeft + Offset(scene.liftPad * scale, scene.liftPad * scale)
        val outcome = session.tryPlace(
            pieceTopLeftInRoot = pieceTopLeft,
            imageTopLeftInRoot = geo.imageTopLeftInRoot,
            imageWidthPx = fit.widthPx,
            snapThresholdPx = snapThresholdPx,
        )
        if (outcome != PlaceOutcome.Locked) {
            returnToRow(id)
            return
        }
        val landing = Settle(id, (pieceTopLeft - geo.imageTopLeftInRoot) / scale)
        settle = landing
        drag.pieceId = null
        scope.launch {
            runCatching { drag.grow.snapTo(0f) }
            landing.progress.animateTo(1f, tween(SettleMs, easing = LinearEasing))
            if (settle === landing) settle = null
        }
        if (session.isComplete) {
            onCompletedRef[0].invoke()
            playFinale()
        }
    }

    fun beginDrag(
        piece: RevealPiece,
        fingerInRoot: Offset,
        grab: Offset,
        iconSize: Size,
        iconTopLeft: Offset,
    ) {
        if (drag.returning || drag.pieceId != null) return
        session.startDrag(piece.id)
        if (session.draggingId != piece.id) return
        drag.iconSizePx = iconSize
        drag.iconTopLeftInRoot = iconTopLeft
        drag.finger = fingerInRoot
        scope.launch { runCatching { drag.grow.snapTo(0f) } }
        scope.launch {
            runCatching {
                drag.grabAnim.snapTo(grab)
                drag.grabAnim.animateTo(PieceCenter, tween(CenterMs, easing = FastOutSlowInEasing))
            }
        }
        drag.pieceId = piece.id
    }

    fun showHint() {
        if (drag.returning || drag.pieceId != null) return
        val piece = session.inspected
            ?: session.pieces.firstOrNull { it.id !in session.placedIds }
            ?: return
        hintJob?.cancel()
        hintJob = scope.launch {
            hintPieceId = piece.id
            hintAlpha.snapTo(0.4f)
            val widthPx = fit.widthPx
            if (widthPx > 1f && fit.pans(geo.viewW)) {
                val scale = widthPx / scene.width.toFloat()
                val center = (piece.bbox.left + piece.bbox.right) / 2f * scale
                val target = (center - geo.viewW / 2f).roundToInt().coerceIn(0, scroll.maxValue)
                scroll.animateScrollTo(target)
            }
            delay(480)
            hintAlpha.animateTo(0f, tween(HintMs, easing = FastOutSlowInEasing))
            if (hintPieceId == piece.id) hintPieceId = null
        }
    }

    val complete = session.isComplete
    LaunchedEffect(profile) {
        if (profile == null) lensOpen = false
    }
    fun leaveWithProgress() {
        if (!startCompleted && !session.isComplete && session.placedCount > 0) {
            onLeaveProgress(session.placedIds.toList())
        }
        onBack()
    }
    val overlayOpen = storyOpen || openedPhoto != null || lensOpen
    BackHandler(enabled = !overlayOpen) { leaveWithProgress() }
    BackHandler(enabled = storyOpen && openedPhoto == null && !lensOpen) { storyOpen = false }

    SharedTransitionLayout(modifier.fillMaxSize()) {
    val transition = this
    Box(
        Modifier
            .fillMaxSize()
            .background(Backdrop)
            .onGloballyPositioned { geo.rootOrigin = it.positionInRoot() },
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            PlayTopBar(
                placed = session.placedCount,
                total = session.pieces.size,
                barAlpha = maxOf(finale.chrome.value, finale.card.value) * revealRest,
                progressAlpha = finale.chrome.value * (1f - finale.card.value),
                onBack = { leaveWithProgress() },
                onReplay = onReplay,
            )

            val skipEnding = complete && !settled
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clipToBounds()
                    .onGloballyPositioned { geo.viewportBounds = it.boundsInRoot() },
            ) {
                val viewW = constraints.maxWidth.toFloat()
                val viewH = constraints.maxHeight.toFloat()
                geo.viewW = viewW
                geo.viewH = viewH
                val fullContain = PhotoFit.contained(scene, viewW, viewH)
                val plan = if (readingBand) {
                    settledBand(
                        containHeightPx = fullContain.heightPx,
                        viewportHeightPx = viewH,
                        minBandPx = with(density) { MinBand.toPx() },
                        maxBandPx = with(density) { MaxBand.toPx() },
                    )
                } else {
                    SettledBand(BandMode.Overlay, 0f)
                }
                val inset = if (plan.mode == BandMode.Shrink) plan.bandPx * shrink.value else 0f
                val photoH = (viewH - inset).coerceAtLeast(1f)
                val play = PhotoFit.of(scene, viewW, photoH)
                val contain = PhotoFit.contained(scene, viewW, photoH)
                val frame = if (scene.isLandscape) {
                    lensFrame(play, contain, viewW, lensStartScroll, lens.value)
                } else {
                    LensFrame(play, 0f)
                }
                val shown = frame.fit
                if (shown != fit) fit = shown
                val scrollTarget = if (lens.value > 0f) frame.scrollPx.roundToInt() else null
                LaunchedEffect(scrollTarget) {
                    if (scrollTarget != null) scroll.scrollTo(scrollTarget.coerceAtLeast(0))
                }
                val imageW = with(density) { shown.widthPx.toDp() }
                val imageH = with(density) { shown.heightPx.toDp() }
                val pans = shown.pans(viewW) && !pinchOn
                val pinchMax = maxPinch(play, contain)

                @Composable
                fun FramedPhoto(modifier: Modifier = Modifier) {
                    Canvas(
                        modifier
                            .requiredSize(imageW, imageH)
                            .graphicsLayer {
                                scaleX = viewer.scale
                                scaleY = viewer.scale
                                translationX = viewer.pan.x
                                translationY = viewer.pan.y
                                transformOrigin = TransformOrigin.Center
                            }
                            .onGloballyPositioned { geo.imageTopLeftInRoot = it.positionInRoot() },
                    ) {
                        drawPhoto(
                            scene = scene,
                            bitmaps = bitmaps,
                            placedIds = session.placedIds,
                            settle = settle,
                            feedback = feedback,
                            finale = finale,
                            hintPieceId = hintPieceId,
                            hintAlpha = if (hintPieceId != null) hintAlpha.value else 0f,
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .fillMaxWidth()
                        .height(with(density) { photoH.toDp() })
                        .clipToBounds()
                        .then(
                            if (pinchOn) {
                                Modifier.pointerInput(pinchMax) {
                                    detectTransformGestures { _, panChange, zoom, _ ->
                                        val next = pinchScale(viewer.scale, zoom, pinchMax)
                                        viewer.scale = next
                                        viewer.pan = pinchPan(
                                            viewer.pan + panChange,
                                            viewW,
                                            photoH,
                                            shown.widthPx * next,
                                            shown.heightPx * next,
                                        )
                                        if (next <= 1.01f) viewer.pan = Offset.Zero
                                    }
                                }
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = finale.pulse.value
                                scaleY = finale.pulse.value
                            }
                            .then(
                                if (pans) {
                                    Modifier.horizontalScroll(scroll, enabled = drag.pieceId == null && !complete)
                                } else {
                                    Modifier
                                },
                            ),
                        contentAlignment = if (pans) Alignment.CenterStart else Alignment.Center,
                    ) {
                        val cardEnding = ending
                        val cardT = finale.card.value
                        if (!pans && complete && cardEnding != null) {
                            Column(
                                Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        val trayPx = TrayBlock.toPx()
                                        val leftoverNow = (photoH - shown.heightPx).coerceAtLeast(0f)
                                        val leftoverAtRest = (leftoverNow - trayPx * cardT).coerceAtLeast(0f)
                                        translationY = leftoverAtRest / 2f * (1f - cardT)
                                    }
                                    .verticalScroll(bandScroll, enabled = cardT > 0.9f),
                            ) {
                                if (guide != null) {
                                    AnimatedVisibility(
                                        visible = !storyOpen,
                                        modifier = Modifier.align(Alignment.CenterHorizontally),
                                        enter = fadeIn(tween(480)),
                                        exit = fadeOut(tween(360)),
                                    ) {
                                        Box {
                                            FramedPhoto(
                                                with(transition) {
                                                    Modifier
                                                        .sharedElement(
                                                            rememberSharedContentState(HeroKey),
                                                            this@AnimatedVisibility,
                                                            boundsTransform = GuideBounds,
                                                        )
                                                        .clickable(
                                                            interactionSource = openPhotoTouch,
                                                            indication = null,
                                                            onClick = { openedPhoto = CloserOpen.Admire },
                                                        )
                                                },
                                            )
                                            if (settled) {
                                                ViewPhotoButton(
                                                    onClick = { openedPhoto = CloserOpen.Admire },
                                                    modifier = Modifier
                                                        .align(Alignment.BottomEnd)
                                                        .padding(12.dp),
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    Box(Modifier.align(Alignment.CenterHorizontally)) {
                                        FramedPhoto(
                                            if (settled) {
                                                Modifier.clickable(
                                                    interactionSource = openPhotoTouch,
                                                    indication = null,
                                                    onClick = { openedPhoto = CloserOpen.Admire },
                                                )
                                            } else {
                                                Modifier
                                            },
                                        )
                                        if (settled) {
                                            ViewPhotoButton(
                                                onClick = { openedPhoto = CloserOpen.Admire },
                                                modifier = Modifier
                                                    .align(Alignment.BottomEnd)
                                                    .padding(12.dp),
                                            )
                                        }
                                    }
                                }
                                if (cardT > 0f) {
                                    with(transition) {
                                        DiscoveryCopy(
                                            ending = cardEnding,
                                            alpha = cardT,
                                            restAlpha = revealRest,
                                            storyOpen = storyOpen,
                                            onDiscover = if (settled && guide != null) {
                                                { storyOpen = true }
                                            } else {
                                                null
                                            },
                                            onLookCloser = if (settled && notes.details.isNotEmpty()) {
                                                { openedPhoto = CloserOpen.Browse }
                                            } else {
                                                null
                                            },
                                            detailCount = notes.details.size,
                                        )
                                    }
                                }
                            }
                        } else {
                            FramedPhoto(
                                Modifier.align(if (pans) Alignment.CenterStart else Alignment.Center),
                            )
                        }
                    }
                }
                if (skipEnding) {
                    Box(
                        Modifier
                            .matchParentSize()
                            .pointerInput(Unit) {
                                detectTapGestures { finishQuickly() }
                            },
                    )
                }
                if (pans && finale.chrome.value > 0.05f) {
                    ViewportTrack(
                        scroll = scroll,
                        imageWidthPx = shown.widthPx,
                        viewWidthPx = viewW,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .offset(y = (-18).dp)
                            .graphicsLayer { alpha = finale.chrome.value },
                    )
                }
                if (settled && ending == null && plan.bandPx > 1f) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(with(density) { plan.bandPx.toDp() })
                            .verticalScroll(bandScroll),
                    ) {
                        footer()
                    }
                }
                val inspected = session.inspected
                if (!complete && inspected != null) {
                    PieceInspectOverlay(
                        piece = inspected,
                        bitmap = bitmaps.lifts[inspected.id] ?: bitmaps.icons.getValue(inspected.id),
                        liftPad = scene.liftPad,
                        mask = bitmaps.hitMasks.getValue(inspected.id),
                        onDismiss = { session.deselect() },
                    )
                }
            }
            val trayOpen = (1f - finale.card.value).coerceIn(0f, 1f)
            if (trayOpen > 0.02f) {
            PieceTray(
                alpha = finale.chrome.value,
                heightScale = trayOpen,
                session = session,
                bitmaps = bitmaps,
                drag = drag,
                geo = geo,
                onHint = ::showHint,
                onTap = { piece ->
                    if (drag.returning || drag.pieceId != null) return@PieceTray
                    session.select(piece.id)
                },
                onDragStart = { piece, fingerInRoot, grab, iconSize, iconTopLeft ->
                    beginDrag(piece, fingerInRoot, grab, iconSize, iconTopLeft)
                },
                onDrag = { fingerInRoot ->
                    if (!drag.returning && drag.pieceId != null) drag.finger = fingerInRoot
                },
                onDragEnd = { if (!drag.returning) release() },
                onDragCancel = { cancelDrag() },
            )
            }
        }

        Canvas(
            Modifier
                .fillMaxSize()
                .graphicsLayer(),
        ) {
            val id = drag.pieceId ?: return@Canvas
            val lift = bitmaps.lifts[id] ?: return@Canvas
            val icon = bitmaps.icons[id] ?: return@Canvas
            val scale = displayScale()
            if (scale <= 0f) return@Canvas
            val fullW = lift.width * scale
            val fullH = lift.height * scale
            val iconScale = if (fullW > 0f) drag.iconSizePx.width / fullW else 1f
            val grow = drag.grow.value
            val drawScale = iconScale + (1f - iconScale) * grow
            val w = fullW * drawScale
            val h = fullH * drawScale
            val topLeft = anchoredTopLeft(drag.finger, drag.grab, w, h) - geo.rootOrigin
            // Small sizes use the icon: shrinking the full lift that far with bilinear filtering breaks up the outline.
            if (grow < 1f) {
                drawScaled(icon, topLeft, w, h, alpha = 1f)
            }
            if (grow > 0f) {
                drawScaled(lift, topLeft, w, h, alpha = grow)
            }
        }
        val shownEnding = ending
        val page = guide
        if (page != null) {
            AnimatedVisibility(
                visible = storyOpen,
                enter = fadeIn(tween(640, delayMillis = 80)),
                exit = fadeOut(tween(360)),
            ) {
                with(transition) {
                    FieldGuidePage(
                        image = bitmaps.alive,
                        aspect = scene.aspectRatio,
                        guide = page,
                        visibility = this@AnimatedVisibility,
                        onClose = { storyOpen = false },
                        onLeave = onBack,
                        onContinue = onContinue,
                        onOpenPhoto = { openedPhoto = CloserOpen.Admire },
                        details = notes.details,
                        photographerName = profile?.name,
                        onOpenPhotographer = { lensOpen = true },
                        onOpenDetail = { openedPhoto = CloserOpen.Focus(it) },
                    )
                }
            }
        }
        if (lensOpen && profile != null) {
            PhotographerPage(
                profile = profile,
                onClose = { lensOpen = false },
                modifier = Modifier.fillMaxSize(),
            )
        }
        val request = openedPhoto
        if (request != null && shownEnding != null) {
            PhotographViewer(
                image = bitmaps.alive,
                title = shownEnding.title,
                location = shownEnding.location,
                onClose = { openedPhoto = null },
                modifier = Modifier.fillMaxSize(),
                details = notes.details,
                closer = request,
                onDiscoverStory = if (page != null) {
                    {
                        openedPhoto = null
                        storyOpen = true
                    }
                } else {
                    null
                },
            )
        }
    }
    }
}

private fun DrawScope.drawPhoto(
    scene: RevealScene,
    bitmaps: RevealBitmaps,
    placedIds: List<Int>,
    settle: Settle?,
    feedback: RevealFeedback,
    finale: Finale,
    hintPieceId: Int?,
    hintAlpha: Float,
) {
    val scale = size.width / scene.width
    drawImage(bitmaps.plate, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()))

    val settlingId = settle?.pieceId
    placedIds.forEach { id ->
        if (id == settlingId) return@forEach
        drawCrop(scene, bitmaps, id, scale)
    }

    if (settle != null) {
        val piece = scene.pieces.first { it.id == settle.pieceId }
        val home = Offset(piece.bbox.left.toFloat(), piece.bbox.top.toFloat())
        val t = settle.progress.value
        val lift = bitmaps.lifts.getValue(piece.id)
        if (t < SettleSlide) {
            val k = FastOutSlowInEasing.transform(t / SettleSlide)
            val at = settle.fromScene + (home - settle.fromScene) * k
            drawLift(lift, at, scene.liftPad, scale, alpha = 1f)
        } else {
            drawCrop(scene, bitmaps, piece.id, scale)
            val fade = 1f - (t - SettleSlide) / (1f - SettleSlide)
            drawLift(lift, home, scene.liftPad, scale, alpha = fade.coerceIn(0f, 1f))
        }
    }

    if (feedback is PieceReward) {
        drawLockBrighten(feedback, scene, bitmaps, scale, settle)
    }

    if (hintPieceId != null && hintAlpha > 0.01f && hintPieceId !in placedIds && hintPieceId != settle?.pieceId) {
        drawCrop(scene, bitmaps, hintPieceId, scale, alpha = hintAlpha)
    }

    val alive = finale.alive.value
    if (alive > 0f) {
        drawImage(
            bitmaps.alive,
            dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
            alpha = alive,
        )
    }

    drawCinematicSheen(finale.sheen.value)

    val flash = finale.flash.value
    if (flash > 0f) {
        drawRect(Color.White, alpha = flash, blendMode = BlendMode.Plus)
    }
}

private fun DrawScope.drawScaled(image: ImageBitmap, topLeft: Offset, width: Float, height: Float, alpha: Float) {
    withTransform({
        translate(topLeft.x, topLeft.y)
        scale(width / image.width, height / image.height, pivot = Offset.Zero)
    }) {
        drawImage(image, alpha = alpha)
    }
}

private fun DrawScope.drawCrop(
    scene: RevealScene,
    bitmaps: RevealBitmaps,
    id: Int,
    scale: Float,
    alpha: Float = 1f,
) {
    val crop = bitmaps.crops[id] ?: return
    val piece = scene.pieces.first { it.id == id }
    drawImage(
        image = crop,
        dstOffset = IntOffset((piece.bbox.left * scale).roundToInt(), (piece.bbox.top * scale).roundToInt()),
        dstSize = IntSize(
            (crop.width * scale).roundToInt().coerceAtLeast(1),
            (crop.height * scale).roundToInt().coerceAtLeast(1),
        ),
        alpha = alpha,
    )
}

private fun DrawScope.drawLift(lift: ImageBitmap, pieceTopLeftScene: Offset, pad: Int, scale: Float, alpha: Float) {
    if (alpha <= 0f) return
    val x = (pieceTopLeftScene.x - pad) * scale
    val y = (pieceTopLeftScene.y - pad) * scale
    drawImage(
        image = lift,
        dstOffset = IntOffset(x.roundToInt(), y.roundToInt()),
        dstSize = IntSize(
            (lift.width * scale).roundToInt().coerceAtLeast(1),
            (lift.height * scale).roundToInt().coerceAtLeast(1),
        ),
        alpha = alpha,
    )
}

@Composable
private fun PlayTopBar(
    placed: Int,
    total: Int,
    barAlpha: Float,
    progressAlpha: Float,
    onBack: () -> Unit,
    onReplay: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .graphicsLayer { alpha = barAlpha }
            .fillMaxWidth()
            .height(48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = OnBackdrop)
        }
        Text(
            text = "$placed / $total pieces",
            style = MaterialTheme.typography.bodyMedium,
            color = OnBackdrop.copy(alpha = progressAlpha.coerceIn(0f, 1f)),
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f),
        )
        Box {
            IconButton(onClick = { menuOpen = true }) {
                Icon(Icons.Filled.MoreVert, contentDescription = "Menu", tint = OnBackdrop)
            }
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
            ) {
                DropdownMenuItem(
                    text = { Text("Play again") },
                    onClick = {
                        menuOpen = false
                        onReplay()
                    },
                )
            }
        }
    }
}

private val TrayBlock = 48.dp + StripIconHeight + 8.dp

@Composable
private fun PieceTray(
    alpha: Float,
    heightScale: Float,
    session: RevealSession,
    bitmaps: RevealBitmaps,
    drag: DragState,
    geo: PlayGeometry,
    onHint: () -> Unit,
    onTap: (RevealPiece) -> Unit,
    onDragStart: (RevealPiece, Offset, Offset, Size, Offset) -> Unit,
    onDrag: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .systemGestureExclusion()
            .windowInsetsPadding(WindowInsets.systemGestures.only(WindowInsetsSides.Horizontal))
            .padding(horizontal = 16.dp)
            .graphicsLayer { this.alpha = alpha.coerceIn(0f, 1f) }
            .height(TrayBlock * heightScale.coerceIn(0f, 1f))
            .clipToBounds(),
    ) {
        if (heightScale > 0.4f) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Remaining pieces",
                    style = MaterialTheme.typography.bodyMedium,
                    color = OnBackdrop.copy(alpha = 0.72f),
                )
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onHint) {
                    Icon(
                        painter = painterResource(R.drawable.ic_hint),
                        contentDescription = "Hint",
                        tint = OnBackdrop,
                    )
                }
            }
            WaitingRow(
                session = session,
                bitmaps = bitmaps,
                drag = drag,
                geo = geo,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(StripIconHeight),
                onTap = onTap,
                onDragStart = onDragStart,
                onDrag = onDrag,
                onDragEnd = onDragEnd,
                onDragCancel = onDragCancel,
            )
        } else {
            Spacer(Modifier.height(48.dp + StripIconHeight))
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun ViewPhotoButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .clip(RoundedCornerShape(50))
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(14.dp)) {
            val stroke = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
            val inset = 1.dp.toPx()
            val arm = size.minDimension * 0.42f
            val right = size.width - inset
            val bottom = size.height - inset
            drawLine(OnBackdrop, Offset(right - arm, inset), Offset(right, inset), strokeWidth = stroke.width, cap = stroke.cap)
            drawLine(OnBackdrop, Offset(right, inset), Offset(right, inset + arm), strokeWidth = stroke.width, cap = stroke.cap)
            drawLine(OnBackdrop, Offset(inset, bottom - arm), Offset(inset, bottom), strokeWidth = stroke.width, cap = stroke.cap)
            drawLine(OnBackdrop, Offset(inset, bottom), Offset(inset + arm, bottom), strokeWidth = stroke.width, cap = stroke.cap)
        }
        Text(
            text = "View photo",
            style = MaterialTheme.typography.labelMedium,
            color = OnBackdrop,
            modifier = Modifier.padding(start = 6.dp),
        )
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun SharedTransitionScope.DiscoveryCopy(
    ending: RevealEnding,
    alpha: Float,
    restAlpha: Float,
    storyOpen: Boolean,
    onDiscover: (() -> Unit)?,
    onLookCloser: (() -> Unit)? = null,
    detailCount: Int = 0,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .graphicsLayer {
                this.alpha = alpha.coerceIn(0f, 1f)
                translationY = (1f - alpha).coerceIn(0f, 1f) * 14.dp.toPx()
            }
            .padding(horizontal = 28.dp)
            .padding(top = 20.dp, bottom = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "✦    A NEW DISCOVERY    ✦",
            style = MaterialTheme.typography.labelSmall,
            color = Sunlight,
            letterSpacing = MaterialTheme.typography.labelSmall.letterSpacing,
            modifier = Modifier.graphicsLayer { this.alpha = restAlpha },
        )
        AnimatedVisibility(
            visible = !storyOpen,
            enter = fadeIn(tween(480)),
            exit = fadeOut(tween(360)),
        ) {
            Text(
                text = ending.title,
                style = MaterialTheme.typography.headlineSmall,
                color = OnBackdrop,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(top = 14.dp)
                    .sharedBounds(
                        rememberSharedContentState(TitleKey),
                        this@AnimatedVisibility,
                        boundsTransform = GuideBounds,
                        resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
                    ),
            )
        }
        if (ending.location.isNotBlank()) {
            AnimatedVisibility(
                visible = !storyOpen,
                enter = fadeIn(tween(480)),
                exit = fadeOut(tween(360)),
            ) {
                Text(
                    text = ending.location,
                    style = MaterialTheme.typography.bodyLarge,
                    color = OnBackdrop.copy(alpha = 0.72f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .sharedBounds(
                            rememberSharedContentState(PlaceKey),
                            this@AnimatedVisibility,
                            boundsTransform = GuideBounds,
                            resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
                        ),
                )
            }
        }
        Row(
            modifier = Modifier
                .padding(top = 16.dp)
                .graphicsLayer { this.alpha = restAlpha },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Filled.Check,
                contentDescription = null,
                tint = OnBackdrop.copy(alpha = 0.72f),
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = "Added to your journal",
                style = MaterialTheme.typography.bodyMedium,
                color = OnBackdrop.copy(alpha = 0.72f),
                modifier = Modifier.padding(start = 6.dp),
            )
        }
        if (onLookCloser != null && detailCount > 0) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 18.dp)
                    .graphicsLayer { this.alpha = restAlpha }
                    .clickable(onClick = onLookCloser),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "Look closer",
                    style = MaterialTheme.typography.titleMedium,
                    color = OnBackdrop,
                )
                Text(
                    text = if (detailCount == 1) "1 detail to discover" else "$detailCount details to discover",
                    style = MaterialTheme.typography.bodyMedium,
                    color = OnBackdrop.copy(alpha = 0.72f),
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        if (onDiscover != null) {
            Button(
                onClick = onDiscover,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 22.dp)
                    .graphicsLayer { this.alpha = restAlpha },
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp),
            ) {
                Text("Discover its story", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun ViewportTrack(
    scroll: ScrollState,
    imageWidthPx: Float,
    viewWidthPx: Float,
    modifier: Modifier = Modifier,
) {
    if (imageWidthPx <= 1f) return
    val span = (viewWidthPx / imageWidthPx).coerceIn(0.08f, 1f)
    val start = (scroll.value / imageWidthPx).coerceIn(0f, 1f - span)
    Box(
        modifier
            .width(148.dp)
            .height(3.dp)
            .semantics { contentDescription = "Visible portion of the photograph" }
            .clip(RoundedCornerShape(50))
            .background(OnBackdrop.copy(alpha = 0.28f)),
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(span)
                .offset(x = 148.dp * start)
                .background(Sunlight),
        )
    }
}

@Composable
private fun WaitingRow(
    session: RevealSession,
    bitmaps: RevealBitmaps,
    drag: DragState,
    geo: PlayGeometry,
    modifier: Modifier = Modifier,
    onTap: (piece: RevealPiece) -> Unit,
    onDragStart: (piece: RevealPiece, fingerInRoot: Offset, grab: Offset, iconSize: Size, iconTopLeft: Offset) -> Unit,
    onDrag: (fingerInRoot: Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
) {
    val selectedId = session.inspected?.id
    val draggingId = drag.pieceId
    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        session.pieces.filter { it.id !in session.placedIds }.forEach { piece ->
            key(piece.id) {
                val icon = bitmaps.icons.getValue(piece.id)
                val (w, h) = iconDp(icon, StripIconHeight)
                WaitingIcon(
                    piece = piece,
                    icon = icon,
                    width = w,
                    height = h,
                    selected = piece.id == selectedId,
                    hidden = draggingId == piece.id,
                    geo = geo,
                    onTap = { onTap(piece) },
                    onDragStart = onDragStart,
                    onDrag = onDrag,
                    onDragEnd = onDragEnd,
                    onDragCancel = onDragCancel,
                )
            }
        }
    }
}

@Composable
private fun WaitingIcon(
    piece: RevealPiece,
    icon: ImageBitmap,
    width: Dp,
    height: Dp,
    selected: Boolean,
    hidden: Boolean,
    geo: PlayGeometry,
    onTap: () -> Unit,
    onDragStart: (piece: RevealPiece, fingerInRoot: Offset, grab: Offset, iconSize: Size, iconTopLeft: Offset) -> Unit,
    onDrag: (fingerInRoot: Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
) {
    val origin = remember { arrayOf(Offset.Zero) }
    Image(
        bitmap = icon,
        contentDescription = piece.label,
        contentScale = ContentScale.FillBounds,
        modifier = Modifier
            .size(width, height)
            .graphicsLayer { alpha = if (hidden) 0f else 1f }
            .then(
                if (selected) {
                    Modifier.border(2.dp, OnBackdrop, RoundedCornerShape(10.dp))
                } else {
                    Modifier
                },
            )
            .onGloballyPositioned {
                origin[0] = it.positionInRoot()
                geo.iconTopLeftInRoot[piece.id] = origin[0]
            }
            .pointerInput(piece.id) {
                val slop = viewConfiguration.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val pointerId = down.id
                    var claimed = false
                    var ended = false
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                            if (!change.pressed) {
                                ended = true
                                if (claimed) onDragEnd() else onTap()
                                break
                            }
                            if (!claimed) {
                                val delta = change.position - down.position
                                when (classifyStripMove(delta.x, delta.y, slop)) {
                                    StripGesture.Pending -> Unit
                                    StripGesture.Scroll -> {
                                        ended = true
                                        break
                                    }
                                    StripGesture.Drag -> {
                                        claimed = true
                                        val sizePx = Size(size.width.toFloat(), size.height.toFloat())
                                        val grab = Offset(
                                            (down.position.x / sizePx.width).coerceIn(0f, 1f),
                                            (down.position.y / sizePx.height).coerceIn(0f, 1f),
                                        )
                                        onDragStart(piece, origin[0] + change.position, grab, sizePx, origin[0])
                                        change.consume()
                                        onDrag(origin[0] + change.position)
                                    }
                                }
                            } else {
                                change.consume()
                                onDrag(origin[0] + change.position)
                            }
                        }
                    } finally {
                        if (claimed && !ended) onDragCancel()
                    }
                }
            },
    )
}

private fun iconDp(icon: ImageBitmap, targetHeight: Dp): Pair<Dp, Dp> {
    val aspect = icon.width.toFloat() / icon.height.toFloat().coerceAtLeast(1f)
    val width = targetHeight * aspect
    return if (width <= IconMaxWidth) width to targetHeight else IconMaxWidth to (IconMaxWidth / aspect)
}

@Composable
private fun MissingRevealScene(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "No reveal scene yet",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = "Drop photo.jpg, photo-bw.jpg, and numbered pieces in shared/source/reveal/<name>/, then run tools/prep_reveal.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 12.dp),
        )
        TextButton(onClick = onBack, modifier = Modifier.padding(top = 24.dp)) {
            Text("Back")
        }
    }
}
