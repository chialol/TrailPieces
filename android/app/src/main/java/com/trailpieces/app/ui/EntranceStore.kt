package com.trailpieces.app.ui

import android.content.Context
import java.io.File

/**
 * Remembers that Begin has been tapped, in the cache directory.
 * Clear cache (and clear storage) drops the file, so the next open shows the welcome page.
 */
class EntranceStore(context: Context) {
    private val marker = File(context.applicationContext.cacheDir, FILE)

    fun hasEntered(): Boolean = marker.exists()

    fun markEntered() {
        marker.writeText("1")
    }

    init {
        val prefs = context.applicationContext.getSharedPreferences(LEGACY_PREFS, Context.MODE_PRIVATE)
        if (prefs.contains(LEGACY_KEY)) {
            prefs.edit().remove(LEGACY_KEY).apply()
        }
    }

    private companion object {
        const val FILE = "welcome_entered"
        const val LEGACY_PREFS = "trail_pieces"
        const val LEGACY_KEY = "has_entered"
    }
}
