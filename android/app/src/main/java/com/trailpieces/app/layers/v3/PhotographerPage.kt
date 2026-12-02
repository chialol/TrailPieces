package com.trailpieces.app.layers.v3

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.trailpieces.journey.PackageEdition
import com.trailpieces.journey.Photographer

data class LensJourney(
    val title: String,
    val caption: String,
    val cover: Any?,
)

data class LensPhoto(
    val title: String,
    val cover: Any?,
)

/** The photographer page, already resolved against downloaded photographs. */
data class LensProfile(
    val name: String,
    val specialties: String,
    val bio: String,
    val note: String,
    val cover: Any?,
    val instagramUrl: String?,
    val journeys: List<LensJourney>,
    val selected: List<LensPhoto>,
)

fun lensProfile(
    person: Photographer,
    editions: List<PackageEdition>,
    coverOf: (String) -> Any?,
): LensProfile {
    val anchors = (person.featured.map { it.photoId } + listOfNotNull(person.cover?.photoId)).toSet()
    val titles = editions.flatMap { it.catalog.photos }.associate { it.id to it.title }
    val journeys = editions.flatMap { edition ->
        edition.catalog.trails.mapNotNull { trail ->
            if (trail.photoIds.none { it in anchors }) return@mapNotNull null
            val count = trail.photoIds.size
            val word = if (count == 1) "photograph" else "photographs"
            LensJourney(
                title = trail.title,
                caption = "${edition.title} · $count $word",
                cover = trail.photoIds.firstOrNull()?.let(coverOf),
            )
        }
    }
    val instagram = person.links.firstOrNull { link ->
        link.type.equals("instagram", ignoreCase = true) ||
            link.url.contains("instagram.com", ignoreCase = true)
    }?.url
    return LensProfile(
        name = person.displayName,
        specialties = person.specialties.joinToString(" · "),
        bio = person.bio,
        note = person.personalNote,
        cover = person.cover?.photoId?.let(coverOf),
        instagramUrl = instagram,
        journeys = journeys,
        selected = person.featured.map { pointer ->
            LensPhoto(title = titles[pointer.photoId] ?: pointer.photoId, cover = coverOf(pointer.photoId))
        },
    )
}

@Composable
fun PhotographerPage(
    profile: LensProfile,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var portfolio by remember { mutableStateOf(false) }
    BackHandler {
        if (portfolio) portfolio = false else onClose()
    }
    if (portfolio) {
        PortfolioPage(profile, onClose = { portfolio = false }, modifier = modifier)
    } else {
        ProfileBody(
            profile = profile,
            onClose = onClose,
            onPortfolio = { portfolio = true }.takeIf { profile.journeys.isNotEmpty() || profile.selected.isNotEmpty() },
            modifier = modifier,
        )
    }
}

@Composable
private fun ProfileBody(
    profile: LensProfile,
    onClose: () -> Unit,
    onPortfolio: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    Box(modifier.fillMaxSize().background(colors.background)) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .padding(top = 56.dp)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            if (profile.cover != null) {
                AsyncImage(
                    model = ImageRequest.Builder(context).data(profile.cover).crossfade(true).build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.7f)
                        .clip(RoundedCornerShape(22.dp)),
                )
            }
            Text(
                text = "THE PHOTOGRAPHER",
                style = MaterialTheme.typography.labelSmall,
                color = colors.secondary,
                modifier = Modifier.padding(top = 22.dp),
            )
            Text(
                text = profile.name,
                style = MaterialTheme.typography.headlineLarge,
                color = colors.onBackground,
                modifier = Modifier.padding(top = 8.dp),
            )
            if (profile.specialties.isNotBlank()) {
                Text(
                    text = profile.specialties,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
            if (profile.bio.isNotBlank()) {
                Text(
                    text = profile.bio,
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.onBackground.copy(alpha = 0.92f),
                    modifier = Modifier.padding(top = 16.dp),
                )
            }
            if (onPortfolio != null || profile.instagramUrl != null) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (onPortfolio != null) {
                        LensButton("Portfolio", onPortfolio, Modifier.weight(1f))
                    }
                    val instagram = profile.instagramUrl
                    if (instagram != null) {
                        LensButton(
                            "Instagram",
                            {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(instagram)))
                            },
                            Modifier.weight(1f),
                        )
                    } else if (onPortfolio != null) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
            if (profile.note.isNotBlank()) {
                Box(
                    Modifier
                        .padding(top = 22.dp)
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(colors.onBackground.copy(alpha = 0.12f)),
                )
                Text(
                    text = "A note from behind the camera",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onBackground,
                    modifier = Modifier.padding(top = 18.dp),
                )
                Text(
                    text = "“${profile.note}”",
                    style = MaterialTheme.typography.bodyLarge.copy(fontStyle = FontStyle.Italic),
                    color = colors.onBackground.copy(alpha = 0.9f),
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
        }
        Row(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .background(colors.background)
                .statusBarsPadding()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.onBackground)
            }
            Text(
                text = "Behind the lens",
                style = MaterialTheme.typography.titleMedium,
                color = colors.onBackground,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, listOf(profile.name, profile.note).filter { it.isNotBlank() }.joinToString("\n\n"))
                    }
                    context.startActivity(Intent.createChooser(send, "Share"))
                },
            ) {
                Icon(Icons.Filled.Share, contentDescription = "Share", tint = colors.onBackground)
            }
        }
    }
}

@Composable
private fun LensButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier
            .height(48.dp)
            .clip(RoundedCornerShape(50))
            .border(1.dp, colors.onBackground.copy(alpha = 0.28f), RoundedCornerShape(50))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = "$label  ›", style = MaterialTheme.typography.bodyLarge, color = colors.onBackground)
    }
}

@Composable
private fun PortfolioPage(profile: LensProfile, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    var showAll by remember { mutableStateOf(profile.journeys.size <= 2) }
    val journeys = if (showAll) profile.journeys else profile.journeys.take(2)
    Box(modifier.fillMaxSize().background(colors.background)) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .padding(top = 64.dp)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            if (profile.journeys.isNotEmpty()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Photographic journeys",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.onBackground,
                        modifier = Modifier.weight(1f),
                    )
                    if (!showAll) {
                        Text(
                            text = "View all",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.clickable { showAll = true }.padding(8.dp),
                        )
                    }
                }
                JourneyGrid(journeys, Modifier.padding(top = 14.dp))
            }
            if (profile.selected.isNotEmpty()) {
                Text(
                    text = "Selected photographs",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.onBackground,
                    modifier = Modifier.padding(top = 28.dp),
                )
                PhotoGrid(profile.selected, Modifier.padding(top = 14.dp))
            }
        }
        IconButton(
            onClick = onClose,
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(start = 4.dp),
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.onBackground)
        }
    }
}

@Composable
private fun JourneyGrid(items: List<LensJourney>, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        items.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { journey ->
                    Column(Modifier.weight(1f)) {
                        Cover(journey.cover, Modifier.aspectRatio(1.15f))
                        Text(
                            text = journey.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                        Text(
                            text = journey.caption,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun PhotoGrid(items: List<LensPhoto>, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { photo ->
                    Cover(photo.cover, Modifier.weight(1f).aspectRatio(1.15f))
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Cover(model: Any?, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(18.dp)
    if (model == null) {
        Box(
            modifier
                .clip(shape)
                .background(MaterialTheme.colorScheme.surface),
        )
    } else {
        AsyncImage(
            model = ImageRequest.Builder(LocalContext.current).data(model).crossfade(true).build(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier.clip(shape),
        )
    }
}
