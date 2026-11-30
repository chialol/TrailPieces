package com.trailpieces.journey

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ExploreCardsTest {

    @Test
    fun placesUseTheFirstPhotoAndThePackageName() {
        val cards = exploreCards(listOf(taiwan()), ExploreLens.Places, setOf("alishan"))
        assertEquals(listOf("taiwan:alishan", "taiwan:mianyue-line"), cards.map { it.id })
        assertEquals("Alishan", cards[0].title)
        assertEquals("Taiwan", cards[0].eyebrow)
        assertEquals("alishan", cards[0].coverPhotoId)
        assertEquals(2, cards[0].discoveries)
        assertEquals(1, cards[0].collected)
        assertEquals("mianyue", cards[1].coverPhotoId)
        assertEquals(0, cards[1].collected)
    }

    @Test
    fun aMoodSharedByTwoPackagesHasNoSinglePlaceName() {
        val second = PackageEdition(
            id = "oregon",
            title = "Oregon",
            catalog = catalog(
                moods = listOf(Mood("misty", "Misty", "")),
                photos = listOf(photo("falls", moodIds = listOf("misty"))),
                trails = emptyList(),
            ),
        )
        val cards = exploreCards(listOf(taiwan(), second), ExploreLens.Mood, emptySet())
        val misty = cards.first { it.id == "misty" }
        assertEquals("Misty", misty.title)
        assertNull(misty.eyebrow)
        assertEquals(2, misty.discoveries)
        assertEquals("quiet-ridge", misty.coverPhotoId)
    }

    @Test
    fun openingAPlaceKeepsCollectedPhotosAndSuggestsTheFirstGap() {
        val edition = PackageEdition(
            id = "taiwan",
            title = "Taiwan",
            catalog = catalog(
                moods = emptyList(),
                photos = listOf(
                    photo("mianyue", title = "Mianyue's Cliffside Gallery", revealId = "mianyue-scene"),
                    photo("mianyue3", title = "Before the First Light"),
                    photo("mianyue5", title = "The Fern-Curtained Tunnel"),
                ),
                trails = listOf(
                    Trail(
                        id = "mianyue-line",
                        title = "Mianyue Line",
                        summary = "A former logging railway.",
                        photoIds = listOf("mianyue", "gone", "mianyue3", "mianyue5"),
                    ),
                ),
            ),
        )
        val detail = placeDetail(listOf(edition), "taiwan:mianyue-line", setOf("mianyue", "mianyue5"))
        assertEquals("Taiwan", detail!!.eyebrow)
        assertEquals("Mianyue Line", detail.title)
        assertEquals("A former logging railway.", detail.summary)
        assertEquals("mianyue", detail.heroPhotoId)
        assertEquals(listOf("mianyue", "mianyue3", "mianyue5"), detail.stops.map { it.photoId })
        assertEquals("mianyue-scene", detail.stops[0].revealId)
        assertEquals("Mianyue's Cliffside Gallery", detail.stops[0].title)
        assertEquals(
            listOf(PlaceStopMark.Collected, PlaceStopMark.InProgress, PlaceStopMark.Collected),
            detail.stops.map { it.mark },
        )
        assertEquals("mianyue3", detail.continuePhotoId)
        assertEquals(2, detail.discovered)
        assertEquals(3, detail.total)
    }

    @Test
    fun stopsAfterTheFirstGapStayUndiscovered() {
        val edition = PackageEdition(
            id = "taiwan",
            title = "Taiwan",
            catalog = catalog(
                moods = emptyList(),
                photos = listOf(
                    photo("mianyue"),
                    photo("mianyue3"),
                    photo("mianyue5"),
                ),
                trails = listOf(
                    Trail(
                        id = "mianyue-line",
                        title = "Mianyue Line",
                        summary = "",
                        photoIds = listOf("mianyue", "mianyue3", "mianyue5"),
                        story = "Built in 1915.",
                    ),
                ),
            ),
        )
        val detail = placeDetail(listOf(edition), "taiwan:mianyue-line", setOf("mianyue"))!!
        assertEquals("Built in 1915.", detail.summary)
        assertEquals(
            listOf(PlaceStopMark.Collected, PlaceStopMark.InProgress, PlaceStopMark.Undiscovered),
            detail.stops.map { it.mark },
        )
        assertEquals("mianyue3", detail.continuePhotoId)
    }

    @Test
    fun aFinishedPlaceContinuesFromTheFirstPhoto() {
        val detail = placeDetail(listOf(taiwan()), "taiwan:mianyue-line", setOf("mianyue"))!!
        assertEquals(PlaceStopMark.Collected, detail.stops.single().mark)
        assertEquals("mianyue", detail.continuePhotoId)
        assertEquals(1, detail.discovered)
    }

    @Test
    fun aMissingPlaceIsAbsent() {
        assertNull(placeDetail(listOf(taiwan()), "taiwan:nope", emptySet()))
        assertNull(placeDetail(listOf(taiwan()), "nope", emptySet()))
    }

    @Test
    fun sceneryKeepsThePackageWhenEveryPhotoIsFromOnePlace() {
        val cards = exploreCards(listOf(taiwan()), ExploreLens.Scenery, setOf("mianyue"))
        val railway = cards.first { it.id == "railway" }
        assertEquals("Railway", railway.title)
        assertEquals("Taiwan", railway.eyebrow)
        assertEquals("mianyue", railway.coverPhotoId)
        assertEquals(1, railway.collected)
    }

    private fun taiwan(): PackageEdition {
        return PackageEdition(
            id = "taiwan",
            title = "Taiwan",
            catalog = catalog(
                moods = listOf(Mood("quiet", "Quiet", ""), Mood("misty", "Misty", "")),
                sceneries = listOf(Scenery("farmland", "Farmland", ""), Scenery("railway", "Railway", "")),
                photos = listOf(
                    photo("alishan", sceneryId = "farmland", moodIds = listOf("quiet")),
                    photo("quiet-ridge", sceneryId = "farmland", moodIds = listOf("misty")),
                    photo("mianyue", sceneryId = "railway", moodIds = listOf("quiet")),
                ),
                trails = listOf(
                    Trail("alishan", "Alishan", "", listOf("alishan", "quiet-ridge")),
                    Trail("mianyue-line", "Mianyue Line", "", listOf("mianyue")),
                ),
            ),
        )
    }

    private fun photo(
        id: String,
        sceneryId: String = "farmland",
        moodIds: List<String> = listOf("quiet"),
        title: String = id,
        revealId: String = id,
    ) = Photo(id, title, sceneryId, moodIds, revealId = revealId, blurb = "")

    private fun catalog(
        moods: List<Mood>,
        sceneries: List<Scenery> = emptyList(),
        photos: List<Photo>,
        trails: List<Trail>,
    ) = Catalog(version = 1, moods = moods, sceneries = sceneries, photos = photos, trails = trails)
}
