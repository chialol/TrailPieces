package com.trailpieces.app.layers.v3

/**
 * The sound bed for one visit to a photograph.
 *
 * It starts with the puzzle and keeps playing through the reveal and the story.
 * Finale phases must not start, stop, or replace it. [endVisit] runs only when
 * the player leaves the photograph.
 *
 * [QuietSceneAmbience] is the stand-in until a soundtrack is attached.
 */
interface SceneAmbience {
    fun ensurePlaying()

    fun endVisit()
}

object QuietSceneAmbience : SceneAmbience {
    override fun ensurePlaying() {}

    override fun endVisit() {}
}
