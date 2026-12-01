package com.trailpieces.app.layers.v3

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Tick when a piece is picked up, and a short brightening when it locks.
 *
 * The photograph is the reward: the locked piece lightens, then is gone.
 * Nothing here waits, and the next drag is never blocked.
 *
 * Turn it off by passing [SilentRevealFeedback] to [RevealScreen].
 * Tune [GlowMs] and [GlowPeak] here. To remove it, delete this file and the
 * three call sites: [RevealSession.startDrag], the [RevealScreen] default,
 * and the draw in `drawPhoto`.
 */

/** How long the lock light lasts. Kept under a fifth of a second. */
private const val GlowMs = 180

/** Peak added brightness of the locked piece. 0 is invisible, 1 is a white overlay. */
private const val GlowPeak = 0.34f

/** Lingers near the peak, then fades. */
private val GlowFade = CubicBezierEasing(0.2f, 0f, 0.4f, 1f)

internal class LockGlow(
    val pieceId: Int,
    val alpha: Animatable<Float, AnimationVector1D>,
)

class PieceReward(
    private val view: View,
    private val scope: CoroutineScope,
) : RevealFeedback {
    internal var glow by mutableStateOf<LockGlow?>(null)

    private var glowJob: Job? = null

    override fun onLift(pieceId: Int) {
        tap(HapticFeedbackConstants.CONTEXT_CLICK)
    }

    override fun onCorrectRelease(pieceId: Int) {
        tap(lockFeedback())
        val alpha = Animatable(GlowPeak)
        val next = LockGlow(pieceId, alpha)
        glowJob?.cancel()
        glow = next
        glowJob = scope.launch {
            alpha.animateTo(0f, tween(GlowMs, easing = GlowFade))
            if (glow === next) glow = null
        }
    }

    fun dismiss() {
        glowJob?.cancel()
        glow = null
    }

    private fun tap(kind: Int) {
        view.performHapticFeedback(kind, HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING)
    }

    private fun lockFeedback(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.CONTEXT_CLICK
        }
    }
}

@Composable
fun rememberPieceReward(): PieceReward {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    return remember(view, scope) { PieceReward(view, scope) }
}

/**
 * Draws the lock light on top of the piece, using the piece's own pixels.
 * While the piece is still sliding home, the light follows the lift.
 */
internal fun DrawScope.drawLockBrighten(
    reward: PieceReward,
    scene: RevealScene,
    bitmaps: RevealBitmaps,
    scale: Float,
    settle: Settle?,
) {
    val glow = reward.glow ?: return
    val amount = glow.alpha.value
    if (amount <= 0.01f) return
    val piece = scene.pieces.firstOrNull { it.id == glow.pieceId } ?: return
    val home = Offset(piece.bbox.left.toFloat(), piece.bbox.top.toFloat())
    val travel = settle?.takeIf { it.pieceId == piece.id && it.progress.value < SettleSlide }
    if (travel != null) {
        val k = FastOutSlowInEasing.transform(travel.progress.value / SettleSlide)
        val at = travel.fromScene + (home - travel.fromScene) * k
        val lift = bitmaps.lifts[piece.id] ?: return
        brighten(
            image = lift,
            left = (at.x - scene.liftPad) * scale,
            top = (at.y - scene.liftPad) * scale,
            width = lift.width * scale,
            height = lift.height * scale,
            amount = amount,
        )
    } else {
        val crop = bitmaps.crops[piece.id] ?: return
        brighten(
            image = crop,
            left = piece.bbox.left * scale,
            top = piece.bbox.top * scale,
            width = crop.width * scale,
            height = crop.height * scale,
            amount = amount,
        )
    }
}

private fun DrawScope.brighten(
    image: ImageBitmap,
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    amount: Float,
) {
    drawImage(
        image = image,
        dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
        dstSize = IntSize(width.roundToInt().coerceAtLeast(1), height.roundToInt().coerceAtLeast(1)),
        alpha = amount,
        blendMode = BlendMode.Plus,
    )
}
