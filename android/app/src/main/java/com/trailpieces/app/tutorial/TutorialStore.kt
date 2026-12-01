package com.trailpieces.app.tutorial

import android.content.Context

/**
 * Survives process death. Cleared when app storage is wiped.
 * [reset] is the tutorial-preferences reset: the photograph viewer shows
 * "Pinch to zoom" again after it.
 */
class TutorialStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun isComplete(): Boolean = prefs.getBoolean(KEY, false)

    fun markComplete() {
        prefs.edit().putBoolean(KEY, true).commit()
    }

    fun hasSeenViewerHint(): Boolean = prefs.getBoolean(VIEWER_HINT, false)

    fun markViewerHintSeen() {
        prefs.edit().putBoolean(VIEWER_HINT, true).commit()
    }

    fun reset() {
        prefs.edit().clear().commit()
    }

    private companion object {
        const val FILE = "trail_pieces"
        const val KEY = "tutorial_complete"
        const val VIEWER_HINT = "photo_viewer_hint_seen"
    }
}
