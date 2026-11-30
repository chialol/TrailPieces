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

enum class PlaceStopMark {
    Collected,
    InProgress,
    Undiscovered,
}

data class PlaceStop(
    val photoId: String,
    val revealId: String,
    val title: String,
    val mark: PlaceStopMark,
)

/** A place opened from Explore. Every photo stays open. */
data class PlaceDetail(
    val id: String,
    val eyebrow: String,
    val title: String,
    val summary: String,
    val heroPhotoId: String,
    val discovered: Int,
    val total: Int,
    val stops: List<PlaceStop>,
    /** First uncollected photo, or the first photo when the place is complete. */
    val continuePhotoId: String,
)

/**
 * [placeId] is the Places card id, `packageId:trailId`.
 * The first uncollected photo in walk order is the suggested next stop.
 * A later photo already collected stays collected.
 */
fun placeDetail(
    editions: List<PackageEdition>,
    placeId: String,
    completedPhotoIds: Set<String>,
): PlaceDetail? {
    val parts = placeId.split(':', limit = 2)
    if (parts.size != 2) return null
    val edition = editions.firstOrNull { it.id == parts[0] } ?: return null
    val trail = edition.catalog.trails.firstOrNull { it.id == parts[1] } ?: return null
    val photosById = edition.catalog.photos.associateBy { it.id }
    val photos = trail.photoIds.mapNotNull { photosById[it] }
    if (photos.isEmpty()) return null
    val firstOpen = photos.indexOfFirst { it.id !in completedPhotoIds }
    val stops = photos.mapIndexed { index, photo ->
        val mark = when {
            photo.id in completedPhotoIds -> PlaceStopMark.Collected
            index == firstOpen -> PlaceStopMark.InProgress
            else -> PlaceStopMark.Undiscovered
        }
        PlaceStop(
            photoId = photo.id,
            revealId = photo.revealId,
            title = photo.title,
            mark = mark,
        )
    }
    return PlaceDetail(
        id = placeId,
        eyebrow = edition.title,
        title = trail.title,
        summary = trail.summary.ifBlank { trail.story },
        heroPhotoId = photos.first().id,
        discovered = stops.count { it.mark == PlaceStopMark.Collected },
        total = photos.size,
        stops = stops,
        continuePhotoId = if (firstOpen >= 0) photos[firstOpen].id else photos.first().id,
    )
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
