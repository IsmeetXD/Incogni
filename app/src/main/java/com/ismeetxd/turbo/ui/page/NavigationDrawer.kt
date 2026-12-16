package com.ismeetxd.turbo.ui.page

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Subscriptions
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.*
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ismeetxd.turbo.R
import com.ismeetxd.turbo.ui.common.LocalWindowWidthState
import com.ismeetxd.turbo.ui.common.Route

@Composable
fun NavigationDrawer(
    modifier: Modifier = Modifier,
    drawerState: DrawerState,
    windowWidth: WindowWidthSizeClass = LocalWindowWidthState.current,
    currentRoute: String? = null,
    currentTopDestination: String? = null,
    showQuickSettings: Boolean = true,
    onNavigateToRoute: (String) -> Unit,
    onDismissRequest: suspend () -> Unit,
    gesturesEnabled: Boolean = true,
    footer: @Composable (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Scaffold(
        bottomBar = {
            if (windowWidth != WindowWidthSizeClass.Expanded) {
                NavigationBar {
                    NavigationBarItem(
                        icon = { Icon(if (currentTopDestination == Route.HOME) Icons.Filled.Download else Icons.Outlined.Download, contentDescription = "Download", modifier = Modifier.size(32.dp)) },
                        selected = currentTopDestination == Route.HOME,
                        onClick = { onNavigateToRoute(Route.HOME) }
                    )
                    NavigationBarItem(
                        icon = { Icon(if (currentTopDestination == Route.DOWNLOADS) Icons.Filled.Subscriptions else Icons.Outlined.Subscriptions, contentDescription = "Downloads", modifier = Modifier.size(32.dp)) },
                        selected = currentTopDestination == Route.DOWNLOADS,
                        onClick = { onNavigateToRoute(Route.DOWNLOADS) }
                    )
                    NavigationBarItem(
                        icon = { Icon(if (currentTopDestination == Route.TORRENT) Icons.Filled.SwapVert else Icons.Outlined.SwapVert, contentDescription = "IncogniTorrents", modifier = Modifier.size(32.dp)) },
                        selected = currentTopDestination == Route.TORRENT,
                        onClick = { onNavigateToRoute(Route.TORRENT) }
                    )
                    NavigationBarItem(
                        icon = { Icon(if (currentTopDestination == Route.SETTINGS_PAGE) Icons.Filled.Settings else Icons.Outlined.Settings, contentDescription = "Settings", modifier = Modifier.size(32.dp)) },
                        selected = currentTopDestination == Route.SETTINGS_PAGE,
                        onClick = { onNavigateToRoute(Route.SETTINGS_PAGE) }
                    )
                }
            }
        }
    ) { paddingValues ->
        Row(modifier = Modifier.padding(paddingValues)) {
            if (windowWidth == WindowWidthSizeClass.Expanded) {
                NavigationRailContent(
                    currentTopDestination = currentTopDestination,
                    onNavigateToRoute = onNavigateToRoute
                )
            }
            Box(modifier = Modifier.weight(1f)) {
                content()
            }
        }
    }
}

@Composable
fun NavigationRailItemVariant(
    modifier: Modifier = Modifier,
    icon: @Composable (() -> Unit),
    selected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier =
            modifier
                .size(56.dp)
                .clip(MaterialTheme.shapes.large)
                .background(
                    if (selected) MaterialTheme.colorScheme.secondaryContainer
                    else Color.Transparent
                )
                .selectable(selected = selected, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(
            LocalContentColor provides
                if (selected) MaterialTheme.colorScheme.onSecondaryContainer
                else MaterialTheme.colorScheme.onSurfaceVariant
        ) {
            icon()
        }
    }
}

@Composable
fun NavigationRailContent(
    modifier: Modifier = Modifier,
    currentTopDestination: String? = null,
    onNavigateToRoute: (String) -> Unit,
) {
    Column(
        modifier = modifier.selectableGroup(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val scope = rememberCoroutineScope()
        NavigationRailItemVariant(
            icon = {
                Icon(
                    if (currentTopDestination == Route.HOME) Icons.Filled.Download
                    else Icons.Outlined.Download,
                    stringResource(R.string.download_queue),
                )
            },
            modifier = Modifier,
            selected = currentTopDestination == Route.HOME,
            onClick = { onNavigateToRoute(Route.HOME) },
        )

        NavigationRailItemVariant(
            icon = {
                Icon(
                    if (currentTopDestination == Route.DOWNLOADS) Icons.Filled.Subscriptions
                    else Icons.Outlined.Subscriptions,
                    stringResource(R.string.downloads_history),
                )
            },
            modifier = Modifier,
            selected = currentTopDestination == Route.DOWNLOADS,
            onClick = { onNavigateToRoute(Route.DOWNLOADS) },
        )

        NavigationRailItemVariant(
            icon = {
                Icon(
                    if (currentTopDestination == Route.TORRENT) Icons.Filled.SwapVert
                    else Icons.Outlined.SwapVert,
                    "IncogniTorrents",
                )
            },
            modifier = Modifier,
            selected = currentTopDestination == Route.TORRENT,
            onClick = { onNavigateToRoute(Route.TORRENT) },
        )

        NavigationRailItemVariant(
            icon = {
                Icon(
                    if (currentTopDestination == Route.SETTINGS_PAGE) Icons.Filled.Settings
                    else Icons.Outlined.Settings,
                    stringResource(R.string.settings),
                )
            },
            modifier = Modifier,
            selected = currentTopDestination == Route.SETTINGS_PAGE,
            onClick = { onNavigateToRoute(Route.SETTINGS_PAGE) },
        )
    }
}
