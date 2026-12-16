package com.ismeetxd.turbo.ui.page

import android.webkit.CookieManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.navigation.navigation
import com.ismeetxd.turbo.App
import com.ismeetxd.turbo.R
import com.ismeetxd.turbo.ui.common.HapticFeedback.slightHapticFeedback
import com.ismeetxd.turbo.ui.common.LocalWindowWidthState
import com.ismeetxd.turbo.ui.common.Route
import com.ismeetxd.turbo.ui.common.animatedComposable
import com.ismeetxd.turbo.ui.common.animatedComposableVariant
import com.ismeetxd.turbo.ui.common.arg
import com.ismeetxd.turbo.ui.common.id
import com.ismeetxd.turbo.ui.common.slideInVerticallyComposable
import com.ismeetxd.turbo.ui.common.tabComposable
import com.ismeetxd.turbo.ui.page.downloadv2.configure.DownloadDialogViewModel
import com.ismeetxd.turbo.ui.page.downloadv2.DownloadPageV2
import com.ismeetxd.turbo.ui.page.settings.SettingsPage
import com.ismeetxd.turbo.ui.page.settings.about.AboutPage
import com.ismeetxd.turbo.ui.page.settings.about.CreditsPage
import com.ismeetxd.turbo.ui.page.settings.about.UpdatePage
import com.ismeetxd.turbo.ui.page.settings.appearance.AppearancePreferences
import com.ismeetxd.turbo.ui.page.settings.appearance.DarkThemePreferences
import com.ismeetxd.turbo.ui.page.settings.appearance.LanguagePage
import com.ismeetxd.turbo.ui.page.settings.directory.DownloadDirectoryPreferences
import com.ismeetxd.turbo.ui.page.settings.format.DownloadFormatPreferences
import com.ismeetxd.turbo.ui.page.settings.format.SubtitlePreference
import com.ismeetxd.turbo.ui.page.settings.general.GeneralDownloadPreferences
import com.ismeetxd.turbo.ui.page.settings.interaction.InteractionPreferencePage
import com.ismeetxd.turbo.ui.page.settings.network.CookieProfilePage
import com.ismeetxd.turbo.ui.page.settings.network.CookiesViewModel
import com.ismeetxd.turbo.ui.page.settings.network.NetworkPreferences
import com.ismeetxd.turbo.ui.page.settings.network.WebViewPage
import com.ismeetxd.turbo.ui.page.torrent.TorrentPage
import com.ismeetxd.turbo.ui.page.torrent.TorrentViewModel
import com.ismeetxd.turbo.ui.page.videolist.VideoListPage
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel

private const val TAG = "HomeEntry"

private val TopDestinations =
    listOf(Route.HOME, Route.TASK_LIST, Route.SETTINGS_PAGE, Route.DOWNLOADS, Route.TORRENT)

@Composable
fun AppEntry(
    dialogViewModel: DownloadDialogViewModel,
    torrentViewModel: TorrentViewModel = koinViewModel(),
) {

    val navController = rememberNavController()
    val context = LocalContext.current
    val view = LocalView.current
    val windowWidth = LocalWindowWidthState.current
    val sheetState by dialogViewModel.sheetStateFlow.collectAsStateWithLifecycle()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val versionReport = App.packageInfo.versionName.toString()
    val appName = stringResource(R.string.app_name)
    val scope = rememberCoroutineScope()

    val onNavigateBack: () -> Unit = {
        with(navController) {
            if (currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED) {
                popBackStack()
            }
        }
    }

    val pendingMagnet by torrentViewModel.pendingMagnet.collectAsStateWithLifecycle()
    val pendingTorrentUri by torrentViewModel.pendingTorrentUri.collectAsStateWithLifecycle()
    LaunchedEffect(pendingMagnet, pendingTorrentUri) {
        if ((!pendingMagnet.isNullOrBlank() || pendingTorrentUri != null) &&
            navController.currentDestination?.route != Route.TORRENT
        ) {
            navController.navigate(Route.TORRENT) {
                launchSingleTop = true
                popUpTo(route = Route.HOME)
            }
        }
    }

    if (sheetState is DownloadDialogViewModel.SheetState.Configure) {
        if (navController.currentDestination?.route != Route.HOME) {
            navController.popBackStack(route = Route.HOME, inclusive = false, saveState = true)
        }
    }

    val currentRoute = navController.currentBackStackEntryAsState().value?.destination?.route
    var currentTopDestination by rememberSaveable { mutableStateOf(currentRoute) }

    LaunchedEffect(currentRoute) {
        if (currentRoute in TopDestinations) {
            currentTopDestination = currentRoute
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        NavigationDrawer(
            windowWidth = windowWidth,
            drawerState = drawerState,
            currentRoute = currentRoute,
            currentTopDestination = currentTopDestination,
            showQuickSettings = true,
            gesturesEnabled = currentRoute == Route.HOME,
            onDismissRequest = { drawerState.close() },
            onNavigateToRoute = {
                if (currentRoute != it) {
                    navController.navigate(it) {
                        launchSingleTop = true
                        popUpTo(route = Route.HOME)
                    }
                }
            },
            footer = {
                Text(
                    appName + "\n" + versionReport + "\n" + currentRoute,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 12.dp),
                )
            },
        ) {
            NavHost(
                modifier = Modifier.align(Alignment.Center),
                navController = navController,
                startDestination = Route.HOME,
                enterTransition = {
                    fadeIn(animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing)) +
                        scaleIn(
                            initialScale = 0.985f,
                            animationSpec =
                                tween(durationMillis = 180, easing = FastOutSlowInEasing),
                        )
                },
                exitTransition = {
                    fadeOut(
                        animationSpec = tween(durationMillis = 140, easing = FastOutLinearInEasing)
                    )
                },
                popEnterTransition = {
                    fadeIn(animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing)) +
                        scaleIn(
                            initialScale = 0.985f,
                            animationSpec =
                                tween(durationMillis = 180, easing = FastOutSlowInEasing),
                        )
                },
                popExitTransition = {
                    fadeOut(
                        animationSpec = tween(durationMillis = 140, easing = FastOutLinearInEasing)
                    )
                },
            ) {
                tabComposable(Route.HOME) {
                    DownloadPageV2(
                        dialogViewModel = dialogViewModel,
                        onMenuOpen = {
                            view.slightHapticFeedback()
                            scope.launch { drawerState.open() }
                        },
                    )
                }
                tabComposable(Route.DOWNLOADS) { VideoListPage { onNavigateBack() } }
                tabComposable(Route.TORRENT) { TorrentPage(viewModel = torrentViewModel) }

                settingsGraph(
                    onNavigateBack = onNavigateBack,
                    onNavigateTo = { route ->
                        navController.navigate(route = route) { launchSingleTop = true }
                    },
                )
            }

            AppUpdater()
            YtdlpUpdater()
        }
    }
}

fun NavGraphBuilder.settingsGraph(
    onNavigateBack: () -> Unit,
    onNavigateTo: (route: String) -> Unit,
) {
    navigation(startDestination = Route.SETTINGS_PAGE, route = Route.SETTINGS) {
        animatedComposable(Route.DOWNLOAD_DIRECTORY) {
            DownloadDirectoryPreferences(onNavigateBack)
        }
        tabComposable(Route.SETTINGS_PAGE) {
            SettingsPage(onNavigateBack = onNavigateBack, onNavigateTo = onNavigateTo)
        }
        animatedComposable(Route.GENERAL_DOWNLOAD_PREFERENCES) {
            GeneralDownloadPreferences(onNavigateBack = { onNavigateBack() }) {
                onNavigateTo(Route.TEMPLATE)
            }
        }
        animatedComposable(Route.DOWNLOAD_FORMAT) {
            DownloadFormatPreferences(onNavigateBack = onNavigateBack) {
                onNavigateTo(Route.SUBTITLE_PREFERENCES)
            }
        }
        animatedComposable(Route.SUBTITLE_PREFERENCES) { SubtitlePreference { onNavigateBack() } }
        animatedComposable(Route.ABOUT) {
            AboutPage(
                onNavigateBack = onNavigateBack,
                onNavigateToCreditsPage = { onNavigateTo(Route.CREDITS) },
                onNavigateToUpdatePage = { onNavigateTo(Route.AUTO_UPDATE) },
                onNavigateToDonatePage = { onNavigateTo(Route.DONATE) },
            )
        }
        
        animatedComposable(Route.CREDITS) { CreditsPage(onNavigateBack) }
        animatedComposable(Route.AUTO_UPDATE) { UpdatePage(onNavigateBack) }
        animatedComposable(Route.APPEARANCE) {
            AppearancePreferences(onNavigateBack = onNavigateBack, onNavigateTo = onNavigateTo)
        }
        animatedComposable(Route.INTERACTION) { InteractionPreferencePage(onBack = onNavigateBack) }
        animatedComposable(Route.LANGUAGES) { LanguagePage { onNavigateBack() } }
        animatedComposable(Route.DOWNLOAD_DIRECTORY) {
            DownloadDirectoryPreferences { onNavigateBack() }
        }
        animatedComposable(Route.DARK_THEME) { DarkThemePreferences { onNavigateBack() } }
        animatedComposable(Route.NETWORK_PREFERENCES) {
            NetworkPreferences(
                navigateToCookieProfilePage = { onNavigateTo(Route.COOKIE_PROFILE) }
            ) {
                onNavigateBack()
            }
        }
        animatedComposable(Route.COOKIE_PROFILE) {
            val activity = LocalActivity.current as ComponentActivity
            val cookiesViewModel: CookiesViewModel = koinViewModel(viewModelStoreOwner = activity)
            CookieProfilePage(
                cookiesViewModel = cookiesViewModel,
                navigateToCookieGeneratorPage = { onNavigateTo(Route.COOKIE_GENERATOR_WEBVIEW) },
            ) {
                onNavigateBack()
            }
        }
        animatedComposable(Route.COOKIE_GENERATOR_WEBVIEW) {
            val activity = LocalActivity.current as ComponentActivity
            val cookiesViewModel: CookiesViewModel = koinViewModel(viewModelStoreOwner = activity)
            WebViewPage(cookiesViewModel = cookiesViewModel) {
                onNavigateBack()
                CookieManager.getInstance().flush()
            }
        }
    }
}
