package com.trailpieces.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.trailpieces.app.layers.v3.FieldGuide
import com.trailpieces.app.layers.v3.RevealEnding
import com.trailpieces.app.layers.v3.RevealScreen
import com.trailpieces.app.layers.v3.lensProfile
import com.trailpieces.journey.JourneyGraph
import com.trailpieces.journey.PackageEdition
import com.trailpieces.journey.PlaceDetail
import com.trailpieces.journey.PlaceStop
import com.trailpieces.journey.PlaceStopMark
import com.trailpieces.journey.placeDetail
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import java.io.File

@Composable
internal fun PlaceScreen(
    graph: JourneyGraph,
    placeId: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    startPhotoId: String? = null,
) {
    var editions by remember { mutableStateOf<List<PackageEdition>?>(null) }
    var completed by remember { mutableStateOf<Set<String>>(emptySet()) }
    var openPieces by remember { mutableStateOf<Map<String, Set<Int>>>(emptyMap()) }
    var progressReady by remember { mutableStateOf(false) }
    var covers by remember { mutableStateOf<Map<String, File?>>(emptyMap()) }
    var playingPhotoId by rememberSaveable { mutableStateOf(startPhotoId) }
    var playingAlreadyDone by rememberSaveable { mutableStateOf(false) }
    val saveScope = rememberCoroutineScope()

    LaunchedEffect(graph, placeId) {
        val remote = graph.remote
        if (remote == null) {
            editions = emptyList()
            return@LaunchedEffect
        }
        remote.generation.collect {
            val progress = graph.progress.load()
            val loaded = remote.downloadedEditions()
            completed = progress.completedPhotoIds
            openPieces = progress.openPieces
            progressReady = true
            editions = loaded
            val photoIds = placeDetail(loaded, placeId, progress.completedPhotoIds)
                ?.stops
                .orEmpty()
                .map { it.photoId }
            covers = photoIds.associateWith { remote.coverFile(it) }
        }
    }

    val detail = editions?.let { placeDetail(it, placeId, completed) }
    val playing = detail?.stops?.firstOrNull { it.photoId == playingPhotoId }
    fun closePuzzle() {
        if (startPhotoId != null) onBack() else playingPhotoId = null
    }
    BackHandler {
        if (playingPhotoId != null) closePuzzle() else onBack()
    }

    fun open(photoId: String) {
        val stop = detail?.stops?.firstOrNull { it.photoId == photoId } ?: return
        playingAlreadyDone = photoId in completed
        playingPhotoId = stop.photoId
    }

    Box(modifier.fillMaxSize()) {
        when {
            editions == null -> PlaceWaiting(onBack = onBack, missing = false)
            detail == null -> PlaceWaiting(onBack = onBack, missing = true)
            startPhotoId != null && playing != null && !progressReady ->
                PlaceWaiting(onBack = onBack, missing = false)
            startPhotoId != null && playing != null -> Unit
            else -> PlaceJourney(
                detail = detail,
                covers = covers,
                onBack = onBack,
                onOpen = ::open,
            )
        }
        if (playing != null && progressReady) {
            key(playing.photoId) {
                val place = detail
                val edition = editions?.firstOrNull { it.id == placeId.substringBefore(':') }
                val catalogPhoto = edition?.catalog?.photos?.firstOrNull { it.id == playing.photoId }
                val done = completed + playing.photoId
                val next = place?.let { nextUnread(it.stops, playing.photoId, done) }
                val location = place?.let {
                    listOf(it.title, it.eyebrow).filter { part -> part.isNotBlank() }.distinct().joinToString(" · ")
                }.orEmpty()
                val person = catalogPhoto?.let { graph.remote?.photographer(it.photographerId) }
                fun storePieces(placed: Set<Int>) {
                    saveScope.launch(start = CoroutineStart.UNDISPATCHED) {
                        openPieces = graph.progress.saveOpenPieces(playing.photoId, placed).openPieces
                    }
                }
                RevealScreen(
                    onBack = { closePuzzle() },
                    initialSceneId = playing.revealId,
                    initialPlaced = openPieces[playing.photoId].orEmpty(),
                    onLeaveProgress = { placed -> storePieces(placed.toSet()) },
                    onReplayStarted = { storePieces(emptySet()) },
                    startCompleted = playingAlreadyDone,
                    ending = place?.let { RevealEnding(playing.title, location) },
                    lens = person?.let {
                        lensProfile(it, editions.orEmpty()) { id -> graph.remote?.coverFile(id) }
                    },
                    guide = place?.let {
                        FieldGuide(
                            title = playing.title,
                            location = location,
                            paragraphs = listOfNotNull(catalogPhoto?.story?.takeIf { it.isNotBlank() }),
                            trailTitle = it.title,
                            discovered = it.stops.count { stop -> stop.photoId in done },
                            total = it.stops.size,
                            nextTitle = next?.title,
                            nextCover = next?.let { stop -> covers[stop.photoId] },
                        )
                    },
                    onContinue = {
                        val stop = next ?: return@RevealScreen
                        playingAlreadyDone = false
                        playingPhotoId = stop.photoId
                    },
                    onCompleted = {
                        val photoId = playing.photoId
                        saveScope.launch(start = CoroutineStart.UNDISPATCHED) {
                            val saved = graph.progress.recordCompletion(photoId)
                            completed = saved.completedPhotoIds
                            graph.remote?.reevaluate()
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

private fun nextUnread(stops: List<PlaceStop>, currentId: String, done: Set<String>): PlaceStop? {
    val index = stops.indexOfFirst { it.photoId == currentId }
    val later = if (index < 0) stops else stops.drop(index + 1)
    later.firstOrNull { it.photoId !in done }?.let { return it }
    return stops.take(index.coerceAtLeast(0)).firstOrNull { it.photoId !in done }
}

@Composable
private fun PlaceWaiting(onBack: () -> Unit, missing: Boolean) {
    Box(Modifier.fillMaxSize()) {
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .statusBarsPadding()
                .padding(start = 8.dp, top = 4.dp)
                .align(Alignment.TopStart),
        ) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = MaterialTheme.colorScheme.onBackground,
            )
        }
        if (missing) {
            Text(
                text = "This place is not on the device.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 32.dp),
            )
        } else {
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.align(Alignment.Center),
            )
        }
    }
}

@Composable
private fun PlaceJourney(
    detail: PlaceDetail,
    covers: Map<String, File?>,
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val frontier = detail.stops.indexOfFirst { it.mark != PlaceStopMark.Collected }
        .let { if (it < 0) detail.stops.lastIndex else it }
    Column(
        Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState()),
    ) {
        Box(Modifier.fillMaxWidth()) {
            PlaceHero(cover = covers[detail.heroPhotoId], title = detail.title)
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(start = 8.dp, top = 4.dp)
                    .align(Alignment.TopStart)
                    .background(scheme.background.copy(alpha = 0.55f), CircleShape),
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = scheme.onBackground,
                )
            }
        }
        Column(
            Modifier
                .padding(horizontal = 20.dp)
                .padding(top = 18.dp, bottom = 20.dp),
        ) {
            Text(
                text = detail.eyebrow.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = scheme.primary,
            )
            Text(
                text = detail.title,
                style = MaterialTheme.typography.headlineLarge,
                color = scheme.onBackground,
                modifier = Modifier.padding(top = 6.dp),
            )
            if (detail.summary.isNotBlank()) {
                Text(
                    text = detail.summary,
                    style = MaterialTheme.typography.bodyLarge,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
            Text(
                text = "${detail.discovered} of ${detail.total} discovered",
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.secondary,
                modifier = Modifier.padding(top = 18.dp),
            )
            Row(
                modifier = Modifier.padding(top = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DiscoveryBar(
                    fraction = if (detail.total == 0) 0f else detail.discovered.toFloat() / detail.total,
                    modifier = Modifier.weight(1f),
                )
                PeakMark(Modifier.padding(start = 12.dp))
            }
            Column(Modifier.padding(top = 18.dp)) {
                detail.stops.forEachIndexed { index, stop ->
                    PlaceStopRow(
                        stop = stop,
                        cover = covers[stop.photoId],
                        index = index,
                        last = detail.stops.lastIndex,
                        frontier = frontier,
                        onOpen = { onOpen(stop.photoId) },
                    )
                }
            }
            TrailPillButton(
                text = "Continue the journey",
                onClick = { onOpen(detail.continuePhotoId) },
                modifier = Modifier.padding(top = 18.dp),
            )
        }
    }
}

@Composable
private fun PlaceHero(cover: File?, title: String) {
    val shape = Modifier
        .fillMaxWidth()
        .aspectRatio(1.15f)
        .background(MaterialTheme.colorScheme.surface)
    if (cover == null) {
        Box(shape)
        return
    }
    val context = LocalContext.current
    AsyncImage(
        model = ImageRequest.Builder(context)
            .data(cover)
            .crossfade(280)
            .build(),
        contentDescription = title,
        contentScale = ContentScale.Crop,
        modifier = shape,
    )
}

@Composable
private fun DiscoveryBar(fraction: Float, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(4.dp)
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surface),
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .background(MaterialTheme.colorScheme.secondary),
        )
    }
}

@Composable
private fun PeakMark(modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Canvas(modifier.size(width = 22.dp, height = 14.dp)) {
        val stroke = Stroke(
            width = 1.3.dp.toPx(),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        )
        val path = Path().apply {
            moveTo(1.dp.toPx(), size.height - 1.dp.toPx())
            lineTo(size.width * 0.36f, size.height * 0.38f)
            lineTo(size.width * 0.54f, size.height * 0.68f)
            lineTo(size.width * 0.72f, 1.dp.toPx())
            lineTo(size.width - 1.dp.toPx(), size.height - 1.dp.toPx())
        }
        drawPath(path, color, style = stroke)
    }
}

@Composable
private fun PlaceStopRow(
    stop: PlaceStop,
    cover: File?,
    index: Int,
    last: Int,
    frontier: Int,
    onOpen: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(84.dp)
            .clickable(onClick = onOpen),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(
            Modifier
                .width(28.dp)
                .fillMaxHeight(),
        ) {
            drawStopRail(
                index = index,
                last = last,
                frontier = frontier,
                mark = stop.mark,
                lit = scheme.secondary,
                dim = scheme.onSurfaceVariant.copy(alpha = 0.35f),
                lichen = scheme.primary,
                ink = scheme.onBackground,
                dot = scheme.onSurfaceVariant,
                plate = scheme.background,
            )
        }
        StopThumb(cover, Modifier.padding(start = 6.dp))
        Column(
            Modifier
                .padding(start = 14.dp, top = 8.dp, bottom = 8.dp)
                .weight(1f),
        ) {
            Text(
                text = stop.title,
                style = MaterialTheme.typography.titleMedium,
                color = scheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stop.mark.label(),
                style = MaterialTheme.typography.bodyMedium,
                color = if (stop.mark == PlaceStopMark.InProgress) {
                    scheme.onBackground
                } else {
                    scheme.onSurfaceVariant
                },
                modifier = Modifier.padding(top = 1.dp),
            )
        }
    }
}

@Composable
private fun StopThumb(cover: File?, modifier: Modifier = Modifier) {
    val shape = modifier
        .size(44.dp)
        .clip(CircleShape)
        .background(MaterialTheme.colorScheme.surface)
    if (cover == null) {
        Box(shape)
        return
    }
    val context = LocalContext.current
    AsyncImage(
        model = ImageRequest.Builder(context)
            .data(cover)
            .crossfade(280)
            .build(),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = shape,
    )
}

private fun DrawScope.drawStopRail(
    index: Int,
    last: Int,
    frontier: Int,
    mark: PlaceStopMark,
    lit: Color,
    dim: Color,
    lichen: Color,
    ink: Color,
    dot: Color,
    plate: Color,
) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val stroke = 1.5.dp.toPx()
    if (index > 0) {
        drawLine(
            color = if (index <= frontier) lit else dim,
            start = Offset(cx, 0f),
            end = Offset(cx, cy),
            strokeWidth = stroke,
        )
    }
    if (index < last) {
        drawLine(
            color = if (index < frontier) lit else dim,
            start = Offset(cx, cy),
            end = Offset(cx, size.height),
            strokeWidth = stroke,
        )
    }
    when (mark) {
        PlaceStopMark.Collected -> drawChecked(Offset(cx, cy), lichen, plate)
        PlaceStopMark.InProgress -> drawDashed(Offset(cx, cy), ink, plate)
        PlaceStopMark.Undiscovered -> drawCircle(dot, radius = 4.dp.toPx(), center = Offset(cx, cy))
    }
}

private fun DrawScope.drawChecked(center: Offset, color: Color, plate: Color) {
    val radius = 8.dp.toPx()
    drawCircle(plate, radius = radius + 1.dp.toPx(), center = center)
    drawCircle(color, radius = radius, center = center, style = Stroke(width = 1.5.dp.toPx()))
    val path = Path().apply {
        moveTo(center.x - radius * 0.38f, center.y + radius * 0.02f)
        lineTo(center.x - radius * 0.08f, center.y + radius * 0.32f)
        lineTo(center.x + radius * 0.42f, center.y - radius * 0.34f)
    }
    drawPath(
        path,
        color,
        style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
}

private fun DrawScope.drawDashed(center: Offset, color: Color, plate: Color) {
    val radius = 8.dp.toPx()
    drawCircle(plate, radius = radius + 1.dp.toPx(), center = center)
    drawCircle(
        color,
        radius = radius,
        center = center,
        style = Stroke(
            width = 1.5.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 2.4.dp.toPx())),
        ),
    )
}

private fun PlaceStopMark.label(): String = when (this) {
    PlaceStopMark.Collected -> "Collected"
    PlaceStopMark.InProgress -> "In progress"
    PlaceStopMark.Undiscovered -> "Undiscovered"
}
