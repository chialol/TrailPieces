package com.trailpieces.app.layers.v3

/**
 * Pickup and lock playback. The session calls [onLift] when a drag starts,
 * [onCorrectRelease] when a piece locks, and [onSceneAlive] when the last
 * piece locks.
 *
 * [PieceReward] is the current playback. [SilentRevealFeedback] plays nothing.
 * The color fade that wakes the whole photo is the completion of the scene,
 * not part of this hook.
 */
interface RevealFeedback {
    fun onLift(pieceId: Int) {}

    fun onCorrectRelease(pieceId: Int) {}

    fun onSceneAlive() {}
}

object SilentRevealFeedback : RevealFeedback
