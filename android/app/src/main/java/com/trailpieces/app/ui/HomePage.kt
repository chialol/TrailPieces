package com.trailpieces.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.trailpieces.app.layers.v3.RevealLoader
import com.trailpieces.journey.HomeFocus
import com.trailpieces.journey.HomePuzzle
import com.trailpieces.journey.HomeTrail
import com.trailpieces.journey.JourneyGraph
import com.trailpieces.journey.PackageEdition
import com.trailpieces.journey.PlayerProgress
import com.trailpieces.journey.homeFocus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.random.Random

@Composable
internal fun HomePage(
    graph: JourneyGraph,
    onPlay: (placeId: String?, photoId: String, revealId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var editions by remember { mutableStateOf<List<PackageEdition>?>(null) }
    var progress by remember { mutableStateOf<PlayerProgress?>(null) }
    var covers by remember { mutableStateOf<Map<String, File?>>(emptyMap()) }
    var featuredId by rememberSaveable { mutableStateOf<String?>(null) }
    val random = remember { Random(System.nanoTime()) }
    val loadedEditions = editions
    val loadedProgress = progress
    val focus = remember(loadedEditions, loadedProgress, featuredId) {
        if (loadedEditions == null || loadedProgress == null) {
            null
        } else {
            homeFocus(loadedEditions, loadedProgress) { choices ->
                choices.firstOrNull { it.photoId == featuredId }
                    ?: choices.random(random).also { featuredId = it.photoId }
            }
        }
    }

    LaunchedEffect(graph) {
        val remote = graph.remote
        if (remote == null) {
            editions = emptyList()
            progress = graph.progress.load()
            return@LaunchedEffect
        }
        remote.generation.collect {
            val loaded = graph.progress.load()
            editions = remote.downloadedEditions()
            progress = loaded
        }
    }
    LaunchedEffect(focus) {
        val remote = graph.remote ?: return@LaunchedEffect
        val ids = when (val shown = focus) {
            is HomeFocus.Resume -> shown.puzzles.map { it.photoId }
            is HomeFocus.Continue -> listOf(shown.trail.heroPhotoId, shown.trail.nextPhotoId)
            is HomeFocus.Discover -> listOf(shown.puzzle.photoId)
            HomeFocus.Quiet, null -> emptyList()
        }
        covers = ids.distinct().associateWith { remote.coverFile(it) }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(top = 12.dp, bottom = 28.dp),
    ) {
        Text(
            text = "TRAIL PIECES",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = "Take a little escape.",
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(top = 8.dp),
        )
        when (val shown = focus) {
            null -> Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 48.dp),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
            is HomeFocus.Resume -> ResumeSection(
                puzzles = shown.puzzles,
                covers = covers,
                onPlay = onPlay,
                modifier = Modifier.padding(top = 18.dp),
            )
            is HomeFocus.Continue -> ContinueSection(
                trail = shown.trail,
                covers = covers,
                onPlay = {
                    onPlay(shown.trail.placeId, shown.trail.nextPhotoId, shown.trail.nextRevealId)
                },
                modifier = Modifier.padding(top = 18.dp),
            )
            is HomeFocus.Discover -> DiscoverSection(
                puzzle = shown.puzzle,
                cover = covers[shown.puzzle.photoId],
                onPlay = { onPlay(shown.puzzle.placeId, shown.puzzle.photoId, shown.puzzle.revealId) },
                modifier = Modifier.padding(top = 18.dp),
            )
            HomeFocus.Quiet -> Text(
                text = "The photographs on this phone are finished.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 22.dp),
            )
        }
    }
}

@Composable
private fun ResumeSection(
    puzzles: List<HomePuzzle>,
    covers: Map<String, File?>,
    onPlay: (placeId: String?, photoId: String, revealId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showAll by rememberSaveable { mutableStateOf(false) }
    val lead = puzzles.first()
    val rest = puzzles.drop(1)
    val visible = if (showAll) rest else rest.take(2)
    val revealIds = puzzles.map { it.revealId }.distinct()
    val context = LocalContext.current
    val pieceTotals by produceState(emptyMap<String, Int>(), revealIds.joinToString(",")) {
        value = withContext(Dispatchers.IO) {
            revealIds.associateWith { id ->
                RevealLoader.load(context, id)?.pieces?.size ?: 0
            }.filterValues { it > 0 }
        }
    }
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = if (puzzles.size == 1) "Pick up where you left off" else "Continue playing",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            if (puzzles.size > 1) {
                Text(
                    text = "All (${puzzles.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        PuzzleHero(
            puzzle = lead,
            cover = covers[lead.photoId],
            total = pieceTotals[lead.revealId],
            action = "Resume puzzle",
            onPlay = { onPlay(lead.placeId, lead.photoId, lead.revealId) },
            modifier = Modifier.padding(top = 14.dp),
        )
        visible.forEach { puzzle ->
            PuzzleRow(
                puzzle = puzzle,
                cover = covers[puzzle.photoId],
                total = pieceTotals[puzzle.revealId],
                onClick = { onPlay(puzzle.placeId, puzzle.photoId, puzzle.revealId) },
                modifier = Modifier.padding(top = 14.dp),
            )
        }
        if (rest.size > 2 && !showAll) {
            Text(
                text = "View all",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .padding(top = 16.dp)
                    .clickable { showAll = true },
            )
        }
    }
}

@Composable
private fun ContinueSection(
    trail: HomeTrail,
    covers: Map<String, File?>,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Text(
            text = "Continue your journey",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        CoverImage(
            file = covers[trail.heroPhotoId],
            contentDescription = trail.title,
            modifier = Modifier
                .padding(top = 14.dp)
                .fillMaxWidth()
                .aspectRatio(1.78f),
        )
        Text(
            text = trail.title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(top = 16.dp),
        )
        Text(
            text = "${trail.placeTitle}  ·  ${trail.discovered} of ${trail.total} discovered",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
        FractionTrack(
            fraction = trail.discovered.toFloat() / trail.total.coerceAtLeast(1),
            modifier = Modifier.padding(top = 12.dp),
        )
        NextRow(
            title = trail.nextTitle,
            cover = covers[trail.nextPhotoId],
            onClick = onPlay,
            modifier = Modifier.padding(top = 16.dp),
        )
        TrailPillButton(
            text = "Continue trail",
            onClick = onPlay,
            modifier = Modifier.padding(top = 16.dp),
        )
    }
}

@Composable
private fun DiscoverSection(
    puzzle: HomePuzzle,
    cover: File?,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Text(
            text = "Somewhere new to wander",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        CoverImage(
            file = cover,
            contentDescription = puzzle.title,
            modifier = Modifier
                .padding(top = 14.dp)
                .fillMaxWidth()
                .aspectRatio(1.78f),
        )
        Text(
            text = puzzle.title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(top = 16.dp),
        )
        val where = puzzle.where()
        if (where.isNotBlank()) {
            Text(
                text = where,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        if (puzzle.blurb.isNotBlank()) {
            Text(
                text = puzzle.blurb,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(top = 10.dp),
            )
        }
        TrailPillButton(
            text = "Begin exploring",
            onClick = onPlay,
            modifier = Modifier.padding(top = 16.dp),
        )
    }
}

@Composable
private fun PuzzleHero(
    puzzle: HomePuzzle,
    cover: File?,
    total: Int?,
    action: String,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        CoverImage(
            file = cover,
            contentDescription = puzzle.title,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.78f),
        )
        Text(
            text = puzzle.title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(top = 14.dp),
        )
        val where = puzzle.where()
        if (where.isNotBlank()) {
            Text(
                text = where,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        PieceLine(
            placed = puzzle.placed,
            total = total,
            modifier = Modifier.padding(top = 12.dp),
        )
        TrailPillButton(
            text = action,
            onClick = onPlay,
            modifier = Modifier.padding(top = 16.dp),
        )
    }
}

@Composable
private fun PuzzleRow(
    puzzle: HomePuzzle,
    cover: File?,
    total: Int?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CoverImage(
            file = cover,
            contentDescription = null,
            modifier = Modifier.size(56.dp),
        )
        Column(
            Modifier
                .weight(1f)
                .padding(horizontal = 12.dp),
        ) {
            Text(
                text = puzzle.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            PieceLine(
                placed = puzzle.placed,
                total = total,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
        Text(
            text = "›",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun NextRow(
    title: String,
    cover: File?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CoverImage(
            file = cover,
            contentDescription = null,
            modifier = Modifier.size(52.dp),
        )
        Column(Modifier.padding(start = 12.dp)) {
            Text(
                text = "UP NEXT",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

@Composable
private fun PieceLine(placed: Int, total: Int?, modifier: Modifier = Modifier) {
    val fraction = if (total == null || total == 0) 0f else placed.toFloat() / total.toFloat()
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = if (total == null) "$placed pieces placed" else "$placed of $total pieces",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            if (total != null && total > 0) {
                Text(
                    text = "${(fraction * 100).toInt()}%",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (total != null && total > 0) {
            FractionTrack(fraction = fraction, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

@Composable
private fun FractionTrack(fraction: Float, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(4.dp)
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surface),
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .background(MaterialTheme.colorScheme.primary),
        )
    }
}

@Composable
private fun CoverImage(
    file: File?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(16.dp)
    if (file == null) {
        Box(
            modifier
                .clip(shape)
                .background(MaterialTheme.colorScheme.surface),
        )
        return
    }
    val context = LocalContext.current
    AsyncImage(
        model = ImageRequest.Builder(context)
            .data(file)
            .crossfade(280)
            .build(),
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface),
    )
}

private fun HomePuzzle.where(): String {
    return listOf(trailTitle, placeTitle).filter { it.isNotBlank() }.distinct().joinToString(" · ")
}
