package com.trailpieces.journey

/** One downloaded package and the catalog it contributed. */
data class PackageEdition(
    val id: String,
    val title: String,
    val catalog: Catalog,
)

enum class ExploreLens {
    Places,
    Mood,
    Scenery,
}

data class ExploreCard(
    val id: String,
    val eyebrow: String?,
    val title: String,
    val discoveries: Int,
    val collected: Int,
    val coverPhotoId: String,
)

/**
 * Places are the authored trails. Mood and scenery group the same downloaded photos.
 * The cover is the first photo in that group.
 */
fun exploreCards(
    editions: List<PackageEdition>,
    lens: ExploreLens,
    completedPhotoIds: Set<String>,
): List<ExploreCard> {
    return when (lens) {
        ExploreLens.Places -> placeCards(editions, completedPhotoIds)
        ExploreLens.Mood -> groupedCards(editions, completedPhotoIds, byMood = true)
        ExploreLens.Scenery -> groupedCards(editions, completedPhotoIds, byMood = false)
    }
}

private fun placeCards(
    editions: List<PackageEdition>,
    completedPhotoIds: Set<String>,
): List<ExploreCard> {
    return editions.flatMap { edition ->
        val photosById = edition.catalog.photos.associateBy { it.id }
        edition.catalog.trails.mapNotNull { trail ->
            val photos = trail.photoIds.mapNotNull { photosById[it] }
            if (photos.isEmpty()) return@mapNotNull null
            card(
                id = "${edition.id}:${trail.id}",
                eyebrow = edition.title,
                title = trail.title,
                photoIds = photos.map { it.id },
                coverPhotoId = photos.first().id,
                completedPhotoIds = completedPhotoIds,
            )
        }
    }
}

private fun groupedCards(
    editions: List<PackageEdition>,
    completedPhotoIds: Set<String>,
    byMood: Boolean,
): List<ExploreCard> {
    val members = linkedMapOf<String, MutableList<Pair<String, String>>>()
    val titles = linkedMapOf<String, String>()
    for (edition in editions) {
        val moodTitles = edition.catalog.moods.associate { it.id to it.title }
        val sceneryTitles = edition.catalog.sceneries.associate { it.id to it.title }
        for (photo in edition.catalog.photos) {
            val keys = if (byMood) photo.moodIds else listOf(photo.sceneryId)
            for (key in keys) {
                if (key.isBlank()) continue
                members.getOrPut(key) { mutableListOf() }.add(edition.title to photo.id)
                if (key !in titles) {
                    titles[key] = (if (byMood) moodTitles[key] else sceneryTitles[key]) ?: key
                }
            }
        }
    }
    return members.map { (id, photos) ->
        val packages = photos.map { it.first }.distinct()
        card(
            id = id,
            eyebrow = packages.singleOrNull(),
            title = titles[id] ?: id,
            photoIds = photos.map { it.second },
            coverPhotoId = photos.first().second,
            completedPhotoIds = completedPhotoIds,
        )
    }
}

private fun card(
    id: String,
    eyebrow: String?,
    title: String,
    photoIds: List<String>,
    coverPhotoId: String,
    completedPhotoIds: Set<String>,
): ExploreCard {
    return ExploreCard(
        id = id,
        eyebrow = eyebrow,
        title = title,
        discoveries = photoIds.size,
        collected = photoIds.count { it in completedPhotoIds },
        coverPhotoId = coverPhotoId,
    )
}
