package com.trailpieces.journey

/**
 * What Home leads with.
 * An unfinished puzzle is one with at least one piece placed.
 * Recency wins over how close that puzzle is to done.
 */
sealed interface HomeFocus {
    data class Resume(val puzzles: List<HomePuzzle>) : HomeFocus
    data class Continue(val trail: HomeTrail) : HomeFocus
    data class Discover(val puzzle: HomePuzzle) : HomeFocus
    data object Quiet : HomeFocus
}

data class HomePuzzle(
    val photoId: String,
    val revealId: String,
    val title: String,
    val blurb: String,
    val trailTitle: String,
    val placeTitle: String,
    val placeId: String?,
    val placed: Int,
    val playedAt: Long,
)

data class HomeTrail(
    val placeId: String,
    val title: String,
    val placeTitle: String,
    val summary: String,
    val discovered: Int,
    val total: Int,
    val heroPhotoId: String,
    val nextPhotoId: String,
    val nextRevealId: String,
    val nextTitle: String,
)

/**
 * Puzzles with a saved piece come first, newest play first.
 * Otherwise the unfinished trail that holds the most recently completed photograph.
 * Otherwise [pick] chooses a photograph in a downloaded package that has not been started.
 * There is no curated list yet.
 */
fun homeFocus(
    editions: List<PackageEdition>,
    progress: PlayerProgress,
    pick: (List<HomePuzzle>) -> HomePuzzle = { choices -> choices.random() },
): HomeFocus {
    val open = openPuzzles(editions, progress)
    if (open.isNotEmpty()) return HomeFocus.Resume(open)
    val trail = unfinishedTrail(editions, progress)
    if (trail != null) return HomeFocus.Continue(trail)
    val fresh = freshPuzzles(editions, progress)
    if (fresh.isEmpty()) return HomeFocus.Quiet
    return HomeFocus.Discover(pick(fresh))
}

private data class Located(
    val edition: PackageEdition,
    val photo: Photo,
    val trail: Trail?,
)

private fun locate(editions: List<PackageEdition>, photoId: String): Located? {
    for (edition in editions) {
        val photo = edition.catalog.photos.firstOrNull { it.id == photoId } ?: continue
        val trail = edition.catalog.trails.firstOrNull { photoId in it.photoIds }
        return Located(edition, photo, trail)
    }
    return null
}

private fun openPuzzles(editions: List<PackageEdition>, progress: PlayerProgress): List<HomePuzzle> {
    return progress.openPieces
        .filter { (_, pieces) -> pieces.isNotEmpty() }
        .mapNotNull { (photoId, pieces) ->
            val located = locate(editions, photoId) ?: return@mapNotNull null
            puzzle(located, placed = pieces.size, playedAt = progress.playedAt[photoId] ?: 0L)
        }
        .sortedWith(compareByDescending<HomePuzzle> { it.playedAt }.thenBy { it.photoId })
}

private data class PartialTrail(
    val trail: HomeTrail,
    val recency: Long,
)

private fun unfinishedTrail(editions: List<PackageEdition>, progress: PlayerProgress): HomeTrail? {
    val partials = editions.flatMap { edition ->
        edition.catalog.trails.mapNotNull { trail -> partial(edition, trail, progress) }
    }
    return partials
        .maxWithOrNull(compareBy<PartialTrail> { it.recency }.thenBy { it.trail.placeId })
        ?.trail
}

private fun partial(edition: PackageEdition, trail: Trail, progress: PlayerProgress): PartialTrail? {
    val photos = trail.photoIds.mapNotNull { id -> edition.catalog.photos.firstOrNull { it.id == id } }
    if (photos.isEmpty()) return null
    val discovered = photos.count { it.id in progress.completedPhotoIds }
    if (discovered == 0 || discovered == photos.size) return null
    val next = photos.first { it.id !in progress.completedPhotoIds }
    val recency = photos
        .filter { it.id in progress.completedPhotoIds }
        .maxOfOrNull { progress.completedAt[it.id] ?: Long.MIN_VALUE }
        ?: Long.MIN_VALUE
    return PartialTrail(
        trail = HomeTrail(
            placeId = "${edition.id}:${trail.id}",
            title = trail.title,
            placeTitle = edition.title,
            summary = trail.summary.ifBlank { trail.story },
            discovered = discovered,
            total = photos.size,
            heroPhotoId = photos.first().id,
            nextPhotoId = next.id,
            nextRevealId = next.revealId,
            nextTitle = next.title,
        ),
        recency = recency,
    )
}

private fun freshPuzzles(editions: List<PackageEdition>, progress: PlayerProgress): List<HomePuzzle> {
    val seen = linkedSetOf<String>()
    val puzzles = mutableListOf<HomePuzzle>()
    for (edition in editions) {
        for (photo in edition.catalog.photos) {
            if (photo.id in progress.completedPhotoIds || photo.id in progress.openPieces) continue
            if (!seen.add(photo.id)) continue
            val trail = edition.catalog.trails.firstOrNull { photo.id in it.photoIds }
            puzzles.add(puzzle(Located(edition, photo, trail), placed = 0, playedAt = 0L))
        }
    }
    return puzzles
}

private fun puzzle(located: Located, placed: Int, playedAt: Long): HomePuzzle {
    return HomePuzzle(
        photoId = located.photo.id,
        revealId = located.photo.revealId,
        title = located.photo.title,
        blurb = located.photo.blurb,
        trailTitle = located.trail?.title.orEmpty(),
        placeTitle = located.edition.title,
        placeId = located.trail?.let { "${located.edition.id}:${it.id}" },
        placed = placed,
        playedAt = playedAt,
    )
}
