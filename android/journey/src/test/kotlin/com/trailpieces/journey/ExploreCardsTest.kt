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
    ) = Photo(id, id, sceneryId, moodIds, revealId = id, blurb = "")

    private fun catalog(
        moods: List<Mood>,
        sceneries: List<Scenery> = emptyList(),
        photos: List<Photo>,
        trails: List<Trail>,
    ) = Catalog(version = 1, moods = moods, sceneries = sceneries, photos = photos, trails = trails)
}
