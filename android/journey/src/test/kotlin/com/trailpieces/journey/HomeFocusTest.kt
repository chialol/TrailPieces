package com.trailpieces.journey

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class HomeFocusTest {

    @Test
    fun theNewestPlayLeadsEvenWhenAnotherPuzzleIsCloserToDone() {
        val progress = PlayerProgress(
            playerId = "p",
            completedPhotoIds = emptySet(),
            openPieces = mapOf("ridge" to setOf(1, 2, 3, 4, 5), "tunnel" to setOf(1)),
            playedAt = mapOf("ridge" to 10L, "tunnel" to 50L),
        )
        val focus = homeFocus(editions(), progress)
        val resume = assertIs<HomeFocus.Resume>(focus)
        assertEquals(listOf("tunnel", "ridge"), resume.puzzles.map { it.photoId })
        assertEquals(1, resume.puzzles.first().placed)
        assertEquals(5, resume.puzzles.last().placed)
    }

    @Test
    fun aVisitThatPlacedNothingIsNotAnUnfinishedPuzzle() {
        val progress = PlayerProgress("p", emptySet())
        val seen = mutableListOf<String>()
        val focus = homeFocus(editions(), progress) { choices ->
            seen += choices.map { it.photoId }
            choices.first()
        }
        assertIs<HomeFocus.Discover>(focus)
        assertEquals(listOf("ridge", "tunnel", "pond", "mist"), seen)
    }

    @Test
    fun severalUnfinishedTrailsFollowTheMostRecentCompletedPhotograph() {
        val progress = PlayerProgress(
            playerId = "p",
            completedPhotoIds = setOf("ridge", "pond"),
            completedAt = mapOf("ridge" to 10L, "pond" to 80L),
        )
        val focus = homeFocus(editions(), progress)
        val trail = assertIs<HomeFocus.Continue>(focus).trail
        assertEquals("taiwan:west", trail.placeId)
        assertEquals("mist", trail.nextPhotoId)
        assertEquals(1, trail.discovered)
    }

    @Test
    fun aFinishedTrailDoesNotHideAnOlderUnfinishedOne() {
        val progress = PlayerProgress(
            playerId = "p",
            completedPhotoIds = setOf("ridge", "pond", "mist"),
            completedAt = mapOf("ridge" to 10L, "pond" to 80L, "mist" to 90L),
        )
        val focus = homeFocus(editions(), progress)
        val trail = assertIs<HomeFocus.Continue>(focus).trail
        assertEquals("taiwan:east", trail.placeId)
        assertEquals("tunnel", trail.nextPhotoId)
    }

    @Test
    fun theFeaturedPuzzleIsWhicheverUnstartedPhotographThePickerReturns() {
        val progress = PlayerProgress("p", setOf("ridge", "tunnel"))
        val focus = homeFocus(editions(), progress) { it.last() }
        val puzzle = assertIs<HomeFocus.Discover>(focus).puzzle
        assertEquals("mist", puzzle.photoId)
        assertTrue(puzzle.placed == 0)
    }

    @Test
    fun nothingLeftToPlayIsQuiet() {
        val progress = PlayerProgress("p", setOf("ridge", "tunnel", "pond", "mist"))
        assertIs<HomeFocus.Quiet>(homeFocus(editions(), progress))
    }
}

private fun editions(): List<PackageEdition> {
    val photos = listOf(
        photo("ridge", "Ridges of Eryanping"),
        photo("tunnel", "Fern-Curtained Tunnel"),
        photo("pond", "Still Pond"),
        photo("mist", "Morning Mist"),
    )
    val catalog = Catalog(
        version = 1,
        moods = emptyList(),
        sceneries = emptyList(),
        photos = photos,
        trails = listOf(
            Trail("east", "Mianyue Line", "A line through the forest.", listOf("ridge", "tunnel")),
            Trail("west", "Alishan", "Ancient trees.", listOf("pond", "mist")),
        ),
    )
    return listOf(PackageEdition(id = "taiwan", title = "Taiwan", catalog = catalog))
}

private fun photo(id: String, title: String) = Photo(
    id = id,
    title = title,
    sceneryId = "forest",
    moodIds = emptyList(),
    revealId = id,
    blurb = "A quiet place.",
)
