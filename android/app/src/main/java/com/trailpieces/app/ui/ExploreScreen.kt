package com.trailpieces.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import com.trailpieces.journey.ExploreCard
import com.trailpieces.journey.ExploreLens
import com.trailpieces.journey.JourneyGraph
import com.trailpieces.journey.PackageEdition
import com.trailpieces.journey.exploreCards
import java.io.File

@Composable
internal fun ExplorePage(
    graph: JourneyGraph,
    onOpenPlace: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var lensName by rememberSaveable { mutableStateOf(ExploreLens.Places.name) }
    val lens = ExploreLens.entries.firstOrNull { it.name == lensName } ?: ExploreLens.Places
    var editions by remember { mutableStateOf<List<PackageEdition>?>(null) }
    var completed by remember { mutableStateOf<Set<String>>(emptySet()) }
    var covers by remember { mutableStateOf<Map<String, File?>>(emptyMap()) }

    LaunchedEffect(graph) {
        val remote = graph.remote
        if (remote == null) {
            editions = emptyList()
            return@LaunchedEffect
        }
        remote.generation.collect {
            val progress = graph.progress.load()
            val loaded = remote.downloadedEditions()
            completed = progress.completedPhotoIds
            editions = loaded
            val photoIds = ExploreLens.entries
                .flatMap { exploreCards(loaded, it, progress.completedPhotoIds) }
                .map { it.coverPhotoId }
                .distinct()
            covers = photoIds.associateWith { remote.coverFile(it) }
        }
    }

    val loadedEditions = editions
    val cards = loadedEditions?.let { exploreCards(it, lens, completed) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(top = 12.dp, bottom = 28.dp),
    ) {
        Text(
            text = "Explore",
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Row(
            modifier = Modifier.padding(top = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ExploreLens.entries.forEach { item ->
                ExploreChip(
                    label = item.label(),
                    selected = item == lens,
                    onClick = { lensName = item.name },
                )
            }
        }
        when {
            cards == null -> Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 48.dp),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
            cards.isEmpty() -> Text(
                text = lens.emptyLine(),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 28.dp),
            )
            else -> cards.forEach { card ->
                PlaceCard(
                    card = card,
                    cover = covers[card.coverPhotoId],
                    onClick = if (lens == ExploreLens.Places) {
                        { onOpenPlace(card.id) }
                    } else {
                        null
                    },
                    modifier = Modifier.padding(top = 22.dp),
                )
            }
        }
    }
}

@Composable
private fun ExploreChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val background = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.surface
    }
    val content = if (selected) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        color = content,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(background)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
    )
}

@Composable
private fun PlaceCard(
    card: ExploreCard,
    cover: File?,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Column(if (onClick == null) modifier else modifier.clickable(onClick = onClick)) {
        val context = LocalContext.current
        if (cover != null) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(cover)
                    .crossfade(280)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.85f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surface),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.85f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surface),
            )
        }
        val eyebrow = card.eyebrow
        if (!eyebrow.isNullOrBlank()) {
            Text(
                text = eyebrow.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 12.dp),
            )
        }
        Text(
            text = card.title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = if (eyebrow.isNullOrBlank()) 12.dp else 2.dp),
        )
        Text(
            text = discoveryLine(card.discoveries, card.collected),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

private fun discoveryLine(discoveries: Int, collected: Int): String {
    val finds = if (discoveries == 1) "1 discovery" else "$discoveries discoveries"
    return "$finds · $collected collected"
}

private fun ExploreLens.label(): String = when (this) {
    ExploreLens.Places -> "Places"
    ExploreLens.Mood -> "Mood"
    ExploreLens.Scenery -> "Scenery"
}

private fun ExploreLens.emptyLine(): String = when (this) {
    ExploreLens.Places -> "Downloaded places will show up here."
    ExploreLens.Mood -> "Moods from downloaded places will show up here."
    ExploreLens.Scenery -> "Scenery from downloaded places will show up here."
}
