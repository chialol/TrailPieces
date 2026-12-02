package com.trailpieces.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.trailpieces.app.journey.JourneyScreen
import com.trailpieces.app.journey.LocalJourney
import com.trailpieces.app.ui.EntranceStore
import com.trailpieces.app.ui.ShellTab
import com.trailpieces.app.ui.TrailShell
import com.trailpieces.app.ui.WelcomeScreen

private enum class AppDestination {
    Welcome,
    Shell,
    Journey,
}

private val DestinationSaver = Saver<AppDestination, String>(
    save = { it.name },
    restore = { saved ->
        AppDestination.entries.firstOrNull { it.name == saved } ?: AppDestination.Shell
    },
)

private val TabSaver = Saver<ShellTab, String>(
    save = { it.name },
    restore = { saved ->
        ShellTab.entries.firstOrNull { it.name == saved } ?: ShellTab.Home
    },
)

@Composable
fun TrailPiecesApp() {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val graph = remember { LocalJourney.graph(context) }
    val entrance = remember { EntranceStore(context) }
    LaunchedEffect(graph, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            graph.remote?.refresh()
            graph.remote?.refreshPhotographers()
        }
    }
    var destination by rememberSaveable(stateSaver = DestinationSaver) {
        mutableStateOf(
            if (entrance.hasEntered()) AppDestination.Shell else AppDestination.Welcome,
        )
    }
    var tab by rememberSaveable(stateSaver = TabSaver) {
        mutableStateOf(ShellTab.Home)
    }
    // Saved state can restore Home after a cache clear. The marker file is the source of truth.
    LaunchedEffect(lifecycle, entrance) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            if (!entrance.hasEntered()) {
                destination = AppDestination.Welcome
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        when (destination) {
            AppDestination.Welcome -> WelcomeScreen(
                onBegin = {
                    entrance.markEntered()
                    destination = AppDestination.Shell
                },
                modifier = Modifier.fillMaxSize(),
            )
            AppDestination.Shell -> TrailShell(
                graph = graph,
                tab = tab,
                onTabSelected = { tab = it },
                onResume = { destination = AppDestination.Journey },
                modifier = Modifier.fillMaxSize(),
            )
            AppDestination.Journey -> JourneyScreen(
                graph = graph,
                saveScope = LocalJourney.saveScope,
                onExit = { destination = AppDestination.Shell },
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing),
            )
        }
    }
}
