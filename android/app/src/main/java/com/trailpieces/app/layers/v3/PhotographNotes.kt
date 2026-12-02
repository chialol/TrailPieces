package com.trailpieces.app.layers.v3

/**
 * A point of interest on a photograph.
 * [anchorX] and [anchorY] run from 0 to 1 across the picture, so the point
 * stays on the same subject at any screen size, orientation, or zoom.
 */
data class PhotoDetail(
    val id: String,
    val title: String,
    val description: String,
    val category: String,
    val anchorX: Float,
    val anchorY: Float,
    val zoom: Float,
)

data class PhotographNotes(
    val details: List<PhotoDetail>,
)

/**
 * Notes that will travel with the photograph. This reads stand-in values
 * until those files are actually published.
 */
object PhotographNotesSource {
    fun load(photoId: String): PhotographNotes {
        return samples[photoId] ?: PhotographNotes(emptyList())
    }

    private val samples = mapOf(
        "mianyue" to PhotographNotes(
            details = listOf(
                PhotoDetail(
                    id = "rockfall-shelter",
                    title = "An Open-Sided Shelter",
                    description = "The open side follows the cliff, while the roof was built to protect passing trains from falling rock.",
                    category = "history",
                    anchorX = 0.82f,
                    anchorY = 0.48f,
                    zoom = 2.5f,
                ),
                PhotoDetail(
                    id = "railway-tracks",
                    title = "The Old Railway Tracks",
                    description = "A closer look at the railway beneath the shelter.",
                    category = "history",
                    anchorX = 0.72f,
                    anchorY = 0.85f,
                    zoom = 2.0f,
                ),
            ),
        ),
    )
}

/** How the shared viewer was opened. Admire is the plain photograph. */
sealed interface CloserOpen {
    data object Admire : CloserOpen
    data object Browse : CloserOpen
    data class Focus(val index: Int) : CloserOpen
}
