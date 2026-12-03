package com.trailpieces.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.trailpieces.app.R
import com.trailpieces.journey.JourneyGraph

internal enum class ShellTab {
    Home,
    Explore,
    Journal,
}

/** Home, Explore, and Journal. Hidden while a place or a puzzle is open. */
@Composable
internal fun TrailShell(
    graph: JourneyGraph,
    tab: ShellTab,
    onTabSelected: (ShellTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    var placeId by rememberSaveable { mutableStateOf<String?>(null) }
    var playPlace by rememberSaveable { mutableStateOf<String?>(null) }
    var playPhoto by rememberSaveable { mutableStateOf<String?>(null) }
    var playReveal by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(tab) {
        if (tab != ShellTab.Explore) placeId = null
    }
    val openPlaceId = placeId?.takeIf { tab == ShellTab.Explore && it.isNotEmpty() }
    val playing = playPhoto != null && playReveal != null
    fun closePlay() {
        playPlace = null
        playPhoto = null
        playReveal = null
    }
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (openPlaceId == null && !playing) {
                TrailBottomBar(
                    selected = tab,
                    onSelected = onTabSelected,
                )
            }
        },
    ) { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            if (playing) {
                key(playPlace, playPhoto) {
                    val photoId = playPhoto
                    val revealId = playReveal
                    val place = playPlace
                    if (photoId != null && revealId != null && place != null) {
                        PlaceScreen(
                            graph = graph,
                            placeId = place,
                            startPhotoId = photoId,
                            onBack = ::closePlay,
                        )
                    } else if (photoId != null && revealId != null) {
                        LoosePuzzle(
                            graph = graph,
                            photoId = photoId,
                            revealId = revealId,
                            onBack = ::closePlay,
                        )
                    }
                }
            } else if (openPlaceId != null) {
                key(openPlaceId) {
                    PlaceScreen(
                        graph = graph,
                        placeId = openPlaceId,
                        onBack = { placeId = null },
                    )
                }
            } else {
                when (tab) {
                    ShellTab.Home -> HomePage(
                        graph = graph,
                        onPlay = { place, photo, reveal ->
                            playPlace = place
                            playPhoto = photo
                            playReveal = reveal
                        },
                    )
                    ShellTab.Explore -> ExplorePage(
                        graph = graph,
                        onOpenPlace = { placeId = it },
                    )
                    ShellTab.Journal -> QuietPage(
                        title = "Journal",
                        subtitle = "Your discoveries",
                        body = "Finished photographs, and the trails you walked, will be kept here.",
                    )
                }
            }
        }
    }
}

@Composable
private fun LoosePuzzle(
    graph: JourneyGraph,
    photoId: String,
    revealId: String,
    onBack: () -> Unit,
) {
    var placed by remember { mutableStateOf<Set<Int>?>(null) }
    LaunchedEffect(photoId) {
        placed = graph.progress.load().openPieces[photoId].orEmpty()
    }
    val ready = placed
    if (ready == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
    } else {
        com.trailpieces.app.layers.v3.RevealScreen(
            onBack = onBack,
            initialSceneId = revealId,
            initialPlaced = ready,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun QuietPage(
    title: String,
    subtitle: String,
    body: String,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 24.dp)
            .padding(top = 28.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(top = 8.dp),
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 20.dp),
        )
    }
}

@Composable
private fun TrailBottomBar(
    selected: ShellTab,
    onSelected: (ShellTab) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.12f)),
        )
        Row(modifier = Modifier.fillMaxWidth()) {
            TrailTab(
                label = "Home",
                icon = R.drawable.ic_tab_home,
                selected = selected == ShellTab.Home,
                onClick = { onSelected(ShellTab.Home) },
                modifier = Modifier.weight(1f),
            )
            TrailTab(
                label = "Explore",
                icon = R.drawable.ic_tab_explore,
                selected = selected == ShellTab.Explore,
                onClick = { onSelected(ShellTab.Explore) },
                modifier = Modifier.weight(1f),
            )
            TrailTab(
                label = "Journal",
                icon = R.drawable.ic_tab_journal,
                selected = selected == ShellTab.Journal,
                onClick = { onSelected(ShellTab.Journal) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun TrailTab(
    label: String,
    icon: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val color = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f)
    }
    Column(
        modifier = modifier
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.Tab,
            )
            .padding(top = 8.dp, bottom = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(22.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = color,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}
